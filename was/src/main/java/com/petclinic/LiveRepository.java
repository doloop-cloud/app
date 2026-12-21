package com.petclinic;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class LiveRepository {
 private final JdbcTemplate db;
 public LiveRepository(JdbcTemplate db) { this.db=db; }
 // Delete-then-insert is safe here: MonitorCoordinator lets only one worker poll at a time.
 public void setLive(String channelId,String title,String imageUrl,int viewers,String category,LocalDateTime checkedAt) {
  db.update("DELETE FROM live_now WHERE channel_id=?",channelId);
  db.update("INSERT INTO live_now(channel_id,live_title,image_url,viewers,category,checked_at) VALUES(?,?,?,?,?,?)",channelId,title,imageUrl,viewers,category,checkedAt);
 }
 public void clearLive(String channelId) { db.update("DELETE FROM live_now WHERE channel_id=?",channelId); }
 public boolean seen(String id) { return db.queryForObject("SELECT COUNT(*) FROM detected_lives WHERE live_id=?",Integer.class,id)>0; }
 @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NESTED)
 public void save(String id,String channelId,String name,String detail,LocalDateTime start) {
  db.update("INSERT IGNORE INTO schedules(owner_id,title,description,event_date,start_time,end_time,status,source,external_id) SELECT user_id,?,?,?,?,?,'진행중','치지직',? FROM user_channels WHERE channel_id=?", "[방송] " + name, detail.substring(0,Math.min(detail.length(),1000)),start.toLocalDate().toString(),start.toLocalTime().toString(),start.toLocalTime().plusMinutes(1).toString(),"chzzk:"+id,channelId);
  db.update("INSERT IGNORE INTO detected_lives(live_id) VALUES(?)",id);
 }
}
