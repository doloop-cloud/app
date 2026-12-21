package com.petclinic;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class QuestRepository {
 private final JdbcTemplate db;
 private final CurrentUser user;
 public QuestRepository(JdbcTemplate db,CurrentUser user) { this.db=db; this.user=user; }
 public List<Map<String,Object>> find(String date) { return db.queryForList("SELECT q.id,q.game,q.title,CASE WHEN c.quest_id IS NULL THEN false ELSE true END AS completed FROM quests q LEFT JOIN quest_checks c ON q.id=c.quest_id AND c.check_date=? WHERE q.owner_id=? ORDER BY q.id",date,user.id()); }
 public List<Map<String,Object>> checks(String from,String to) { return db.queryForList("SELECT c.quest_id AS questId,DATE_FORMAT(c.check_date,'%Y-%m-%d') AS date FROM quest_checks c JOIN quests q ON q.id=c.quest_id WHERE q.owner_id=? AND c.check_date>=? AND c.check_date<=? ORDER BY c.check_date",user.id(),from,to); }
 public void add(String game,String title) { db.update("INSERT INTO quests(owner_id,game,title) VALUES(?,?,?)",user.id(),game,title); }
 public int delete(long id) { return db.update("DELETE FROM quests WHERE id=? AND owner_id=?",id,user.id()); }
 public boolean exists(long id) { return db.queryForObject("SELECT COUNT(*) FROM quests WHERE id=? AND owner_id=?",Integer.class,id,user.id())>0; }
 public void check(long id,String date,boolean completed) { if(completed) db.update("INSERT IGNORE INTO quest_checks(quest_id,check_date) SELECT id,? FROM quests WHERE id=? AND owner_id=?",date,id,user.id()); else db.update("DELETE FROM quest_checks WHERE quest_id=? AND check_date=? AND quest_id IN (SELECT id FROM quests WHERE owner_id=?)",id,date,user.id()); }
}
