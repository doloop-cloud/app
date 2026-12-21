package com.petclinic;

import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ScheduleController {
 private final ScheduleService service;
 public ScheduleController(ScheduleService service) { this.service = service; }
 @GetMapping("/health") public Map<String,Object> health() { return service.health(); }
 @GetMapping("/schedules") public List<Map<String,Object>> schedules(@RequestParam(value="date",required=false) String date,@RequestParam(value="source",required=false) String source) { return source==null||source.isEmpty() ? service.find(date) : service.recent(source); }
 @GetMapping("/schedule-days") public List<Map<String,Object>> days(@RequestParam("month") String month) { return service.days(month); }
 @PostMapping("/schedules") public ResponseEntity<?> add(@RequestBody ScheduleRequest request) { service.add(request); return ResponseEntity.status(201).build(); }
 @PutMapping("/schedules/{id}") public ResponseEntity<?> edit(@PathVariable("id") long id, @RequestBody ScheduleRequest request) { return ResponseEntity.status(service.edit(id,request) == 0 ? 404 : 200).build(); }
 @DeleteMapping("/schedules/{id}") public ResponseEntity<?> delete(@PathVariable("id") long id) { return ResponseEntity.status(service.delete(id) == 0 ? 404 : 204).build(); }
}
