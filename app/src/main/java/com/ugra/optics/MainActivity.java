package com.ugra.optics;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.io.IOException;

public class MainActivity extends Activity {
    private OpticsView optics;
    private TextView micButton, opticsButton, diagnostics;
    private volatile float level;
    private volatile boolean listening;
    private AudioRecord recorder;
    private Thread audioThread;
    private long started;
    private boolean requested;
    private int dp(float x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        try { buildUi(); } catch (RuntimeException | LinkageError e) {
            android.util.Log.e("UgraOptics", "Startup error", e);
            ScrollView scroll=new ScrollView(this); TextView report=label("Optics startup error\n\n"+android.util.Log.getStackTraceString(e),14,Color.WHITE); report.setTextIsSelectable(true); report.setPadding(dp(16),dp(16),dp(16),dp(16)); scroll.setBackgroundColor(0xff11151f); scroll.addView(report); setContentView(scroll);
        }
    }
    private void buildUi() {
        getWindow().setStatusBarColor(0xff11151f); getWindow().setNavigationBarColor(0xff11151f);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(0xff11151f);
        LinearLayout head = new LinearLayout(this); head.setOrientation(LinearLayout.VERTICAL); head.setPadding(dp(20),dp(8),dp(20),dp(8));
        TextView brand=label("U G R A   /   O P T I C S",11,0xffaeb9cd); head.addView(brand);
        TextView title=label("Liquid Glass Lab",27,0xfff5f7ff); title.setTypeface(Typeface.DEFAULT,Typeface.BOLD); head.addView(title);
        head.addView(label("Drag the lens · tap to expand · use two fingers to stretch",11,0xffaeb9cd)); root.addView(head);
        optics=new OpticsView(); root.addView(optics,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout controls=new LinearLayout(this); controls.setOrientation(LinearLayout.VERTICAL); controls.setPadding(dp(16),dp(4),dp(16),dp(6));
        slider(controls,"Refraction",64,v->{optics.refraction=v/100f; optics.invalidate();});
        slider(controls,"Glass thickness",55,v->{optics.thickness=v/100f; optics.invalidate();});
        slider(controls,"Dispersion",30,v->{optics.dispersion=v/100f; optics.invalidate();});
        LinearLayout actions=new LinearLayout(this); actions.setGravity(Gravity.CENTER_VERTICAL);
        micButton=button("Mic test",()->toggleMic()); actions.addView(micButton,new LinearLayout.LayoutParams(0,dp(46),1));
        actions.addView(button("Photo",()->choosePhoto()),new LinearLayout.LayoutParams(0,dp(46),1));
        actions.addView(button("Reset scene",()->{stopMic();optics.reset();}),new LinearLayout.LayoutParams(0,dp(46),1));
        controls.addView(actions);
        opticsButton=button("Enable optics",()->{if(optics.shader!=null)optics.disableShader();else optics.enableShader();});
        controls.addView(opticsButton,new LinearLayout.LayoutParams(-1,dp(40)));
        diagnostics=label("Safe start: shader off. Enable optics to test refraction.",11,0xffbfc9dc); diagnostics.setTextIsSelectable(true); controls.addView(diagnostics);
        root.addView(controls); setContentView(root);
    }
    private void showDiagnostic(String message){if(diagnostics!=null)diagnostics.setText(message);}
    private TextView label(String s,int sp,int color){TextView t=new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color);return t;}
    private TextView button(String text,Runnable r){TextView t=label(text,13,0xfff5f7ff);t.setGravity(Gravity.CENTER); t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); t.setOnClickListener(v->r.run()); t.setContentDescription(text); return t;}
    interface IntChange {void change(int v);}
    private void slider(LinearLayout root,String name,int initial,IntChange f){
        LinearLayout line=new LinearLayout(this); line.setGravity(Gravity.CENTER_VERTICAL);
        TextView t=label(name+"  "+initial,12,0xffbfc9dc); line.addView(t,new LinearLayout.LayoutParams(dp(132),-2));
        SeekBar s=new SeekBar(this); s.setMax(100);s.setProgress(initial);s.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffc2d9ff));s.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff0f6ff));
        line.addView(s,new LinearLayout.LayoutParams(0,dp(34),1)); s.setContentDescription(name);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){t.setText(name+"  "+n);f.change(n);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});root.addView(line);
    }
    private void choosePhoto(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,8);}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==8&&result==RESULT_OK&&data!=null&&data.getData()!=null){try{
        Bitmap image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),data.getData()),(decoder,info,source)->{decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);int w=info.getSize().getWidth(),h=info.getSize().getHeight();float scale=Math.min(1f,1800f/Math.max(w,h));decoder.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));});optics.photo=image;optics.rebuild();
    }catch(Exception e){Toast.makeText(this,"Could not load photo",Toast.LENGTH_SHORT).show();}}}
    private void toggleMic(){if(listening){stopMic();return;} if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requested=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7);return;}startMic();}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==7&&requested){requested=false;if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)startMic();else Toast.makeText(this,"Microphone permission denied",Toast.LENGTH_SHORT).show();}}
    private void startMic(){if(listening||audioThread!=null)return; AudioRecord a=null;try{
        int rate=16000, n=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);if(n<=0)throw new IllegalStateException("Microphone unavailable");
        a=new AudioRecord(MediaRecorder.AudioSource.MIC,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(n*2,4096));if(a.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("Microphone unavailable");a.startRecording();if(a.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("Microphone unavailable");
        recorder=a; final AudioRecord current=a;listening=true;started=SystemClock.elapsedRealtime();micButton.setText("Stop mic");optics.expand=true;optics.invalidate();
        audioThread=new Thread(()->{short[] buf=new short[640];try{while(listening){int read=current.read(buf,0,buf.length);if(read<=0)break;double sum=0;for(int k=0;k<read;k++){double v=buf[k]/32768.0;sum+=v*v;}level=(float)Math.min(1,Math.sqrt(sum/read)*5);}}catch(Exception ignored){}finally{runOnUiThread(()->{if(recorder==current)stopMic();});}},"mic-level");audioThread.start();
    }catch(Exception e){if(a!=null)a.release();recorder=null;listening=false;Toast.makeText(this,"Cannot start microphone",Toast.LENGTH_SHORT).show();}}
    private void stopMic(){listening=false;AudioRecord a=recorder;recorder=null;if(a!=null){try{a.stop();}catch(Exception ignored){} }Thread t=audioThread;audioThread=null;if(t!=null){try{t.join(250);}catch(InterruptedException e){Thread.currentThread().interrupt();}}if(a!=null)a.release();level=0;if(micButton!=null)micButton.setText("Mic test");if(optics!=null)optics.invalidate();}
    @Override protected void onPause(){stopMic();super.onPause();}

    final class OpticsView extends View {
        final Paint paint=new Paint(3), lensPaint=new Paint(3); final RectF rect=new RectF();
        Bitmap background,photo; RuntimeShader shader; String shaderError; boolean expand=false,drag=false,stretch=false,stopHit=false; float cx,cy,morph,morphVelocity,deform,deformVelocity,stretchTarget,scale=1,initialSpan,baseScale,refraction=.64f,thickness=.55f,dispersion=.30f,audio,downX,downY,lastX,lastY,offsetX,offsetY; long lastFrame,downTime;
        final String agsl="""
            uniform shader scene;
            uniform float2 center;
            uniform float2 halfSize;
            uniform float2 resolution;
            uniform float depth;
            uniform float bevel;
            uniform float dispersion;
            uniform float voice;
            uniform float live;
            uniform float clock;
            uniform float expanded;
            float2 safeCoord(float2 p){return clamp(p,float2(0.5),resolution-float2(0.5));}
            half4 main(float2 p){
                float2 q=p-center;
                float radius=halfSize.y;
                float axis=max(0.0,halfSize.x-radius);
                float2 a=float2(clamp(q.x,-axis,axis),0.0);
                float2 delta=q-a;
                float len=length(delta);
                float dist=radius-len;
                float2 n=delta/max(len,0.001);
                float u=clamp(dist/max(bevel,1.0),0.0,1.0);
                float slope=1.0-u;
                float bend=slope*sqrt(max(0.0,1.0-u*u));
                float shift=min(depth*bend,bevel*1.35);
                float2 sampleAt=p-n*shift-q*0.035;
                float2 ca=n*dispersion*bend*0.55;
                float2 inner=q-float2(halfSize.x-radius,0.0);
                float innerDist=radius*0.70-length(inner);
                float innerMask=smoothstep(-1.0,1.0,innerDist)*expanded;
                float2 innerNormal=inner/max(length(inner),0.001);
                float innerEdge=1.0-clamp(innerDist/max(1.0,bevel*0.65),0.0,1.0);
                sampleAt-=innerNormal*innerEdge*innerMask*depth*0.48;
                ca+=innerNormal*innerEdge*innerMask*dispersion*0.60;
                half4 c=scene.eval(safeCoord(sampleAt));
                half r=scene.eval(safeCoord(sampleAt-ca)).r;
                half b=scene.eval(safeCoord(sampleAt+ca)).b;
                float3 rgb=float3(r,c.g,b);
                float3 soft=float3(scene.eval(safeCoord(sampleAt+float2(1.4,0.0))).rgb+scene.eval(safeCoord(sampleAt-float2(1.4,0.0))).rgb)*0.5;
                rgb=mix(rgb,soft,0.18);
                float rim=exp(-max(dist,0.0)/max(1.0,bevel*0.065));
                float shoulderPos=(dist-bevel*0.33)/max(2.0,bevel*0.28);
                float shoulder=exp(-shoulderPos*shoulderPos);
                float light=clamp(dot(n,normalize(float2(-0.65,-1.0))),0.0,1.0);
                float dark=clamp(dot(n,normalize(float2(0.65,1.0))),0.0,1.0);
                float spec=pow(light,5.0);
                float bounce=pow(dark,3.0);
                rgb=mix(rgb,float3(0.96,0.98,1.0),0.025+rim*(0.07+0.52*spec)+shoulder*0.12*bounce);
                rgb*=1.0-shoulder*0.13*light;
                float x=q.x/max(halfSize.x,1.0);
                float y=q.y/max(radius,1.0);
                float yy=(y-0.66)*2.0;
                float glow=exp(-yy*yy-x*x*1.1025);
                float3 spectrum=0.5+0.5*cos(float3(0.0,2.1,4.2)+x*2.6+clock*1.4);
                rgb=mix(rgb,spectrum,live*glow*(0.025+0.18*voice));
                rgb=mix(rgb,float3(0.95,0.98,1.0),innerMask*exp(-abs(innerDist)/1.8)*(0.08+0.32*pow(clamp(dot(innerNormal,normalize(float2(-0.65,-1.0))),0.0,1.0),4.0)));
                float alpha=smoothstep(-0.8,0.8,dist);
                return half4(half3(clamp(rgb,0.0,1.0))*half(alpha),half(alpha));
            }
            """;
        OpticsView(){super(MainActivity.this);setContentDescription("Interactive refractive glass lens. Tap to expand; drag to move; pinch to stretch.");}
        void disableShader(){lensPaint.setShader(null);shader=null;shaderError=null;if(opticsButton!=null)opticsButton.setText("Enable optics");showDiagnostic("Safe mode: shader off.");invalidate();}
        void shaderFailed(Throwable e){android.util.Log.e("UgraOptics","Optics shader failed",e);lensPaint.setShader(null);shader=null;shaderError=e.toString();if(opticsButton!=null)opticsButton.setText("Retry optics");showDiagnostic("Shader error: "+shaderError.substring(0,Math.min(350,shaderError.length())));invalidate();}
        void bindScene(){if(shader==null||background==null)return;BitmapShader bs=new BitmapShader(background,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);bs.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);shader.setInputShader("scene",bs);}
        void enableShader(){try{if(background==null){showDiagnostic("Scene not ready. Try again.");return;}if(!isHardwareAccelerated()){showDiagnostic("Hardware acceleration unavailable.");return;}shader=new RuntimeShader(agsl);bindScene();shaderError=null;opticsButton.setText("Disable optics");showDiagnostic("Native shader enabled.");invalidate();}catch(RuntimeException | LinkageError e){shaderFailed(e);}}
        float d(float x){return x*getResources().getDisplayMetrics().density;}
        void reset(){photo=null;expand=false;scale=1;deform=0;stretchTarget=0;cx=getWidth()/2f;cy=getHeight()/2f;rebuild();}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){cx=w/2f;cy=h/2f;rebuild();}
        void rebuild(){int w=getWidth(),h=getHeight();if(w<1||h<1)return; background=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(background);paint.setShader(null);
            if(photo!=null){float s=Math.max(w/(float)photo.getWidth(),h/(float)photo.getHeight());float pw=photo.getWidth()*s,ph=photo.getHeight()*s;c.drawBitmap(photo,null,new RectF((w-pw)/2,(h-ph)/2,(w+pw)/2,(h+ph)/2),paint);}else{
                paint.setShader(new LinearGradient(0,0,w,h,new int[]{0xff2f5689,0xff7999aa,0xffc198b9,0xff24314c},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);paint.setShader(null);
                for(int i=0;i<12;i++){float x=w*(.12f+((i*37)%100)/125f),y=h*(.08f+((i*61)%100)/120f),r=w*(.12f+(i%4)*.035f);int col=new int[]{0xff799dc4,0xffba98bd,0xff4d6e9d,0xffa6b9c7}[i%4];paint.setShader(new RadialGradient(x-r*.3f,y-r*.35f,r*1.4f,new int[]{col,0xff233452},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r,paint);paint.setShader(null);}
                paint.setColor(0x35ffffff);paint.setStrokeWidth(d(.7f));for(float x=0;x<w;x+=d(22))c.drawLine(x,0,x,h,paint);for(float y=0;y<h;y+=d(22))c.drawLine(0,y,w,y,paint);
                paint.setColor(0x90ffffff);paint.setTypeface(Typeface.create("sans-serif-medium",0));paint.setTextSize(d(34));paint.setTextAlign(Paint.Align.CENTER);c.drawText("O P T I C S",w/2f,h*.49f,paint);paint.setTextSize(d(11));c.drawText("REFRACTION / DISPERSION / MOTION",w/2f,h*.55f,paint);paint.setTextAlign(Paint.Align.LEFT);
            }
            if(shader!=null){try{bindScene();}catch(RuntimeException | LinkageError e){shaderFailed(e);}}invalidate();
        }
        float hy(){return d(35)*(1-.075f*Math.abs(deform));}
        float hx(){return Math.max(hy(),Math.min(getWidth()*.46f,d(35)+d(108)*morph+d(20)*deform+(scale-1)*d(62)));}
        @Override protected void onDraw(Canvas c){super.onDraw(c);if(background==null)return;long now=SystemClock.uptimeMillis();float dt=lastFrame==0?.016f:Math.min(.032f,Math.max(.001f,(now-lastFrame)/1000f));lastFrame=now;
            float target=expand?1:0; morphVelocity+=(target-morph)*220*dt;morphVelocity*=Math.exp(-19*dt);morph+=morphVelocity*dt;morph=Math.max(0,Math.min(1.08f,morph));
            deformVelocity+=(stretchTarget-deform)*180*dt;deformVelocity*=Math.exp(-15*dt);deform+=deformVelocity*dt;deform=Math.max(-.4f,Math.min(1.5f,deform));audio+=(level-audio)*Math.min(1,dt*12);
            float xh=hx(),yh=hy();cx=Math.max(xh,Math.min(getWidth()-xh,cx));cy=Math.max(yh,Math.min(getHeight()-yh,cy));
            paint.setShader(null);paint.setColor(Color.WHITE);c.drawBitmap(background,0,0,paint);
            rect.set(cx-xh,cy-yh,cx+xh,cy+yh);
            boolean rendered=false; if(shader!=null&&c.isHardwareAccelerated()){try{shader.setFloatUniform("center",cx,cy);shader.setFloatUniform("halfSize",xh,yh);shader.setFloatUniform("resolution",(float)getWidth(),(float)getHeight());shader.setFloatUniform("depth",d(4+refraction*44));shader.setFloatUniform("bevel",d(4+thickness*23));shader.setFloatUniform("dispersion",d(dispersion*7));shader.setFloatUniform("voice",audio);shader.setFloatUniform("live",listening?1f:0f);shader.setFloatUniform("clock",(now%100000)/1000f);shader.setFloatUniform("expanded",Math.max(0,Math.min(1,(morph-.45f)*2.5f)));lensPaint.setShader(shader);c.drawRect(rect.left-1,rect.top-1,rect.right+1,rect.bottom+1,lensPaint);rendered=true;}catch(RuntimeException | LinkageError e){post(()->shaderFailed(e));lensPaint.setShader(null);shader=null;}}
            if(!rendered){paint.setColor(0x77ffffff);c.drawRoundRect(rect,yh,yh,paint);paint.setColor(0xffffffff);paint.setTextSize(d(11));c.drawText(shaderError==null?"Safe mode: shader off":"Shader unavailable",d(8),d(15),paint);}
            float left=cx-(xh-yh);drawMic(c,left,cy);
            if(morph>.45f){float a=Math.min(1,(morph-.45f)*2.5f);paint.setColor(Color.argb((int)(255*a),255,255,255));paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif-medium",0));paint.setTextSize(d(23));long sec=listening?(SystemClock.elapsedRealtime()-started)/1000:0;String text=listening?String.format(java.util.Locale.ROOT,"%02d:%02d",sec/60,sec%60):"Glass";c.drawText(text,cx,cy+d(8),paint);paint.setTextAlign(Paint.Align.LEFT);float right=cx+xh-yh;paint.setColor(0x28ffffff);c.drawCircle(right,cy,yh*.70f,paint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d(1));paint.setColor(0x28ffffff);c.drawCircle(right,cy,yh*.70f,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);rect.set(right-d(7),cy-d(7),right+d(7),cy+d(7));c.drawRoundRect(rect,d(3),d(3),paint);}
            if(listening||Math.abs(target-morph)>.001f||Math.abs(morphVelocity)>.005f||Math.abs(stretchTarget-deform)>.001f||Math.abs(deformVelocity)>.005f||audio>.002f)postInvalidateOnAnimation();
        }
        void drawMic(Canvas c,float x,float y){paint.setColor(Color.WHITE);paint.setStyle(Paint.Style.FILL);rect.set(x-d(5),y-d(15),x+d(5),y+d(3));c.drawRoundRect(rect,d(5),d(5),paint);paint.setStrokeWidth(d(2));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStyle(Paint.Style.STROKE);rect.set(x-d(10),y-d(8),x+d(10),y+d(10));c.drawArc(rect,0,180,false,paint);c.drawLine(x,y+d(10),x,y+d(16),paint);c.drawLine(x-d(5),y+d(16),x+d(5),y+d(16),paint);paint.setStyle(Paint.Style.FILL);}
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){float x=e.getX(),y=e.getY();switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: if(Math.abs(x-cx)>hx()+d(10)||Math.abs(y-cy)>hy()+d(10))return false;downX=lastX=x;downY=lastY=y;offsetX=cx-x;offsetY=cy-y;downTime=SystemClock.uptimeMillis();drag=false;stretch=false;stopHit=expand&&x>cx+hx()-hy()*1.6f;return true;
            case MotionEvent.ACTION_POINTER_DOWN: if(e.getPointerCount()>=2){stretch=true;drag=true;initialSpan=Math.max(d(15),Math.abs(e.getX(1)-e.getX(0)));baseScale=scale;expand=true;}return true;
            case MotionEvent.ACTION_MOVE:if(e.getPointerCount()>=2&&stretch){float span=Math.abs(e.getX(1)-e.getX(0));scale=Math.max(.65f,Math.min(1.45f,baseScale*span/initialSpan));stretchTarget=Math.max(-.3f,Math.min(1.2f,(span-initialSpan)/d(90)));invalidate();return true;}if(stretch)return true;if(Math.hypot(x-downX,y-downY)>d(5))drag=true;if(drag){cx=x+offsetX;cy=y+offsetY;stretchTarget=Math.min(1.2f,Math.abs(x-lastX)/d(12));lastX=x;lastY=y;invalidate();}return true;
            case MotionEvent.ACTION_POINTER_UP: stretchTarget=0;invalidate();return true;
            case MotionEvent.ACTION_UP: if(!drag){performClick();performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);if(stopHit){stopMic();expand=false;scale=1;}else if(expand&&listening){stopMic();expand=false;}else{expand=!expand;if(!expand)scale=1;}}stretchTarget=0;drag=false;stretch=false;invalidate();return true;
            case MotionEvent.ACTION_CANCEL:stretchTarget=0;drag=false;stretch=false;invalidate();return true;
        }return true;}
    }
}
