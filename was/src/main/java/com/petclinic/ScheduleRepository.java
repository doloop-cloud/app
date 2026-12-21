package com.petclinic;

import java.time.YearMonth;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ScheduleRepository {
 private final JdbcTemplate db;
 private final CurrentUser user;
 public ScheduleRepository(JdbcTemplate db, CurrentUser user) { this.db = db; this.user=user; }
 private static final String SELECT="SELECT id,title,description,DATE_FORMAT(event_date,'%Y-%m-%d') AS date,TIME_FORMAT(start_time,'%H:%i') AS startTime,TIME_FORMAT(end_time,'%H:%i') AS endTime,status,source FROM schedules";
 public void checkHealth() { db.queryForObject("SELECT 1",Integer.class); }
 public List<Map<String,Object>> find(String date) {
  return date == null || date.isEmpty() ? db.queryForList(SELECT + " WHERE owner_id=? ORDER BY event_date,start_time LIMIT 500",user.id()) : db.queryForList(SELECT + " WHERE owner_id=? AND event_date=? ORDER BY start_time",user.id(),date);
 }
 public List<Map<String,Object>> recent(String source) { return db.queryForList(SELECT + " WHERE owner_id=? AND source=? ORDER BY event_date DESC,start_time DESC LIMIT 100",user.id(),source); }
 public List<Map<String,Object>> days(YearMonth period) { return db.queryForList("SELECT DATE_FORMAT(event_date,'%Y-%m-%d') AS date, COUNT(*) AS count FROM schedules WHERE owner_id=? AND event_date>=? AND event_date<? GROUP BY event_date ORDER BY event_date",user.id(),period.atDay(1).toString(),period.plusMonths(1).atDay(1).toString()); }
 public void add(ScheduleRequest s) { db.update("INSERT INTO schedules(owner_id,title,description,event_date,start_time,end_time,status) VALUES(?,?,?,?,?,?,?)",user.id(),s.title.trim(),s.description==null?"":s.description,s.date,s.startTime,s.endTime,s.status); }
 public int edit(long id, ScheduleRequest s) { return db.update("UPDATE schedules SET title=?,description=?,event_date=?,start_time=?,end_time=?,status=? WHERE id=? AND owner_id=?",s.title.trim(),s.description==null?"":s.description,s.date,s.startTime,s.endTime,s.status,id,user.id()); }
 public int delete(long id) { return db.update("DELETE FROM schedules WHERE id=? AND owner_id=?",id,user.id()); }
}
