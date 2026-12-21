package com.petclinic;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
 @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
 @Bean UserDetailsService users(JdbcTemplate db) {
  return username -> db.query("SELECT username,password_hash FROM users WHERE username=?", rs -> {
   if(!rs.next()) throw new UsernameNotFoundException("인증 실패");
   return User.withUsername(rs.getString(1)).password(rs.getString(2)).roles("USER").build();
  },username);
 }
 @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
  http.authorizeHttpRequests(a -> a.requestMatchers("/api/auth/csrf","/api/auth/register","/api/auth/login","/api/health","/actuator/health/liveness","/actuator/health/readiness").permitAll().anyRequest().authenticated())
   .csrf(Customizer.withDefaults())
   .exceptionHandling(e -> e.authenticationEntryPoint((req,res,ex)->{res.setStatus(401);res.setContentType("application/json;charset=UTF-8");res.getWriter().write("{\"message\":\"로그인이 필요해요.\"}");}))
   .formLogin(f -> f.loginProcessingUrl("/api/auth/login").successHandler((req,res,auth)->{res.setStatus(200);res.setContentType("application/json;charset=UTF-8");res.getWriter().write("{\"message\":\"로그인 성공\"}");}).failureHandler((req,res,ex)->{res.setStatus(401);res.setContentType("application/json;charset=UTF-8");res.getWriter().write("{\"message\":\"아이디 또는 비밀번호를 확인해주세요.\"}");}).permitAll())
   .logout(l -> l.logoutUrl("/api/auth/logout").invalidateHttpSession(true).deleteCookies("JSESSIONID", "SESSION").logoutSuccessHandler((req,res,auth)->res.setStatus(204)));
  return http.build();
 }
}
