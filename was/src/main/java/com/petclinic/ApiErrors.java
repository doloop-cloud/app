package com.petclinic;
import java.util.Collections;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice
public class ApiErrors {
 @ExceptionHandler(IllegalArgumentException.class)
 public ResponseEntity<?> bad(IllegalArgumentException e) { return ResponseEntity.badRequest().body(Collections.singletonMap("message",e.getMessage())); }
}
