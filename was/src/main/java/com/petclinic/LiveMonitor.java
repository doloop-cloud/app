package com.petclinic;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.scheduling.annotation.Scheduled;

@org.springframework.stereotype.Component
public class LiveMonitor {
 private final ChannelRepository channels;
 private final LiveRepository lives;
 private final ChzzkClient client;
 private final MonitorCoordinator coordinator;
 private final boolean enabled;
 public LiveMonitor(ChannelRepository channels, LiveRepository lives, ChzzkClient client, MonitorCoordinator coordinator,
                    @org.springframework.beans.factory.annotation.Value("${petclinic.monitor.enabled:true}") boolean enabled) {
  this.channels = channels; this.lives = lives; this.client = client; this.coordinator = coordinator; this.enabled = enabled;
 }
 public String status() { return coordinator.status(); }

 @Scheduled(fixedDelay=300000, initialDelay=15000)
 public void poll() {
  if (!enabled) return;
  try { coordinator.runIfDue(this::checkChannels); }
  catch (org.springframework.dao.PessimisticLockingFailureException | org.springframework.dao.QueryTimeoutException e) { /* Another worker is checking or the lock timed out. */ }
  catch (Exception e) {
   // Log the exception type and an application source location, never exception messages or request data.
   String location = java.util.Arrays.stream(e.getStackTrace())
     .filter(frame -> frame.getClassName().startsWith("com.petclinic."))
     .findFirst().map(frame -> frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber())
     .orElse("위치 확인 불가");
   System.err.println("방송 감지 실행 실패: " + e.getClass().getSimpleName() + " (" + location + ")");
  }
 }

 private String checkChannels() {
  try {
   List<Map<String,Object>> channels = this.channels.forMonitoring();
   if (channels.isEmpty()) return "등록된 채널이 없습니다.";
   int checked = 0, errors = 0;
   for (Map<String,Object> entry : channels) {
    String channelId = (String) entry.get("channel_id");
    String name = (String) entry.get("name");
    try {
     if (channelId == null || !channelId.matches("[a-zA-Z0-9_-]{1,64}")) throw new IOException("채널 ID 오류");
     JsonNode live = client.fetchLive(channelId);
     String status = live.path("status").asText();
     if ("OPEN".equals(status)) { saveNow(live, channelId); saveLive(live, channelId, name); }
     else if ("CLOSE".equals(status) || "CLOSED".equals(status)) lives.clearLive(channelId);
     else throw new IOException("알 수 없는 방송 상태");
     checked++;
    } catch (Exception e) {
     errors++;
     // External exception messages can contain request URLs or sensitive values.
     System.err.println("치지직 채널 확인 실패: " + e.getClass().getSimpleName());
    }
   }
   String time = LocalDateTime.now(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"));
   return errors == 0 ? "정상 확인: " + time + " · " + checked + "개 채널 (5분 간격)" : "일부 채널 확인 실패: " + errors + "개 · 성공 " + checked + "개. 로그를 확인해주세요.";
  } catch (Exception e) {
   System.err.println("방송 확인 실패: " + e.getClass().getSimpleName());
   throw e;
  }
 }

 private void saveNow(JsonNode live, String channelId) {
  // Thumbnails come as a template with a {type} size slot; 480 is enough for a card.
  String image = client.safeImageUrl(live.path("liveImageUrl").asText("").replace("{type}", "480"));
  lives.setLive(channelId, cut(live.path("liveTitle").asText(""), 200), image, Math.max(0, live.path("concurrentUserCount").asInt(0)),
    cut(live.path("liveCategoryValue").asText(""), 100), LocalDateTime.now(ZoneId.of("Asia/Seoul")));
 }
 private static String cut(String value, int max) { return value.length() <= max ? value : value.substring(0, max); }

 private void saveLive(JsonNode live, String channelId, String name) {
  String id = live.path("liveId").asText("");
  if (id.isEmpty() || "null".equals(id)) throw new IllegalArgumentException("방송 ID 누락");
  LocalDateTime start = parseDate(live.path("openDate").asText());
  String detail = live.path("liveTitle").asText("");
  lives.save(id,channelId,name,detail,start);
 }
 private LocalDateTime parseDate(String raw) {
  try { return OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.of("Asia/Seoul")).toLocalDateTime(); } catch (Exception ignored) {}
  try { return Instant.parse(raw).atZone(ZoneId.of("Asia/Seoul")).toLocalDateTime(); } catch (Exception ignored) {}
  try { return LocalDateTime.parse(raw.replace(" ", "T")); } catch (Exception ignored) { throw new IllegalArgumentException("방송 시작 시간 형식 오류"); }
 }
}
