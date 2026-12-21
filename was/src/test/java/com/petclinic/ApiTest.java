package com.petclinic;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.*;
import java.net.http.*;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@org.springframework.test.context.TestExecutionListeners(listeners=org.springframework.test.context.support.DependencyInjectionTestExecutionListener.class)
@org.springframework.context.annotation.Import(ApiTest.FakeChzzk.class)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.datasource.url=jdbc:h2:mem:membership;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE", "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.sql.init.mode=always", "spring.flyway.enabled=false", "spring.session.jdbc.initialize-schema=always"})
class ApiTest {
 @LocalServerPort int port;
 @Autowired JdbcTemplate db;
 @Autowired LiveRepository lives;
 @Autowired LiveMonitor monitor;
 @org.springframework.boot.test.context.TestConfiguration
 static class FakeChzzk {
  @org.springframework.context.annotation.Bean @org.springframework.context.annotation.Primary
  ChzzkClient fakeClient() { var m=new ObjectMapper(); return new ChzzkClient(m) {
   @Override public com.fasterxml.jackson.databind.JsonNode fetchLive(String id) throws java.io.IOException {
    return m.readTree("{\"status\":\"OPEN\",\"liveId\":\"fixture_monitor\",\"openDate\":\"2026-09-01T12:00:00\",\"liveTitle\":\"fixture\",\"liveImageUrl\":\"https://example.test/image_{type}.jpg\",\"concurrentUserCount\":123}");
   }
  }; }
 }
 final ObjectMapper mapper=new ObjectMapper();
 class Browser {
  final HttpClient c=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
  HttpResponse<String> req(String method,String path,String body,boolean csrf,String type) throws Exception {
   var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path));
   if(csrf) { var t=mapper.readTree(req("GET","/api/auth/csrf",null,false,null).body()); b.header(t.path("headerName").asText(),t.path("token").asText()); }
   if(type!=null)b.header("Content-Type",type);
   b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body));
   return c.send(b.build(),HttpResponse.BodyHandlers.ofString());
  }
  HttpResponse<String> json(String method,String path,Object body) throws Exception { return req(method,path,body==null?null:mapper.writeValueAsString(body),true,"application/json"); }
  HttpResponse<String> login(String name,String pass) throws Exception {String form="username="+URLEncoder.encode(name,"UTF-8")+"&password="+URLEncoder.encode(pass,"UTF-8");return req("POST","/api/auth/login",form,true,"application/x-www-form-urlencoded");}
 }
 @Test void probesArePublicAndOtherActuatorPathsAreNot() throws Exception {
  var guest=new Browser();
  for(String path:List.of("/actuator/health/liveness","/actuator/health/readiness")) {
   var res=guest.req("GET",path,null,false,null);
   assertEquals(200,res.statusCode());assertEquals("UP",mapper.readTree(res.body()).path("status").asText());
  }
  assertEquals(401,guest.req("GET","/actuator/health",null,false,null).statusCode());
  assertEquals(401,guest.req("GET","/actuator/env",null,false,null).statusCode());
 }
 @Test void registrationLoginIsolationAndBroadcast() throws Exception {
  String suffix=UUID.randomUUID().toString().replace("-","").substring(0,10),a="userA_"+suffix,b="userB_"+suffix,pass=UUID.randomUUID().toString();
  var A=new Browser();var B=new Browser();var guest=new Browser();
  assertEquals(401,guest.req("GET","/api/schedules",null,false,null).statusCode());
  assertTrue(Set.of(401,403).contains(guest.req("POST","/api/auth/login","username=x",false,"application/x-www-form-urlencoded").statusCode()));
  assertEquals(201,A.json("POST","/api/auth/register",Map.of("username",a,"password",pass)).statusCode());
  assertEquals(409,A.json("POST","/api/auth/register",Map.of("username",a,"password",pass)).statusCode());
  assertEquals(201,B.json("POST","/api/auth/register",Map.of("username",b,"password",pass)).statusCode());
  assertNotEquals(pass,db.queryForObject("SELECT password_hash FROM users WHERE username=?",String.class,a));
  assertEquals(401,A.login(a,UUID.randomUUID().toString()).statusCode());
  assertEquals(200,A.login(a,pass).statusCode());assertEquals(200,B.login(b,pass).statusCode());
  assertEquals(403,A.req("POST","/api/schedules","{}",false,"application/json").statusCode());
  assertEquals(a,mapper.readTree(A.req("GET","/api/auth/me",null,false,null).body()).path("username").asText());
  var s=Map.of("title","A 일정","description","","date","2026-11-12","startTime","10:00","endTime","11:00","status","예정");
  assertEquals(201,A.json("POST","/api/schedules",s).statusCode());
  var list=mapper.readTree(A.req("GET","/api/schedules?date=2026-11-12",null,false,null).body()); assertEquals(1,list.size()); long sid=list.get(0).path("id").asLong();
  assertEquals(0,mapper.readTree(B.req("GET","/api/schedules?date=2026-11-12",null,false,null).body()).size());
  assertEquals(404,B.json("PUT","/api/schedules/"+sid,s).statusCode());assertEquals(404,B.json("DELETE","/api/schedules/"+sid,null).statusCode());
  assertEquals(201,A.json("POST","/api/quests",Map.of("game","g","title","q")).statusCode());
  var quests=mapper.readTree(A.req("GET","/api/quests?date=2026-11-12",null,false,null).body());long qid=quests.get(0).path("id").asLong();
  assertEquals(0,mapper.readTree(B.req("GET","/api/quests?date=2026-11-12",null,false,null).body()).size());
  assertEquals(404,B.json("PUT","/api/quests/"+qid+"/check",Map.of("date","2026-11-12","completed",true)).statusCode());
  assertEquals(404,B.json("DELETE","/api/quests/"+qid,null).statusCode());
  assertEquals(200,A.json("PUT","/api/quests/"+qid+"/check",Map.of("date","2026-11-12","completed",true)).statusCode());
  assertEquals(1,mapper.readTree(A.req("GET","/api/quests/checks?from=2026-11-01&to=2026-11-30",null,false,null).body()).size());
  assertEquals(0,mapper.readTree(B.req("GET","/api/quests/checks?from=2026-11-01&to=2026-11-30",null,false,null).body()).size());
  assertEquals(400,A.req("GET","/api/quests/checks?from=2026-11-30&to=2026-11-01",null,false,null).statusCode());
  assertEquals(400,A.req("GET","/api/quests/checks?from=2024-01-01&to=2026-11-01",null,false,null).statusCode());
  assertEquals(201,A.json("POST","/api/channels",Map.of("channelId","same_channel","name","streamer")).statusCode());
  assertEquals(404,B.req("GET","/api/channels/same_channel/profile",null,false,null).statusCode());
  assertEquals(404,B.json("DELETE","/api/channels/same_channel",null).statusCode());
  assertEquals(201,B.json("POST","/api/channels",Map.of("channelId","same_channel","name","다른 이름")).statusCode());
  assertEquals("streamer",mapper.readTree(A.req("GET","/api/channels",null,false,null).body()).path("channels").get(0).path("name").asText());
  db.update("UPDATE monitor_coordination SET next_poll_at=NULL WHERE monitor_id=1");
  monitor.poll();
  assertEquals(1,mapper.readTree(A.req("GET","/api/schedules?date=2026-09-01",null,false,null).body()).size());
  var liveChannel=mapper.readTree(A.req("GET","/api/channels",null,false,null).body()).path("channels").get(0);
  assertTrue(liveChannel.path("live").asBoolean());assertEquals(123,liveChannel.path("viewers").asInt());assertTrue(liveChannel.toString().contains("https://example.test/image_480.jpg"));
  db.update("UPDATE live_now SET checked_at=?",java.sql.Timestamp.valueOf(LocalDateTime.now().minusHours(1)));
  assertFalse(mapper.readTree(A.req("GET","/api/channels",null,false,null).body()).path("channels").get(0).path("live").asBoolean());
  assertEquals(1,mapper.readTree(B.req("GET","/api/schedules?date=2026-09-01",null,false,null).body()).size());
  assertNotNull(db.queryForObject("SELECT next_poll_at FROM monitor_coordination WHERE monitor_id=1", java.sql.Timestamp.class));
  monitor.poll(); // The saved, future deadline must suppress another execution.
  assertEquals(1,mapper.readTree(A.req("GET","/api/schedules?date=2026-09-01",null,false,null).body()).size());
  db.update("UPDATE monitor_coordination SET next_poll_at=? WHERE monitor_id=1", java.sql.Timestamp.valueOf(LocalDateTime.of(2020,1,1,0,0)));
  monitor.poll(); // A due deadline runs again; duplicate broadcasts must remain deduplicated.
  assertTrue(db.queryForObject("SELECT next_poll_at FROM monitor_coordination WHERE monitor_id=1", java.sql.Timestamp.class).toLocalDateTime().isAfter(LocalDateTime.of(2020,1,1,0,0)));
  assertEquals(1,mapper.readTree(A.req("GET","/api/schedules?date=2026-09-01",null,false,null).body()).size());
  assertEquals(1,mapper.readTree(B.req("GET","/api/schedules?date=2026-09-01",null,false,null).body()).size());
  lives.save("live_"+suffix,"same_channel","streamer","fixture",LocalDateTime.of(2026,10,1,12,0));
  lives.save("live_"+suffix,"same_channel","streamer","fixture",LocalDateTime.of(2026,10,1,12,0));
  assertEquals(1,mapper.readTree(A.req("GET","/api/schedules?date=2026-10-01",null,false,null).body()).size());
  assertEquals(1,mapper.readTree(B.req("GET","/api/schedules?date=2026-10-01",null,false,null).body()).size());
  assertEquals(204,B.json("DELETE","/api/channels/same_channel",null).statusCode());
  assertEquals(1,mapper.readTree(A.req("GET","/api/channels",null,false,null).body()).path("channels").size());
  assertEquals(0,mapper.readTree(B.req("GET","/api/channels",null,false,null).body()).path("channels").size());
  lives.save("live2_"+suffix,"same_channel","streamer","fixture",LocalDateTime.of(2026,10,2,12,0));
  assertEquals(1,mapper.readTree(A.req("GET","/api/schedules?date=2026-10-02",null,false,null).body()).size());
  var detected=mapper.readTree(A.req("GET","/api/schedules?source="+URLEncoder.encode("치지직","UTF-8"),null,false,null).body());
  assertEquals(3,detected.size());assertEquals("2026-10-02",detected.get(0).path("date").asText());
  assertEquals(0,mapper.readTree(B.req("GET","/api/schedules?date=2026-10-02",null,false,null).body()).size());
  assertEquals(204,A.json("POST","/api/auth/logout",null).statusCode());
  assertEquals(401,A.req("GET","/api/schedules",null,false,null).statusCode());
  assertEquals(200,A.login(a,pass).statusCode());assertEquals(1,mapper.readTree(A.req("GET","/api/schedules?date=2026-11-12",null,false,null).body()).size());
  var changed=Map.of("title","수정된 일정","description","","date","2026-11-12","startTime","10:00","endTime","11:00","status","완료");
  assertEquals(200,A.json("PUT","/api/schedules/"+sid,changed).statusCode());
  assertEquals("수정된 일정",mapper.readTree(A.req("GET","/api/schedules?date=2026-11-12",null,false,null).body()).get(0).path("title").asText());
  assertEquals(204,A.json("DELETE","/api/schedules/"+sid,null).statusCode());
  assertEquals(0,mapper.readTree(A.req("GET","/api/schedules?date=2026-11-12",null,false,null).body()).size());
 }
}
