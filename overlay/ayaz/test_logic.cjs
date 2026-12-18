const fs=require('fs'),vm=require('vm'),assert=require('assert/strict');
const html=fs.readFileSync(process.argv[2],'utf8'),scripts=[...html.matchAll(/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/g)].map(x=>x[1]),data=process.argv.includes('--fixture')?JSON.stringify({date:'2026-12-17',playlistDate:'2026-12-17',approved:[],channels:[...['TRT Haber','A Haber','Halk TV',...Array.from({length:15},(_,i)=>'Haber '+(i+1))].map((name,i)=>['fixture'+i+'.tr',name,'TR',['news'],1,'','']),...Array.from({length:110},(_,i)=>['other'+i+'.tr','Kanal '+i,'TR',['general'],1,'',''])],streams:Object.fromEntries(Array.from({length:18},(_,i)=>['fixture'+i+'.tr',[['https://example.invalid/live'+i+'.m3u8','360p']]]))}):scripts[0];
const nodes=new Map(),storage=new Map(),timers=new Map();let tid=0;
class El{constructor(tag='div'){this.tagName=tag.toUpperCase();this.children=[];this.dataset={};this.style={setProperty(){}};this.classList={add(){},remove(){},toggle(){}};this.handlers={};this.attrs={};this.hidden=false;this.value='';this.textContent='';this.clientWidth=1000;this.clientHeight=600;this.scrollHeight=600;this.scrollTop=0;this.selectedOptions=[{textContent:'Fit'}];}
get firstChild(){return this.children[0]}append(...xs){this.children.push(...xs)}prepend(...xs){this.children.unshift(...xs)}replaceChildren(...xs){this.children=xs}remove(){}setAttribute(k,v){this.attrs[k]=v}addEventListener(n,fn){this.handlers[n]=fn}querySelectorAll(sel){const res=[];function walk(n){for(const x of n.children||[]){if(x.className===sel.slice(1))res.push(x);walk(x)}}walk(this);return res}closest(){return null}pause(){} load(){} play(){return Promise.resolve()} removeAttribute(){} getBoundingClientRect(){return {width:400,height:200,x:0,y:0}}setPointerCapture(){}canPlayType(){return true}}
const document={getElementById:(id)=>{if(!nodes.has(id))nodes.set(id,new El());return nodes.get(id)},createElement:t=>new El(t),createDocumentFragment:()=>new El(),documentElement:new El(),body:new El(),activeElement:new El(),addEventListener(){},querySelectorAll(){return []},hidden:false};document.getElementById('catalog-data').textContent=data;
const ctx={document,console,URL,Intl,Date,JSON,Set,Map,Math,Array,Object,String,Number,Promise,RegExp,TextDecoder,Blob,AbortSignal,innerWidth:1000,innerHeight:600,localStorage:{getItem:k=>storage.get(k)||null,setItem:(k,v)=>storage.set(k,v)},setTimeout:(fn,t)=>{timers.set(++tid,{fn,t});return tid},clearTimeout:id=>timers.delete(id),matchMedia:()=>({matches:true}),requestAnimationFrame:f=>f(),addEventListener(){},confirm:()=>true,fetch:()=>Promise.reject(Error('network disabled')),window:null};const globals={...ctx};ctx.window=ctx;vm.createContext(ctx);vm.runInContext(scripts[2],ctx);const ev=s=>vm.runInContext(s,ctx);const json=s=>JSON.parse(ev('JSON.stringify('+s+')'));
assert(ev("channels.length>100"));assert.equal(ev("mediaURL('https://www.youtube.com/a')"),'');assert(ev("safeURL('https://example.com/a.m3u8')"));
ev("command('Haber kanallarını topluca göster')");assert.equal(ev('multiActive'),true);assert.equal(ev('multiFilter.k'),'news');assert.equal(ev("document.getElementById('multiGrid').children.length"),8);assert(ev('multiPlayers.length===8&&multiPlayers.every(x=>x.v.muted)'));ev('pageDelta(1)');assert.equal(ev('multiIndex'),1);ev('pageDelta(-1)');assert.equal(ev('multiIndex'),0);let expected=ev('multiItems[2].id');ev("command('Üçüncü kanalı aç')");assert.equal(ev('current.id'),expected);assert.equal(ev('multiActive'),false);assert.equal(ev('multiPlayers.length'),0);
ev("editing=true;show('channels');runOrder('Ulusal, Haber, Spor, Belgesel')");assert.deepEqual(json('state.categoryOrder.slice(0,4)'),['general','news','sports','documentary']);
ev("runOrder('Haber: TRT Haber, A Haber, Halk TV')");assert.equal(ev('state.category'),'news');assert.deepEqual(json("state.orders['tr|all|news'].slice(0,3).map(id=>byId.get(id).name)"),['TRT Haber','A Haber','Halk TV']);ev("runOrder('Kaydet')");assert.equal(ev('editing'),false);assert.deepEqual(json("readState().categoryOrder.slice(0,4)"),['general','news','sports','documentary']);ev("undoOrder()");assert(!ev("state.orders['tr|all|news']"));
assert(ev("circle(Array.from({length:49},(_,i)=>({x:200+100*Math.cos(i*Math.PI/24),y:200+100*Math.sin(i*Math.PI/24)})))"));assert(!ev("circle(Array.from({length:30},(_,i)=>({x:i*5,y:100})))"));
ev("show('');showRail()");assert.equal(document.getElementById('rail').hidden,false);ev('hideRail()');assert.equal(document.getElementById('rail').hidden,true);
console.log('PASS: actual V5 JavaScript executed in a simulated DOM: catalogue, blocklist, 8 muted players, next/prev page, ordinal voice select, cleanup, category order, channel order, save/read/undo, circle recognition, rail visibility.');
// V5 regressions: old preferences migrate to fixed timing, direct streams reject YouTube.
assert.equal(ev("sanitizeState({settings:{holdMs:1050,hideMs:3000}}).settings.holdMs"),2000);
assert.equal(ev("sanitizeState({settings:{holdMs:1050,hideMs:3000}}).settings.hideMs"),500);
assert(ev("safeURL('https://www.youtube.com/watch?v=abcdefghijk')"));
assert.equal(ev("mediaURL('https://youtu.be/abcdefghijk')"),'');
assert.equal(ev("mediaURL('https://video.googlevideo.com/live.m3u8')"),'');
// Test the exact 2-second press / 500 ms release timer contract.
ev("show('');hideRail();state.settings.gHold=true");
const gesture=document.getElementById('gesture');let evt={pointerId:1,button:0,clientX:500,clientY:300,target:gesture};
gesture.handlers.pointerdown(evt);let hold=[...timers.values()].find(t=>t.t===2000);assert(hold);assert.equal(document.getElementById('rail').hidden,true);
hold.fn();assert.equal(document.getElementById('rail').hidden,false);gesture.handlers.pointerup(evt);let release=[...timers.values()].filter(t=>t.t===500).at(-1);assert(release);release.fn();assert.equal(document.getElementById('rail').hidden,true);
ev("snapshot.channels.push(['youtube-fixture.tr','YouTube Fixture','TR',['news'],1,'','']);snapshot.youtube={'youtube-fixture.tr':{route:'/@fixture',video:'abcdefghijk'}};merge()");
assert.equal(ev("byId.get('youtube-fixture.tr').youtube"),null);
assert.equal(ev("sanitizeState({youtubeOnly:true}).youtubeOnly"),false);
console.log('PASS: IPTV-only mode prevents YouTube catalogue entries and legacy filter activation.');

