package com.petclinic;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class ChannelRepository {
 private final JdbcTemplate db;
 private final CurrentUser user;
 public ChannelRepository(JdbcTemplate db,CurrentUser user) { this.db=db; this.user=user; }
 // A live row the monitor has not refreshed for three polls (15 min) is treated as ended.
 public List<Map<String,Object>> find() { return db.queryForList("SELECT c.channel_id AS channelId,c.name,l.channel_id IS NOT NULL AS live,l.live_title AS liveTitle,l.image_url AS liveImageUrl,l.viewers,l.category FROM channels c JOIN user_channels uc ON uc.channel_id=c.channel_id LEFT JOIN live_now l ON l.channel_id=c.channel_id AND l.checked_at>=? WHERE uc.user_id=? ORDER BY c.name",java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Seoul")).minusMinutes(15),user.id()); }
 public boolean exists(String id) { return db.queryForObject("SELECT COUNT(*) FROM user_channels WHERE user_id=? AND channel_id=?",Integer.class,user.id(),id)>0; }
 public List<Map<String,Object>> forMonitoring() { return db.queryForList("SELECT DISTINCT c.channel_id,c.name FROM channels c JOIN user_channels uc ON uc.channel_id=c.channel_id"); }
 @org.springframework.transaction.annotation.Transactional public void add(String id,String name) { db.update("INSERT IGNORE INTO channels(channel_id,name) VALUES(?,?)",id,name); db.update("INSERT IGNORE INTO user_channels(user_id,channel_id) VALUES(?,?)",user.id(),id); }
 public int delete(String id) { return db.update("DELETE FROM user_channels WHERE user_id=? AND channel_id=?",user.id(),id); }
}
