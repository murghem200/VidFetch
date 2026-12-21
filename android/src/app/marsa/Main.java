package app.marsa;

import android.app.*;
import android.content.*;
import android.content.ClipboardManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import static app.marsa.Engine.*;
import static app.marsa.Transfers.*;

public class Main extends Activity {
    int bg,paper,ink,muted,accent,tint,line,tab=0,filter=0;
    final int navy=0xff801939,mint=0xffffe7d4;
    boolean dark;
    Typeface regular,strong; Browser browser;
    void browse(String url){
        if(this instanceof Share){outer.setVisibility(View.VISIBLE);outer.setBackgroundColor(bg);}
        if(modal!=null)modal.dismiss();
        if(browser==null)browser=new Browser(this);
        resetSelection();tab=3;browser.show(url);
    }
    Drawable glyph(int id,int color,int size){
        Drawable d=getDrawable(id).mutate();d.setTint(color);d.setBounds(0,0,dp(size),dp(size));return d;
    }
    ImageView icon(int id,String desc,Runnable fn){return icon(id,desc,fn,false);}
    ImageView icon(int id,String desc,Runnable fn,boolean on){
        ImageView v=new ImageView(this);v.setContentDescription(desc);v.setImageDrawable(glyph(id,on?mint:ink,22));v.setScaleType(ImageView.ScaleType.FIT_CENTER);pad(v,10,10);
        v.setMinimumWidth(dp(43));v.setMinimumHeight(dp(43));v.setOnClickListener(x->fn.run());
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30bb8890),round(on?navy:0,14),round(-1,14)));return v;
    }
    String clockLabel(double seconds){
        int duration=(int)Math.round(seconds);
        return duration<=0?"":String.format(Locale.US,"%d:%02d",duration/60,duration%60);
    }
    LinearLayout outer,body,nav,feed;
    ScrollView scroll;
    EditText input;
    SharedPreferences settings;
    Run run;
    Dialog modal;
    String query="";
    static final ExecutorService io=Executors.newFixedThreadPool(3);
    static final android.util.LruCache<String,Bitmap> previews=new android.util.LruCache<>(42);
    final Set<String> pending=new HashSet<>();
    Runnable update=()->runOnUiThread(()->{if((tab==0||tab==1)&&!isDestroyed())renderJobs();});
    int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
    LinearLayout box(boolean row){
        LinearLayout x=new LinearLayout(this);x.setOrientation(row?0:1);x.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);if(row)x.setGravity(Gravity.CENTER_VERTICAL);return x;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void add(LinearLayout p,View v,int w,int h,int margin){
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h);l.topMargin=dp(margin);p.addView(v,l);
    }
    void fill(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void gap(LinearLayout p,int w){add(p,new Space(this),w,1,0);}
    GradientDrawable round(int color,int r){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));return d;}
    TextView text(String s,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);t.setTypeface(bold?strong:regular);t.setIncludeFontPadding(false);return t;
    }
    TextView btn(String s,int color,int fg,Runnable f){
        TextView t=text(s,14,fg,true);pad(t,12,7);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(45));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x29b55d73),round(color,14),round(-1,14)));
        t.setOnClickListener(v->f.run());return t;
    }
    TextView title(LinearLayout p,String s){TextView v=text(s,18,ink,true);add(p,v,-1,-2,19);return v;}
    LinearLayout card(LinearLayout p){
        LinearLayout c=box(false);c.setBackground(round(paper,16));pad(c,12,10);add(p,c,-1,-2,9);return c;
    }
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    void theme(){
        dark=settings.getBoolean("dark",true);
        bg=dark?0xff190e15:0xfffbf7f4;paper=dark?0xff291921:0xffffffff;ink=dark?0xfffff4eb:0xff361422;
        muted=dark?0xffc2a8b0:0xff795a65;accent=dark?0xffefb898:0xff86193e;tint=dark?0xff492333:0xfff6e3e6;line=dark?0xff422b37:0xffebdadd;
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        outer.setBackgroundColor(bg);nav.setBackgroundColor(paper);
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);regular=Typeface.createFromAsset(getAssets(),"Regular.ttf");strong=Typeface.createFromAsset(getAssets(),"SemiBold.ttf");io.execute(()->Browser.load(getApplicationContext()));settings=prefs(this);load(this);outer=box(false);nav=box(true);theme();
        outer.setOnApplyWindowInsetsListener((v,w)->{v.setPadding(w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop(),w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom());return w;});
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);body=box(false);scroll.addView(body);
        outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));pad(nav,5,5);add(outer,nav,-1,-2,0);setContentView(outer);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
        if(this instanceof Share){
            outer.setVisibility(View.INVISIBLE);getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            receive(getIntent());if(modal==null)finish();
        }else{page(0);receive(getIntent());}
    }
    public void onBackPressed(){back();}
    void back(){if(selecting){resetSelection();renderJobs();return;}if(tab==3){browser.back();return;}if(tab!=0)page(0);else moveTaskToBack(true);}
    protected void onResume(){super.onResume();Library.sync(this);Cleanup.schedule(this);}
    protected void onStart(){super.onStart();if(tab==3&&browser.web!=null)browser.web.onResume();listener=update;update.run();}
    protected void onStop(){if(tab==3&&browser.web!=null)browser.web.onPause();if(listener==update)listener=null;super.onStop();}
    protected void onDestroy(){if(browser!=null)browser.destroy();if(run!=null)run.cancel();if(modal!=null)modal.dismiss();super.onDestroy();}
    protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);receive(i);}
    void receive(Intent i){
        if(i.getBooleanExtra("jobs",false)){page(1);return;}
        if(!Intent.ACTION_SEND.equals(i.getAction())&&!Intent.ACTION_SEND_MULTIPLE.equals(i.getAction()))return;
        StringBuilder b=new StringBuilder();Object s=i.getExtras()==null?null:i.getExtras().get(Intent.EXTRA_TEXT);
        if(s instanceof List)for(Object z:(List<?>)s)b.append(z).append('\n');else if(s!=null)b.append(s).append('\n');
        ClipData data=i.getClipData();if(data!=null)for(int k=0;k<data.getItemCount();k++)b.append(data.getItemAt(k).getText()).append('\n');
        List<String> urls=links(b.toString());if(urls.isEmpty()){toast("لم أجد رابطًا في النص المشترك");return;}
        if(this instanceof Share){
            if(urls.size()==1)analyze(urls.get(0),0);
            else{Info a=new Info(urls.get(0));a.title="الروابط المشتركة";a.batch=true;for(String u:urls)a.more.put(u,u);choices(a,"");}
            return;
        }
        page(0);input.setText(TextUtils.join("\n",urls));submit(false);
    }
    void page(int index){
        if(this instanceof Share){finish();return;}
        resetSelection();
        if(index!=1||tab!=1){history=false;filter=0;query="";}
        if(browser!=null)browser.hide();tab=index;body.removeAllViews();nav.removeAllViews();feed=null;scroll.scrollTo(0,0);
        int side=Math.max(16,(getResources().getConfiguration().screenWidthDp-600)/2);
        body.setPadding(dp(side),dp(15),dp(side),dp(30));
        LinearLayout head=box(true);add(body,head,-1,-2,0);
        if(tab==0){
            head.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.logo);add(head,mark,36,36,0);gap(head,8);
            TextView word=text("VidFetch",25,ink,true);word.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));word.setLetterSpacing(-0.05f);word.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);fill(head,word);
        }else fill(head,text(index==1?"التنزيلات":index==4?"استكشف":"الإعدادات",23,ink,true));
        head.addView(icon(R.drawable.ic_bookmark,"المفضلة",this::favorites));
        head.addView(icon(dark?R.drawable.ic_sun:R.drawable.ic_moon,"تبديل المظهر",()->{
            settings.edit().putBoolean("dark",!dark).apply();theme();page(tab);
        }));
        String[] labels={"الرئيسية","المتصفح","استكشف","مكتبتي","الإعدادات"};
        int[] indices={0,3,4,1,2},icons={R.drawable.ic_home,R.drawable.ic_world,R.drawable.ic_discover,R.drawable.ic_folder,R.drawable.ic_settings};
        for(int n=0;n<labels.length;n++){
            int k=indices[n];boolean on=k==tab;
            TextView item=btn(labels[n],paper,on?accent:muted,()->{if(k==3)browse(null);else page(k);});
            item.setTypeface(on?strong:regular);item.setTextSize(11);item.setSingleLine();pad(item,0,6);
            item.setCompoundDrawables(null,glyph(icons[n],on?accent:muted,21),null,null);item.setCompoundDrawablePadding(dp(3));fill(nav,item);
        }
        if(tab==4){discover();return;}
        if(tab==0)home();
        if(tab==1){
            Library.sync(this);
            LinearLayout sections=box(true);add(body,sections,-1,-2,12);
            fill(sections,btn("الملفات",history?paper:navy,history?muted:mint,()->switchList(false)));gap(sections,5);
            fill(sections,btn("السجل",history?navy:paper,history?mint:muted,()->switchList(true)));gap(sections,5);
            sections.addView(btn("تحديد",tint,accent,()->{if(selecting){resetSelection();renderJobs();}else toggle(null);}));
            if(!history){
            HorizontalScrollView bar=new HorizontalScrollView(this);bar.setHorizontalScrollBarEnabled(false);LinearLayout row=box(true);bar.addView(row);add(body,bar,-1,-2,16);
            String[] names={"الكل","قيد التنزيل","فيديو","صوت","صورة","ملف"};
            for(int i=0;i<names.length;i++){int k=i;row.addView(btn(names[i],i==filter?navy:paper,i==filter?mint:muted,()->{filter=k;page(1);}));gap(row,6);}
            if(filter>1)bar.post(()->bar.fullScroll(View.FOCUS_LEFT));
            }
            EditText find=field(history?"ابحث بالاسم أو الموقع أو الصيغة":"ابحث في التنزيلات",query);find.setSingleLine(true);add(body,find,-1,-2,12);
            find.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int i,int x,int y){}public void onTextChanged(CharSequence s,int i,int x,int y){query=s.toString();renderJobs();}public void afterTextChanged(Editable e){}});
        }
        if(tab!=2){feed=box(false);add(body,feed,-1,-2,0);renderJobs();}else settingsPage();
    }
    EditText field(String hint,String value){
        EditText e=new EditText(this);e.setHint(hint);e.setTypeface(regular);e.setHintTextColor(muted);e.setTextColor(ink);e.setTextSize(15);e.setText(value);e.setBackground(round(paper,14));pad(e,14,12);e.setMinHeight(dp(52));e.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);return e;
    }
    void home(){
        String old=input==null?"":input.getText().toString();
        LinearLayout dock=box(false);dock.setBackground(new Silk());pad(dock,13,13);add(body,dock,-1,-2,15);
        LinearLayout fieldRow=box(true);fieldRow.setBackground(round(0xfffffaf6,13));add(dock,fieldRow,-1,-2,0);
        ImageView chain=new ImageView(this);chain.setImageDrawable(glyph(R.drawable.ic_link,navy,19));pad(chain,8,8);add(fieldRow,chain,36,38,0);
        input=field("رابط أو بحث في YouTube",old);input.setSingleLine();input.setTextSize(14);input.setBackground(null);input.setTextColor(0xff381623);input.setHintTextColor(0xff835e6b);pad(input,1,5);input.setMinHeight(dp(47));
        input.setImeOptions(EditorInfo.IME_ACTION_GO);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|InputType.TYPE_TEXT_VARIATION_URI);
        input.setOnEditorActionListener((v,k,e)->{submit(false);return true;});fill(fieldRow,input);
        TextView paste=btn("لصق",0x00ffffff,navy,()->{
            ClipboardManager cb=getSystemService(ClipboardManager.class);ClipData clip=cb.getPrimaryClip();
            if(clip!=null&&clip.getItemCount()>0){input.setText(clip.getItemAt(0).getText());submit(false);}else toast("الحافظة فارغة");
        });fieldRow.addView(paste);
        LinearLayout tools=box(true);add(dock,tools,-1,-2,10);
        TextView analyze=btn("خيارات التنزيل",0xffffddbb,0xff501529,()->submit(false));
        analyze.setCompoundDrawables(null,null,glyph(R.drawable.ic_save,0xff641c33,19),null);analyze.setCompoundDrawablePadding(dp(6));fill(tools,analyze);
        for(int n:new int[]{0,1}){
            gap(tools,8);ImageView shortcut=icon(n==0?R.drawable.ic_world:R.drawable.ic_playlist,n==0?"فتح الرابط في المتصفح":"قائمة تشغيل",()->{
                if(n==1){submit(true);return;}
                List<String> found=links(input.getText().toString());browse(found.isEmpty()?input.getText().toString().trim():found.get(0));
            });
            shortcut.setColorFilter(0xfffff8ee);shortcut.setBackground(round(0x30ffffff,13));add(tools,shortcut,44,45,0);
        }
        LinearLayout sources=box(true);add(body,sources,-1,-2,18);
        String[] names={"YouTube","Instagram","TikTok","Facebook"};
        String[] sites={"https://m.youtube.com/","https://www.instagram.com/","https://www.tiktok.com/","https://m.facebook.com/"};
        int[] logos={R.drawable.brand_youtube,R.drawable.brand_instagram,R.drawable.brand_tiktok,R.drawable.brand_facebook};
        for(int i=0;i<4;i++){
            int k=i;LinearLayout item=box(false);item.setGravity(Gravity.CENTER);item.setOnClickListener(v->browse(sites[k]));
            ImageView icon=new ImageView(this);icon.setImageDrawable(glyph(logos[i],new int[]{0xffff4054,0xffef518d,dark?0xffffffff:0xff191620,0xff448dff}[i],24));pad(icon,10,10);icon.setBackground(round(paper,15));
            add(item,icon,48,48,0);TextView site=text(names[i],11,muted,false);site.setTypeface(Typeface.create("sans-serif-medium",0));add(item,site,-2,-2,6);fill(sources,item);
        }
        LinearLayout section=box(true);add(body,section,-1,-2,11);fill(section,text("أحدث التنزيلات",18,ink,true));section.addView(btn("عرض الكل",bg,accent,()->{filter=0;query="";page(1);}));
    }
    void discover(){
        EditText find=field("ابحث عن فيديو","");find.setSingleLine();find.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        find.setOnEditorActionListener((v,k,e)->{String q=find.getText().toString().trim();if(!q.isEmpty())analyze(q,2);return true;});add(body,find,-1,-2,18);
        String recent=settings.getString("interest","");
        if(!recent.isEmpty()){
            title(body,"من اهتماماتك");add(body,btn(recent,paper,accent,()->analyze(recent,2)),-1,-2,8);
            try{
                org.json.JSONArray pool=new org.json.JSONArray(settings.getString("suggestions","[]"));
                List<Integer> order=new ArrayList<>();
                for(int i=0;i<pool.length();i++)order.add(i);
                Collections.shuffle(order);int count=0;
                for(int i:order){
                    org.json.JSONObject item=pool.getJSONObject(i);String u=item.getString("url");
                    if(jobs.stream().anyMatch(j->j.url.equals(u)))continue;
                    result(body,u,item.getString("name"));if(++count==4)break;
                }
            }catch(Exception ignored){}
        }
        title(body,"مواضيع لمشاهدتها");
        String[] topics={"علوم وفضاء","وثائقيات الطبيعة","تقنية","موسيقى هادئة","رحلات وسفر","أفلام قصيرة","رياضة","تصوير وفنون"};
        for(int i=0;i<topics.length;i+=2){
            LinearLayout row=box(true);add(body,row,-1,-2,9);
            for(int j=i;j<i+2;j++){
                String label=topics[j];TextView entry=btn(label,paper,ink,()->analyze(label,2));
                entry.setCompoundDrawables(null,glyph(R.drawable.ic_play,accent,20),null,null);entry.setCompoundDrawablePadding(dp(7));entry.setMinHeight(dp(84));fill(row,entry);if(j==i)gap(row,9);
            }
        }
        add(body,text("اختر موضوعًا لعرض نتائجه من YouTube. يمكنك حفظ آخر موضوع محليًا من الإعدادات.",13,muted,false),-1,-2,16);
    }
    void remember(String topic,Info a){
        if(!settings.getBoolean("remember",false))return;
        try{
            org.json.JSONArray all=new org.json.JSONArray(),old=new org.json.JSONArray(settings.getString("suggestions","[]"));
            for(Map.Entry<String,String> item:a.more.entrySet()){
                all.put(new org.json.JSONObject().put("url",item.getKey()).put("name",item.getValue()));
            }
            for(int i=0;i<old.length()&&all.length()<36;i++){
                org.json.JSONObject item=old.getJSONObject(i);
                if(!a.more.containsKey(item.getString("url")))all.put(item);
            }
            settings.edit().putString("interest",topic).putString("suggestions",all.toString()).apply();
        }catch(Exception ignored){}
    }
    void result(LinearLayout parent,String url,String label){
        LinearLayout row=box(true);row.setBackground(round(paper,14));pad(row,8,7);add(parent,row,-1,-2,8);
        row.addView(icon(R.drawable.ic_save,"خيارات التنزيل",()->analyze(url,0),true));gap(row,8);
        TextView name=text(label,14,ink,true);name.setMaxLines(3);name.setEllipsize(TextUtils.TruncateAt.END);fill(row,name);
        row.setOnClickListener(v->analyze(url,0));
        row.addView(icon(R.drawable.ic_world,"فتح في المتصفح",()->browse(url)));
    }
    void settingsPage(){
        retentionSettings();title(body,"تفضيلات التنزيل");
        LinearLayout c=card(body);Switch wifi=new Switch(this);wifi.setTextColor(ink);wifi.setText("التنزيل عبر Wi-Fi فقط");wifi.setChecked(settings.getBoolean("wifi",false));wifi.setOnCheckedChangeListener((v,b)->settings.edit().putBoolean("wifi",b).apply());add(c,wifi,-1,50,0);
        add(c,text("يُفحص الاتصال عند بدء كل مهمة. يظل تحليل الروابط والبحث متاحين عبر بيانات الهاتف.",13,muted,false),-1,-2,4);
        add(c,btn("إعدادات الإشعارات",tint,accent,()->{
            try{startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){toast("افتح إعدادات الإشعارات من النظام");}
        }),-1,-2,12);
        Switch interest=new Switch(this);interest.setTextColor(ink);interest.setText("تذكّر آخر بحث في «استكشف»");interest.setChecked(settings.getBoolean("remember",false));
        interest.setText("اقتراحات من عمليات البحث الأخيرة");
        interest.setOnCheckedChangeListener((v,on)->{settings.edit().putBoolean("remember",on).apply();if(!on)settings.edit().remove("interest").remove("suggestions").apply();});add(c,interest,-1,52,5);
        add(c,text("يحفظ التطبيق حتى ٣٦ نتيجة على الجهاز لاستعراضها في «استكشف». إيقاف الميزة يحذف الاقتراحات.",13,muted,false),-1,-2,4);
        title(body,"المتصفح");LinearLayout privacy=card(body);add(privacy,text("الحجب المحلي لنطاقات الإعلانات والتتبع مفعّل افتراضيًا. اضغط الدرع في المتصفح لضبطه أو لمسح بيانات التصفح. لا تنتقل جلسات تسجيل الدخول إلى أداة التنزيل.",14,muted,false),-1,-2,4);
        title(body,"مجلد الحفظ");LinearLayout store=card(body);add(store,text("Download / VidFetch",17,accent,true),-1,-2,0);add(store,text("يمكنك الوصول إلى ملفاتك من مدير الملفات في الهاتف.",14,muted,false),-1,-2,5);
        title(body,"حول VidFetch");LinearLayout about=card(body);add(about,text("VidFetch   3.3   ·   ARM64",16,ink,true),-1,-2,0);
        add(about,text("تطبيق عربي بلا إعلانات. تُحفظ التنزيلات وروابطها على جهازك. يرسل البحث كلماتك إلى YouTube، ويتصل تحليل الروابط بمواقع المصادر. استخدمه للمحتوى المسموح لك بحفظه.",14,muted,false),-1,-2,8);
        add(about,text("yt-dlp 2026.12.12  ·  FFmpeg\nPython 3.12  ·  QuickJS  ·  jsoup\nGPLv3  ·  youtubedl-android 0.18.1",13,muted,false),-1,-2,12);
    }
    void submit(boolean playlist){
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        String s=input.getText().toString().trim();if(s.isEmpty()){toast("أدخل رابطًا أو عبارة بحث");return;}
        List<String> urls=links(s);if(urls.isEmpty()&&s.matches("[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/\\S*)?"))urls=links("https://"+s);
        if(urls.isEmpty()){if(playlist)toast("ألصق رابط قائمة التشغيل");else analyze(s,2);return;}
        if(urls.size()>1){Info a=new Info(urls.get(0));a.title="الروابط المشتركة";a.batch=true;for(String u:urls)a.more.put(u,u);choices(a,"");return;}
        analyze(urls.get(0),playlist?1:0);
    }
    LinearLayout loadingContent;
    TextView sheetHeading;
    final List<Run> thumbnailJobs=new ArrayList<>();
    void stopThumbnails(){
        for(Run task:thumbnailJobs)task.cancel();
        thumbnailJobs.clear();
    }
    void analyze(String s,int mode){
        if(run!=null)run.cancel();
        Run r=run=new Run();
        String ig=mode==0?Instagram.canonical(s):null;
        boolean story=ig!=null&&ig.contains("/stories/");
        int shape=ig==null?Skeleton.FORMATS:story?Skeleton.STORY:Skeleton.GRID;
        LinearLayout p=sheet(mode==2?"نتائج البحث":story?"تنزيل القصة":ig!=null?"تنزيل المنشور":"خيارات التنزيل");
        loadingContent=p;
        Dialog active=modal;
        String host=mode==2?"YouTube":ig!=null?"Instagram":Uri.parse(s).getHost();
        TextView status=text(host+"  ·  "+(mode==2?"جارٍ البحث":"جارٍ تجهيز المعاينة"),13,muted,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(p,status,-1,-2,0);
        add(p,new Skeleton(this,shape),-1,shape==Skeleton.FORMATS?291:shape==Skeleton.STORY?278:296,7);
        active.setOnCancelListener(d->r.cancel());
        if(story)add(p,btn("عرض القصة في صفحة إنستغرام",paper,accent,()->{
            r.cancel();loadingContent=null;InstagramWindow.show(this,ig);
        }),-1,-2,6);
        p.postDelayed(()->{
            if(!r.stopped&&active.isShowing()&&loadingContent==p)
                status.setText(host+"  ·  ما زلنا ننتظر استجابة الموقع");
        },8500);
        io.execute(()->{
            try{Info a=mode==0?inspect(this,r,s):Engine.list(this,r,s,mode==2);
                runOnUiThread(()->{if(!r.stopped&&r==run&&!isDestroyed()&&active.isShowing()){
                    if(mode==2){remember(s,a);if(tab==4&&settings.getBoolean("remember",false))page(4);}
                    choices(a,mode==2?"":s);
                }});
            }catch(Exception e){runOnUiThread(()->{if(!r.stopped&&r==run&&!isDestroyed()&&active.isShowing()){
                LinearLayout err=sheet(ig==null?"تعذّر عرض الخيارات":story?"افتح القصة في إنستغرام":"افتح المنشور في إنستغرام");
                if(ig!=null){
                    add(err,text(story?"لم يوفّر إنستغرام رابط القصة مباشرة. اعرضها هنا، وسجّل الدخول في صفحة إنستغرام إذا طلب منك ذلك. لا يمكن استعادة قصة منتهية.":"لم تظهر وسائط المنشور في الصفحة العامة. جرّب عرضه هنا لاختيار الوسائط الظاهرة.",14,muted,false),-1,-2,10);
                    add(err,btn(story?"عرض القصة هنا":"عرض المنشور هنا",navy,mint,()->InstagramWindow.show(this,ig)),-1,50,16);
                }else{
                    add(err,text(error(e),15,ink,false),-1,-2,14);
                    if(mode==0)add(err,btn("فتح في المتصفح",paper,ink,()->browse(s)),-1,-2,12);
                }
                add(err,btn("إعادة المحاولة",tint,accent,()->analyze(s,mode)),-1,-2,10);
            }});}
        });
    }
    LinearLayout sheet(String heading){
        stopThumbnails();
        if(loadingContent!=null&&modal!=null&&modal.isShowing()){
            LinearLayout p=loadingContent;loadingContent=null;
            modal.setOnCancelListener(null);sheetHeading.setText(heading);
            p.removeAllViews();p.setAlpha(.5f);p.animate().alpha(1f).setDuration(150).start();
            return p;
        }
        loadingContent=null;
        if(modal!=null)modal.dismiss();
        Dialog d=modal=new Dialog(this,dark?android.R.style.Theme_Material_Dialog_NoActionBar:android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        LinearLayout panel=box(false);panel.setBackground(round(bg,24));panel.setPadding(dp(15),dp(9),dp(15),dp(16));
        View handle=new View(this);handle.setBackground(round(dark?0xff765362:0xffd6bec6,2));
        LinearLayout.LayoutParams hl=new LinearLayout.LayoutParams(dp(34),dp(4));hl.gravity=Gravity.CENTER_HORIZONTAL;panel.addView(handle,hl);
        LinearLayout row=box(true);add(panel,row,-1,-2,7);
        sheetHeading=text(heading,19,ink,true);fill(row,sheetHeading);
        TextView close=btn("×",paper,muted,d::cancel);close.setContentDescription("إغلاق");close.setTextSize(19);pad(close,0,0);add(row,close,41,41,0);
        ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);
        LinearLayout content=box(false);sc.addView(content);add(panel,sc,-1,-2,3);
        d.setOnDismissListener(x->{
            if(modal==d){
                stopThumbnails();loadingContent=null;
                if(this instanceof Share&&outer.getVisibility()!=View.VISIBLE&&!isFinishing())finish();
            }
        });
        d.setContentView(panel);d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        d.getWindow().setDimAmount(.46f);d.setCanceledOnTouchOutside(true);d.show();
        d.getWindow().setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        d.getWindow().setLayout(Math.min(dp(570),getResources().getDisplayMetrics().widthPixels-dp(10)),-2);
        return content;
    }
    void preview(Dialog dialog,FrameLayout cell,ImageView image,String url,int height,int sample){
        Skeleton placeholder=new Skeleton(this,Skeleton.TILE);
        cell.addView(placeholder,0,new FrameLayout.LayoutParams(-1,height));
        Run fetch=new Run();thumbnailJobs.add(fetch);
        io.execute(()->{
            try{
                fetch.check();
                try(InputStream stream=open(url,fetch,0,"").getInputStream()){
                    BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;
                    Bitmap b=BitmapFactory.decodeStream(stream,null,opts);
                    if(b==null)throw new IOException();
                    runOnUiThread(()->{
                        if(!dialog.isShowing()||fetch.stopped)return;
                        cell.removeView(placeholder);image.setImageBitmap(b);
                        image.setAlpha(0f);image.animate().alpha(1f).setDuration(180).start();
                    });
                }
            }catch(Exception ignored){
                runOnUiThread(()->{
                    if(!dialog.isShowing()||fetch.stopped)return;
                    cell.removeView(placeholder);image.setImageDrawable(glyph(R.drawable.ic_reload,muted,24));
                    image.setScaleType(ImageView.ScaleType.CENTER);image.setContentDescription("تعذّرت المعاينة");
                });
            }finally{if(fetch.http!=null)fetch.http.disconnect();}
        });
    }
    void gallery(Info a){
        boolean one=a.more.size()==1;
        LinearLayout p=sheet(a.source.contains("/stories/")?"تنزيل القصة":one?"تنزيل الوسائط":"اختيار الوسائط");
        Dialog current=modal;
        List<String> urls=new ArrayList<>(a.more.keySet());
        Set<String> picked=new HashSet<>(urls);
        List<TextView> marks=new ArrayList<>();
        LinearLayout header=box(true);add(p,header,-1,-2,4);
        TextView count=text("",13,muted,false);fill(header,count);
        TextView all=btn("",tint,accent,()->{});header.addView(all);if(one)header.setVisibility(View.GONE);
        ScrollView viewport=new ScrollView(this);
        LinearLayout rows=box(false);viewport.addView(rows);
        int columns=urls.size()==1?1:urls.size()==2?2:3;
        int square=Math.min(dp(140),(Math.min(dp(570),getResources().getDisplayMetrics().widthPixels-dp(10))-dp(35+5*columns))/columns);
        int height=Math.min((int)(getResources().getDisplayMetrics().heightPixels*.46f),one?dp(255):((urls.size()+columns-1)/columns)*(square+dp(5)));
        add(p,viewport,-1,1,10);viewport.getLayoutParams().height=height;
        viewport.setOnTouchListener((v,e)->{v.getParent().requestDisallowInterceptTouchEvent(true);return false;});
        TextView download=btn("",navy,mint,()->{
            List<Job> tasks=new ArrayList<>();
            for(String url:urls)if(picked.contains(url)){
                String path=Uri.parse(url).getLastPathSegment();
                String suffix=ext(path==null?"":path);
                boolean video=a.more.get(url).startsWith("فيديو");
                if(video&&!kind(suffix).equals("فيديو"))suffix="mp4";
                if(!video&&!kind(suffix).equals("صورة"))suffix="jpg";
                Job job=new Job(a.title+" "+(urls.indexOf(url)+1),new Option(a.more.get(url),"",url,"direct","",suffix));
                job.source=a.source;tasks.add(job);
            }
            if(!tasks.isEmpty())begin(tasks);
        });
        Runnable refresh=()->{
            count.setText("المحدّد  "+picked.size()+" / "+urls.size());
            all.setText(picked.size()==urls.size()?"إلغاء الكل":"تحديد الكل");
            download.setText(one?"تنزيل":"تنزيل المحدّد  ·  "+picked.size());
            download.setEnabled(!picked.isEmpty());download.setAlpha(picked.isEmpty()?.45f:1f);
            for(int k=0;k<marks.size();k++){
                boolean on=picked.contains(urls.get(k));TextView v=marks.get(k);
                v.setText(on?"✓":"");GradientDrawable bg=round(on?navy:0x55000000,18);
                bg.setStroke(dp(1),0xeeffffff);v.setBackground(bg);
                FrameLayout tile=(FrameLayout)v.getParent();
                tile.setAlpha(on?1f:.58f);tile.setSelected(on);
            }
        };
        all.setOnClickListener(v->{if(picked.size()==urls.size())picked.clear();else picked.addAll(urls);refresh.run();});
        for(int i=0;i<urls.size();i+=columns){
            LinearLayout row=box(true);add(rows,row,-1,-2,i==0?0:5);
            for(int k=i;k<i+columns;k++){
                if(k>i)gap(row,5);
                if(k>=urls.size()){fill(row,new Space(this));continue;}
                String url=urls.get(k);
                FrameLayout cell=new FrameLayout(this);fill(row,cell);
                cell.setContentDescription(a.more.get(url));cell.setBackground(round(paper,13));cell.setClipToOutline(true);
                ImageView img=new ImageView(this);img.setScaleType(urls.size()==1?ImageView.ScaleType.FIT_CENTER:ImageView.ScaleType.CENTER_CROP);
                cell.addView(img,new FrameLayout.LayoutParams(-1,one?height:square));
                TextView mark=text("",17,Color.WHITE,true);mark.setGravity(Gravity.CENTER);marks.add(mark);
                FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.RIGHT|Gravity.TOP);
                pos.setMargins(0,dp(6),dp(6),0);cell.addView(mark,pos);
                if(one)mark.setVisibility(View.GONE);
                else cell.setOnClickListener(v->{if(!picked.add(url))picked.remove(url);refresh.run();});
                boolean video=a.more.get(url).startsWith("فيديو");
                String thumb=a.covers.getOrDefault(url,video?null:url);
                if(thumb!=null)preview(current,cell,img,thumb,one?height:square,a.covers.containsKey(url)?1:4);
                if(video){
                    TextView play=text("▶",16,Color.WHITE,true);play.setGravity(Gravity.CENTER);play.setBackground(round(0x99000000,20));
                    cell.addView(play,new FrameLayout.LayoutParams(dp(38),dp(38),Gravity.CENTER));
                }
            }
        }
        add(p,download,-1,51,12);refresh.run();
    }
    void choices(Info a,String src){
        if(a.batch&&!a.more.isEmpty()&&a.more.values().stream().allMatch(x->x.startsWith("صورة")||x.startsWith("فيديو"))){gallery(a);return;}
        LinearLayout p=sheet(a.options.isEmpty()?"اختر عنصرًا":"الجودة والصيغة");
        TextView name=text(a.title,15,ink,true);name.setMaxLines(3);name.setEllipsize(TextUtils.TruncateAt.END);add(p,name,-1,-2,10);
        if(!src.isEmpty()){
            LinearLayout row=box(true);add(p,row,-1,-2,4);fill(row,text(a.host+(a.duration>0?"   ·   "+clockLabel(a.duration):""),12,muted,false));row.addView(btn("حفظ الرابط",bg,accent,()->{settings.edit().putString("fav:"+src,a.title).apply();toast("تم حفظ الرابط");}));
        }
        if(!a.options.isEmpty()){
            LinearLayout list=box(false);
            boolean hasAudio=a.options.stream().anyMatch(o->o.title.startsWith("صوت"));
            boolean hasVideo=a.options.stream().anyMatch(o->o.title.startsWith("فيديو"));
            if(hasAudio&&hasVideo){
                LinearLayout types=box(true);add(p,types,-1,-2,8);
                TextView v=btn("فيديو",navy,mint,()->{}),s=btn("صوت",paper,muted,()->{});
                fill(types,v);gap(types,6);fill(types,s);
                v.setOnClickListener(x->{v.setBackground(round(navy,14));v.setTextColor(mint);s.setBackground(round(paper,14));s.setTextColor(muted);options(list,a,false,true);});
                s.setOnClickListener(x->{s.setBackground(round(navy,14));s.setTextColor(mint);v.setBackground(round(paper,14));v.setTextColor(muted);options(list,a,true,true);});
            }
            add(p,list,-1,-2,0);options(list,a,false,hasAudio&&hasVideo);
        }
        if(!a.more.isEmpty()){
            if(!a.options.isEmpty())title(p,"وسائط أخرى");
            if(a.batch&&a.more.size()>1)add(p,btn("تنزيل مجموعة  ·  "+a.more.size(),navy,mint,()->batch(a)),-1,-2,10);
            for(Map.Entry<String,String> it:a.more.entrySet()){
                result(p,it.getKey(),it.getValue());
            }
        }
    }
    void batch(Info a){
        LinearLayout p=sheet("تنزيل مجموعة");
        add(p,text("حدّد العناصر ثم اختر صيغة التنزيل. إذا لم تتوفر الصيغة لأحد العناصر يمكنك تغييره لاحقًا من المكتبة.",14,muted,false),-1,-2,10);
        Set<String> selected=new LinkedHashSet<>();
        String[] formats={"الجودة الأفضل أو الملف الأصلي","MP4 حتى 720p بالدقات المعلنة","MP3 بمعدل 192 kbps"};
        String[] codes={"original","720","mp3"};
        RadioGroup group=new RadioGroup(this);group.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for(int i=0;i<3;i++){RadioButton rb=new RadioButton(this);rb.setText(formats[i]);rb.setTextColor(ink);rb.setId(400+i);group.addView(rb);}
        group.check(400);add(p,group,-1,-2,8);
        List<CheckBox> checks=new ArrayList<>();
        TextView launch=btn("تنزيل المحدّد",mint,navy,()->{
            if(selected.isEmpty()){toast("حدّد عنصرًا واحدًا على الأقل");return;}
            int k=group.getCheckedRadioButtonId()-400;List<Job> tasks=new ArrayList<>();
            for(String url:a.more.keySet())if(selected.contains(url))tasks.add(new Job(a.more.get(url),new Option(formats[k],"",url,"batch",codes[k],"")));
            begin(tasks);
        });
        add(p,launch,-1,-2,12);
        add(p,btn("تحديد الكل أو إلغاء التحديد",tint,accent,()->{boolean on=selected.size()!=checks.size();for(CheckBox cb:checks)cb.setChecked(on);}),-1,-2,8);
        for(Map.Entry<String,String> item:a.more.entrySet()){
            CheckBox cb=new CheckBox(this);cb.setText(item.getValue());cb.setTextColor(ink);cb.setMaxLines(2);cb.setEllipsize(TextUtils.TruncateAt.END);cb.setMinHeight(dp(50));
            cb.setOnCheckedChangeListener((b,on)->{if(on)selected.add(item.getKey());else selected.remove(item.getKey());launch.setText("تنزيل المحدّد  ·  "+selected.size());});
            checks.add(cb);add(p,cb,-1,-2,6);
        }
        add(p,btn("بدء التنزيل",mint,navy,launch::performClick),-1,-2,12);
    }
    void options(LinearLayout list,Info a,boolean audio,boolean split){
        list.removeAllViews();
        for(Option o:a.options){
            if(split&&audio!=o.title.startsWith("صوت"))continue;
            LinearLayout c=card(list);LinearLayout row=box(true);c.addView(row);LinearLayout desc=box(false);fill(row,desc);
            boolean best=o.title.contains("أفضل جودة");
            if(best)c.setBackground(round(tint,16));
            desc.addView(text(o.title,15,best?accent:ink,true));TextView details=text(o.sub,12,muted,false);details.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_LTR);desc.addView(details);
            if(best&&!o.mirrors.isEmpty())desc.addView(text("مصادر بديلة بالجودة نفسها",11,muted,false));
            ImageView dl=icon(R.drawable.ic_save,"تنزيل "+o.title,()->start(a.title,o),true);add(row,dl,41,41,0);c.setOnClickListener(v->start(a.title,o));
        }
    }
    void start(String name,Option o){
        begin(Collections.singletonList(new Job(name,o)));
    }
    void begin(List<Job> tasks){
        if(this instanceof Share){
            enqueue(this,tasks);toast("أُضيف إلى التنزيلات  ·  "+tasks.size());modal.dismiss();finish();return;
        }
        modal.dismiss();input.setText("");history=false;filter=0;query="";page(1);
        enqueue(this,tasks);
        if(Build.VERSION.SDK_INT>=33&&!settings.getBoolean("asked",false)&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
            settings.edit().putBoolean("asked",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},23);
        }
    }
    void favorites(){
        LinearLayout p=sheet("روابطي");int n=0;
        for(Map.Entry<String,?> e:settings.getAll().entrySet())if(e.getKey().startsWith("fav:")){
            n++;LinearLayout row=box(true);add(p,row,-1,-2,9);fill(row,btn(String.valueOf(e.getValue()),paper,accent,()->analyze(e.getKey().substring(4),0)));
            row.addView(icon(R.drawable.ic_world,"فتح في المتصفح",()->browse(e.getKey().substring(4))));
            gap(row,6);row.addView(btn("إزالة",bg,muted,()->{settings.edit().remove(e.getKey()).apply();favorites();}));
        }
        if(n==0)add(p,text("اضغط «حفظ الرابط» في شاشة الجودة للعودة إليه لاحقًا.",15,muted,false),-1,-2,15);
    }
    void art(ImageView image,Job j){
        image.setTag(j.id);Bitmap bitmap=previews.get(j.id);
        if(bitmap!=null)image.setImageBitmap(bitmap);
        else if(pending.add(j.id))io.execute(()->{
            try{
                Bitmap b=getContentResolver().loadThumbnail(Uri.parse(j.uri),new android.util.Size(380,230),null);
                previews.put(j.id,b);
                runOnUiThread(()->{pending.remove(j.id);ImageView current=feed==null?null:feed.findViewWithTag(j.id);if(current!=null)current.setImageBitmap(b);});
            }catch(Exception ignored){runOnUiThread(()->pending.remove(j.id));}
        });
    }
    String summary(Job j){
        return j.ext.toUpperCase(Locale.US)+(j.resolution.isEmpty()?"":"  ·  "+j.resolution)+"  ·  "+size(j.bytes);
    }
    void recent(Job j){
        LinearLayout row=box(true);add(feed,row,-1,-2,10);pad(row,0,3);
        FrameLayout frame=new FrameLayout(this);frame.setBackground(round(paper,12));frame.setClipToOutline(true);
        add(row,frame,98,69,0);
        ImageView pic=new ImageView(this);pic.setScaleType(ImageView.ScaleType.CENTER_CROP);frame.addView(pic,new FrameLayout.LayoutParams(-1,-1));
        if(kind(j.ext).matches("صورة|فيديو"))art(pic,j);else{pic.setScaleType(ImageView.ScaleType.CENTER);pic.setImageDrawable(glyph(R.drawable.ic_folder,accent,30));}
        if(j.duration>0){
            TextView time=text(clockLabel(j.duration),10,Color.WHITE,true);time.setBackground(round(0xc6170e14,5));pad(time,4,2);
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT);p.setMargins(0,0,dp(5),dp(5));frame.addView(time,p);
        }
        gap(row,11);LinearLayout col=box(false);fill(row,col);
        TextView name=text(j.name,14,ink,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setGravity(Gravity.RIGHT);add(col,name,-1,-2,0);
        TextView sub=text(summary(j),11,muted,false);sub.setGravity(Gravity.RIGHT);sub.setTextDirection(View.TEXT_DIRECTION_LTR);add(col,sub,-1,-2,4);
        ImageView more=icon(R.drawable.ic_more,"خيارات الملف",()->actions(j));pad(more,5,7);more.setColorFilter(muted);add(row,more,26,40,0);
        row.setOnClickListener(v->openJob(j,0));row.setOnLongClickListener(v->{actions(j);return true;});
    }
    boolean history,selecting;
    final Set<String> selected=new HashSet<>(),visibleIds=new LinkedHashSet<>();
    LinearLayout tools;
    void resetSelection(){
        selected.clear();selecting=false;
        if(tools!=null){outer.removeView(tools);tools=null;}
    }
    void switchList(boolean journal){
        history=journal;filter=0;query="";page(1);
    }
    void toggle(String id){
        selecting=true;
        if(id!=null&&!selected.add(id))selected.remove(id);
        renderJobs();
    }
    void selectable(LinearLayout c,LinearLayout row,String id){
        visibleIds.add(id);
        c.setOnLongClickListener(v->{toggle(id);return true;});
        if(selecting){
            boolean on=selected.contains(id);
            c.setBackground(round(on?tint:paper,16));
            TextView tick=text(on?"✓":"○",22,on?accent:muted,true);
            tick.setGravity(Gravity.CENTER);tick.setContentDescription(on?"محدّد":"غير محدّد");
            add(row,tick,36,44,0);
            c.setOnClickListener(v->toggle(id));
        }
    }
    List<Job> chosenFiles(){
        List<Job> out=new ArrayList<>();
        for(Job j:jobs)if(selected.contains(j.id)&&"done".equals(j.status))out.add(j);
        return out;
    }
    void selectionBar(){
        if(!selecting)return;
        selected.retainAll(visibleIds);
        if(tools==null){
            tools=box(false);tools.setBackgroundColor(paper);pad(tools,12,5);
            outer.addView(tools,outer.indexOfChild(nav),new LinearLayout.LayoutParams(-1,-2));
        }
        tools.removeAllViews();
        LinearLayout top=box(true);add(tools,top,-1,-2,0);
        fill(top,text("المحدّد  "+selected.size(),15,ink,true));
        boolean all=!selected.isEmpty()&&selected.containsAll(visibleIds);
        top.addView(btn(all?"إلغاء الكل":"تحديد الكل",paper,accent,()->{
            selected.clear();if(!all)selected.addAll(visibleIds);renderJobs();
        }));
        top.addView(btn("إنهاء",paper,muted,()->{resetSelection();renderJobs();}));
        if(selected.isEmpty())return;
        LinearLayout actions=box(true);add(tools,actions,-1,-2,2);
        if(history){
            Set<String> ids=new HashSet<>(selected);
            fill(actions,btn("حذف من السجل",navy,mint,()->forget(ids)));
        }else{
            fill(actions,btn("نقل",tint,accent,()->moveFiles(chosenFiles())));gap(actions,6);
            fill(actions,btn("مشاركة",tint,accent,()->shareFiles(chosenFiles())));gap(actions,6);
            fill(actions,btn("حذف",navy,mint,()->deleteFiles(chosenFiles())));
        }
    }
    void shareFiles(List<Job> list){
        if(list.isEmpty())return;
        if(list.size()==1){openJob(list.get(0),1);return;}
        ArrayList<Uri> uris=new ArrayList<>();
        String type=mime(list.get(0).ext);
        for(Job j:list){
            uris.add(Uri.parse(j.uri));
            String next=mime(j.ext);
            if(!type.equals(next))type=type.split("/")[0].equals(next.split("/")[0])?type.split("/")[0]+"/*":"*/*";
        }
        Intent send=new Intent(Intent.ACTION_SEND_MULTIPLE).setType(type).putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
        ClipData clip=ClipData.newRawUri("VidFetch",uris.get(0));
        for(int i=1;i<uris.size();i++)clip.addItem(new ClipData.Item(uris.get(i)));
        send.setClipData(clip);send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivity(Intent.createChooser(send,"مشاركة الملفات"));}catch(Exception e){toast("تعذّرت المشاركة");}
    }
    void editFiles(List<Job> targets,String path){
        resetSelection();renderJobs();
        Library.edit(this,targets,path,(ok,fail)->{
            if(isDestroyed())return;
            toast((path==null?"تم الحذف":"تم النقل")+"  ·  "+ok+(fail>0?"   تعذّر إتمام "+fail:""));
            Library.sync(this);
        });
    }
    void moveFiles(List<Job> targets){
        LinearLayout p=sheet("نقل إلى  ·  "+targets.size());
        add(p,text("اختر وجهة داخل Download أو اكتب اسم مجلد جديد.",14,muted,false),-1,-2,6);
        EditText folder=field("اسم المجلد","");folder.setSingleLine();add(p,folder,-1,-2,12);
        add(p,btn("نقل إلى المجلد",navy,mint,()->{
            String name=folder.getText().toString().trim();
            if(name.isEmpty()||name.startsWith(".")||name.endsWith(".")||name.length()>80||name.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*")){
                folder.setError("أدخل اسمًا صالحًا لمجلد واحد");return;
            }
            modal.dismiss();editFiles(targets,Library.ROOT+name+"/");
        }),-1,-2,8);
        Set<String> paths=new LinkedHashSet<>(Arrays.asList(Library.ROOT+"VidFetch/",Library.ROOT));
        for(Job j:jobs)if(j.path.startsWith(Library.ROOT))paths.add(j.path);
        for(String path:paths)add(p,btn(path,paper,ink,()->{modal.dismiss();editFiles(targets,path);}),-1,-2,7);
    }
    void deleteFiles(List<Job> targets){
        if(targets.isEmpty())return;
        new AlertDialog.Builder(this).setTitle("حذف نهائي من الهاتف")
            .setMessage((targets.size()==1?"«"+targets.get(0).name+"»":"عدد الملفات المحدّدة  "+targets.size())+"\nسيبقى سجل التنزيل إن كان محفوظًا.")
            .setPositiveButton("حذف",(d,w)->editFiles(targets,null)).setNegativeButton("إلغاء",null).show();
    }
    void forget(Set<String> ids){
        new AlertDialog.Builder(this).setTitle("حذف من السجل فقط؟")
            .setMessage("عدد العناصر  "+ids.size()+"\nستبقى الملفات على الهاتف.")
            .setPositiveButton("حذف",(d,w)->{resetSelection();Library.forget(this,ids);}).setNegativeButton("إلغاء",null).show();
    }
    void renderHistory(){
        Set<String> available=new HashSet<>();
        for(Job j:jobs)if("done".equals(j.status))available.add(j.id);
        java.text.DateFormat date=new java.text.SimpleDateFormat("yyyy/MM/dd  HH:mm",Locale.US);
        for(Library.Entry e:Library.entries){
            String host=Uri.parse(e.url).getHost();
            if(host==null)host="";
            if(!(e.name+" "+host+" "+e.ext).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))continue;
            LinearLayout c=card(feed),r=box(true);add(c,r,-1,-2,0);
            fill(r,text(e.name,15,ink,true));selectable(c,r,e.id);
            String meta=e.ext.toUpperCase(Locale.ROOT)+(e.res.isEmpty()?"":"  ·  "+e.res)+(e.bytes>0?"  ·  "+size(e.bytes):"")+(e.seconds>0?"  ·  "+clockLabel(e.seconds):"");
            add(c,text(meta,13,accent,false),-1,-2,3);
            add(c,text(host+"  ·  "+(available.contains(e.id)?"في المكتبة":"غير موجود في المكتبة"),13,muted,false),-1,-2,4);
            if(e.when>0)add(c,text((e.estimated?"تاريخ الاستيراد  ":"")+date.format(new Date(e.when)),13,muted,false),-1,-2,3);
            if(!selecting){
                LinearLayout row=box(true);add(c,row,-1,-2,8);
                if(!e.url.isEmpty())fill(row,btn("تنزيل مجددًا",tint,accent,()->analyze(e.url,0)));
                fill(row,btn("حذف من السجل",paper,muted,()->forget(Collections.singleton(e.id))));
            }
        }
        if(visibleIds.isEmpty())title(feed,query.isEmpty()?"السجل فارغ":"لا توجد نتائج");
        selectionBar();
    }
    final int[] periods={0,1,7,30,90,365};
    final String[] durations={"الاحتفاظ دائمًا","بعد يوم واحد","بعد 7 أيام","بعد 30 يومًا","بعد 90 يومًا","بعد سنة"};
    void retentionSettings(){
        title(body,"سجل التنزيلات");
        int index=0;
        for(int i=0;i<periods.length;i++)if(periods[i]==settings.getInt("retention",0))index=i;
        final int current=index;
        LinearLayout p=card(body);
        add(p,btn(durations[current],tint,accent,()->{
            new AlertDialog.Builder(this).setTitle("مدة الاحتفاظ بالسجل").setSingleChoiceItems(durations,current,(d,i)->{
                d.dismiss();if(i==current)return;
                Runnable apply=()->{
                    settings.edit().putInt("retention",periods[i]).apply();
                    Library.prune(this);Cleanup.schedule(this);page(2);
                };
                if(i==0){apply.run();return;}
                new AlertDialog.Builder(this).setTitle("حذف تلقائي "+durations[i])
                    .setMessage("ستُحذف الآن كل السجلات التي تجاوزت هذه المدة، وستبقى الملفات على الهاتف.")
                    .setPositiveButton("تفعيل",(a,b)->apply.run()).setNegativeButton("إلغاء",null).show();
            }).show();
        }),-1,-2,0);
        add(p,text("تبدأ المدة من اكتمال التنزيل. يُنظّف السجل دوريًا وعند فتح التطبيق دون حذف الملفات.",13,muted,false),-1,-2,7);
    }
    void renderJobs(){
        if(feed==null)return;feed.removeAllViews();int count=0;visibleIds.clear();
        if(tab==1&&history){renderHistory();return;}
        for(Job j:jobs){
            boolean done=j.status.equals("done");
            if(tab==1&&((filter==1&&done)||(filter>1&&!kind(j.ext).equals(new String[]{"فيديو","صوت","صورة","ملف"}[filter-2]))||!j.name.toLowerCase().contains(query.toLowerCase())))continue;
            if(selecting&&!done)continue;
            if(tab==0&&count>=6)break;count++;if(tab==0&&done){recent(j);continue;}
            LinearLayout c=card(feed),r=box(true);add(c,r,-1,-2,0);
            if(done&&kind(j.ext).matches("صورة|فيديو")){
                ImageView image=new ImageView(this);image.setBackground(round(tint,11));image.setClipToOutline(true);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                add(r,image,58,46,0);gap(r,9);
                art(image,j);
            }
            LinearLayout info=box(false);fill(r,info);TextView file=text(j.name,14,ink,true);file.setMaxLines(2);file.setEllipsize(TextUtils.TruncateAt.END);add(info,file,-1,-2,0);
            gap(r,4);if(!selecting)r.addView(btn("•••",paper,muted,()->actions(j)));
            add(info,text(done?summary(j)+(j.duration>0?"  ·  "+clockLabel(j.duration):""):j.label,12,accent,false),-1,-2,3);
            if(!done){
                if(j.active()){
                    ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);b.setIndeterminate(j.percent<0);b.setProgress(j.percent);add(c,b,-1,12,6);
                }
                add(c,text(j.note+(j.active()&&j.percent>=0?"   "+j.percent+"%":""),13,j.status.equals("failed")?(dark?0xffff9696:0xffac372c):muted,false),-1,-2,6);
                add(c,btn(j.active()?"إيقاف مؤقت":j.status.equals("failed")?"إعادة المحاولة":"استئناف",tint,accent,()->{if(j.active())pause(this,j);else queue(this,j);}),-1,-2,9);
                if(j.status.equals("failed"))add(c,btn("اختيار صيغة أخرى",paper,accent,()->analyze(j.url,0)),-1,-2,5);
            }else{
                if(tab==1){
                    selectable(c,r,j.id);
                    if(!j.path.isEmpty())add(info,text(j.path,12,muted,false),-1,-2,2);
                    if(selecting)continue;
                    LinearLayout row=box(true);add(c,row,-1,-2,9);fill(row,btn("فتح",tint,accent,()->openJob(j,0)));gap(row,7);fill(row,btn("مشاركة",bg,ink,()->openJob(j,1)));}c.setOnClickListener(v->openJob(j,0));
            }
        }
        selectionBar();
        if(count==0){
            LinearLayout empty=card(feed);pad(empty,17,16);ImageView folder=new ImageView(this);folder.setImageDrawable(glyph(R.drawable.ic_folder,accent,27));add(empty,folder,-1,27,0);
            TextView h=text(jobs.isEmpty()?"لا تنزيلات بعد":"لا توجد نتائج",17,ink,true);h.setGravity(Gravity.CENTER);add(empty,h,-1,-2,3);
            TextView hint=text(jobs.isEmpty()?"شارك رابطًا من أي تطبيق واختر «VidFetch» لعرض صيغ التنزيل المتاحة.":"جرّب تغيير البحث أو نوع الملف.",14,muted,false);hint.setGravity(Gravity.CENTER);add(empty,hint,-1,-2,7);
        }
    }
    void actions(Job j){
        LinearLayout p=sheet("خيارات الملف");
        add(p,btn("مشاركة الرابط",paper,accent,()->{
            modal.dismiss();startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,j.url),"مشاركة الرابط"));}),-1,-2,8);
        if(!j.uri.isEmpty())add(p,btn("مشاركة الملف",paper,accent,()->{modal.dismiss();openJob(j,1);}),-1,-2,9);
        if(!j.uri.isEmpty())add(p,btn("فتح بتطبيق آخر",paper,accent,()->{modal.dismiss();openJob(j,2);}),-1,-2,10);
        add(p,btn("نسخ الرابط",paper,ink,()->{getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("VidFetch",j.url));modal.dismiss();}),-1,-2,9);
        add(p,btn("عرض صيغ أخرى",paper,ink,()->analyze(j.url,0)),-1,-2,9);
        if("done".equals(j.status)){
            add(p,btn("نقل إلى مجلد",paper,ink,()->{modal.dismiss();moveFiles(Collections.singletonList(j));}),-1,-2,9);
            add(p,btn("حذف الملف من الهاتف",0xffffeae6,0xffa73321,()->{modal.dismiss();deleteFiles(Collections.singletonList(j));}),-1,-2,9);
        }else if(!j.active())add(p,btn("إلغاء وحذف الجزء المؤقت",paper,ink,()->remove(j)),-1,-2,9);
    }
    void remove(Job j){
        if(j.active()||!j.uri.isEmpty())return;
        try{
            settings.edit().remove("playback:"+j.uri).apply();jobs.remove(j);previews.remove(j.id);getSystemService(NotificationManager.class).cancel(j.id.hashCode());modal.dismiss();save(this);io.execute(()->erase(j.folder(this)));
        }catch(Exception e){toast("تعذّر حذف الملف");}
    }
    void openJob(Job j,int mode){
        try{
            Uri u=Uri.parse(j.uri);String m=mime(j.ext);
            if(mode==0&&!kind(j.ext).equals("ملف"))startActivity(new Intent(this,Player.class).setData(u).putExtra("mime",m).putExtra("title",j.name));
            else{
                Intent i=mode==1?new Intent(Intent.ACTION_SEND).setType(m).putExtra(Intent.EXTRA_STREAM,u):new Intent(Intent.ACTION_VIEW).setDataAndType(u,m);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,mode==1?"مشاركة":"فتح"));
            }
        }catch(Exception e){toast("تعذّر فتح الملف");}
    }
}
