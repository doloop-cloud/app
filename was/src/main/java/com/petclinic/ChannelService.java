package com.petclinic;
import java.io.IOException;
import java.util.*;
import org.springframework.stereotype.Service;
@Service
public class ChannelService {
 private final ChannelRepository repository;
 private final ChzzkClient client;
 private final LiveMonitor monitor;
 private final Map<String,ImageCache> images=new java.util.concurrent.ConcurrentHashMap<>();
 private record ImageCache(String url,long expiresAt) {}
 public ChannelService(ChannelRepository repository,ChzzkClient client,LiveMonitor monitor) { this.repository=repository; this.client=client; this.monitor=monitor; }
 public List<Map<String,String>> search(String query) throws IOException {
  String keyword=query==null?"":query.trim();
  if(keyword.isEmpty()||keyword.length()>50) throw new IllegalArgumentException("방송인 이름을 1~50자로 입력해주세요.");
  return client.search(keyword);
 }
 public Map<String,Object> find() { Map<String,Object> r=new HashMap<>(); r.put("channels",repository.find()); r.put("monitor",monitor.status()); return r; }
 public void add(ChannelRequest c) {
  if(c==null||c.channelId==null||!c.channelId.matches("[a-zA-Z0-9_-]{1,64}")||c.name==null||c.name.trim().isEmpty()||c.name.length()>100) throw new IllegalArgumentException("채널 ID와 이름을 확인해주세요.");
  repository.add(c.channelId,c.name.trim());
 }
 public String profileImage(String id) {
  if(id==null || !id.matches("[a-zA-Z0-9_-]{1,64}")) throw new IllegalArgumentException("채널 ID를 확인해주세요.");
  if(!repository.exists(id)) throw new NoSuchElementException("등록되지 않은 채널입니다.");
  long now=System.currentTimeMillis(); ImageCache cached=images.get(id);
  if(cached!=null && cached.expiresAt()>now) return cached.url();
  String url="";
  try { url=client.profileImage(id); } catch(Exception e) { /* UI displays initial on failure. */ }
  if(images.size()>=512) images.clear();
  images.put(id,new ImageCache(url,now+(url.isEmpty()?120_000L:3_600_000L)));
  return url;
 }
 public int delete(String id) { images.remove(id); return repository.delete(id); }
}
