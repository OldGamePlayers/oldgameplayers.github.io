/* Native Android adapter, bundled in the APK only. The Web/PWA stays unchanged. */
(() => {
 'use strict';
 const tv = navigator.userAgent.includes('OGP-Android-TV');
 const home = !!document.getElementById('libraryOpen');
 const $ = id => document.getElementById(id);
 const tell = message => {
   const el = $('status');
   if(el) el.textContent = message;
   else alert(message);
 };
 const cloudMessage = () => alert('OGP Cloud n’est pas encore intégré à cette version Android. Utilisez les exports de sauvegardes pour transférer vos parties.');
 let exporting=false;
 async function exportBlob(blob,name){
   if(exporting){tell('Un export est déjà en cours.');return}
   if(!window.OGPAndroid){alert('Export natif indisponible : mettez Android System WebView à jour.');return}
   if(!blob.size || blob.size>128*1024*1024){alert('Export limité à 128 Mio.');return}
   exporting=true;
   const call = obj => new Promise((resolve,reject)=>{
     const timer=setTimeout(()=>{window.OGPAndroid.onmessage=null;reject(Error('Délai dépassé'))},15000);
     window.OGPAndroid.onmessage=event=>{clearTimeout(timer);window.OGPAndroid.onmessage=null;String(event.data)==='ok'?resolve():reject(Error(String(event.data)))};
     try {window.OGPAndroid.postMessage(JSON.stringify(obj))}
     catch(e){clearTimeout(timer);window.OGPAndroid.onmessage=null;reject(e)}
   });
   try{
     await call({op:'start',name:String(name).replace(/[^A-Za-z0-9._-]/g,'_').slice(0,180),size:blob.size});
     for(let i=0;i<blob.size;i+=96*1024){
       const bytes=new Uint8Array(await blob.slice(i,i+96*1024).arrayBuffer());
       let s='';for(let j=0;j<bytes.length;j+=8192)s+=String.fromCharCode(...bytes.subarray(j,j+8192));
       await call({op:'chunk',data:btoa(s)});
     }
     await call({op:'finish'});
   }catch(e){try{await call({op:'cancel'})}catch(_){}alert('Export impossible. Réessayez sans quitter le jeu.')}
   finally{exporting=false}
 }
 window.ogpNativeExport=exportBlob;
 // The original Web reader declares a classic script global download function.
 if(!home && typeof download==='function') download=(blob,name)=>{void exportBlob(blob,name)};
 if(home){
   if($('templateZip') && typeof folderZip==='function') $('templateZip').onclick=()=>void exportBlob(new Blob(folderZip(),{type:'application/zip'}),'OldGamePlayers-dossiers.zip');
   if(typeof launch==='function'){
     const originalLaunch=launch;
     launch=function(r){if(r?.system==='psp'){alert('PSP : moteur pas encore validé dans l’APK Android.');return}return originalLaunch(r)}
   }
   for(const id of ['cloudBtn','cloudTop'])if($(id))$(id).onclick=cloudMessage;
   document.addEventListener('click',event=>{const a=event.target.closest?.('a');if(a&&a.href.includes('/cloud.html')){event.preventDefault();cloudMessage()}},true);
   if($('cloudMini'))$('cloudMini').textContent='Cloud à venir sur Android';
   if($('offlineMenu'))$('offlineMenu').onclick=()=>alert('L’interface est intégrée à l’APK. Le jeu hors connexion reste à valider sur Android ; la première ouverture d’un moteur nécessite Internet.');
   // Android's document picker supports multiple files, not webkitdirectory.
   for(const id of ['folderMenu','importFolder','folder'])if($(id))$(id).hidden=true;
 }
 if(tv){
   document.documentElement.classList.add('ogp-tv');
   const style=document.createElement('style');style.textContent=
    'html.ogp-tv body{padding:18px 26px;box-sizing:border-box} .ogp-tv button:focus-visible,.ogp-tv a:focus-visible,.ogp-tv input:focus-visible,.ogp-tv select:focus-visible,.ogp-tv summary:focus-visible{outline:3px solid #e8cf93!important;outline-offset:3px!important;box-shadow:0 0 0 6px #b5a1ef44!important} .ogp-tv dialog{max-width:90vw;max-height:85vh} .ogp-tv button{min-height:38px}';
   document.head.append(style);
   function candidates(){
     const modal=[...document.querySelectorAll('dialog[open]')].pop();
     const savePanel=$('ogpSaves');
     const scope=modal||(savePanel&&!savePanel.hidden?savePanel:document);
     return [...scope.querySelectorAll('button:not(:disabled),a[href],input:not([type=hidden]):not([type=file]):not(:disabled),select:not(:disabled),summary,[tabindex="0"]')].filter(e=>{
       const b=e.getBoundingClientRect();return b.width>0&&b.height>0&&getComputedStyle(e).visibility!=='hidden'&&!e.closest('[hidden]')&&!e.closest('#game');
     });
   }
   function focusDirection(key){
     const nodes=candidates();if(!nodes.length)return;
     const current=document.activeElement;
     if(!nodes.includes(current)){nodes[0].focus();return}
     if(/^(INPUT|SELECT)$/.test(current.tagName))return;
     if(home&&['center','left','right'].includes(current.id)&&['ArrowLeft','ArrowRight'].includes(key)&&typeof move==='function'){
       move(key==='ArrowLeft'?-1:1);$('center')?.focus();return
     }
     const b=current.getBoundingClientRect(),x=b.left+b.width/2,y=b.top+b.height/2;
     const horizontal=key==='ArrowLeft'||key==='ArrowRight',sign=key==='ArrowLeft'||key==='ArrowUp'?-1:1;
     let winner=null,best=Infinity;
     for(const e of nodes){if(e===current)continue;const q=e.getBoundingClientRect(),dx=q.left+q.width/2-x,dy=q.top+q.height/2-y;
       const forward=(horizontal?dx:dy)*sign,side=Math.abs(horizontal?dy:dx);
       if(forward<3)continue;
       const score=forward+side*2.5;if(score<best){best=score;winner=e}
     }
     winner?.focus();
   }
   document.addEventListener('keydown',e=>{
     if(!['ArrowUp','ArrowDown','ArrowLeft','ArrowRight'].includes(e.key))return;
     // Leave the actual emulator keyboard/gamepad input untouched.
     if(!home && document.body.classList.contains('ogp-running') && !document.querySelector('dialog[open]') && $('ogpSaves')?.hidden)return;
     if(/^(INPUT|SELECT|TEXTAREA)$/.test(document.activeElement?.tagName||''))return;
     e.preventDefault();e.stopImmediatePropagation();focusDirection(e.key);
   },true);
   setTimeout(()=>{if(home)$('center')?.focus();else $('start')?.focus()},350);
 }
 window.ogpAndroidBack=()=>{
   const dialogs=[...document.querySelectorAll('dialog[open]')];
   if(dialogs.length){dialogs.at(-1).close();return true}
   if(!home){if($('ogpSaves')&&!$('ogpSaves').hidden){$('closeSaves')?.click();return true}
     if($('back')){$('back').click();return true}return false}
   if(typeof mode!=='undefined'&&mode==='games'){$('back')?.click();return true}
   return false;
 };
})();