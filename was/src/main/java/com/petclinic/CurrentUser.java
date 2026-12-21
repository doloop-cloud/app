package com.petclinic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
@Component
public class CurrentUser {
 private final JdbcTemplate db;
 public CurrentUser(JdbcTemplate db) { this.db=db; }
 public long id() { return db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,SecurityContextHolder.getContext().getAuthentication().getName()); }
}
