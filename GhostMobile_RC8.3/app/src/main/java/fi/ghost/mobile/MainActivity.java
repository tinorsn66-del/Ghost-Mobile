package fi.ghost.mobile;

import android.Manifest;
import android.app.Activity;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.content.res.Configuration;
import android.view.Surface;
import android.view.Gravity;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.media.AudioRecord;
import android.media.AudioFormat;
import android.media.MediaRecorder;
import android.view.TextureView;
import android.view.View;
import android.widget.*;
import org.json.JSONObject;
import java.net.URL;
import java.net.InetAddress;
import java.net.Proxy;
import java.util.Collections;
import okhttp3.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

@SuppressWarnings("deprecation")
public class MainActivity extends Activity {
    private LinearLayout root, shell, panels, controls, cameraPanel;
    private ScrollView controlScroll; private FrameLayout previewFrame;
    private Spinner profile; private int previewWidth=640,previewHeight=480,displayAngle=90;
    private boolean autoConnect=false; private boolean manuallyStopped=false;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable heartbeat=new Runnable(){public void run(){if(resumed&&autoConnect&&!manuallyStopped&&connection!=null)send("ping",new JSONObject());if(resumed)ui.postDelayed(this,5000);}};
    private static final String KEY_ALIAS="ghost-mobile-settings-v1";
    private SecretKey settingsKey() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(KEY_ALIAS)){KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());kg.generateKey();}
        return (SecretKey)ks.getKey(KEY_ALIAS,null);
    }
    private void saveSettings(String address,String ip,String secret) throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,settingsKey());
        getPreferences(MODE_PRIVATE).edit().putString("address",address).putString("ip",ip).putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP)).putString("secret",Base64.encodeToString(c.doFinal(secret.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP)).putInt("profile",profile.getSelectedItemPosition()).putBoolean("auto",true).apply();
    }
    private void loadSettings(){try{android.content.SharedPreferences p=getPreferences(MODE_PRIVATE);endpoint.setText(p.getString("address",BuildConfig.GHOST_URL));fixedIp.setText(p.getString("ip",BuildConfig.GHOST_IP));profile.setSelection(p.getInt("profile",0)==1?1:0);String enc=p.getString("secret",null);if(enc==null){if(!BuildConfig.GHOST_TOKEN.isEmpty()){autoConnect=config();}return;}Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,settingsKey(),new GCMParameterSpec(128,Base64.decode(p.getString("iv",""),Base64.NO_WRAP)));token.setText(new String(c.doFinal(Base64.decode(enc,Base64.NO_WRAP)),StandardCharsets.UTF_8));autoConnect=p.getBoolean("auto",false);if(autoConnect)config();}catch(Exception e){status.setText("Tallennettu avain ei ole käytettävissä. Syötä avain uudelleen.");}}
    private void updateOrientation(){
        if(camera!=null){try{Camera.CameraInfo info=new Camera.CameraInfo();Camera.getCameraInfo(cameraId,info);int r=getWindowManager().getDefaultDisplay().getRotation();int degrees=r==Surface.ROTATION_90?90:r==Surface.ROTATION_180?180:r==Surface.ROTATION_270?270:0;displayAngle=info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT?(360-(info.orientation+degrees)%360)%360:(info.orientation-degrees+360)%360;camera.setDisplayOrientation(displayAngle);}catch(RuntimeException ignored){}}
        fitPreview();
    }
    private void fitPreview(){if(previewFrame==null||preview==null)return;int w=previewFrame.getWidth(),h=previewFrame.getHeight();if(w<=0||h<=0)return;double aspect=(displayAngle%180==0)?(double)previewWidth/previewHeight:(double)previewHeight/previewWidth;int pw=w,ph=(int)Math.round(w/aspect);if(ph>h){ph=h;pw=(int)Math.round(h*aspect);}FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)preview.getLayoutParams();if(lp.width!=pw||lp.height!=ph){lp.width=pw;lp.height=ph;lp.gravity=Gravity.CENTER;preview.setLayoutParams(lp);}}
    private void arrange(){boolean wide=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;panels.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);cameraPanel.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,1.35f):new LinearLayout.LayoutParams(-1,0,1.2f));controlScroll.setLayoutParams(wide?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));panels.post(this::updateOrientation);}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);arrange();}
     private TextureView preview; private EditText endpoint, token, fixedIp;
    private TextView status, vision, hearing; private Button camButton, micButton;
    private volatile Camera camera; private volatile AudioRecord recorder; private volatile boolean listening;
    private volatile int generation; private int cameraId; private volatile boolean resumed;
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final class Connection {
        final String address, secret, ip; final OkHttpClient client;
        Connection(String address,String secret,String ip,OkHttpClient client){this.address=address;this.secret=secret;this.ip=ip;this.client=client;}
    }
    private volatile Connection connection;
    private static byte[] tailscaleIpv4(String value) {
        String[] parts=value.split("\\.",-1); if(parts.length!=4)throw new IllegalArgumentException("IPv4");
        byte[] raw=new byte[4]; int[] nums=new int[4];
        for(int i=0;i<4;i++){if(!parts[i].matches("0|[1-9][0-9]{0,2}"))throw new IllegalArgumentException("IPv4");nums[i]=Integer.parseInt(parts[i]);if(nums[i]>255)throw new IllegalArgumentException("IPv4");raw[i]=(byte)nums[i];}
        if(nums[0]!=100||nums[1]<64||nums[1]>127)throw new IllegalArgumentException("Tailscale IPv4");
        return raw;
    }
    private ExecutorService lane(){return new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());}
    private final ExecutorService network=lane(), visionNet=lane(), hearingNet=lane(), mediaVisionNet=lane(), mediaAudioNet=lane(), stopNet=lane();
    private volatile boolean rawMedia=false; private volatile String mediaStream=""; private CheckBox rawConsent; private long lastMediaFrame=0;
    private void endMedia(){String old=mediaStream;rawMedia=false;mediaStream="";if(connection!=null)connection.client.dispatcher().cancelAll();if(!old.isEmpty()){try{JSONObject j=new JSONObject();j.put("stream",old);send("media_stop",j);}catch(Exception ignored){}}}
    private void clearConsent(){if(rawConsent!=null&&rawConsent.isChecked())rawConsent.setChecked(false);else endMedia();}
    private void sendMedia(String kind,byte[] raw,long stamp){String stream=mediaStream;if(!rawMedia||stream.isEmpty())return;try{JSONObject j=new JSONObject();j.put("media",Base64.encodeToString(raw,Base64.NO_WRAP));j.put("captured_ms",stamp);j.put("stream",stream);send(kind,j);}catch(Exception ignored){}}
    private void frameMedia(byte[] data,int w,int h){if(!rawMedia)return;long stamp=System.currentTimeMillis();long now=android.os.SystemClock.elapsedRealtime();if(now-lastMediaFrame<1000)return;lastMediaFrame=now;try{java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();new android.graphics.YuvImage(data,android.graphics.ImageFormat.NV21,w,h,null).compressToJpeg(new android.graphics.Rect(0,0,w,h),65,out);byte[] jpg=out.toByteArray();android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeByteArray(jpg,0,jpg.length);if(bmp==null)return;Camera.CameraInfo info=new Camera.CameraInfo();Camera.getCameraInfo(cameraId,info);android.graphics.Matrix matrix=new android.graphics.Matrix();matrix.postRotate(info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT?(360-displayAngle)%360:displayAngle);android.graphics.Bitmap rotated=android.graphics.Bitmap.createBitmap(bmp,0,0,bmp.getWidth(),bmp.getHeight(),matrix,true);out.reset();rotated.compress(android.graphics.Bitmap.CompressFormat.JPEG,65,out);if(rotated!=bmp)rotated.recycle();bmp.recycle();sendMedia("image",out.toByteArray(),stamp);}catch(Exception ignored){}}

    private long lastFrame; private byte[] prior;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.rgb(237,221,255));t.setPadding(dp(12),dp(10),dp(12),dp(10));root.addView(t);return t;}
    private GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));d.setStroke(dp(1),0xff7846ad);return d;}
    private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setTextColor(0xffefd8ff);b.setBackground(bg(0xff35204e));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.setMargins(0,dp(5),0,dp(5));root.addView(b,p);b.setOnClickListener(v->r.run());return b;}
    private EditText field(String hint,String initial){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(-1);e.setHint(hint);e.setText(initial);root.addView(e);return e;}
    @Override public void onCreate(Bundle b){super.onCreate(b);
        shell=new LinearLayout(this);shell.setOrientation(1);shell.setBackgroundColor(0xff100b20);shell.setPadding(dp(10),dp(8),dp(10),dp(8));setContentView(shell);
        shell.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(10),i.getSystemWindowInsetTop()+dp(8),dp(10),i.getSystemWindowInsetBottom()+dp(8));return i;});
        root=shell;TextView title=text("GHOST  /  MOBILE    •    RC8.3",22);title.setTypeface(null,1);title.setTextColor(0xffd5b9ff);text("L5  /  AISTIKESKUS  •  SALATTU YHTEYS",11);
        panels=new LinearLayout(this);shell.addView(panels,new LinearLayout.LayoutParams(-1,0,1));
        cameraPanel=new LinearLayout(this);cameraPanel.setOrientation(1);cameraPanel.setBackground(bg(0xff171126));panels.addView(cameraPanel);root=cameraPanel;
        vision=text("NÄKÖ  •  pois",14);previewFrame=new FrameLayout(this);previewFrame.setBackgroundColor(0xff07060b);cameraPanel.addView(previewFrame,new LinearLayout.LayoutParams(-1,0,1));preview=new TextureView(this);previewFrame.addView(preview,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));previewFrame.addOnLayoutChangeListener((v,l,t,r,bot,ol,ot,orr,ob)->fitPreview());
        preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){fitPreview();} public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){} public boolean onSurfaceTextureDestroyed(SurfaceTexture s){stopCamera();return true;} public void onSurfaceTextureUpdated(SurfaceTexture s){}});
        controlScroll=new ScrollView(this);controlScroll.setFillViewport(true);panels.addView(controlScroll);controls=new LinearLayout(this);controls.setOrientation(1);controls.setPadding(dp(8),0,dp(8),0);controlScroll.addView(controls);root=controls;
        status=text("Ei yhteyttä",15);status.setBackground(bg(0xff211534));
        LinearLayout connectionFields=new LinearLayout(this);connectionFields.setOrientation(1);root.addView(connectionFields);button("Yhteysasetukset ▾",()->connectionFields.setVisibility(connectionFields.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));root=connectionFields;
        endpoint=field("Palvelimen HTTPS-osoite",BuildConfig.GHOST_URL);fixedIp=field("Tailscale IPv4 (valinnainen)",BuildConfig.GHOST_IP);token=field("Yhteysavain",BuildConfig.GHOST_TOKEN);token.setInputType(129);
        profile=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Companion • käyttöpuhelin","Resource • resurssipuhelin (esikatselu)"});profile.setAdapter(adapter);root.addView(profile);
        button("Tallenna ja yhdistä",()->{if(config()){try{saveSettings(connection.address,connection.ip,connection.secret);autoConnect=true;manuallyStopped=false;send("ping",new JSONObject());connectionFields.setVisibility(View.GONE);}catch(Exception e){status.setText("Asetusten suojattu tallennus epäonnistui");}}});
        root=controls;rawConsent=new CheckBox(this);rawConsent.setText("Salli varsinaisen kuvan ja äänen lähetys omaan Ghostiin");rawConsent.setTextColor(0xffefd8ff);root.addView(rawConsent);rawConsent.setOnCheckedChangeListener((v,on)->{if(on){mediaStream=java.util.UUID.randomUUID().toString();rawMedia=true;}else endMedia();});camButton=button("Käynnistä näkö",()->{if(camera!=null)stopCamera();else if(config())permission(Manifest.permission.CAMERA,11);});
        button("Vaihda kameraa",()->{boolean active=camera!=null;stopCamera();int n=Camera.getNumberOfCameras();if(n>0)cameraId=(cameraId+1)%n;if(active)startCamera();});
        hearing=text("KUULO  •  pois",14);micButton=button("Käynnistä kuulo",()->{if(listening)stopAudio();else if(config())permission(Manifest.permission.RECORD_AUDIO,12);});
        button("Käynnistä molemmat",()->{if(!config())return;if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){startCamera();startAudio();}else requestPermissions(new String[]{Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO},13);});
        button("KESKEYTÄ AISTIT",()->{generation++;manuallyStopped=true;clearConsent();stopCamera();stopAudio();status.setText("Aistit keskeytetty");});
        text("Kuva säilyttää mittasuhteensa. Varsinainen media lähetetään vain erillisellä luvalla. Resource-profiili ei vielä anna etäkäyttöoikeuksia.",12);
        arrange();loadSettings();if(autoConnect&&connection!=null)connectionFields.setVisibility(View.GONE);
    }
    private boolean config(){
        try {
            String raw=endpoint.getText().toString().trim(); URL u=new URL(raw);
            boolean loop=u.getHost().equals("127.0.0.1")||u.getHost().equals("localhost");
            boolean tls=u.getProtocol().equals("https");
            if(!tls&&!(loop&&u.getProtocol().equals("http")))throw new IllegalArgumentException("Tarvitaan HTTPS tai USB:n paikallinen HTTP.");
            if(u.getHost().isEmpty()||u.getUserInfo()!=null||u.getQuery()!=null||u.getRef()!=null||(!u.getPath().isEmpty()&&!u.getPath().equals("/")))throw new IllegalArgumentException("Anna palvelimen perusosoite ilman polkua.");
            String k=token.getText().toString().trim(); if(k.length()<32)throw new IllegalArgumentException("Yhteysavaimen tulee olla vähintään 32 merkkiä.");
            String ip=fixedIp.getText().toString().trim(); String url=u.toString().replaceAll("/+$","");
            Connection old=connection;
            if(old!=null&&old.address.equals(url)&&old.secret.equals(k)&&old.ip.equals(ip))return true;
            OkHttpClient.Builder builder=new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).connectTimeout(2500,TimeUnit.MILLISECONDS).readTimeout(3500,TimeUnit.MILLISECONDS).callTimeout(7000,TimeUnit.MILLISECONDS);
            if(!ip.isEmpty()){
                String host=u.getHost(); if(!tls||!host.toLowerCase(java.util.Locale.ROOT).endsWith(".ts.net"))throw new IllegalArgumentException("IP-ohitus vaatii Tailscalen HTTPS-verkkotunnuksen.");
                byte[] rawIp=tailscaleIpv4(ip); InetAddress target=InetAddress.getByAddress(rawIp);
                builder.proxy(Proxy.NO_PROXY).dns(name -> name.equalsIgnoreCase(host)?Collections.singletonList(target):Dns.SYSTEM.lookup(name));
            }
            generation++; if(old!=null)old.client.dispatcher().cancelAll(); connection=new Connection(url,k,ip,builder.build()); return true;
        }catch(IllegalArgumentException e){status.setText("Asetusvirhe: "+e.getMessage());return false;}catch(Exception e){status.setText("Virheellinen palvelinosoite tai IP.");return false;}
    }
    private void permission(String p,int code){if(checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED){if(code==11)startCamera();else startAudio();}else requestPermissions(new String[]{p},code);}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(!resumed)return;if(r==13){if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)startCamera();if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)startAudio();return;}if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED){if(r==11)startCamera();if(r==12)startAudio();}}
    private void startCamera(){if(!resumed||camera!=null||!preview.isAvailable())return;manuallyStopped=false;try{camera=Camera.open(cameraId);Camera.Parameters p=camera.getParameters();p.setPreviewFormat(android.graphics.ImageFormat.NV21);Camera.Size best=p.getPreviewSize();for(Camera.Size s:p.getSupportedPreviewSizes())if(s.width==640&&s.height==480)best=s;p.setPreviewSize(best.width,best.height);camera.setParameters(p);previewWidth=best.width;previewHeight=best.height;updateOrientation();camera.setPreviewTexture(preview.getSurfaceTexture());prior=null;lastFrame=0;camera.setPreviewCallback((data,c)->{long now=android.os.SystemClock.elapsedRealtime();if(now-lastFrame<500)return;lastFrame=now;Camera.Size size=c.getParameters().getPreviewSize();int count=Math.min(size.width*size.height,data.length);if(count<256)return;byte[] sample=new byte[256];double sum=0,diff=0;for(int i=0;i<256;i++){sample[i]=data[i*count/256];int v=sample[i]&255;sum+=v;if(prior!=null)diff+=Math.abs(v-(prior[i]&255));}boolean hasPrior=prior!=null;prior=sample;double light=sum/(256*255),motion=diff/(256*255);vision.setText(String.format(java.util.Locale.US,"Näkö: aktiivinen · valo %.0f %% · muutos %.0f %%",light*100,motion*100));try{JSONObject j=new JSONObject();j.put("light",light);if(hasPrior)j.put("motion",motion);send("vision",j);frameMedia(data,size.width,size.height);}catch(Exception ignored){}});camera.startPreview();camButton.setText("Pysäytä näkö");vision.setText("Näkö: aktiivinen");}catch(Exception e){stopCamera();vision.setText("Kameravirhe: "+e.getClass().getSimpleName());}}
    private void stopCamera(){Camera c=camera;camera=null;if(c!=null){try{c.setPreviewCallback(null);c.stopPreview();}catch(Exception ignored){}c.release();}if(camButton!=null)camButton.setText("Käynnistä näkö");if(vision!=null)vision.setText("Näkö: pois");}
    private void startAudio(){if(!resumed||listening)return;manuallyStopped=false;try{int n=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);if(n<=0)throw new IllegalStateException();AudioRecord a=new AudioRecord(MediaRecorder.AudioSource.MIC,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(n,32000));if(a.getState()!=AudioRecord.STATE_INITIALIZED){a.release();throw new IllegalStateException();}recorder=a;a.startRecording();listening=true;micButton.setText("Pysäytä kuulo");new Thread(()->{short[] buf=new short[8000];java.io.ByteArrayOutputStream pcm=new java.io.ByteArrayOutputStream();String audioStream="";try{while(listening&&recorder==a){int count=a.read(buf,0,buf.length);if(count<=0)break;double power=0;int crossings=0;for(int i=0;i<count;i++){double v=buf[i]/32768.;power+=v*v;if(i>0&&(buf[i]>=0)!=(buf[i-1]>=0))crossings++;}double rms=Math.sqrt(power/count),z=crossings/(double)count;if(!listening||recorder!=a)break;JSONObject j=new JSONObject();j.put("rms",rms);j.put("crossings",z);send("hearing",j);if(rawMedia){if(!audioStream.equals(mediaStream)){pcm.reset();audioStream=mediaStream;}for(int i=0;i<count;i++){pcm.write(buf[i]&255);pcm.write((buf[i]>>8)&255);}if(pcm.size()>=96000){sendMedia("audio",pcm.toByteArray(),System.currentTimeMillis());pcm.reset();}}else pcm.reset();runOnUiThread(()->{if(recorder==a)hearing.setText(String.format(java.util.Locale.US,"Kuulo: aktiivinen · %.1f dBFS",20*Math.log10(Math.max(rms,1e-6))));});}}catch(Exception ignored){}finally{runOnUiThread(()->{if(recorder==a)stopAudio();});}},"Ghost-audio").start();}catch(Exception e){stopAudio();hearing.setText("Mikrofonivirhe");}}
    private void stopAudio(){listening=false;AudioRecord a=recorder;recorder=null;if(a!=null){try{a.stop();}catch(Exception ignored){}a.release();}if(micButton!=null)micButton.setText("Käynnistä kuulo");if(hearing!=null)hearing.setText("Kuulo: pois");}
    private void send(String kind,JSONObject data){
        final int g=generation; final Connection cfg=connection; if(cfg==null)return;
        (kind.equals("vision")?visionNet:kind.equals("hearing")?hearingNet:kind.equals("image")?mediaVisionNet:kind.equals("audio")?mediaAudioNet:kind.equals("media_stop")?stopNet:network).execute(()->{
            if((kind.equals("image")&&(!rawMedia||camera==null||!mediaStream.equals(data.optString("stream"))))||(kind.equals("audio")&&(!rawMedia||!listening||!mediaStream.equals(data.optString("stream")))))return;
            if(g!=generation||(!kind.equals("ping")&&!kind.equals("media_stop")&&(!resumed||(kind.equals("vision")&&camera==null)||(kind.equals("hearing")&&!listening))))return;
            try {
                data.put("kind",kind); byte[] bytes=data.toString().getBytes(StandardCharsets.UTF_8);
                Request request=new Request.Builder().url(cfg.address+"/observe").header("Authorization","Bearer "+cfg.secret).post(RequestBody.create(bytes,JSON)).build();
                try(Response response=cfg.client.newCall(request).execute()){
                    int result=response.code(); runOnUiThread(()->{if(g==generation)status.setText(result==200?"Ghost-yhteys OK · "+kind:result==401?"Yhteysavain ei kelpaa (401)":"Palvelinvirhe "+result);});
                }
            }catch(Exception e){runOnUiThread(()->{if(g==generation)status.setText("Yhteysvirhe: "+e.getClass().getSimpleName());});}
        });
    }
    @Override protected void onResume(){super.onResume();resumed=true;ui.removeCallbacks(heartbeat);ui.post(heartbeat);}
    @Override protected void onPause(){resumed=false;ui.removeCallbacks(heartbeat);generation++;if(camera!=null||listening)clearConsent();else if(connection!=null)connection.client.dispatcher().cancelAll();stopCamera();stopAudio();super.onPause();}
    @Override protected void onDestroy(){if(connection!=null){connection.client.dispatcher().cancelAll();connection.client.connectionPool().evictAll();}network.shutdownNow();visionNet.shutdownNow();hearingNet.shutdownNow();mediaVisionNet.shutdownNow();mediaAudioNet.shutdownNow();stopNet.shutdown();super.onDestroy();}
}
