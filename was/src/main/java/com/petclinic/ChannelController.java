package com.petclinic;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/channels")
public class ChannelController {
 private final ChannelService service;
 public ChannelController(ChannelService service) { this.service=service; }
 @GetMapping("/search") public ResponseEntity<?> search(@RequestParam("q") String query) {
  try { return ResponseEntity.ok(service.search(query)); }
  catch(IllegalArgumentException e) { throw e; }
  catch(Exception e) { return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Collections.singletonMap("message","방송인 검색에 실패했어요. 잠시 후 다시 시도하거나 채널 ID를 직접 입력해주세요.")); }
 }
 @GetMapping("/{id}/profile") public ResponseEntity<?> profile(@PathVariable("id") String id) {
  try { return ResponseEntity.ok(Collections.singletonMap("imageUrl",service.profileImage(id))); }
  catch(NoSuchElementException e) { return ResponseEntity.notFound().build(); }
 }
 @GetMapping public Map<String,Object> find() { return service.find(); }
 @PostMapping public ResponseEntity<?> add(@RequestBody ChannelRequest c) { service.add(c); return ResponseEntity.status(201).build(); }
 @DeleteMapping("/{id}") public ResponseEntity<?> delete(@PathVariable("id") String id) { return ResponseEntity.status(service.delete(id)==0?404:204).build(); }
}
