package com.oldgameplayers.nativealpha;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.util.AtomicFile;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

public final class MainActivity extends Activity {
    static { System.loadLibrary("ogp_native"); }
    private static native boolean nativeLoad(byte[] rom, byte[] save);
    private static native double nativeFps();
    private static native int nativeSampleRate();
    private static native int nativeStep(int keys, ByteBuffer image, ByteBuffer samples);
    private static native byte[] nativeSave();
    private static native void nativeClose();
    private static final int PICK=20, LIMIT=32*1024*1024;
    private static final int BG=0xff141219, CARD=0xff29243a, INK=0xfff6f2e9, ACCENT=0xffb5a1ef;
    private File library, saves;
    private boolean tv, tablet, destroyed, importing;
    private volatile Session session;
    private volatile boolean activityPaused;
    private final AtomicInteger touch=new AtomicInteger(), physical=new AtomicInteger(), axis=new AtomicInteger();
    private TextView status;
    private GameSurface surface;
    private LinearLayout controls;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        library=new File(getFilesDir(),"roms");library.mkdirs();
        saves=new File(getFilesDir(),"saves");saves.mkdirs();
        detect();showLibrary();
    }
    private void detect(){
        tv=((UiModeManager)getSystemService(UI_MODE_SERVICE)).getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION;
        tablet=!tv&&getResources().getConfiguration().smallestScreenWidthDp>=600;
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        if(tv)getWindow().getDecorView().setSystemUiVisibility(5894);
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER);return v;}
    private TextView text(String value,int sp,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);return t;}
    private android.graphics.drawable.GradientDrawable bg(int color,int stroke){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));if(stroke!=0)d.setStroke(dp(2),stroke);return d;
    }
    private Button button(String value,Runnable run){
        Button b=new Button(this);b.setText(value);b.setAllCaps(false);b.setTextColor(INK);b.setTextSize(tv?20:15);
        b.setPadding(dp(12),dp(8),dp(12),dp(8));b.setFocusable(true);
        b.setBackground(bg(CARD,0));b.setOnFocusChangeListener((v,f)->b.setBackground(bg(f?0xff403456:CARD,f?ACCENT:0)));
        b.setOnClickListener(v->run.run());return b;
    }
    private void showLibrary(){
        if(destroyed)return;surface=null;controls=null;
        LinearLayout root=column();root.setBackgroundColor(BG);root.setPadding(dp(tv?28:16),dp(14),dp(tv?28:16),dp(12));
        TextView title=text("OldGamePlayers",tv?36:28,INK);root.addView(title);
        root.addView(text("Native Alpha 01  ·  "+(tv?"Google TV":tablet?"Tablette":"Smartphone")+"  ·  Game Boy Advance",tv?18:13,ACCENT));
        Button add=button("+ Importer un jeu GBA",this::pick);root.addView(add,new LinearLayout.LayoutParams(-1,dp(tv?64:52)));
        status=text(importing?"Importation…":"Vos jeux restent sur cet appareil.",tv?16:13,0xffc7bed7);root.addView(status);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout list=column();scroll.addView(list);
        File[] files=library.listFiles((d,n)->n.matches("[a-f0-9]{64}\\.gba"));if(files==null)files=new File[0];
        Arrays.sort(files,Comparator.comparing(this::name,String.CASE_INSENSITIVE_ORDER));
        if(files.length==0){TextView empty=text("Importez votre propre fichier .gba pour commencer.",18,INK);empty.setPadding(0,dp(22),0,0);list.addView(empty);}
        int cols=tv?3:tablet?2:1;
        for(int i=0;i<files.length;i+=cols){
            LinearLayout line=row();list.addView(line,new LinearLayout.LayoutParams(-1,-2));
            for(int j=0;j<cols;j++){
                if(i+j>=files.length){line.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));continue;}
                File file=files[i+j];String label=name(file);
                Button tile=button("▰   "+label+"\nGame Boy Advance  ·  Jouer",()->play(file));tile.setGravity(Gravity.CENTER);tile.setMaxLines(3);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(tv?128:tablet?102:76),1);lp.setMargins(dp(4),dp(5),dp(4),dp(5));line.addView(tile,lp);
            }
        }
        setContentView(root);if(tv)add.requestFocus();
    }
    private String name(File f){return getSharedPreferences("names",0).getString(f.getName(), "Jeu GBA "+f.getName().substring(0,8));}
    private String clean(String s){
        String n=s.replaceFirst("(?i)\\.gba$","").replace('_',' ').replaceAll("(?i)\\s*\\((?:France|USA|Europe|Japan|World|En|Fr|Rev\\s*\\d+)(?:,\\s*[^)]*)?\\)","").replaceAll("\\s+"," ").trim();
        return n.isEmpty()?"Jeu GBA":n.substring(0,Math.min(140,n.length()));
    }
    private void pick(){
        if(importing||session!=null)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){Toast.makeText(this,"Sélecteur de fichiers indisponible sur cet appareil.",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=PICK||result!=RESULT_OK||data==null||data.getData()==null||importing)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;
        importing=true;status.setText("Importation…");
        new Thread(()->{
            File tmp=null;String error=null;
            try{
                String label="Jeu GBA";
                try(android.database.Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                    if(c!=null&&c.moveToFirst()&&!c.isNull(0))label=c.getString(0);
                }
                if(!label.toLowerCase(Locale.ROOT).endsWith(".gba"))throw new IOException("Sélectionnez un fichier .gba.");
                tmp=File.createTempFile("import-",".tmp",library);
                MessageDigest hash=MessageDigest.getInstance("SHA-256");int total=0;byte[] first=new byte[192];int firstCount=0;
                try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
                    if(in==null)throw new IOException("Fichier inaccessible.");
                    byte[] buf=new byte[65536];int n;
                    while((n=in.read(buf))!=-1){if(n==0)continue;total+=n;if(total>LIMIT)throw new IOException("ROM supérieure à 32 Mio.");
                        int m=Math.min(n,192-firstCount);if(m>0){System.arraycopy(buf,0,first,firstCount,m);firstCount+=m;}
                        hash.update(buf,0,n);out.write(buf,0,n);}
                }
                if(total<192||(first[0xb2]&255)!=0x96)throw new IOException("En-tête GBA invalide.");
                StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
                File dest=new File(library,hex+".gba");
                if(!dest.exists()&&!tmp.renameTo(dest))throw new IOException("Enregistrement impossible.");
                getSharedPreferences("names",0).edit().putString(dest.getName(),clean(label)).apply();
            }catch(Exception e){error=e.getMessage();}finally{if(tmp!=null)tmp.delete();}
            final String resultText=error;runOnUiThread(()->{importing=false;if(!destroyed&&session==null){showLibrary();if(resultText!=null)status.setText(resultText);}});
        },"OGP-import").start();
    }
    private void play(File file){
        if(session!=null||importing)return;
        touch.set(0);physical.set(0);axis.set(0);
        Session next=new Session(file);session=next;showPlayer(next);next.thread.start();
    }
    private void showPlayer(Session s){
        LinearLayout root=column();root.setBackgroundColor(BG);root.setPadding(dp(6),dp(4),dp(6),dp(4));
        LinearLayout bar=row();
        bar.addView(button("‹ Quitter",this::askStop));
        TextView title=text(name(s.file),tv?20:14,INK);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        bar.addView(button("Sauver",()->s.saveRequested=true));root.addView(bar);
        status=text("Démarrage du moteur natif…",tv?16:12,ACCENT);root.addView(status);
        surface=new GameSurface(this);s.display=surface;root.addView(surface,new LinearLayout.LayoutParams(-1,0,1));
        if(!tv){
            controls=column();LinearLayout shoulder=row();
            shoulder.addView(key("L",10));shoulder.addView(key("Select",2));shoulder.addView(key("Start",3));shoulder.addView(key("R",11));controls.addView(shoulder);
            LinearLayout keys=row();LinearLayout dpad=column();
            LinearLayout up=row();up.addView(key("↑",4));dpad.addView(up);
            LinearLayout middle=row();middle.addView(key("←",6));middle.addView(key("↓",5));middle.addView(key("→",7));dpad.addView(middle);
            keys.addView(dpad,new LinearLayout.LayoutParams(0,-2,1));keys.addView(key("B",0));keys.addView(key("A",8));controls.addView(keys);root.addView(controls);
        }else root.addView(text("Manette : A/B, croix, L/R, Start et Select. Retour : menu de sortie.",14,0xffc7bed7));
        setContentView(root);if(tv)surface.requestFocus();
    }
    private Button key(String label,int id){
        Button b=button(label,()->{});b.setFocusable(false);int flag=1<<id;
        b.setOnTouchListener((v,event)->{int a=event.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN)touch.getAndUpdate(x->x|flag);
            else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)touch.getAndUpdate(x->x&~flag);
            return true;});return b;
    }
    private int mapKey(int k){
        switch(k){
            case KeyEvent.KEYCODE_DPAD_UP:return 4;case KeyEvent.KEYCODE_DPAD_DOWN:return 5;
            case KeyEvent.KEYCODE_DPAD_LEFT:return 6;case KeyEvent.KEYCODE_DPAD_RIGHT:return 7;
            case KeyEvent.KEYCODE_BUTTON_A:case KeyEvent.KEYCODE_DPAD_CENTER:return 8;
            case KeyEvent.KEYCODE_BUTTON_B:return 0;case KeyEvent.KEYCODE_BUTTON_L1:return 10;
            case KeyEvent.KEYCODE_BUTTON_R1:return 11;case KeyEvent.KEYCODE_BUTTON_SELECT:return 2;
            case KeyEvent.KEYCODE_BUTTON_START:return 3;default:return -1;
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(session!=null&&!session.menuOpen){
            int id=mapKey(e.getKeyCode());
            if(id>=0){int bit=1<<id;if(e.getAction()==KeyEvent.ACTION_DOWN)physical.getAndUpdate(x->x|bit);
                else if(e.getAction()==KeyEvent.ACTION_UP)physical.getAndUpdate(x->x&~bit);return true;}
        }return super.dispatchKeyEvent(e);
    }
    @Override public boolean onGenericMotionEvent(MotionEvent e){
        if(session!=null&&!session.menuOpen&&(e.getSource()&InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK){
            float x=e.getAxisValue(MotionEvent.AXIS_X),y=e.getAxisValue(MotionEvent.AXIS_Y);
            float hx=e.getAxisValue(MotionEvent.AXIS_HAT_X),hy=e.getAxisValue(MotionEvent.AXIS_HAT_Y);
            if(Math.abs(hx)>.5)x=hx;if(Math.abs(hy)>.5)y=hy;
            axis.set((x<-.5?1<<6:x>.5?1<<7:0)|(y<-.5?1<<4:y>.5?1<<5:0));return true;
        }return super.onGenericMotionEvent(e);
    }
    private void askStop(){
        Session s=session;if(s==null||s.menuOpen)return;s.menuOpen=true;touch.set(0);physical.set(0);axis.set(0);
        new AlertDialog.Builder(this).setTitle("Quitter le jeu ?").setMessage("La sauvegarde classique du jeu sera copiée. Sauvegardez d’abord dans le jeu.")
            .setPositiveButton("Quitter",(d,w)->{s.stop=true;s.menuOpen=false;})
            .setNegativeButton("Continuer",(d,w)->s.menuOpen=false).setOnCancelListener(d->s.menuOpen=false).show();
    }
    @Override public void onBackPressed(){if(session!=null)askStop();else super.onBackPressed();}
    @Override protected void onPause(){activityPaused=true;touch.set(0);physical.set(0);axis.set(0);super.onPause();}
    @Override protected void onResume(){super.onResume();activityPaused=false;}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);detect();if(session==null)showLibrary();}
    @Override protected void onDestroy(){destroyed=true;Session s=session;if(s!=null)s.stop=true;super.onDestroy();}
    private byte[] read(File file,int limit)throws IOException{
        if(!file.exists())return null;if(file.length()>limit)throw new IOException("Fichier trop volumineux.");
        try(InputStream in=new FileInputStream(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){if(out.size()+n>limit)throw new IOException("Fichier trop volumineux.");out.write(buf,0,n);}return out.toByteArray();}
    }
    private void post(Session s,String value){runOnUiThread(()->{if(!destroyed&&session==s&&status!=null)status.setText(value);});}
    private final class Session implements Runnable{
        final File file,saveFile;final Thread thread;volatile boolean stop,menuOpen,saveRequested;volatile GameSurface display;
        byte[] last;boolean saveFailed;
        Session(File f){file=f;saveFile=new File(saves,f.getName()+".sav");thread=new Thread(this,"OGP-mGBA");}
        void save(boolean manual){
            try{
                byte[] data=nativeSave();if(data==null||Arrays.equals(data,last))return;
                boolean empty=true;for(byte b:data)if((b&255)!=255){empty=false;break;}if(empty)return;
                AtomicFile af=new AtomicFile(saveFile);FileOutputStream stream=af.startWrite();
                try{stream.write(data);af.finishWrite(stream);}catch(Exception e){af.failWrite(stream);throw e;}
                last=data;saveFailed=false;if(manual)post(this,"Sauvegarde locale confirmée.");
            }catch(Exception e){saveFailed=true;post(this,"Écriture de sauvegarde non confirmée.");}
        }
        @Override public void run(){
            AudioTrack track=null;boolean loaded=false;String failure=null;
            try{
                byte[] rom=read(file,LIMIT);last=read(saveFile,128*1024);
                if(!nativeLoad(rom,last))throw new IOException("ROM refusée par mGBA.");
                loaded=true;rom=null;
                double fps=nativeFps();int hz=nativeSampleRate();if(fps<30||fps>120||hz<8000||hz>96000)throw new IOException("Paramètres moteur invalides.");
                int min=AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT);
                if(min>0){
                    track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                        .setBufferSizeInBytes(Math.max(min,hz*4/10)).setTransferMode(AudioTrack.MODE_STREAM).build();
                    if(track.getState()!=AudioTrack.STATE_INITIALIZED){track.release();track=null;}else track.play();
                }
                ByteBuffer frame=ByteBuffer.allocateDirect(240*160*2).order(ByteOrder.nativeOrder());
                ByteBuffer pcm=ByteBuffer.allocateDirect(16384).order(ByteOrder.nativeOrder());
                long step=(long)(1_000_000_000/fps),next=System.nanoTime(),sample=next,lastSave=next;int count=0;boolean paused=false;
                while(!stop){
                    if(activityPaused||menuOpen){
                        if(!paused){save(false);if(track!=null){track.pause();track.flush();}paused=true;}
                        LockSupport.parkNanos(50_000_000);continue;
                    }
                    if(paused){if(track!=null)track.play();next=sample=System.nanoTime();count=0;paused=false;}
                    frame.clear();pcm.clear();int n=nativeStep(touch.get()|physical.get()|axis.get(),frame,pcm);if(n<0)throw new IOException("Erreur moteur.");
                    GameSurface screen=display;if(screen!=null)screen.drawFrame(frame);
                    if(track!=null&&n>0){pcm.position(0);pcm.limit(n);track.write(pcm,n,AudioTrack.WRITE_BLOCKING);}
                    count++;long now=System.nanoTime();
                    if(saveRequested||now-lastSave>=15_000_000_000L){boolean manual=saveRequested;saveRequested=false;save(manual);lastSave=now;}
                    if(now-sample>=3_000_000_000L){double measured=count*1e9/(now-sample);post(this,String.format(Locale.FRANCE,"mGBA natif · %.1f / %.1f images/s%s",measured,fps,saveFailed?" · sauvegarde à vérifier":""));sample=now;count=0;}
                    next+=step;if(now-next>step*3)next=now;long wait=next-System.nanoTime();if(wait>0)LockSupport.parkNanos(wait);
                }
            }catch(Exception e){failure=e.getMessage();}finally{
                if(loaded){save(false);nativeClose();}
                if(track!=null){try{track.stop();}catch(Exception ignored){}track.release();}
                final String message=failure!=null?failure:saveFailed?"Sauvegarde à vérifier.":null;
                runOnUiThread(()->{if(session==this){session=null;if(!destroyed){showLibrary();if(message!=null)status.setText(message);}}});
            }
        }
    }
    private static final class GameSurface extends SurfaceView{
        private final Bitmap bitmap=Bitmap.createBitmap(240,160,Bitmap.Config.RGB_565);
        private final Paint paint=new Paint();
        private final Rect dst=new Rect();
        GameSurface(Context c){super(c);setFocusable(true);paint.setFilterBitmap(false);}
        void drawFrame(ByteBuffer frame){
            SurfaceHolder h=getHolder();if(!h.getSurface().isValid())return;
            frame.position(0);bitmap.copyPixelsFromBuffer(frame);Canvas canvas=null;
            try{canvas=h.lockHardwareCanvas();if(canvas==null)return;canvas.drawColor(Color.BLACK);
                float scale=Math.min(canvas.getWidth()/240f,canvas.getHeight()/160f);
                int w=Math.round(scale*240),hh=Math.round(scale*160),x=(canvas.getWidth()-w)/2,y=(canvas.getHeight()-hh)/2;
                dst.set(x,y,x+w,y+hh);canvas.drawBitmap(bitmap,null,dst,paint);
            }catch(IllegalArgumentException|IllegalStateException ignored){}finally{if(canvas!=null)try{h.unlockCanvasAndPost(canvas);}catch(Exception ignored){}}
        }
    }
}
