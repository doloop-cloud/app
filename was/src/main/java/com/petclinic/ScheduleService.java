package com.petclinic;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class ScheduleService {
 private final ScheduleRepository repository;
 public ScheduleService(ScheduleRepository repository) { this.repository = repository; }
 public Map<String,Object> health() { repository.checkHealth(); return Collections.singletonMap("status", "UP"); }
 public List<Map<String,Object>> find(String date) {
  if (date != null && !date.isEmpty()) { try { LocalDate.parse(date); } catch(Exception e) { throw new IllegalArgumentException("날짜를 확인해주세요."); } }
  return repository.find(date);
 }
 public List<Map<String,Object>> recent(String source) {
  if(source.length()>20) throw new IllegalArgumentException("출처를 확인해주세요.");
  return repository.recent(source);
 }
 public List<Map<String,Object>> days(String month) {
  YearMonth period;
  try { period = YearMonth.parse(month); } catch(Exception e) { throw new IllegalArgumentException("월을 확인해주세요."); }
  return repository.days(period);
 }
 public void add(ScheduleRequest s) { validate(s); repository.add(s); }
 public int edit(long id, ScheduleRequest s) { validate(s); return repository.edit(id,s); }
 public int delete(long id) { return repository.delete(id); }
 private void validate(ScheduleRequest s) {
  if(s==null || s.title==null || s.title.trim().isEmpty() || s.title.length()>120 || (s.description!=null && s.description.length()>1000)) throw new IllegalArgumentException("제목과 내용을 확인해주세요.");
  try { LocalDate.parse(s.date); LocalTime a=LocalTime.parse(s.startTime), b=LocalTime.parse(s.endTime); if(!b.isAfter(a)) throw new Exception(); } catch(Exception e) { throw new IllegalArgumentException("날짜와 시간을 확인해주세요. 종료 시간은 시작 시간보다 늦어야 합니다."); }
  if(!Arrays.asList("예정","진행중","완료").contains(s.status)) throw new IllegalArgumentException("상태를 확인해주세요.");
 }
}
