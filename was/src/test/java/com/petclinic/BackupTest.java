package com.petclinic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import java.nio.file.Path;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class BackupTest {
 @Test void h2BackupAndRestoreSeparateDatabases(@TempDir Path dir) throws Exception {
  String from="jdbc:h2:mem:backup_source;MODE=MySQL;DB_CLOSE_DELAY=-1";
  String to="jdbc:h2:mem:backup_target;MODE=MySQL;DB_CLOSE_DELAY=-1";
  String file=dir.resolve("h2-backup.sql").toAbsolutePath().toString().replace("\\","/").replace("'","''");
  try(var src=DriverManager.getConnection(from,"sa",""); var stmt=src.createStatement()) {
   ScriptUtils.executeSqlScript(src,new ClassPathResource("schema.sql"));
   stmt.executeUpdate("INSERT INTO schedules(title,event_date,start_time,end_time) VALUES('일정','2026-11-12','10:00','11:00')");
   stmt.executeUpdate("INSERT INTO quests(game,title) VALUES('게임','퀘스트')");
   stmt.executeUpdate("INSERT INTO quest_checks VALUES(1,'2026-11-12')");
   stmt.executeUpdate("INSERT INTO channels VALUES('test','방송인')");
   stmt.executeUpdate("INSERT INTO detected_lives(live_id) VALUES('live1')");
   stmt.execute("SCRIPT TO '"+file+"'");
  }
  try(var dst=DriverManager.getConnection(to,"sa",""); var stmt=dst.createStatement()) {
   stmt.execute("RUNSCRIPT FROM '"+file+"'");
   for(String table:new String[]{"schedules","quests","quest_checks","channels","detected_lives"}) {
    try(var rows=stmt.executeQuery("SELECT COUNT(*) FROM "+table)) { assertTrue(rows.next()); assertEquals(1,rows.getInt(1),table); }
   }
   try(var rows=stmt.executeQuery("SELECT title FROM schedules")) { assertTrue(rows.next()); assertEquals("일정",rows.getString(1)); }
  }
 }
}
