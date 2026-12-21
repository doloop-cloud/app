package com.petclinic;

import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class QuestService {
 private final QuestRepository repository;
 public QuestService(QuestRepository repository) { this.repository=repository; }
 private void validateDate(String date) { try { LocalDate.parse(date); } catch(Exception e) { throw new IllegalArgumentException("날짜를 확인해주세요."); } }
 public List<Map<String,Object>> find(String date) { validateDate(date); return repository.find(date); }
 public List<Map<String,Object>> checks(String from,String to) {
  LocalDate a,b;
  try { a=LocalDate.parse(from); b=LocalDate.parse(to); } catch(Exception e) { throw new IllegalArgumentException("날짜를 확인해주세요."); }
  if(b.isBefore(a)||a.plusDays(366).isBefore(b)) throw new IllegalArgumentException("기간은 1년 이내로 지정해주세요.");
  return repository.checks(a.toString(),b.toString());
 }
 public void add(QuestRequest q) {
  if(q==null||q.game==null||q.title==null||q.game.trim().isEmpty()||q.title.trim().isEmpty()||q.game.length()>50||q.title.length()>120) throw new IllegalArgumentException("시간대와 할 일을 확인해주세요.");
  repository.add(q.game.trim(),q.title.trim());
 }
 public int delete(long id) { return repository.delete(id); }
 public boolean check(long id,QuestCheckRequest c) { validateDate(c.date); if(!repository.exists(id)) return false; repository.check(id,c.date,c.completed); return true; }
}
