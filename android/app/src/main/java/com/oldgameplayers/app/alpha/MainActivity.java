package com.oldgameplayers.app.alpha;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.UiModeManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Toast;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.JavaScriptReplyProxy;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MainActivity extends Activity {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final String HOME = ORIGIN + "/assets/index.html";
    private static final int PICK = 401, SAVE = 402;
    private static final long MAX_EXPORT = 128L * 1024 * 1024;
    private WebView web;
    private ValueCallback<Uri[]> chooser;
    private File exportFile;
    private FileOutputStream exportStream;
    private long exportSize, exportWritten;
    private String exportName;
    private boolean selectingExport;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(20,18,25));
        getWindow().setNavigationBarColor(Color.rgb(20,18,25));
        boolean tv = ((UiModeManager)getSystemService(Context.UI_MODE_SERVICE)).getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
        if(tv) getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(20,18,25));
        setContentView(web);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        ActivityManager am = (ActivityManager)getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(memory);
        int ramMB = (int)Math.min(Integer.MAX_VALUE, memory.totalMem / (1024L * 1024L));
        int sw = getResources().getConfiguration().smallestScreenWidthDp;
        String device = tv ? "TV" : (sw >= 600 ? "Tablet" : "Phone");
        boolean low = (am != null && am.isLowRamDevice()) || (ramMB > 0 && ramMB <= 3072);
        settings.setUserAgentString(settings.getUserAgentString() + " OGP-Android"
            + (tv ? "-TV" : "") + " OGPDevice/" + device
            + " OGPRam/" + ramMB + " OGPCores/" + Runtime.getRuntime().availableProcessors()
            + " OGPProfile/" + (low ? "Lite" : "Standard"));
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        WebView.setWebContentsDebuggingEnabled(false);
        final WebViewAssetLoader.AssetsPathHandler assets = new WebViewAssetLoader.AssetsPathHandler(this);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", path -> assets.handle("www/" + (path.isEmpty() ? "index.html" : path)))
            .build();
        web.setWebViewClient(new WebViewClientCompat() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (isLocal(request.getUrl())) {
                    WebResourceResponse response = loader.shouldInterceptRequest(request.getUrl());
                    if (response != null) return response;
                    return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",
                        Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
                }
                return null;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) return false;
                Uri uri = request.getUrl();
                if (isLocal(uri)) {
                    String path = uri.getPath();
                    if (path != null && path.endsWith("/cloud.html")) {
                        toast("OGP Cloud n’est pas encore intégré à l’APK.");
                        return true;
                    }
                    return false;
                }
                if ("https".equals(uri.getScheme()) && request.hasGesture()) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                    catch (ActivityNotFoundException e) { toast("Aucun navigateur disponible."); }
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (chooser != null) chooser.onReceiveValue(null);
                chooser = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                try { startActivityForResult(i,PICK); }
                catch (ActivityNotFoundException e) { chooser.onReceiveValue(null); chooser=null; toast("Aucun sélecteur de fichiers disponible."); }
                return true;
            }
        });
        web.setDownloadListener((url,agent,disposition,mime,length) -> toast("Utilisez l’export OGP dans le menu des sauvegardes."));
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(web,"OGPAndroid",Collections.singleton(ORIGIN),
                (view,message,sourceOrigin,isMainFrame,reply) -> {
                    if (!isMainFrame || !isOrigin(sourceOrigin)) return;
                    try { exportMessage(new JSONObject(message.getData()),reply); }
                    catch (Exception e) { if (!selectingExport) discardExport(); reply.postMessage("error:Export impossible"); }
                });
        }
        web.loadUrl(HOME);
    }
    private boolean isOrigin(Uri u) {
        return "https".equals(u.getScheme()) && "appassets.androidplatform.net".equals(u.getHost())
            && (u.getPort()==-1 || u.getPort()==443);
    }
    private boolean isLocal(Uri u) {
        return isOrigin(u) && u.getPath()!=null && u.getPath().startsWith("/assets/");
    }
    private void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }
    private void exportMessage(JSONObject json, JavaScriptReplyProxy reply) throws Exception {
        String op = json.getString("op");
        if (selectingExport) { reply.postMessage("error:Un export est déjà en cours"); return; }
        if ("start".equals(op)) {
            discardExport();
            exportName=json.getString("name");
            exportSize=json.getLong("size");
            if (!exportName.matches("[A-Za-z0-9._-]{1,180}") || exportSize<1 || exportSize>MAX_EXPORT)
                throw new IllegalArgumentException("Invalid export");
            exportFile=File.createTempFile("ogp-export-", ".tmp",getCacheDir());
            exportStream=new FileOutputStream(exportFile);
            exportWritten=0;
        } else if ("chunk".equals(op)) {
            if (exportStream==null) throw new IllegalStateException();
            String encoded=json.getString("data");
            if (encoded.length()>140000) throw new IllegalArgumentException("Chunk too large");
            byte[] data=Base64.decode(encoded,Base64.DEFAULT);
            if (data.length==0 || exportWritten+data.length>exportSize) throw new IllegalArgumentException("Invalid size");
            exportStream.write(data); exportWritten+=data.length;
        } else if ("finish".equals(op)) {
            if (exportStream==null || exportWritten!=exportSize) throw new IllegalStateException("Incomplete");
            exportStream.close(); exportStream=null;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/octet-stream"); i.putExtra(Intent.EXTRA_TITLE,exportName);
            selectingExport=true;
            try { startActivityForResult(i,SAVE); }
            catch (Exception e) { selectingExport=false; throw e; }
        } else if ("cancel".equals(op)) { discardExport(); }
        else throw new IllegalArgumentException("Invalid operation");
        reply.postMessage("ok");
    }
    private void discardExport() {
        if (exportStream!=null) try { exportStream.close(); } catch(Exception ignored) {}
        exportStream=null;
        if (exportFile!=null) exportFile.delete();
        exportFile=null; exportWritten=0; exportSize=0;
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode==PICK && chooser!=null) {
            List<Uri> uris=new ArrayList<>();
            if (resultCode==RESULT_OK && data!=null) {
                ClipData clip=data.getClipData();
                if (clip!=null) for(int j=0;j<clip.getItemCount();j++) {
                    Uri uri=clip.getItemAt(j).getUri(); if(uri!=null && "content".equals(uri.getScheme())) uris.add(uri);
                }
                else if(data.getData()!=null && "content".equals(data.getData().getScheme())) uris.add(data.getData());
            }
            chooser.onReceiveValue(uris.isEmpty()?null:uris.toArray(new Uri[0]));chooser=null;
        } else if (requestCode==SAVE) {
            selectingExport=false;
            File file=exportFile;
            if (resultCode!=RESULT_OK || data==null || data.getData()==null || file==null) { discardExport(); toast("Export annulé."); return; }
            Uri dest=data.getData();
            exportFile=null;
            new Thread(() -> {
                boolean success=false;
                try (FileInputStream in=new FileInputStream(file); OutputStream out=getContentResolver().openOutputStream(dest,"w")) {
                    if(out==null) throw new IllegalStateException();
                    byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1) out.write(b,0,n);
                    out.flush();success=true;
                } catch(Exception ignored) {} finally {file.delete();}
                final boolean ok=success;runOnUiThread(() -> toast(ok?"Export enregistré.":"Échec de l’écriture de l’export."));
            },"OGP-export").start();
        }
    }
    @Override public void onBackPressed() {
        if (web==null) { super.onBackPressed(); return; }
        web.evaluateJavascript("typeof window.ogpAndroidBack==='function' && window.ogpAndroidBack()", value -> {
            if (!"true".equals(value)) {
                if (!HOME.equals(web.getUrl())) web.loadUrl(HOME);
                else super.onBackPressed();
            }
        });
    }
    @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
    @Override protected void onPause(){if(web!=null)web.onPause();super.onPause();}
    @Override protected void onDestroy(){
        if(chooser!=null) {chooser.onReceiveValue(null);chooser=null;}
        discardExport();
        if(web!=null){web.destroy();web=null;}
        super.onDestroy();
    }
}
