const CACHE='ogp-shell-1.0.2';
const ASSETS=['./','./index.html','./player.html','./cloud.html','./privacy.html','./nouveautes.html','./mentions-legales.html','./infos.css','./icon.svg','./icon-180.png','./icon-192.png','./icon-512.png','./icon-maskable-512.png','./manifest.webmanifest'];
const PSP_PREFIX=new URL('./__ogp_psp_engine__/',self.registration.scope).pathname;
const PSP_BETA_PREFIX=new URL('./__ogp_psp_beta__/',self.registration.scope).pathname;
const PSP_PAGE=new URL('./player.html',self.registration.scope).pathname;
const PSP_CDN='https://cdn.emulatorjs.org/4.2.3/data/';
self.addEventListener('install',event=>event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(ASSETS)).then(()=>self.skipWaiting())));
self.addEventListener('activate',event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(key=>key.startsWith('ogp-shell-')&&key!==CACHE).map(key=>caches.delete(key)))).then(()=>self.clients.claim())));
function isolate(response){const h=new Headers(response.headers);h.set('Cross-Origin-Opener-Policy','same-origin');h.set('Cross-Origin-Embedder-Policy','require-corp');h.set('Cross-Origin-Resource-Policy','same-origin');h.delete('content-encoding');h.delete('content-length');return new Response(response.body,{status:response.status,statusText:response.statusText,headers:h})}
function enginePath(path,prefix=PSP_PREFIX){const file=path.slice(prefix.length);return path.startsWith(prefix)&&/^[A-Za-z0-9._/-]+$/.test(file)&&!file.split('/').some(s=>!s||s==='.'||s==='..')?file:null}
async function pspEngine(url){const beta=url.pathname.startsWith(PSP_BETA_PREFIX),file=enginePath(url.pathname,beta?PSP_BETA_PREFIX:PSP_PREFIX);if(!file)return new Response('Chemin invalide',{status:400});try{const remote=await fetch((beta?'https://cdn.emulatorjs.org/4.3.0-pre/data/':PSP_CDN)+file+url.search,{mode:'cors',credentials:'omit',redirect:'error'});if(!remote.ok)return new Response('Moteur indisponible',{status:remote.status});const headers=new Headers();const type=file.endsWith('.js')?'text/javascript':remote.headers.get('content-type');if(type)headers.set('content-type',type);headers.set('Cross-Origin-Resource-Policy','same-origin');headers.set('Cross-Origin-Embedder-Policy','require-corp');return new Response(remote.body,{status:remote.status,headers})}catch(e){return new Response('Moteur PSP inaccessible',{status:502})}}

const ENGINE_CACHE='ogp-engine-4.2.3-v1';
const ENGINE_ORIGIN='https://cdn.emulatorjs.org';
const ENGINE_PREFIX='/4.2.3/data/';
const ENGINE_MAX_FILES=220;
function engineAsset(u){return u.origin===ENGINE_ORIGIN&&u.pathname.startsWith(ENGINE_PREFIX)&&/^[A-Za-z0-9._%/-]+$/.test(u.pathname)&&!u.pathname.split('/').some(s=>s==='.'||s==='..')}
async function cachedEngine(request){
 let cache;try{cache=await caches.open(ENGINE_CACHE);const hit=await cache.match(request);if(hit)return hit}catch(_){}
 // No opaque responses: their HTTP status cannot be validated.
 let response;
 try{const source=request.mode==='no-cors'?new Request(request.url,{mode:'cors',credentials:'omit',referrerPolicy:'no-referrer'}):request;response=await fetch(source)}
 catch(e){if(request.mode==='no-cors')return fetch(request);throw e}
 if(cache&&response.ok&&response.status===200&&response.type!=='opaque'&&!response.redirected){
  try{const keys=await cache.keys();if(keys.length<ENGINE_MAX_FILES)await cache.put(request,response.clone())}catch(_){}
 }
 return response;
}
self.addEventListener('message',event=>{
 const type=event.data?.type,port=event.ports?.[0];if(!port||!['ogp-offline-info','ogp-offline-clear'].includes(type))return;
 event.waitUntil((async()=>{try{if(type==='ogp-offline-clear')await caches.delete(ENGINE_CACHE);const engine=await caches.open(ENGINE_CACHE),shell=await caches.open(CACHE),keys=await engine.keys();port.postMessage({ok:true,files:keys.length,shell:(await shell.keys()).length})}catch(_){port.postMessage({ok:false})}})());
});
self.addEventListener('fetch',event=>{const r=event.request,u=new URL(r.url);if(r.method!=='GET')return;if(engineAsset(u)&&!r.headers.has('range')){event.respondWith(cachedEngine(r));return}if(u.origin!==self.location.origin)return;if(u.pathname.startsWith(PSP_PREFIX)||u.pathname.startsWith(PSP_BETA_PREFIX)){event.respondWith(pspEngine(u));return}if(r.mode==='navigate'){event.respondWith((async()=>{let response;try{response=await fetch(r,{cache:'no-store'})}catch(e){response=await caches.match(r,{ignoreSearch:true})||new Response('Page indisponible hors ligne.',{status:503,headers:{'Content-Type':'text/plain; charset=utf-8'}})}return u.pathname===PSP_PAGE&&u.searchParams.get('psp')==='1'?isolate(response):response})());return;}event.respondWith(caches.match(r).then(hit=>hit||fetch(r)));});
