package com.petclinic;

import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/quests")
public class QuestController {
 private final QuestService service;
 public QuestController(QuestService service) { this.service=service; }
 @GetMapping public List<Map<String,Object>> find(@RequestParam("date") String date) { return service.find(date); }
 @GetMapping("/checks") public List<Map<String,Object>> checks(@RequestParam("from") String from,@RequestParam("to") String to) { return service.checks(from,to); }
 @PostMapping public ResponseEntity<?> add(@RequestBody QuestRequest q) { service.add(q); return ResponseEntity.status(201).build(); }
 @DeleteMapping("/{id}") public ResponseEntity<?> delete(@PathVariable("id") long id) { return ResponseEntity.status(service.delete(id)==0?404:204).build(); }
 @PutMapping("/{id}/check") public ResponseEntity<?> check(@PathVariable("id") long id,@RequestBody QuestCheckRequest check) { return service.check(id,check) ? ResponseEntity.ok().build() : ResponseEntity.notFound().build(); }
}
