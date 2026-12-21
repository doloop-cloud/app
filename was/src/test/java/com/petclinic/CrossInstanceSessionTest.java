package com.petclinic;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import static org.junit.jupiter.api.Assertions.*;

class CrossInstanceSessionTest {
 private final ObjectMapper json = new ObjectMapper();
 private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();

 private ConfigurableApplicationContext start(String url) {
  return new SpringApplicationBuilder(PetclinicApplication.class).run(
   "--server.port=0", "--spring.datasource.url="+url, "--spring.datasource.driver-class-name=org.h2.Driver",
   "--spring.datasource.username=sa", "--spring.datasource.password=", "--spring.sql.init.mode=never",
   "--spring.session.jdbc.initialize-schema=never", "--spring.main.banner-mode=off");
 }
 private int port(ConfigurableApplicationContext context) {
  return ((ServletWebServerApplicationContext)context).getWebServer().getPort();
 }
 private HttpResponse<String> request(int port, String method, String path, String body, String type, int tokenPort) throws Exception {
  HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path));
  if (type != null) request.header("Content-Type", type);
  if (tokenPort > 0) {
   var csrf = json.readTree(request(tokenPort,"GET","/api/auth/csrf",null,null,0).body());
   request.header(csrf.path("headerName").asText(),csrf.path("token").asText());
  }
  request.method(method,body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
  return client.send(request.build(),HttpResponse.BodyHandlers.ofString());
 }
 @Test void separateApplicationContextsShareAuthenticationCsrfAndLogout() throws Exception {
  String url="jdbc:h2:mem:multi_"+UUID.randomUUID().toString().replace("-","")+";MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE";
  JdbcDataSource source=new JdbcDataSource(); source.setURL(url); source.setUser("sa"); source.setPassword("");
  new ResourceDatabasePopulator(new ClassPathResource("schema.sql"), new ClassPathResource("org/springframework/session/jdbc/schema-h2.sql")).execute(source);
  String name="tester_"+UUID.randomUUID().toString().substring(0,8), password=UUID.randomUUID().toString();
  try (ConfigurableApplicationContext a=start(url); ConfigurableApplicationContext b=start(url)) {
   int pa=port(a), pb=port(b);
   assertNotEquals(pa,pb);
   assertNotSame(a.getBean(MonitorCoordinator.class),b.getBean(MonitorCoordinator.class));
   assertEquals(201,request(pa,"POST","/api/auth/register",json.writeValueAsString(Map.of("username",name,"password",password)),"application/json",pa).statusCode());
   String form="username="+URLEncoder.encode(name,StandardCharsets.UTF_8)+"&password="+URLEncoder.encode(password,StandardCharsets.UTF_8);
   assertEquals(200,request(pa,"POST","/api/auth/login",form,"application/x-www-form-urlencoded",pa).statusCode());
   assertEquals(name,json.readTree(request(pb,"GET","/api/auth/me",null,null,0).body()).path("username").asText());
   String schedule=json.writeValueAsString(Map.of("title","fixture","description","","date","2026-11-20","startTime","10:00","endTime","11:00","status","예정"));
   assertEquals(201,request(pb,"POST","/api/schedules",schedule,"application/json",pa).statusCode());
   var items=json.readTree(request(pa,"GET","/api/schedules?date=2026-11-20",null,null,0).body());
   assertEquals(1,items.size());
   long id=items.get(0).path("id").asLong();
   String changed=json.writeValueAsString(Map.of("title","changed","description","","date","2026-11-20","startTime","10:00","endTime","11:00","status","완료"));
   assertEquals(200,request(pb,"PUT","/api/schedules/"+id,changed,"application/json",pa).statusCode());
   assertEquals("changed",json.readTree(request(pa,"GET","/api/schedules?date=2026-11-20",null,null,0).body()).get(0).path("title").asText());
   assertEquals(204,request(pb,"DELETE","/api/schedules/"+id,null,null,pa).statusCode());
   assertEquals(0,json.readTree(request(pa,"GET","/api/schedules?date=2026-11-20",null,null,0).body()).size());
   assertTrue(Set.of(401,403).contains(request(pb,"POST","/api/schedules",schedule,"application/json",0).statusCode()));
   a.close();
   assertEquals(200,request(pb,"GET","/api/auth/me",null,null,0).statusCode());
   try (ConfigurableApplicationContext restarted=start(url)) {
    int pr=port(restarted);
    assertEquals(200,request(pr,"GET","/api/auth/me",null,null,0).statusCode());
    assertEquals(204,request(pb,"POST","/api/auth/logout",null,null,pr).statusCode());
    assertEquals(401,request(pr,"GET","/api/auth/me",null,null,0).statusCode());
   }
  }
 }
}