// V5.1 — per-tile audio UI and exclusivity; click directly without exiting grid.
ev("state.youtubeOnly=false;state.category='news';$('search').value='';state.favOnly=false;startMulti();setVolume(65,false)");
assert(ev('multiPlayers.length===8&&multiPlayers.every(x=>x.v.muted)'));
assert.equal(ev('multiAudioSlot'),-1);
ev("multiAudioButtons[2].onclick({stopPropagation(){}})");
assert.equal(ev('multiAudioSlot'),2);assert.equal(ev('multiActive'),true);
assert.deepEqual(json('multiPlayers.filter(x=>!x.v.muted).map(x=>x.slot)'),[2]);
assert.equal(ev("multiAudioButtons[2].attrs['aria-pressed']"),'true');
ev("multiAudioButtons[5].onclick({stopPropagation(){}})");
assert.deepEqual(json('multiPlayers.filter(x=>!x.v.muted).map(x=>x.slot)'),[5]);
assert.equal(ev("multiAudioButtons[2].attrs['aria-pressed']"),'false');
ev('setVolume(0,false)');assert(ev('multiPlayers.every(x=>x.v.muted)'));assert.equal(ev('multiAudioSlot'),5);
ev('setVolume(37,false)');assert.deepEqual(json('multiPlayers.filter(x=>!x.v.muted).map(x=>x.slot)'),[5]);assert.equal(ev('multiPlayers[5].v.volume'),.37);
ev("multiAudioButtons[5].onclick({stopPropagation(){}})");assert.equal(ev('multiAudioSlot'),-1);assert(ev('multiPlayers.every(x=>x.v.muted)'));
ev("command('Üçüncü kanalın sesini aç')");assert.equal(ev('multiAudioSlot'),2);assert.equal(ev('multiActive'),true);
ev("command('Sesi kapat')");assert.equal(ev('multiAudioSlot'),-1);
let named=ev('multiItems.slice(multiIndex*8,multiIndex*8+8).findIndex(c=>c.name==="TRT Haber")');
if(named>=0){ev("command('TRT Haber sesini aç')");assert.equal(ev('multiAudioSlot'),named)}
ev('setMultiAudio(0)');assert.equal(ev('multiAudioSlot'),0);ev('pageDelta(1)');assert.equal(ev('multiAudioSlot'),-1);assert(ev('multiPlayers.every(x=>x.v.muted)'));ev('pageDelta(-1)');
ev('setMultiAudio(1)');const old=ev('multiPlayers[1].v');ev('exitMulti(false)');assert.equal(old.muted,true);assert.equal(ev('multiAudioSlot'),-1);

