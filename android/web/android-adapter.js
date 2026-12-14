/* Native Android adapter, bundled in the APK only. The Web/PWA stays unchanged. */
(() => {
 'use strict';
 const tv = navigator.userAgent.includes('OGP-Android-TV');
 const home = !!document.getElementById('libraryOpen');
 const device = tv?'tv':navigator.userAgent.includes('OGPDevice/Tablet')?'tablet':'phone';
 const ram = Number(navigator.userAgent.match(/OGPRam\/(\d+)/)?.[1]||0);
 const coresCount = Number(navigator.userAgent.match(/OGPCores\/(\d+)/)?.[1]||navigator.hardwareConcurrency||0);
 const lite = tv || navigator.userAgent.includes('OGPProfile/Lite');
 const root = document.documentElement;
 root.classList.add('ogp-android','ogp-'+device,lite?'ogp-lite':'ogp-standard');
 const css=document.createElement('style');css.textContent=
 '.ogp-android body{background:#141219}.ogp-android main{max-width:100%;margin-inline:auto;width:100%}'+
 '.ogp-android button,.ogp-android dialog,.ogp-android .tile,.ogp-android .libraryArt svg,.ogp-android .tile svg{box-shadow:none!important;filter:none!important;backdrop-filter:none!important}'+
 '.ogp-lite *,.ogp-lite *::before,.ogp-lite *::after{animation:none!important;transition:none!important;backdrop-filter:none!important}'+
 '.ogp-lite .tile,.ogp-lite .libraryArt svg,.ogp-lite #coverPreview svg{filter:none!important}'+
 '.ogp-android body.ogp-running{background:#141219!important}.ogp-android body.ogp-running #game .ejs_canvas{image-rendering:pixelated}'+
 '.ogp-phone .libraryGrid{grid-template-columns:repeat(auto-fill,minmax(min(140px,100%),1fr))}'+
 '.ogp-tablet main{max-width:1100px}.ogp-tablet .libraryGrid{grid-template-columns:repeat(auto-fill,minmax(min(210px,100%),1fr))}.ogp-tablet .tile svg{max-height:230px}.ogp-tablet #carousel[data-mode="games"]>#center svg{max-height:min(28dvh,230px)}'+
 '.ogp-tablet #carousel[data-count="1"]>#center,.ogp-tablet #carousel[data-count="0"]>#center{width:min(100%,360px)}'+
 '.ogp-tv main{max-width:1280px}.ogp-tv .libraryGrid{grid-template-columns:repeat(auto-fill,minmax(min(235px,100%),1fr));gap:16px}.ogp-tv .tile svg{max-height:min(31dvh,280px)}.ogp-tv #carousel[data-mode="games"]>#center svg{max-height:min(30dvh,260px)}'+
 '.ogp-tv #title{font-size:clamp(24px,3vw,42px);max-width:100%}.ogp-tv #carousel[data-count="1"]>#center,.ogp-tv #carousel[data-count="0"]>#center{width:min(100%,380px)}.ogp-tv #libraryQuick button{font-size:14px;padding:8px 14px}'+
 '.ogp-tv #game .ejs_virtualGamepad_parent{display:none!important}.ogp-tv #game .ejs_canvas_parent{inset:0!important;width:100%!important;height:100%!important}.ogp-tv #touchSettings{display:none!important}'+
 '.ogp-android #androidProfile{font-size:11px;color:#c0bacb;margin:4px 0}.ogp-android #androidPerformance{font-size:12px;color:#c0bacb;margin:6px 0}.ogp-android #androidPerformance summary{cursor:pointer}';
 document.head.append(css);
 // Selection is Android-only; the alternate graphics mode still works via ?legacy=1.
 window.ogpAndroidGraphics = (system,legacy) => {
   if(legacy || !['gb','gbc','gba','nes','snes','sms','md','gg'].includes(system))return null;
   let supported=false;
   try{const canvas=document.createElement('canvas'),gl=canvas.getContext('webgl2',{failIfMajorPerformanceCaveat:true});supported=!!gl;gl?.getExtension('WEBGL_lose_context')?.loseContext()}catch(_){}
   return supported?'enabled':'disabled';
 };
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
 const deviceName={tv:'Google TV / Android TV',tablet:'Tablette Android',phone:'Smartphone Android'}[device];
 if(home){
   const profile=document.createElement('p');profile.id='androidProfile';
   profile.textContent=deviceName+' · '+(lite?'Léger':'Standard')+(ram?' · '+Math.round(ram/1024*10)/10+' Go RAM':'');
   $('details')?.insertAdjacentElement('afterend',profile);
   // Avoid heavy title database downloads during game selection on memory-constrained hardware.
   if(lite&&typeof scanTitles==='function'){
     const originalScan=scanTitles;scanTitles=force=>force?originalScan(true):Promise.resolve();
     if($('titleScanStatus'))$('titleScanStatus').textContent='Identification par base de données disponible à la demande.';
   }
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
 if(!home){
   const details=document.createElement('details');details.id='androidPerformance';
   const summary=document.createElement('summary');summary.textContent='Performances Android';
   const info=document.createElement('p');info.textContent=deviceName+' · '+(lite?'Léger':'Standard')+(ram?' · '+ram+' Mio RAM':'')+(coresCount?' · '+coresCount+' cœurs logiques':'');
   const rate=document.createElement('p');rate.textContent='Lancez un jeu pour mesurer sa cadence.';
   const sample=document.createElement('button');sample.textContent='Mesurer pendant 10 secondes';
   sample.disabled=true;
   details.append(summary,info,rate,sample);$('intro')?.insertAdjacentElement('afterend',details);
   let timer=null,startedAt=0,frameStart=0;
   function measure(){
     if(!gameRunning||document.hidden)return;
     let frame;try{frame=gm().getFrameNum()}catch(_){return}if(!Number.isFinite(frame))return;
     clearInterval(timer);startedAt=performance.now();frameStart=frame;
     rate.textContent='Mesure en cours…';
     timer=setInterval(()=>{if(document.hidden||!gameRunning){clearInterval(timer);return}
       let current;try{current=gm().getFrameNum()}catch(_){clearInterval(timer);return}
       const elapsed=(performance.now()-startedAt)/1000;if(!Number.isFinite(current)||current<frameStart){clearInterval(timer);rate.textContent='Mesure interrompue.';return}
       const fps=(current-frameStart)/elapsed;rate.textContent='Cadence moteur : '+fps.toFixed(1)+' images/s · '+Math.min(10,Math.floor(elapsed))+'/10 s';
       if(elapsed>=10){clearInterval(timer);rate.textContent='Cadence moyenne : '+fps.toFixed(1)+' images/s (indicatif).'}
     },2000);
   }
   sample.onclick=measure;
   window.ogpAndroidGameStarted=()=>{sample.disabled=false;const mode=window.EJS_defaultOptions?.webgl2Enabled==='enabled'?'WebGL 2 demandé':'Mode graphique compatible';info.textContent+=' · '+mode;
     if(tv){document.body.classList.add('padTouchHidden');scheduleOgpLayout();resizeGame()}
     // A short baseline only; no continuous profiling.
     setTimeout(measure,1200);
   };
   window.addEventListener('pagehide',()=>clearInterval(timer));
 }
 if(tv){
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