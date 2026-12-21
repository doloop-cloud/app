package com.petclinic;
import java.sql.DriverManager;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MigrationTest {
 @Test void legacyRowsRemainUnassignedInIsolatedH2() throws Exception {
  try(var c=DriverManager.getConnection("jdbc:h2:mem:legacy;MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");var s=c.createStatement()) {
   s.execute("CREATE TABLE schedules(id BIGINT PRIMARY KEY,title VARCHAR(120),external_id VARCHAR(100) UNIQUE)");
   s.execute("CREATE TABLE quests(id BIGINT PRIMARY KEY,title VARCHAR(120))");
   s.execute("CREATE TABLE channels(channel_id VARCHAR(64) PRIMARY KEY,name VARCHAR(100))");
   s.execute("INSERT INTO schedules VALUES (1,'legacy','chzzk:legacy')"); s.execute("INSERT INTO quests VALUES (1,'legacy')"); s.execute("INSERT INTO channels VALUES ('old','legacy')");
   s.execute("CREATE TABLE users(id BIGINT AUTO_INCREMENT PRIMARY KEY,username VARCHAR(30) UNIQUE,password_hash VARCHAR(100))");
   s.execute("ALTER TABLE schedules ADD COLUMN owner_id BIGINT"); s.execute("ALTER TABLE quests ADD COLUMN owner_id BIGINT");
   s.execute("CREATE TABLE user_channels(user_id BIGINT,channel_id VARCHAR(64),PRIMARY KEY(user_id,channel_id))");
   try(var r=s.executeQuery("SELECT COUNT(*) FROM schedules WHERE owner_id IS NULL")) {r.next();assertEquals(1,r.getInt(1));}
   try(var r=s.executeQuery("SELECT COUNT(*) FROM quests WHERE owner_id IS NULL")) {r.next();assertEquals(1,r.getInt(1));}
   try(var r=s.executeQuery("SELECT COUNT(*) FROM channels")) {r.next();assertEquals(1,r.getInt(1));}
   try(var r=s.executeQuery("SELECT COUNT(*) FROM user_channels")) {r.next();assertEquals(0,r.getInt(1));}
  }
 }
}