console.log('PASS: V5.1 speaker buttons, mutual exclusion, volume zero/restore, voice selection, page-change cleanup, IPTV-only audio.');

// Native bridge regression: the actual app sends a distinct token/slot selection instead of opening another screen.
// Emulate Android host only for message verification; real decoder/audio output requires Android device.
nodes.clear();storage.clear();timers.clear();document.getElementById('catalog-data').textContent=data;
let messages=[];const native={...globals,AyazHost:{postMessage(v){messages.push(JSON.parse(v))}}};native.window=native;vm.createContext(native);vm.runInContext(scripts[2],native);
const nv=s=>vm.runInContext(s,native);
nv("state.category='news';startMulti()");const start=messages.filter(m=>m.type==='multiStart').at(-1);assert.equal(start.items.length,8);assert.equal(start.audioSlot,-1);
nv("multiAudioButtons[3].onclick({stopPropagation(){}})");assert.equal(nv('multiActive'),true);
assert.deepEqual(messages.filter(m=>m.type==='multiAudio').at(-1),{type:'multiAudio',token:start.token,slot:3,revision:nv('multiAudioRevision')});
nv("multiAudioButtons[6].onclick({stopPropagation(){}})");assert.equal(messages.filter(m=>m.type==='multiAudio').at(-1).slot,6);
nv("nativeMultiAudioStatus({token:multiToken,revision:multiAudioRevision,requested:6,slot:-1})");assert.equal(nv('multiAudioSlot'),-1);
nv("setMultiAudio(4);pageDelta(1)");const next=messages.filter(m=>m.type==='multiStart').at(-1);assert.notEqual(next.token,start.token);assert.equal(next.audioSlot,-1);
nv("nativeMultiAudioStatus({token:multiToken-1,revision:multiAudioRevision,requested:-1,slot:3})");assert.equal(nv('multiAudioSlot'),-1);
nv("setMultiAudio(2);exitMulti(false)");assert.equal(messages.at(-1).type,'multiStop');
console.log('PASS: V5.1 native bridge selection, token isolation, negative acknowledgement, reset and release.');

// Stale selection acknowledgements must not override current audio request.
nv("state.category='news';startMulti();setMultiAudio(1);setMultiAudio(2);setMultiAudio(1)");
nv("nativeMultiAudioStatus({token:multiToken,revision:multiAudioRevision-2,requested:1,slot:-1})");assert.equal(nv('multiAudioSlot'),1);
nv("nativeMultiStatus({token:multiToken,slot:1,state:'error'})");assert.equal(nv('multiAudioSlot'),-1);assert.equal(nv('multiAudioButtons[1].disabled'),true);assert.equal(nv('setMultiAudio(1)'),false);
console.log('PASS: stale audio acknowledgements ignored; failed source cannot be selected.');
