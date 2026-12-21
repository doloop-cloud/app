'use strict';
// Hash-routed views. app.js still loads every panel; this file switches views, moves the routine and
// channel panels between the overview and their own pages, and fills the two history panels.
(() => {
 // Hash names must not match an element id, or the browser scrolls to that element.
 const names=['today','routines','live'];
 const isOpen=name=>!document.querySelector(`[data-view="${name}"]`).hidden;

 function show(){
  const name=names.includes(location.hash.slice(1))?location.hash.slice(1):'today';
  document.querySelectorAll('[data-view]').forEach(v=>{v.hidden=v.dataset.view!==name});
  // Moving (not copying) keeps one copy of each panel, so app.js ids and listeners stay valid.
  const side=$('[data-slot="today"]');
  if(name==='routines')$('[data-slot="routines"]').append($('#quests-panel'));else side.prepend($('#quests-panel'));
  if(name==='live')$('[data-slot="live"]').append($('#channels-panel'));else side.append($('#channels-panel'));
  document.querySelectorAll('[data-nav]').forEach(a=>{
   const on=a.dataset.nav===name;
   a.classList.toggle('nav-active',on);
   if(on)a.setAttribute('aria-current','page');else a.removeAttribute('aria-current');
  });
  if(name==='routines')loadRoutines();
  if(name==='live')loadLives();
 }

 // ---------- routine history: the last 5 weeks, aligned to the weekday columns ----------
 let routineSerial=0;
 async function loadRoutines(){
  const serial=++routineSerial,end=today(),start=fromDate(end);
  start.setDate(start.getDate()-28-start.getDay());
  try{
   const [items,checks]=await Promise.all([api('/quests?date='+end),api(`/quests/checks?from=${localDate(start)}&to=${end}`)]);
   if(serial===routineSerial)renderHistory(start,end,items,checks);
  }catch(e){
   if(serial===routineSerial)$('#routineStats').innerHTML='<div class="empty"><strong>기록을 불러오지 못했어요</strong>서버 연결을 확인하고 다시 시도해주세요.</div>';
  }
 }

 function renderHistory(start,end,items,checks){
  const perDay=new Map(),perRoutine=new Map();
  checks.forEach(c=>{
   const id=c.questId??c.questid;
   perDay.set(c.date,(perDay.get(c.date)||0)+1);
   if(!perRoutine.has(id))perRoutine.set(id,new Set());
   perRoutine.get(id).add(c.date);
  });
  // shortcut: routines have no creation date, so each day is measured against today's routine count; add created_at to quests if past days must be exact.
  const total=items.length,cells=[],d=new Date(start);
  while(localDate(d)<=end){
   const key=localDate(d),done=perDay.get(key)||0,ratio=total?done/total:0;
   const level=ratio===0?0:ratio<1/3?1:ratio<2/3?2:ratio<1?3:4;
   cells.push(`<span class="h-cell l${level}${key===end?' is-today':''}" role="img" aria-label="${esc(labelDate(key))}: ${total} 중 ${Math.min(done,total)}개 완료">${d.getDate()}</span>`);
   d.setDate(d.getDate()+1);
  }
  while(cells.length%7)cells.push('<span class="h-cell is-future" aria-hidden="true"></span>');
  $('#routineHistory').innerHTML=cells.join('');

  if(!total){$('#routineStats').innerHTML='<div class="empty">루틴을 추가하면 여기에 기록이 쌓여요.</div>';return;}
  // Today not done yet keeps yesterday's streak alive. shortcut: streaks cap at the 5-week window fetched above.
  const streak=set=>{const x=fromDate(end);if(!set.has(end))x.setDate(x.getDate()-1);let n=0;while(set.has(localDate(x))){n++;x.setDate(x.getDate()-1)}return n};
  $('#routineStats').innerHTML=`<table class="stat-table"><thead><tr><th scope="col">루틴</th><th scope="col">연속</th><th scope="col">5주간</th></tr></thead><tbody>${items.map(x=>{
   const set=perRoutine.get(x.id)||new Set(),n=streak(set);
   return `<tr><th scope="row">${esc(x.title)}<small>${esc(x.game)}</small></th><td class="${n?'has-streak':''}">${n?n+'일':'—'}</td><td>${set.size}일</td></tr>`;
  }).join('')}</tbody></table>`;
 }

 // ---------- live now + broadcast history ----------
 function renderNow(channels){
  const live=channels.filter(x=>x.live);
  if(!channels.length){$('#liveNow').innerHTML='<div class="empty"><strong>등록한 채널이 없어요</strong>왼쪽에서 채널을 등록하면 방송 상태를 보여드려요.</div>';return;}
  if(!live.length){$('#liveNow').innerHTML='<div class="empty"><strong>지금 방송 중인 채널이 없어요</strong>방송이 시작되면 5분 안에 여기에 나타나요.</div>';return;}
  $('#liveNow').innerHTML=live.map(x=>{
   const url=esc(liveUrl(x.channelId)),img=safeImageUrl(x.liveImageUrl||'');
   return `<a class="now-card" href="${url}" target="_blank" rel="noopener noreferrer" aria-label="${esc(x.name)} 방송 보러 가기 (새 탭)">
    <span class="now-thumb">${img?`<img class="now-image" src="${esc(img)}" alt="" loading="lazy" referrerpolicy="no-referrer">`:''}<span class="now-badge">방송 중</span></span>
    <span class="now-body"><strong>${esc(x.name)}</strong><span class="now-title">${esc(x.liveTitle||'제목 없는 방송')}</span>
    <span class="now-meta">${x.category?`<span>${esc(x.category)}</span>`:''}<span>${Number(x.viewers||0).toLocaleString('ko-KR')}명 시청 중</span></span></span></a>`;
  }).join('');
 }
 // Thumbnails can expire or be withheld (e.g. age-restricted streams); fall back to the empty frame.
 document.addEventListener('error',e=>{if(e.target.classList?.contains('now-image'))e.target.remove()},true);

 let liveSerial=0;
 async function loadLives(){
  const serial=++liveSerial;
  api('/channels').then(data=>{if(serial===liveSerial)renderNow(data.channels)}).catch(()=>{
   if(serial===liveSerial)$('#liveNow').innerHTML='<div class="empty"><strong>방송 상태를 불러오지 못했어요</strong>서버 연결을 확인하고 다시 시도해주세요.</div>';
  });
  try{
   const items=await api('/schedules?source='+encodeURIComponent('치지직'));
   if(serial!==liveSerial)return;
   if(!items.length){$('#liveHistory').innerHTML='<div class="empty"><strong>아직 감지된 방송이 없어요</strong>채널을 등록해두면 방송이 시작될 때 여기에 기록돼요.</div>';return;}
   const days=new Map();
   items.forEach(x=>{if(!days.has(x.date))days.set(x.date,[]);days.get(x.date).push(x)});
   $('#liveHistory').innerHTML=[...days].map(([date,list])=>`<div class="live-day"><h3>${esc(labelDate(date))}</h3>${list.map(x=>`<div class="live-item"><span class="live-time">${esc(x.startTime)}</span><span>${esc(x.title)}</span></div>`).join('')}</div>`).join('');
  }catch(e){
   if(serial===liveSerial)$('#liveHistory').innerHTML='<div class="empty"><strong>방송 기록을 불러오지 못했어요</strong>서버 연결을 확인하고 다시 시도해주세요.</div>';
  }
 }

 // app.js re-renders these lists after every change and refresh; follow it while the view is open.
 new MutationObserver(()=>{if(isOpen('routines'))loadRoutines()}).observe($('#quests'),{childList:true});
 new MutationObserver(()=>{if(isOpen('live'))loadLives()}).observe($('#channels'),{childList:true});
 window.addEventListener('hashchange',()=>{show();window.scrollTo(0,0)});
 show();
})();
