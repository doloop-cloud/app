package com.petclinic;

import java.sql.Timestamp;
import java.util.function.Supplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** A single shared row serializes workers using a database transaction. */
@Component
public class MonitorCoordinator {
 private final JdbcTemplate db;
 public MonitorCoordinator(JdbcTemplate db) { this.db = db; }

 public String status() {
  try { return db.queryForObject("SELECT status FROM monitor_coordination WHERE monitor_id=1", String.class); }
  catch (org.springframework.dao.DataAccessException e) { return "방송 감지 상태를 확인할 수 없습니다. DB 마이그레이션을 확인해주세요."; }
 }

 @Transactional
 public boolean runIfDue(Supplier<String> work) {
  // NOWAIT: a competing worker skips instead of occupying a connection while waiting.
  // Request a JDBC Timestamp explicitly: getObject() can return LocalDateTime for MySQL DATETIME.
  var rows = db.query("SELECT next_poll_at FROM monitor_coordination WHERE monitor_id=1 FOR UPDATE NOWAIT",
    (rs, rowNum) -> rs.getTimestamp("next_poll_at"));
  if (rows.size() != 1) throw new IllegalStateException("방송 감지 DB 마이그레이션이 필요합니다.");
  Timestamp next = rows.get(0);
  Timestamp now = db.queryForObject("SELECT CURRENT_TIMESTAMP",Timestamp.class);
  if(next != null && next.after(now)) return false;
  String status = work.get();
  // Set the interval after completion, like the original fixedDelay scheduler.
  Timestamp finished = db.queryForObject("SELECT CURRENT_TIMESTAMP",Timestamp.class);
  db.update("UPDATE monitor_coordination SET status=?, next_poll_at=? WHERE monitor_id=1",status,Timestamp.valueOf(finished.toLocalDateTime().plusMinutes(5)));
  return true;
 }
}
