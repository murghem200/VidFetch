package app.marsa;

import static app.marsa.Lang.t;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;

public class Player extends Activity implements TextureView.SurfaceTextureListener {
    FrameLayout root,controls;
    LinearLayout top,bottom;
    TextureView video;
    Surface surface;
    TextView time,total,speed,hud,subtitle;
    ImageView toggle,lock,repeat;
    MediaPlayer media;
    SeekBar seek;
    Uri uri;
    String title,key;
    Typeface font;
    boolean movie,image,ready,playing=true,locked,loop,scrubbing,scaled,finished;
    float zoom=1,volume=1,rate=1,x0,y0,initial,dx,dy,px,py;
    int fit,mode,origin,target,width,height;
    static final int GOLD=0xffffd7af;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Runnable fade=()->show(false),hideHud=()->hud.setVisibility(View.GONE);
    final ArrayList<Cue> cues=new ArrayList<>();
    final Runnable tick=new Runnable(){public void run(){
        if(ready&&!scrubbing){
            int n=media.getCurrentPosition();
            seek.setProgress(n);time.setText(format(n));String caption="";
            for(Cue cue:cues){if(cue.start>n)break;if(n<cue.end)caption=cue.line;}
            if(!caption.contentEquals(subtitle.getText()))subtitle.setText(caption);
        }
        handler.postDelayed(this,280);
    }};
    int d(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    String format(int ms){int s=Math.max(0,ms/1000);return String.format(Locale.US,s>=3600?"%d:%02d:%02d":"%02d:%02d",s>=3600?s/3600:s/60,s>=3600?s/60%60:s%60,s%60);}
    GradientDrawable capsule(int color,int r){GradientDrawable x=new GradientDrawable();x.setColor(color);x.setCornerRadius(d(r));return x;}
    TextView text(String s,int size){
        TextView v=new TextView(this);v.setText(s);v.setTextColor(-1);v.setTextSize(size);v.setTypeface(font);v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);return v;
    }
    LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);return r;}
    void place(View v,int w,int h,int gravity){controls.addView(v,new FrameLayout.LayoutParams(w,h,gravity));}
    ImageView icon(int id,String desc,Runnable f){
        ImageView i=new ImageView(this);i.setImageResource(id);i.setColorFilter(Color.WHITE);i.setContentDescription(desc);
        i.setPadding(d(10),d(10),d(10),d(10));i.setScaleType(ImageView.ScaleType.FIT_CENTER);i.setOnClickListener(v->{awake();f.run();});return i;
    }
    void tool(LinearLayout r,View v){r.addView(v,new LinearLayout.LayoutParams(0,d(44),1));}
    void normal(LinearLayout r,View v){r.addView(v,d(44),d(44));}
    void awake(){handler.removeCallbacks(fade);if(playing&&!scrubbing&&!image)handler.postDelayed(fade,3500);}
    void show(boolean on){
        if(controls==null)return;
        controls.setVisibility(on&&!isInPictureInPictureMode()?View.VISIBLE:View.GONE);
        if(subtitle!=null){FrameLayout.LayoutParams l=(FrameLayout.LayoutParams)subtitle.getLayoutParams();l.bottomMargin=d(on?107:24);subtitle.setLayoutParams(l);}
        if(on)awake();
    }
    void hint(String s){hud.setText(s);hud.setVisibility(View.VISIBLE);handler.removeCallbacks(hideHud);handler.postDelayed(hideHud,1100);}
    void protect(boolean on){
        locked=on;show(true);
        for(int i=0;i<controls.getChildCount();i++){View child=controls.getChildAt(i);child.setVisibility((child==lock)==on?View.VISIBLE:View.GONE);}
        hint(on?t(R.string.lock_controls):t(R.string.unlocked));
    }
    @Override protected void attachBaseContext(android.content.Context c){super.attachBaseContext(Lang.localized(c));}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        font=Typeface.createFromAsset(getAssets(),"SemiBold.ttf");
        uri=getIntent().getData();key="playback:"+uri;title=getIntent().getStringExtra("title");
        String type=getIntent().getStringExtra("mime");movie=type.startsWith("video");image=type.startsWith("image");
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController ctl=getWindow().getInsetsController();
            if(ctl!=null){ctl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);ctl.hide(WindowInsets.Type.systemBars());}
        }else getWindow().getDecorView().setSystemUiVisibility(5894);
        if(image){
            ImageView canvas=new ImageView(this);canvas.setScaleType(ImageView.ScaleType.FIT_CENTER);root.addView(canvas);
            new Thread(()->{try{Bitmap bm=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(dec,inf,src)->dec.setTargetSampleSize(Math.max(1,Math.max(inf.getSize().getWidth(),inf.getSize().getHeight())/2000)));runOnUiThread(()->canvas.setImageBitmap(bm));}catch(Exception ex){runOnUiThread(this::fail);}}).start();
        }else{
            video=new TextureView(this);root.addView(video);video.setSurfaceTextureListener(this);
            if(!movie){root.setBackgroundColor(0xff260f1b);TextView art=text(title,21);art.setPadding(d(20),0,d(20),d(145));art.setTextColor(GOLD);root.addView(art);}
        }
        subtitle=text("",19);subtitle.setShadowLayer(5,1,1,Color.BLACK);subtitle.setPadding(d(8),0,d(8),0);root.addView(subtitle,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        controls=new FrameLayout(this);root.addView(controls);
        controls.setOnApplyWindowInsetsListener((v,in)->{
            int left=0,right=0,t=0,bot=0;
            if(Build.VERSION.SDK_INT>=30){Insets g=in.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());left=g.left;right=g.right;t=g.top;bot=g.bottom;}
            v.setPadding(left,Math.min(t,d(32)),right,Math.min(bot,d(28)));return in;
        });
        top=row();top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xc0000000,0x00000000}));
        normal(top,icon(R.drawable.ic_back,t(R.string.back_to_library),this::finish));
        TextView name=text(title,14);name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.END);name.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);top.addView(name,new LinearLayout.LayoutParams(0,d(52),1));
        if(movie){
            normal(top,icon(R.drawable.ic_subs,t(R.string.subtitles),this::subtitles));
            if(getPackageManager().hasSystemFeature("android.software.picture_in_picture"))normal(top,icon(R.drawable.ic_pi,t(R.string.picture_in_picture),this::pip));
        }
        place(top,-1,d(56),Gravity.TOP);
        if(!image){
            LinearLayout center=row();
            for(int shift:new int[]{-10,0,10}){
                if(shift==0){
                    toggle=icon(R.drawable.ic_pause,t(R.string.pause),()->play(!playing));toggle.setBackground(capsule(0xee8f1e40,40));toggle.setPadding(d(14),d(14),d(14),d(14));center.addView(toggle,d(61),d(61));
                }else{
                    TextView jump=text(shift>0?"+10":"−10",17);jump.setContentDescription(shift>0?t(R.string.forward_10_seconds):t(R.string.back_10_seconds));
                    jump.setBackground(capsule(0x93000000,30));jump.setOnClickListener(v->{if(ready)move(media.getCurrentPosition()+shift*1000);});
                    LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(d(48),d(48));l.setMargins(d(18),0,d(18),0);center.addView(jump,l);
                }
            }
            place(center,-2,-2,Gravity.CENTER);
            bottom=row();bottom.setOrientation(LinearLayout.VERTICAL);bottom.setPadding(d(10),d(13),d(10),d(4));
            bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xe8000000,0x00000000}));
            LinearLayout timeline=row();time=text("00:00",12);total=text("00:00",12);timeline.addView(time);
            seek=new SeekBar(this);seek.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);seek.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));seek.setThumbTintList(android.content.res.ColorStateList.valueOf(GOLD));seek.setContentDescription(t(R.string.progress));
            timeline.addView(seek,new LinearLayout.LayoutParams(0,d(41),1));timeline.addView(total);
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar b,int p,boolean user){if(user)time.setText(format(p));}
                public void onStartTrackingTouch(SeekBar b){scrubbing=true;awake();}
                public void onStopTrackingTouch(SeekBar b){scrubbing=false;move(b.getProgress());}
            });
            bottom.addView(timeline,-1,-2);
            LinearLayout tools=row();
            speed=text("1×",15);speed.setContentDescription(t(R.string.playback_speed));speed.setOnClickListener(v->speeds());tool(tools,speed);
            repeat=icon(R.drawable.ic_repeat,t(R.string.action_repeat),()->{loop=!loop;if(ready)media.setLooping(loop);repeat.setColorFilter(loop?GOLD:-1);hint(loop?t(R.string.repeat_on):t(R.string.repeat_off));});tool(tools,repeat);
            tool(tools,icon(R.drawable.ic_lock,t(R.string.lock_controls),()->protect(true)));
            if(movie){
                tool(tools,icon(R.drawable.ic_fit,t(R.string.aspect_ratio),()->{fit=(fit+1)%3;zoom=1;px=py=0;transform();hint(new String[]{t(R.string.fit),t(R.string.fill_screen),t(R.string.stretch)}[fit]);}));
                tool(tools,icon(R.drawable.ic_rotate,t(R.string.rotate_screen),()->setRequestedOrientation(getResources().getConfiguration().orientation==2?ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT:ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)));
            }
            bottom.addView(tools,-1,-2);place(bottom,-1,-2,Gravity.BOTTOM);
            lock=icon(R.drawable.ic_unlock,t(R.string.unlock),()->protect(false));lock.setBackground(capsule(0x99000000,22));place(lock,d(46),d(46),Gravity.CENTER_VERTICAL|Gravity.LEFT);lock.setVisibility(View.GONE);
        }
        hud=text("",16);hud.setBackground(capsule(0xc5201119,14));hud.setPadding(d(18),d(9),d(18),d(9));hud.setVisibility(View.GONE);
        FrameLayout.LayoutParams h=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER);h.bottomMargin=d(85);root.addView(hud,h);
        gestures();show(true);
        if(!image){
            media=new MediaPlayer();
            media.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
            media.setOnErrorListener((m,x,y)->{fail();return true;});
            media.setOnVideoSizeChangedListener((m,w,hh)->{width=w;height=hh;transform();});
            media.setOnPreparedListener(m->{
                ready=true;width=m.getVideoWidth();height=m.getVideoHeight();transform();seek.setMax(m.getDuration());total.setText(format(m.getDuration()));
                int saved=Transfers.prefs(this).getInt(key,0);
                if(saved>2000&&saved<m.getDuration()-3000){move(saved);hint(t(R.string.resume_from)+format(saved));}
                play(playing);handler.post(tick);
            });
            media.setOnCompletionListener(m->{finished=true;play(false);show(true);remember();});
            try{media.setDataSource(this,uri);media.prepareAsync();}catch(Exception e){fail();}
        }
    }
    void play(boolean yes){
        playing=yes;if(!ready)return;
        if(yes){if(finished)move(0);media.start();try{media.setPlaybackParams(media.getPlaybackParams().setSpeed(rate));}catch(Exception ignored){}}
        else if(media.isPlaying())media.pause();
        root.setKeepScreenOn(yes);toggle.setImageResource(yes?R.drawable.ic_pause:R.drawable.ic_play);toggle.setContentDescription(yes?t(R.string.pause):t(R.string.play));awake();
    }
    void move(int pos){
        if(!ready)return;
        finished=false;pos=Math.max(0,Math.min(media.getDuration()-1,pos));media.seekTo(pos,MediaPlayer.SEEK_CLOSEST);
        time.setText(format(pos));seek.setProgress(pos);awake();
    }
    void speeds(){
        handler.removeCallbacks(fade);String[] options={"0.5×","0.75×","1×","1.25×","1.5×","1.75×","2×"};
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert).setTitle(t(R.string.playback_speed)).setItems(options,(dlg,index)->{
            rate=.5f+.25f*index;speed.setText(options[index]);if(playing)play(true);hint(options[index]);
        }).setOnDismissListener(dlg->awake()).show();
    }
    void pip(){
        if(!ready)return;
        try{PictureInPictureParams.Builder params=new PictureInPictureParams.Builder();
            if(width>0&&height>0&&width*2.39>height&&height*2.39>width)params.setAspectRatio(new android.util.Rational(width,height));
            enterPictureInPictureMode(params.build());
        }catch(Exception e){hint(t(R.string.could_not_open_picture_in_picture));}
    }
    void transform(){
        if(!movie||width<1||height<1||video.getWidth()<1)return;
        float w=video.getWidth(),h=video.getHeight(),ratio=fit==1?Math.max(w/width,h/height):Math.min(w/width,h/height);
        float sx=zoom*(fit==2?1:ratio*width/w),sy=zoom*(fit==2?1:ratio*height/h);
        float mx=Math.max(0,(sx-1)*w*.5f),my=Math.max(0,(sy-1)*h*.5f);
        px=Math.max(-mx,Math.min(mx,px));py=Math.max(-my,Math.min(my,py));
        Matrix m=new Matrix();m.setScale(sx,sy,w/2,h/2);m.postTranslate(px,py);video.setTransform(m);
    }
    void gestures(){
        GestureDetector tap=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(MotionEvent e){return true;}
            public boolean onSingleTapConfirmed(MotionEvent e){show(controls.getVisibility()!=View.VISIBLE);return true;}
            public boolean onDoubleTap(MotionEvent e){
                if(!locked&&ready){float f=e.getX()/root.getWidth();if(f>.35&&f<.65)play(!playing);else{move(media.getCurrentPosition()+(f>.5?10000:-10000));hint(f>.5?"+10 s":"−10 s");}}
                return true;
            }
        });
        ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector g){if(movie&&!locked){scaled=true;zoom=Math.max(1,Math.min(4,zoom*g.getScaleFactor()));transform();hint(Math.round(100*zoom)+"%");}return true;}
        });
        pinch.setQuickScaleEnabled(false);
        root.setOnTouchListener((v,e)->{
            tap.onTouchEvent(e);if(!ready||locked)return true;pinch.onTouchEvent(e);
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                scaled=false;mode=0;x0=e.getX();y0=e.getY();origin=media.getCurrentPosition();dx=px;dy=py;
            }else if(action==MotionEvent.ACTION_MOVE&&!scaled&&e.getPointerCount()==1){
                float x=e.getX()-x0,y=y0-e.getY();
                if(mode==0&&Math.max(Math.abs(x),Math.abs(y))>d(11)){
                    mode=zoom>1.02f?4:Math.abs(x)>Math.abs(y)?1:x0<v.getWidth()/2?2:3;
                    initial=mode==3?volume:getWindow().getAttributes().screenBrightness;
                    if(initial<0)initial=.55f;
                }
                if(mode==1){target=(int)Math.min(media.getDuration(),Math.max(0,origin+x/v.getWidth()*Math.min(media.getDuration(),120000)));hint(format(target));}
                if(mode==2||mode==3){
                    float fraction=Math.max(0,Math.min(1,initial+1.5f*y/v.getHeight()));
                    if(mode==2){WindowManager.LayoutParams attr=getWindow().getAttributes();attr.screenBrightness=Math.max(.025f,fraction);getWindow().setAttributes(attr);}
                    else{volume=fraction;media.setVolume(volume,volume);}
                    hint((mode==2?t(R.string.brightness):t(R.string.player_volume))+Math.round(fraction*100)+"%");
                }
                if(mode==4){px=dx+x;py=dy-y;transform();}
            }else if(action==MotionEvent.ACTION_UP&&mode==1&&!scaled)move(target);
            return true;
        });
    }
    static class Cue{int start,end;String line;}
    int stamp(String s){String[] n=s.split("[:,.]");return Integer.parseInt(n[3])+1000*(Integer.parseInt(n[2])+60*(Integer.parseInt(n[1])+60*Integer.parseInt(n[0])));}
    void subtitles(){
        if(!cues.isEmpty()){cues.clear();hint(t(R.string.subtitles_off));return;}
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try{startActivityForResult(pick,41);}catch(Exception ex){hint(t(R.string.could_not_open_files));}
    }
    protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);if(req!=41||result!=RESULT_OK||data==null)return;
        new Thread(()->{
            try(InputStream in=getContentResolver().openInputStream(data.getData());BufferedReader r=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
                ArrayList<Cue> list=new ArrayList<>();String line;Cue c=null;int bytes=0;
                Pattern pattern=Pattern.compile("(\\d{2}:\\d{2}:\\d{2}[,.]\\d{3})\\s*-->\\s*(\\d{2}:\\d{2}:\\d{2}[,.]\\d{3})");
                while((line=r.readLine())!=null){
                    if((bytes+=line.length()+1)>2000000)throw new IOException();
                    Matcher m=pattern.matcher(line);if(m.find()){c=new Cue();c.start=stamp(m.group(1));c.end=stamp(m.group(2));c.line="";list.add(c);}
                    else if(line.trim().isEmpty())c=null;else if(c!=null&&c.line.length()<900)c.line+=(c.line.isEmpty()?"":"\n")+line.replaceAll("<[^>]+>","");
                }
                if(list.isEmpty())throw new IOException();
                runOnUiThread(()->{cues.clear();cues.addAll(list);hint(t(R.string.subtitles_loaded));});
            }catch(Exception e){runOnUiThread(()->hint(t(R.string.choose_a_utf_8_srt_file)));}
        }).start();
    }
    public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){surface=new Surface(s);if(media!=null)media.setSurface(surface);transform();}
    public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){transform();}
    public void onSurfaceTextureUpdated(SurfaceTexture s){}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture s){if(media!=null)media.setSurface(null);if(surface!=null)surface.release();surface=null;return true;}
    public void onPictureInPictureModeChanged(boolean pip,Configuration c){super.onPictureInPictureModeChanged(pip,c);show(!pip);hud.setVisibility(View.GONE);if(video!=null)video.post(this::transform);}
    void remember(){if(ready)Transfers.prefs(this).edit().putInt(key,finished?0:media.getCurrentPosition()).apply();}
    protected void onStop(){remember();if(!isInPictureInPictureMode()&&!image)play(false);super.onStop();}
    protected void onDestroy(){handler.removeCallbacksAndMessages(null);ready=false;if(media!=null){media.release();media=null;}super.onDestroy();}
    void fail(){Toast.makeText(this,t(R.string.could_not_play_media_try_another),Toast.LENGTH_LONG).show();finish();}
}
