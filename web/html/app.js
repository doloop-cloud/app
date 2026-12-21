'use strict';
const $ = selector => document.querySelector(selector);
const today = () => localDate(new Date());
function localDate(d) { return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`; }
function fromDate(s) { const [y,m,d] = s.split('-').map(Number); return new Date(y,m-1,d); }
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const modal=$('#modal'), form=$('#scheduleForm');
let selected=today(), view=fromDate(selected), monthDays=new Set(), current=[], todayQuests=[], requestId=0, monthRequest=0, seenLives=null, toastTimer, pendingScheduleScroll=null;
view.setDate(1);
function labelDate(s) { return new Intl.DateTimeFormat('ko-KR',{year:'numeric',month:'long',day:'numeric',weekday:'long'}).format(fromDate(s)); }
function toast(message) { const el=$('#toast'); el.textContent=message; el.classList.add('show'); clearTimeout(toastTimer); toastTimer=setTimeout(()=>el.classList.remove('show'),3500); }
async function api(path, options={}) {
 let res;
 try { const headers={'Content-Type':'application/json',...(options.headers||{})}; if(options.method && !['GET','HEAD','OPTIONS'].includes(options.method.toUpperCase())) {const token=await fetch('/api/auth/csrf',{cache:'no-store'}).then(r=>{if(!r.ok)throw new Error();return r.json()});headers[token.headerName]=token.token;} res=await fetch('/api'+path,{...options,headers}); }
 catch(e) { throw new Error('서버에 연결할 수 없어요. 잠시 후 다시 시도해주세요.'); }
 if(res.status===401){location.assign('/login.html');throw new Error('로그인 시간이 만료됐어요. 다시 로그인해주세요.');}
 if(!res.ok){ const data=await res.json().catch(()=>({})); throw new Error(data.message||'요청을 처리하지 못했어요. 서버 상태를 확인해주세요.'); }
 if(res.status===204) return null;
 const text=await res.text(); return text?JSON.parse(text):null;
}
const send=(path,method,data)=>api(path,{method,body:data===undefined?undefined:JSON.stringify(data)});
function monthKey(d){return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}`;}
function renderCalendar(){
 $('#monthTitle').textContent=`${view.getFullYear()}년 ${view.getMonth()+1}월`;
 const first=new Date(view.getFullYear(),view.getMonth(),1), last=new Date(view.getFullYear(),view.getMonth()+1,0), cells=Math.ceil((first.getDay()+last.getDate())/7)*7;
 let html=''; for(let i=0;i<cells;i++) {let d=new Date(view.getFullYear(),view.getMonth(),1-first.getDay()+i), key=localDate(d), cls=['day']; if(d.getMonth()!==view.getMonth())cls.push('other'); if(key===today())cls.push('today'); if(key===selected)cls.push('selected'); html+=`<button type="button" class="${cls.join(' ')}" data-date="${key}" aria-label="${esc(labelDate(key))}${monthDays.has(key)?', 일정 있음':''}${key===today()?', 오늘':''}" ${key===selected?'aria-pressed="true"':'aria-pressed="false"'}><span class="day-number">${d.getDate()}</span><span class="day-dot ${monthDays.has(key)?'':'empty-dot'}" aria-hidden="true"></span></button>`; }
 $('#calendarGrid').innerHTML=html;
}
async function loadMonth(){const serial=++monthRequest,key=monthKey(view);monthDays=new Set();renderCalendar();try{const days=await api('/schedule-days?month='+encodeURIComponent(key));if(serial!==monthRequest)return;monthDays=new Set(days.map(d=>d.date));renderCalendar();}catch(e){if(serial===monthRequest)toast('달력의 일정 표시를 불러오지 못했어요.');}}
function updateHeader(){ $('#introDate').textContent=labelDate(today());$('#selectedLabel').textContent=labelDate(selected);$('#questDate').textContent=selected===today()?'오늘':'선택한 날짜: '+labelDate(selected); }
function renderSchedules(items){$('#scheduleCount').textContent=`${items.length}개의 일정`;$('#schedules').innerHTML=items.length?items.map(x=>`<article class="schedule-item"><div class="schedule-time">${esc(x.startTime)}<small>${esc(x.endTime)}</small></div><div class="schedule-line"></div><div class="schedule-body"><strong>${esc(x.title)}</strong>${x.description?`<p>${esc(x.description)}</p>`:''}<div class="schedule-meta"><span class="status ${x.status==='완료'?'done':''}">${esc(x.status)}</span>${x.source==='치지직'?'<span class="source">치지직 감지</span>':''}</div></div><div class="item-actions"><button class="small-button" data-edit="${x.id}" aria-label="${esc(x.title)} 수정">수정</button><button class="small-button danger" data-del="${x.id}" aria-label="${esc(x.title)} 삭제">삭제</button></div></article>`).join(''):'<div class="empty"><strong>아직 등록된 일정이 없어요</strong>새로운 일정을 추가해 하루를 계획해보세요.</div>';}
function renderQuests(items,todayItems){
 const order=['아침','오후','저녁','자기 전','언제든'],rank=x=>{const i=order.indexOf(x.game);return i<0?order.length:i};
 const done=todayItems.filter(x=>Boolean(x.completed)).length,total=todayItems.length;
 $('#questCount').textContent=total?Math.round(done/total*100)+'%':'—';
 $('#questSummary').textContent=total?`${total}개 중 ${done}개 완료`:'';
 $('#questProgress').innerHTML=[...todayItems].sort((x,y)=>rank(x)-rank(y)).map(x=>`<i class="${x.completed?'on':''}"></i>`).join('');
 if(!items.length){$('#quests').innerHTML='<div class="empty"><strong>아직 루틴이 없어요</strong>물 마시기, 스트레칭처럼 매일 할 일을 추가해보세요.</div>';return;}
 // Known time slots first, then anything else (e.g. older game-named groups) in insertion order.
 const groups=new Map(order.map(k=>[k,[]]));
 items.forEach(x=>{if(!groups.has(x.game))groups.set(x.game,[]);groups.get(x.game).push(x)});
 $('#quests').innerHTML=[...groups].filter(([,q])=>q.length).map(([slot,quests])=>`<div class="quest-group"><h3>${esc(slot)}<span>${quests.filter(x=>x.completed).length}/${quests.length}</span></h3>${quests.map(x=>`<div class="quest-item ${x.completed?'done':''}"><label><input type="checkbox" data-check="${x.id}" ${x.completed?'checked':''}> <span>${esc(x.title)}</span></label><button class="small-button danger" data-qdel="${x.id}" aria-label="${esc(x.title)} 루틴 삭제">삭제</button></div>`).join('')}</div>`).join('');
}
// Images are optional; channel IDs remain internal for lookup and deletion.
const profileCache=new Map();
function safeImageUrl(value){try{const u=new URL(value);return u.protocol==='https:'&&!u.username&&!u.password&&value.length<=2048?u.href:''}catch(e){return ''}}
function avatar(name,url=''){
 const src=safeImageUrl(url);
 return `<span class="avatar" aria-hidden="true"><span class="avatar-initial">${esc((name||'?').slice(0,1))}</span>${src?`<img class="avatar-image" src="${esc(src)}" alt="" referrerpolicy="no-referrer" loading="lazy">`:''}</span>`;
}
document.addEventListener('load',e=>{const img=e.target;if(img.classList?.contains('avatar-image'))img.classList.add('is-loaded')},true);
document.addEventListener('error',e=>{const img=e.target;if(img.classList?.contains('avatar-image'))img.remove()},true);
async function channelImage(id){
 const now=Date.now(), cached=profileCache.get(id);
 if(cached && (cached.pending||cached.expires>now))return cached.pending||cached.url;
 const pending=api('/channels/'+encodeURIComponent(id)+'/profile').then(x=>safeImageUrl(x?.imageUrl)).catch(()=>'').then(url=>{
  profileCache.set(id,{url,expires:Date.now()+(url?3600000:120000)});return url;
 });
 if(profileCache.size>=512)profileCache.clear(); profileCache.set(id,{pending});return pending;
}
const liveUrl=id=>'https://chzzk.naver.com/live/'+encodeURIComponent(id);
function renderChannels(data){
 data.channels.sort((a,b)=>Boolean(b.live)-Boolean(a.live));
 $('#monitorBox').hidden=data.channels.length===0;
 $('#monitor').textContent=data.monitor||'감지 상태를 확인할 수 없어요.';
 $('#channels').innerHTML=data.channels.length?data.channels.map(x=>`<div class="channel-item">${avatar(x.name)}<div class="channel-info"><strong>${esc(x.name)}</strong>${x.live?`<a class="live-badge" href="${esc(liveUrl(x.channelId))}" target="_blank" rel="noopener noreferrer" aria-label="${esc(x.name)} 방송 보러 가기 (새 탭)">방송 중</a>`:''}</div><button class="small-button danger" data-cdel="${esc(x.channelId)}" aria-label="${esc(x.name)} 채널 삭제">삭제</button></div>`).join(''):'<div class="empty">등록한 채널이 없어요.</div>';
 const entries=$('#channels').querySelectorAll('.channel-item');
 data.channels.forEach((x,i)=>{const row=entries[i];channelImage(x.channelId).then(url=>{if(row?.isConnected && url)row.querySelector('.avatar').outerHTML=avatar(x.name,url)})});
}
async function load(){
 const serial=++requestId, key=selected;updateHeader();$('#schedules').innerHTML='<div class="empty">일정을 불러오는 중이에요.</div>';$('#quests').innerHTML='<div class="empty">루틴을 불러오는 중이에요.</div>';$('#scheduleCount').textContent='확인 중';
 const results=await Promise.allSettled([api('/schedules?date='+key),api('/quests?date='+key),key===today()?null:api('/quests?date='+today()),api('/channels')]);if(serial!==requestId)return;
 let [s,q,t,c]=results;if(s.status==='fulfilled'){current=s.value;renderSchedules(current)}else{$('#schedules').innerHTML='<div class="empty"><strong>일정을 불러오지 못했어요</strong>서버 연결을 확인하고 다시 시도해주세요.</div>';$('#scheduleCount').textContent='확인 실패';current=[];}
 if(q.status==='fulfilled'&&(key===today()||t.status==='fulfilled')){todayQuests=key===today()?q.value:t.value;renderQuests(q.value,todayQuests)}else{$('#quests').innerHTML='<div class="empty">루틴을 불러오지 못했어요.</div>';$('#questCount').textContent='—';$('#questSummary').textContent='';$('#questProgress').innerHTML=''}
 if(c.status==='fulfilled')renderChannels(c.value);else{$('#channels').innerHTML='<div class="empty">채널을 불러오지 못했어요.</div>';$('#monitorBox').hidden=false;$('#monitor').textContent='서버 연결을 확인해주세요.';}
 if(results.some(r=>r.status==='rejected'))toast('일부 정보를 불러오지 못했어요. 서버 연결을 확인해주세요.');
 if(pendingScheduleScroll?.date===key && selected===key){
  const request=pendingScheduleScroll;pendingScheduleScroll=null;
  requestAnimationFrame(()=>{
   if(selected!==request.date || pendingScheduleScroll)return;
   const heading=$('#scheduleTitle');
   if(request.keyboard && (document.activeElement===document.body || $('#calendarGrid').contains(document.activeElement)))heading.focus({preventScroll:true});
   heading.closest('.schedule-panel').scrollIntoView({behavior:window.matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth',block:'start'});
  });
 }
}
function selectDate(key,keyboard=false){selected=key;pendingScheduleScroll={date:key,keyboard};const d=fromDate(key);if(monthKey(d)!==monthKey(view)){view=new Date(d.getFullYear(),d.getMonth(),1);loadMonth()}else renderCalendar();load();}
function openForm(x){form.reset();$('#formError').textContent='';form.elements.id.value=x?.id||'';form.elements.date.value=x?.date||selected;for(const k of ['title','description','startTime','endTime','status'])if(x)form.elements[k].value=x[k]||'';$('#modalTitle').textContent=x?'일정 수정':'일정 추가';modal.showModal();form.elements.title.focus();}
$('#addSchedule').onclick=()=>openForm();$('#closeModal').onclick=()=>modal.close();$('#cancelModal').onclick=()=>modal.close();
$('#previousMonth').onclick=()=>{view=new Date(view.getFullYear(),view.getMonth()-1,1);loadMonth()};$('#nextMonth').onclick=()=>{view=new Date(view.getFullYear(),view.getMonth()+1,1);loadMonth()};$('#todayBtn').onclick=()=>{pendingScheduleScroll=null;selected=today();view=fromDate(selected);view.setDate(1);loadMonth();load()};
$('#calendarGrid').addEventListener('click',e=>{const b=e.target.closest('[data-date]');if(b)selectDate(b.dataset.date,e.detail===0)});
form.onsubmit=async e=>{e.preventDefault();let v=Object.fromEntries(new FormData(form)), id=v.id;delete v.id;$('#formError').textContent='';if(v.endTime<=v.startTime){$('#formError').textContent='종료 시간은 시작 시간보다 늦어야 해요.';return}$('#saveSchedule').disabled=true;try{await send('/schedules'+(id?'/'+id:''),id?'PUT':'POST',v);modal.close();selected=v.date;view=fromDate(selected);view.setDate(1);loadMonth();await load();toast(id?'일정을 수정했어요.':'일정을 추가했어요.')}catch(err){$('#formError').textContent=err.message}finally{$('#saveSchedule').disabled=false}};
$('#questForm').onsubmit=async e=>{e.preventDefault();let b=e.submitter;b.disabled=true;try{await send('/quests','POST',Object.fromEntries(new FormData(e.target)));e.target.reset();e.target.closest('details').open=false;await load();toast('루틴을 추가했어요.')}catch(err){toast(err.message)}finally{b.disabled=false}};
let channelSearchResults=[], channelSearchSerial=0;
$('#channelSearchForm').onsubmit=async e=>{e.preventDefault();const b=e.submitter, query=e.target.elements.query.value.trim(), result=$('#channelSearchResults'), serial=++channelSearchSerial;if(!query){result.innerHTML='<p class="search-message error">방송인 이름을 입력해주세요.</p>';return}b.disabled=true;result.innerHTML='<p class="search-message">방송인을 찾고 있어요…</p>';try{const matches=await api('/channels/search?q='+encodeURIComponent(query));if(serial!==channelSearchSerial)return;channelSearchResults=matches;result.innerHTML=matches.length?matches.map((x,i)=>`<div class="search-result">${avatar(x.name,x.imageUrl)}<div class="channel-info"><strong>${esc(x.name)}</strong></div><button type="button" class="btn subtle" data-channel-add="${i}" aria-label="${esc(x.name)} 채널 등록">등록</button></div>`).join(''):'<p class="search-message">검색 결과가 없어요. 다른 이름으로 검색하거나 채널 ID를 직접 입력해주세요.</p>'}catch(err){if(serial===channelSearchSerial)result.innerHTML=`<p class="search-message error">${esc(err.message)}</p>`}finally{if(serial===channelSearchSerial)b.disabled=false}};
$('#channelSearchResults').addEventListener('click',async e=>{const b=e.target.closest('[data-channel-add]');if(!b)return;const channel=channelSearchResults[Number(b.dataset.channelAdd)];if(!channel)return;b.disabled=true;try{await send('/channels','POST',{channelId:channel.channelId,name:channel.name});const img=safeImageUrl(channel.imageUrl);if(img)profileCache.set(channel.channelId,{url:img,expires:Date.now()+3600000});$('#channelSearchResults').innerHTML='';$('#channelSearchForm').reset();$('#channelSearchForm').closest('details').open=false;await load();toast(channel.name+' 채널을 등록했어요.')}catch(err){toast(err.message)}finally{b.disabled=false}});
$('#channelForm').onsubmit=async e=>{e.preventDefault();let b=e.submitter;b.disabled=true;try{await send('/channels','POST',Object.fromEntries(new FormData(e.target)));e.target.reset();e.target.closest('details').open=false;await load();toast('채널을 등록했어요.')}catch(err){toast(err.message)}finally{b.disabled=false}};
document.body.addEventListener('click',async e=>{let b=e.target.closest('button');if(!b)return;let d=b.dataset;try{if(d.edit)openForm(current.find(x=>String(x.id)===d.edit));if(d.del&&confirm('이 일정을 삭제할까요?')){await send('/schedules/'+d.del,'DELETE');loadMonth();await load();toast('일정을 삭제했어요.')}if(d.qdel&&confirm('이 루틴과 완료 기록을 삭제할까요?')){await send('/quests/'+d.qdel,'DELETE');await load();toast('루틴을 삭제했어요.')}if(d.cdel&&confirm('이 채널 감지를 중지할까요?')){await send('/channels/'+encodeURIComponent(d.cdel),'DELETE');await load();toast('채널을 삭제했어요.')}}catch(err){toast(err.message)}});
document.body.addEventListener('change',async e=>{if(e.target.dataset.check){const box=e.target;box.disabled=true;try{await send('/quests/'+box.dataset.check+'/check','PUT',{date:selected,completed:box.checked});await load();toast(box.checked?'루틴을 완료했어요.':'완료 표시를 취소했어요.')}catch(err){toast(err.message);await load()}finally{box.disabled=false}}});
async function liveNotifications(){try{const items=await api('/schedules?date='+today()),lives=items.filter(x=>x.source==='치지직'),ids=new Set(lives.map(x=>String(x.id)));if(seenLives&&'Notification' in window&&Notification.permission==='granted')for(const x of lives)if(!seenLives.has(String(x.id)))new Notification(x.title,{body:x.description||'방송이 시작됐어요.'});seenLives=ids}catch(e){}}
const settingsModal=$('#settingsModal');
function updateNotificationSettings(){
 const status=$('#notificationStatus'),help=$('#notificationHelp'),button=$('#enableNotifications');
 button.disabled=true;button.hidden=true;
 if(!('Notification' in window)){status.textContent='지원하지 않음';help.textContent='이 브라우저에서는 알림을 사용할 수 없어요. 다른 브라우저의 지원 여부를 확인해주세요.';return;}
 if(!window.isSecureContext){status.textContent='보안 연결 필요';help.textContent='알림을 사용하려면 HTTPS 또는 로컬 호스트로 접속해주세요.';return;}
 if(Notification.permission==='granted'){status.textContent='허용됨';help.textContent='이 브라우저에서 알림 권한이 허용되어 있어요. 권한을 바꾸려면 브라우저의 사이트 설정을 이용해주세요.';return;}
 if(Notification.permission==='denied'){status.textContent='차단됨';help.textContent='이 사이트의 알림이 차단되어 있어요. 브라우저 주소창의 사이트 설정에서 알림을 허용해주세요.';return;}
 status.textContent='아직 선택하지 않음';help.textContent='알림을 받으려면 아래 버튼을 누르고 브라우저에서 허용해주세요.';button.hidden=false;button.disabled=false;
}
$('#openSettings').onclick=()=>{$('#notificationError').textContent='';updateNotificationSettings();settingsModal.showModal();};
$('#closeSettings').onclick=$('#doneSettings').onclick=()=>settingsModal.close();
$('#enableNotifications').onclick=async()=>{const button=$('#enableNotifications');$('#notificationError').textContent='';button.disabled=true;try{const permission=await Notification.requestPermission();updateNotificationSettings();if(permission==='granted')toast('브라우저 알림을 허용했어요.');}catch(e){updateNotificationSettings();$('#notificationError').textContent='알림 권한을 요청하지 못했어요. 브라우저 설정을 확인해주세요.';}};
window.addEventListener('focus',()=>{if(settingsModal.open)updateNotificationSettings()});
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&settingsModal.open)updateNotificationSettings()});
async function startApp(){try{const user=await api('/auth/me');$('#currentUser').textContent=user.username+'님';updateHeader();loadMonth();load();liveNotifications();setInterval(()=>{updateHeader();loadMonth();load();liveNotifications()},60000)}catch(e){if(!location.pathname.endsWith('/login.html'))toast(e.message)}}
$('#logoutButton').onclick=async()=>{try{await send('/auth/logout','POST');location.assign('/login.html')}catch(e){toast(e.message)}};
startApp();
