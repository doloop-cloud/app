package com.petclinic;

import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.io.InputStream;
import java.io.IOException;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/** Existing unofficial CHZZK endpoints: behavior may change without notice. */
@Component
public class ChzzkClient {
 private final ObjectMapper mapper;
 private final String baseUrl;
 @org.springframework.beans.factory.annotation.Autowired
 public ChzzkClient(ObjectMapper mapper) { this(mapper,"https://api.chzzk.naver.com"); }
 ChzzkClient(ObjectMapper mapper,String baseUrl) { this.mapper=mapper; this.baseUrl=baseUrl; }
 private JsonNode get(String path,int connectTimeout,int readTimeout) throws IOException {
  HttpURLConnection con=(HttpURLConnection)new URL(baseUrl+path).openConnection();
  try {
   con.setConnectTimeout(connectTimeout); con.setReadTimeout(readTimeout); con.setRequestProperty("Accept","application/json");
   int code=con.getResponseCode(); if(code!=200) throw new IOException("치지직 조회 HTTP " + code);
   try(InputStream input=con.getInputStream()) { return mapper.readTree(input); }
  } finally { con.disconnect(); }
 }
 public List<Map<String,String>> search(String keyword) throws IOException {
  JsonNode data=get("/service/v1/search/channels?keyword="+URLEncoder.encode(keyword,"UTF-8")+"&offset=0&size=10",5000,8000).path("content").path("data");
  if(!data.isArray()) throw new IOException("unexpected search response");
  List<Map<String,String>> result=new ArrayList<>();
  for(JsonNode item:data) {
   JsonNode c=item.path("channel"); String id=c.path("channelId").asText(""), name=c.path("channelName").asText("");
   if(id.matches("[a-zA-Z0-9_-]{1,64}") && !name.trim().isEmpty() && name.length()<=100) { Map<String,String> channel=new HashMap<>(); channel.put("channelId",id); channel.put("name",name); channel.put("imageUrl",safeImageUrl(c.path("channelImageUrl").asText(""))); result.add(channel); }
  }
  return result;
 }
 /** Optional image URL from the existing unofficial channel detail endpoint. */
 public String profileImage(String channelId) throws IOException {
  JsonNode content=get("/service/v1/channels/"+channelId,3000,4000).path("content");
  if(!content.isObject() || !channelId.equals(content.path("channelId").asText())) throw new IOException("unexpected channel response");
  return safeImageUrl(content.path("channelImageUrl").asText(""));
 }
 String safeImageUrl(String value) {
  try {
   if(value.length()>2048) return "";
   java.net.URI uri=java.net.URI.create(value);
   if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null) return "";
   return uri.toASCIIString();
  } catch(IllegalArgumentException e) { return ""; }
 }
 public JsonNode fetchLive(String channelId) throws IOException {
  JsonNode content=get("/service/v3/channels/"+channelId+"/live-detail",10000,10000).path("content");
  if(!content.isObject()) throw new IOException("예상하지 못한 치지직 응답");
  return content;
 }
}
