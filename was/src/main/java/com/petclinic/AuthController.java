package com.petclinic;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/auth")
public class AuthController {
 private final JdbcTemplate db; private final PasswordEncoder encoder;
 public AuthController(JdbcTemplate db,PasswordEncoder encoder) { this.db=db; this.encoder=encoder; }
 public static class Credentials { public String username,password; }
 @GetMapping("/csrf") public Map<String,String> csrf(CsrfToken token) { return Map.of("token",token.getToken(),"headerName",token.getHeaderName()); }
 @GetMapping("/me") public Map<String,String> me(Principal principal) { return Map.of("username",principal.getName()); }
 @PostMapping("/register") public ResponseEntity<?> register(@RequestBody Credentials c) {
  if(c==null || c.username==null || !c.username.matches("[A-Za-z0-9_]{4,30}")) throw new IllegalArgumentException("아이디는 영문, 숫자, 밑줄 4~30자로 입력해주세요.");
  if(c.password==null || c.password.length()<10 || c.password.getBytes(StandardCharsets.UTF_8).length>72) throw new IllegalArgumentException("비밀번호는 10자 이상, UTF-8 기준 72바이트 이하로 입력해주세요.");
  try { db.update("INSERT INTO users(username,password_hash) VALUES(?,?)",c.username,encoder.encode(c.password)); }
  catch(DuplicateKeyException e) { return ResponseEntity.status(409).body(Map.of("message","이미 사용 중인 아이디예요.")); }
  return ResponseEntity.status(201).build();
 }
}
