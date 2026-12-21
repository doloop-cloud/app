package com.petclinic;

import java.sql.Timestamp;
import java.sql.ResultSet;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

class MonitorCoordinatorTest {
 private JdbcTemplate db;
 private MonitorCoordinator coordinator;
 private TransactionTemplate tx;

 @BeforeEach void setUp() {
  JdbcDataSource source = new JdbcDataSource();
  source.setURL("jdbc:h2:mem:monitor_" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=1000");
  db = new JdbcTemplate(source);
  db.execute("CREATE TABLE monitor_coordination (monitor_id INT PRIMARY KEY, status VARCHAR(255), next_poll_at DATETIME)");
  db.update("INSERT INTO monitor_coordination VALUES (1, 'initial', NULL)");
  coordinator = new MonitorCoordinator(db);
  tx = new TransactionTemplate(new DataSourceTransactionManager((DataSource)source));
 }

 @Test void nullFutureAndPastDeadlinesControlRepeatedPolls() {
  AtomicInteger calls = new AtomicInteger();
  assertTrue(Boolean.TRUE.equals(tx.execute(s -> coordinator.runIfDue(() -> { calls.incrementAndGet(); return "ok"; }))));
  assertNotNull(db.queryForObject("SELECT next_poll_at FROM monitor_coordination", Timestamp.class));
  assertFalse(Boolean.TRUE.equals(tx.execute(s -> coordinator.runIfDue(() -> { calls.incrementAndGet(); return "ok"; }))));
  db.update("UPDATE monitor_coordination SET next_poll_at=?", Timestamp.valueOf(LocalDateTime.of(2020,1,1,0,0)));
  assertTrue(Boolean.TRUE.equals(tx.execute(s -> coordinator.runIfDue(() -> { calls.incrementAndGet(); return "ok again"; }))));
  assertEquals(2, calls.get());
  assertEquals("ok again", coordinator.status());
 }

 @Test void rowMapperRequestsTimestampEvenIfDriverObjectWouldBeLocalDateTime() {
  Timestamp due = Timestamp.valueOf(LocalDateTime.of(2020,1,1,0,0));
  Timestamp now = Timestamp.valueOf(LocalDateTime.of(2026,1,1,0,0));
  ResultSet rs = (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ResultSet.class}, (proxy, method, args) -> {
   if (method.getName().equals("getObject")) return due.toLocalDateTime();
   if (method.getName().equals("getTimestamp")) return due;
   throw new UnsupportedOperationException(method.getName());
  });
  JdbcTemplate fake = new JdbcTemplate() {
   @Override public <T> List<T> query(String sql, RowMapper<T> mapper) {
    try { return java.util.Collections.singletonList(mapper.mapRow(rs, 0)); }
    catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
   }
   @Override public <T> T queryForObject(String sql, Class<T> type) { return type.cast(now); }
   @Override public int update(String sql, Object... args) { return 1; }
  };
  assertTrue(new MonitorCoordinator(fake).runIfDue(() -> "ok"));
 }

 @Test void workerErrorRollsBackAndLaterWorkerCanRetry() {
  assertThrows(IllegalStateException.class, () -> tx.execute(s -> coordinator.runIfDue(() -> { throw new IllegalStateException("fixture"); })));
  assertNull(db.queryForObject("SELECT next_poll_at FROM monitor_coordination", Timestamp.class));
  assertTrue(Boolean.TRUE.equals(tx.execute(s -> coordinator.runIfDue(() -> "recovered"))));
 }

 @Test void h2TwoTransactionsDoNotBothExecuteWork() throws Exception {
  CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
  AtomicInteger calls = new AtomicInteger();
  try (var executor = Executors.newFixedThreadPool(2)) {
   var first = executor.submit(() -> tx.execute(s -> coordinator.runIfDue(() -> {
    calls.incrementAndGet(); entered.countDown();
    try { if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("timeout"); }
    catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
    return "first";
   })));
   assertTrue(entered.await(5, TimeUnit.SECONDS));
   var second = executor.submit(() -> {
    try { return tx.execute(s -> coordinator.runIfDue(() -> { calls.incrementAndGet(); return "second"; })); }
    catch (org.springframework.dao.DataAccessException e) { return false; }
   });
   try { assertFalse(Boolean.TRUE.equals(second.get(4, TimeUnit.SECONDS))); }
   finally { release.countDown(); }
   assertTrue(Boolean.TRUE.equals(first.get(5, TimeUnit.SECONDS)));
   assertEquals(1, calls.get());
  }
 }
}
