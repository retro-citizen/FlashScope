package local.flashscope;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.content.*;
import java.io.*;
import java.util.*;

public class Main extends Activity {
    final int mint=0xff67e1bf, muted=0xffa6b9c4, white=0xfff3f8ff, amber=0xffffc584;
    LinearLayout root;
    String report;
    private static final String LANGUAGE="language";
    private static final String[] LANGS={"","zh","en","ko"};

    @Override protected void attachBaseContext(Context base){
        String code=base.getSharedPreferences("settings",MODE_PRIVATE).getString(LANGUAGE,"");
        if(!code.isEmpty()){
            android.content.res.Configuration config=new android.content.res.Configuration();
            config.setLocale(Locale.forLanguageTag(code));
            base=base.createConfigurationContext(config);
        }
        super.attachBaseContext(base);
    }

    private void chooseLanguage(){
        SharedPreferences prefs=getSharedPreferences("settings",MODE_PRIVATE);
        int checked=Arrays.asList(LANGS).indexOf(prefs.getString(LANGUAGE,""));
        String[] labels={getString(R.string.automatic),getString(R.string.chinese),"English",getString(R.string.korean)};
        new AlertDialog.Builder(this).setTitle(R.string.language)
            .setSingleChoiceItems(labels,checked,(dialog,index)->{
                dialog.dismiss();
                if(index==checked)return;
                prefs.edit().putString(LANGUAGE,LANGS[index]).apply();
                recreate();
            }).show();
    }

    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable box(int c){
        GradientDrawable g=new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(14)); return g;
    }
    TextView label(LinearLayout parent,String s,int size,int color){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0,dp(3),0,dp(3)); parent.addView(t); return t;
    }
    LinearLayout row(){
        LinearLayout r=new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(r,-1,-2); return r;
    }
    void action(LinearLayout r,String name,View.OnClickListener click){
        TextView t=label(r,name,14,mint); t.setBackground(box(0xff203a40));
        t.setPadding(dp(10),dp(9),dp(10),dp(9)); t.setFocusable(true);
        t.setOnFocusChangeListener((v,b)->v.setBackground(box(b?0xff37566a:0xff203a40)));
        t.setOnClickListener(click);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(46));
        stretch(t);
    }
    void stretch(View t){t.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(0xff0d161f);
        ScrollView scroll=new ScrollView(this); scroll.setBackgroundColor(0xff0d161f);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14),dp(8),dp(14),dp(12)); scroll.addView(root); setContentView(scroll);
        if(b!=null)pending=b.getByteArray("pending");
        if(getLastNonConfigurationInstance() instanceof Probe)render((Probe)getLastNonConfigurationInstance());
        else if(b!=null&&b.getString("uri")!=null)load(Uri.parse(b.getString("uri")));
        else scan();
    }
    @Override public Object onRetainNonConfigurationInstance(){return shown;}
    static class Probe {
        V4 imported;
        int mode;
        Receipt saved;
        long time;
        String code="";
        boolean denied;
        String type="", date="", info="", source="";
        int a=-1,b=-1,e=-1;
        String read(String path){
            try(BufferedReader r=new BufferedReader(new FileReader(path))){
                String s=r.readLine(); return s==null?"":s.trim();
            }catch(IOException ex){
                if(ex.getMessage()!=null && (ex.getMessage().contains("EACCES")||ex.getMessage().contains("EPERM"))) denied=true;
                return "";
            }
        }
        static int number(String s){
            try{return Integer.parseInt(s.replaceFirst("(?i)^0x",""),16);}
            catch(NumberFormatException ex){return -1;}
        }
        void scan(){
            String bus="/sys/bus/platform/devices/";
            Set<String> paths=new LinkedHashSet<>();
            String[] names=new File(bus).list();
            if(names!=null) for(String n:names) if(n.toLowerCase(Locale.ROOT).contains("ufs")) paths.add(bus+n+"/");
            for(String n:new String[]{"1d84000.ufshc","1d84000.ufs","1da4000.ufshc","112b0000.ufshci","14700000.ufs","22000000.ufs"})
                paths.add(bus+n+"/");
            for(String p:paths){
                String h=p+"health_descriptor/";
                a=number(read(h+"life_time_estimation_a")); b=number(read(h+"life_time_estimation_b"));
                e=number(read(h+"eol_info")); if(e<0)e=number(read(h+"pre_eol_info"));
                if(a<0&&b<0&&e<0){
                    if(new File(h).isDirectory()){type="UFS";source=h;}
                    continue;
                }
                source=h; type="UFS";
                String v=read(p+"device_descriptor/specification_version");
                if(v.matches("0x0[1-9][0-9]0"))type+=" "+v.charAt(3)+"."+v.charAt(4);
                info=(read("/sys/block/sda/device/vendor")+"  "+read("/sys/block/sda/device/model")).trim();
                date=read(p+"device_descriptor/manufacturing_date");
                return;
            }
            String m="/sys/block/mmcblk0/device/";
            String card=read(m+"type");
            boolean embedded=false;
            try{
                android.system.Os.readlink("/sys/block/mmcblk0boot0");
                android.system.Os.readlink("/sys/block/mmcblk0boot1");
                embedded=true;
            }catch(android.system.ErrnoException ignored){}
            if("MMC".equals(card)||(card.isEmpty()&&embedded)){
                type="eMMC"; source=m; info=read(m+"name");
                String[] life=read(m+"life_time").split("\\s+");
                if(life.length>=2){a=number(life[0]); b=number(life[1]);}
                e=number(read(m+"pre_eol_info"));
                try{
                    String target=android.system.Os.readlink("/dev/block/by-name/userdata");
                    if(target.matches("(.*/)?mmcblk0p[0-9]+")){
                        String boot="/proc/bootdevice/";
                        if(a<0)a=V4.hex(read(boot+"life_time_est_typ_a"));
                        if(b<0)b=V4.hex(read(boot+"life_time_est_typ_b"));
                        if(e<0)e=V4.hex(read(boot+"pre_eol_info"));
                        if(info.isEmpty())info=read(boot+"product_name");
                    }
                }catch(android.system.ErrnoException ignored){}

            }
        }
    }
    Probe shown;
    AlertDialog waiting, confirmStop;
    byte[] pending;
    final Handler timer=new Handler(Looper.getMainLooper());
    int request;
    static final int DIRECT=0, SCRIPT=1, TEXT=2, HISTORY=3;

    @Override protected void onResume(){
        super.onResume();
        Live.visible=this;
        deliver();
    }
    @Override protected void onPause(){
        timer.removeCallbacks(tick);
        Live.visible=null;
        super.onPause();
    }
    @Override protected void onDestroy(){
        timer.removeCallbacksAndMessages(null);
        if(confirmStop!=null)confirmStop.dismiss();
        if(waiting!=null)waiting.dismiss();
        super.onDestroy();
    }
    void help(){
        new AlertDialog.Builder(this).setTitle(R.string.help)
            .setMessage(R.string.instructions).setPositiveButton(R.string.ok,null).show();
    }
    void challenge(boolean script){
        EditText input=new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});
        input.setHint(R.string.optional_code);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(script?R.string.live:R.string.challenge)
            .setMessage(script?R.string.live_help:R.string.challenge_help)
            .setView(input).setNegativeButton(R.string.close,null)
            .setPositiveButton(R.string.start,null).show();
        d.getButton(-1).setOnClickListener(v->{
            String code=input.getText().toString();
            if(code.isEmpty())code=Live.code();
            if(!code.matches("[0-9]{6}")){input.setError(getString(R.string.six));return;}
            d.dismiss();
            if(!script){scan(code);return;}
            if(Live.current!=null){deliver();return;}
            Live.Session s=new Live.Session(code);
            Live.current=s;
            deliver();
            new Thread(()->export(s)).start();
        });
    }
    final Runnable tick=this::deliver;
    void deliver(){
        timer.removeCallbacks(tick);
        Live.Session s=Live.current;
        if(s==null)return;
        long remaining=s.until-SystemClock.elapsedRealtime();
        if(s.result==null&&remaining>0){
            long seconds=(remaining+999)/1000;
            String title=getString(R.string.wait_title,
                String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60));
            if(waiting==null){
                waiting=new AlertDialog.Builder(this).setTitle(title)
                    .setMessage(s.created.isEmpty()?getString(R.string.scanning):getString(R.string.wait_body,s.runner))
                    .setCancelable(false)
                    .setNegativeButton(R.string.cancel,null).show();
                waiting.setCanceledOnTouchOutside(false);
                waiting.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{
                    if(Live.current!=s||confirmStop!=null)return;
                    confirmStop=new AlertDialog.Builder(this)
                        .setTitle(R.string.stop_title)
                        .setMessage(R.string.stop_body)
                        .setNegativeButton(R.string.keep_waiting,null)
                        .setPositiveButton(R.string.stop_run,(d,w)->{
                            if(s.result==null)cancel(s);else deliver();
                        }).create();
                    confirmStop.setOnDismissListener(d->{
                        if(confirmStop==d)confirmStop=null;
                    });
                    confirmStop.show();
                    confirmStop.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
                });
            }else{
                waiting.setTitle(title);
                if(!s.created.isEmpty())waiting.setMessage(getString(R.string.wait_body,s.runner));
            }
            timer.postDelayed(tick,(remaining-1)%1000+1);
            return;
        }
        if(Live.visible!=this)return;
        cancel(s);
        if(s.result==null){message(getString(R.string.timeout));return;}
        ++request;
        last=null;
        Probe p=from(s.result);
        p.mode=SCRIPT;
        p.time=s.received;
        p.code=s.code;
        if(validLive(p))remember(p);
        render(p);
    }
    void cancel(Live.Session s){
        if(Live.current!=s)return;
        timer.removeCallbacks(tick);
        Live.current=null;
        if(confirmStop!=null){confirmStop.dismiss();confirmStop=null;}
        if(waiting!=null){waiting.dismiss();waiting=null;}
        new Thread(()->{
            for(Uri u:s.created)try{getContentResolver().delete(u,null,null);}catch(Exception ignored){}
        }).start();
    }
    static Probe from(V4 x){
        Probe p=new Probe();
        p.imported=x;p.a=x.a;p.b=x.b;p.e=x.e;p.type=x.type;p.info=x.info;p.source=x.source;
        return p;
    }
    void liveFile(OutputStream out,Live.Session s,boolean runner)throws IOException{
        if(runner){
            out.write(("sh /sdcard/Download/"+s.file+" --live\n").getBytes("UTF-8"));
            return;
        }
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open(scripts[0]),"UTF-8"))){
            String line;
            while((line=r.readLine())!=null){
                if(line.equals("# Report only; no changes to hardware, system settings or security policy."))break;
                out.write((line+"\n").getBytes("UTF-8"));
            }
            if(line==null)throw new IOException();
        }
        String tail="data=$(main 2>/dev/null | base64 | tr -d '\\r\\n')\n"+
            "[ -n \"$data\" ] && [ \"${#data}\" -le 65536 ] || exit 1\n"+
            "am broadcast --user current -a local.flashscope.LIVE -n local.flashscope/.Live "+
            "--es challenge "+s.token+" --es data \"$data\" >/dev/null\n";
        out.write(tail.getBytes("UTF-8"));
    }
    void save(Probe p){
        Receipt r=new Receipt(p.mode==DIRECT?"device":"script",Build.MODEL,p.type,p.code,p.time,p.a,p.b,p.e);
        new Thread(()->{
            try{
                byte[] bytes=r.sign(Live.signer());
                if(Build.VERSION.SDK_INT>=29){
                    ContentResolver cr=getContentResolver();
                    ContentValues values=new ContentValues();
                    values.put("_display_name","FlashScope-"+p.code+".fsr");
                    values.put("relative_path","Download/");
                    values.put("mime_type","application/octet-stream");
                    values.put("is_pending",1);
                    Uri u=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
                    if(u==null)throw new IOException();
                    try{
                        try(OutputStream out=cr.openOutputStream(u,"wt")){
                            if(out==null)throw new IOException();
                            out.write(bytes);
                        }
                        values.clear();
                        values.put("is_pending",0);
                        if(cr.update(u,values,null,null)!=1)throw new IOException();
                    }catch(Exception failure){
                        cr.delete(u,null,null);
                        throw failure;
                    }
                    message("Download · "+p.code+"\n"+getString(R.string.saved));
                    return;
                }
                runOnUiThread(()->{
                    if(isDestroyed()||shown!=p)return;
                    pending=bytes;
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .setType("application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE,"FlashScope-"+p.code+".fsr"),30);
                });
            }catch(Exception ex){message(getString(R.string.sign_error));}
        }).start();
    }
    Probe parse(InputStream in)throws Exception{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        byte[] chunk=new byte[4096];
        int n;
        while((n=in.read(chunk))!=-1){
            if(buf.size()+n>524288)throw new IOException();
            buf.write(chunk,0,n);
        }
        byte[] data=buf.toByteArray();
        if(new String(data,0,Math.min(10,data.length),"UTF-8").startsWith("FlashScope")){
            try{
                Receipt r=Receipt.verify(data,Live.verifier());
                Probe p=new Probe();
                p.mode=HISTORY;p.code=r.code;p.time=r.time;p.type=r.type;
                p.a=r.a;p.b=r.b;p.e=r.e;p.saved=r;
                return p;
            }catch(Exception ex){throw new SecurityException(ex);}
        }
        Probe p=from(V4.parse(new ByteArrayInputStream(data)));
        p.mode=TEXT;
        return p;
    }

    Uri last;
    final String[] scripts={"flash_probe.sh","run_flash_probe.sh"};
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        if(pending!=null)out.putByteArray("pending",pending);
        if(last!=null)out.putString("uri",last.toString());
    }
    void message(String s){
        runOnUiThread(()->{
            if(!isDestroyed()&&!isFinishing())new AlertDialog.Builder(this).setMessage(s)
                .setPositiveButton(getString(R.string.ok),null).show();
        });
    }
    void guide(){
        new AlertDialog.Builder(this).setTitle(getString(R.string.guide_title))
            .setMessage(getString(R.string.guide))
            .setNegativeButton(getString(R.string.close),null).setPositiveButton(getString(R.string.export),(d,w)->{
                if(Build.VERSION.SDK_INT>=29)new Thread(()->export(null)).start();
                else choose(0);
            }).show();
    }
    void choose(int i){
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,scripts[i]),20+i);
    }
    void write(Uri uri,String name)throws IOException{
        try(InputStream in=getAssets().open(name); OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
            if(out==null)throw new IOException();
            byte[] b=new byte[4096]; int n;
            while((n=in.read(b))!=-1)out.write(b,0,n);
        }
    }
    String done(){return getString(R.string.done);}
    synchronized void export(Live.Session s){
        ContentResolver cr=getContentResolver();
        List<Uri> created=new ArrayList<>();
        try{
            for(String name:s==null?scripts:new String[]{s.file,s.runner}){
                ContentValues values=new ContentValues();
                values.put("_display_name",name); values.put("relative_path","Download/");
                values.put("mime_type","application/octet-stream"); values.put("is_pending",1);
                Uri uri=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
                if(uri==null)throw new IOException();
                created.add(uri);
                try(android.database.Cursor c=cr.query(uri,new String[]{"_display_name"},null,null,null)){
                    if(c==null||!c.moveToFirst()||!name.equals(c.getString(0)))throw new IOException();
                }
                if(s==null)write(uri,name);
                else try(OutputStream out=cr.openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException();
                    liveFile(out,s,name.equals(s.runner));
                }
            }
            ContentValues ready=new ContentValues(); ready.put("is_pending",0);
            for(Uri u:created)if(cr.update(u,ready,null,null)!=1)throw new IOException();
            if(s==null)message(getString(R.string.exported)+" "+done());
            else runOnUiThread(()->{
                if(Live.current!=s){
                    for(Uri u:created)try{cr.delete(u,null,null);}catch(RuntimeException ignored){}
                    return;
                }
                s.created.addAll(created);
                if(Live.visible!=null)Live.visible.deliver();
            });
        }catch(Exception ex){
            for(Uri u:created)try{cr.delete(u,null,null);}catch(RuntimeException ignored){}
            if(s!=null)runOnUiThread(()->{if(Live.current==s)cancel(s);});
            message(getString(R.string.export_error));
        }
    }
    void load(Uri uri){
        int id=++request;
        new Thread(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException();
                Probe p=parse(in);
                runOnUiThread(()->{if(id==request){last=uri;render(p);}});
            }catch(Exception ex){
                runOnUiThread(()->{
                    if(id!=request)return;
                    if(root.getChildCount()==0)scan();
                    message(getString(ex instanceof SecurityException?R.string.invalid:R.string.import_error));
                });
            }
        }).start();
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(!"content".equals(uri.getScheme()))return;
        if(code==30){
            byte[] signed=pending;
            pending=null;
            new Thread(()->{
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(signed==null||out==null)throw new IOException();
                    out.write(signed);
                }catch(Exception ex){message(getString(R.string.sign_error));return;}
                message(getString(R.string.saved));
            }).start();
        }else if(code==10)load(uri);
        else if(code==20||code==21)new Thread(()->{
            try{
                write(uri,scripts[code-20]);
                if(code==20)runOnUiThread(()->choose(1));else message(done());
            }catch(Exception ex){message(getString(R.string.save_error));}
        }).start();
    }
    void scan(){scan(Live.code());}
    void scan(String code){
        int id=++request;
        shown=null;
        last=null;
        root.removeAllViews(); label(root,getString(R.string.scanning),18,mint);
        new Thread(()->{
            Probe p=new Probe();
            p.scan();
            p.time=System.currentTimeMillis();
            p.code=code;
            runOnUiThread(()->{if(id==request)render(p);});
        }).start();
    }
    String describe(int v,boolean eol){
        if(v<0)return getString(R.string.missing);
        if(eol&&v>=1&&v<=3)return new String[]{"",getString(R.string.normal),getString(R.string.warning),getString(R.string.urgent)}[v];
        if(!eol&&v==11)return getString(R.string.exceeded);
        if(!eol&&v>=1&&v<=10)return getString(R.string.wear,v*10-10,v*10);
        return getString(R.string.unknown);
    }
    void metric(LinearLayout cards,String name,int v,boolean eol){
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(box(0xff192835)); c.setPadding(dp(9),dp(5),dp(7),dp(5));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1); lp.setMarginEnd(dp(5)); cards.addView(c,lp);
        String raw=v<0?"—":String.format(Locale.ROOT,"0x%02X",v);
        String value=describe(v,eol);
        label(c,name,13,muted); label(c,value,18,v>=1&&v<=(eol?1:7)?mint:amber); label(c,raw,13,muted);
        report+="\n"+name+"  "+value+"  "+raw;
    }
    void gap(LinearLayout r){r.addView(new Space(this),dp(6),1);}
    String clean(String s){
        return s.replaceAll("[\\p{C}\\p{Zl}\\p{Zp}]"," ").trim();
    }
    static final int RECENT=4;
    static final java.util.concurrent.ExecutorService historyIO=
        java.util.concurrent.Executors.newSingleThreadExecutor();
    static boolean validLive(Probe p){
        return (p.a>=1&&p.a<=11)||(p.b>=1&&p.b<=11)||(p.e>=1&&p.e<=3);
    }
    void remember(Probe p){
        historyIO.execute(()->{
            try{
                Receipt r=new Receipt("script",Build.MODEL,p.type,p.code,p.time,p.a,p.b,p.e);
                String data=Base64.getEncoder().encodeToString(r.sign(Live.signer()));
                if(!getSharedPreferences("recent",MODE_PRIVATE).edit().putString("live",data).commit())
                    throw new IOException();
            }catch(Exception e){message(getString(R.string.history_error));}
        });
    }
    void openLive(){
        if(Build.VERSION.SDK_INT<29){message(getString(R.string.old));return;}
        if(Live.current!=null){deliver();return;}
        int id=++request;
        historyIO.execute(()->{
            String data=getSharedPreferences("recent",MODE_PRIVATE).getString("live",null);
            Probe p=new Probe();
            try{
                if(data!=null){
                    Receipt r=Receipt.verify(Base64.getDecoder().decode(data),Live.verifier());
                    if(!"script".equals(r.origin)||!Build.MODEL.equals(r.model))throw new IOException();
                    p.a=r.a;p.b=r.b;p.e=r.e;p.type=r.type;p.code=r.code;p.time=r.time;
                    p.saved=r;p.mode=RECENT;
                }
            }catch(Exception e){
                runOnUiThread(()->{
                    if(id==request&&!isDestroyed()&&!isFinishing())
                        new AlertDialog.Builder(this).setMessage(R.string.invalid)
                            .setPositiveButton(R.string.again,(d,w)->challenge(true))
                            .setNegativeButton(R.string.close,null).show();
                });
                return;
            }
            runOnUiThread(()->{
                if(id!=request||isDestroyed()||isFinishing()||Live.current!=null)return;
                if(data==null)challenge(true);
                else{last=null;render(p);}
            });
        });
    }
    void more(Probe p){
        List<Integer> items=new ArrayList<>(Arrays.asList(R.string.help,R.string.language,R.string.challenge));
        if((p.mode==DIRECT||p.mode==SCRIPT||p.mode==RECENT)&&(p.a>=0||p.b>=0||p.e>=0))items.add(R.string.sign);
        items.add(R.string.copy_short);
        items.add(R.string.txt);
        String[] names=new String[items.size()];
        for(int i=0;i<names.length;i++)names[i]=getString(items.get(i));
        new AlertDialog.Builder(this).setItems(names,(dialog,i)->{
            int item=items.get(i);
            if(item==R.string.help)help();
            else if(item==R.string.language)chooseLanguage();
            else if(item==R.string.challenge)challenge(false);
            else if(item==R.string.sign)save(p);
            else if(item==R.string.txt)guide();
            else{
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name),report));
                if(Build.VERSION.SDK_INT<33)Toast.makeText(this,getString(R.string.copied),Toast.LENGTH_SHORT).show();
            }
        }).show();
    }
    void compact(LinearLayout bar,String name,View.OnClickListener click){
        action(bar,name,click);
        bar.getChildAt(bar.getChildCount()-1).setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
    }
    void render(Probe p){
        shown=p;
        root.removeAllViews();
        ((ScrollView)root.getParent()).scrollTo(0,0);
        LinearLayout head=row();
        int tag=new int[]{R.string.badge_device,R.string.badge_script,R.string.badge_txt,R.string.badge_signed,R.string.recent}[p.mode];
        int color=new int[]{mint,0xff92ccff,amber,0xffcebaff,0xff92ccff}[p.mode];
        String badge=getString(tag);
        TextView brand=label(head,getString(R.string.brand),16,mint);
        brand.setTypeface(null,android.graphics.Typeface.BOLD);
        try{
            String version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
            android.text.SpannableString titleText=new android.text.SpannableString(
                getString(R.string.brand)+"   v"+version);
            int start=titleText.length()-version.length()-1;
            titleText.setSpan(new android.text.style.RelativeSizeSpan(0.76f),start,titleText.length(),0);
            titleText.setSpan(new android.text.style.ForegroundColorSpan(muted),start,titleText.length(),0);
            brand.setText(titleText);
        }catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        stretch(brand);
        compact(head,getString(R.string.more),v->more(p));
        LinearLayout tools=row();
        tools.setPadding(0,dp(6),0,dp(10));
        action(tools,getString(R.string.method),v->scan());
        gap(tools);
        action(tools,getString(R.string.live),v->{
            openLive();
        });
        gap(tools);
        action(tools,getString(R.string.import_report),v->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),10));
        int active=p.mode==DIRECT?0:(p.mode==SCRIPT||p.mode==RECENT)?2:4;
        TextView selected=(TextView)tools.getChildAt(active);
        selected.setSelected(true);
        selected.setTypeface(null,android.graphics.Typeface.BOLD);
        selected.setBackground(box(color));
        selected.setTextColor(0xff0d161f);
        selected.setOnFocusChangeListener((v,focus)->v.setBackground(box(focus?white:color)));
        V4 x=p.imported;
        String model=p.saved!=null?p.saved.model:x==null?Build.MODEL:clean(x.model);
        String device=V4.join(model.isEmpty()?getString(R.string.unknown_model):model,
            p.type.isEmpty()?getString(R.string.storage):p.type);
        TextView title=label(root,device,20,white);
        title.setSingleLine();title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        String info=x==null?V4.join("Android "+Build.VERSION.RELEASE,p.info):
            V4.join("Android "+x.android,x.soc,x.ram.isEmpty()?"":getString(R.string.memory,x.ram),x.info);
        String date=x==null?p.date:x.date;
        if(!date.isEmpty())info=V4.join(info,getString(R.string.date_code,date));
        if(p.saved!=null)info=getString(p.saved.origin.equals("device")?R.string.history_device:R.string.history_script);
        if(p.mode==RECENT)info=getString(R.string.recorded,
            new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date(p.time)));
        if(p.mode==TEXT)info=V4.join(Build.MODEL.equals(x.model)?"":getString(R.string.different),info,x.time);
        TextView detail=label(root,clean(info),12,muted);
        detail.setSingleLine();detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout band=row();
        GradientDrawable panel=box(new int[]{0xff12392f,0xff14304b,0xff432f18,0xff302443,0xff14304b}[p.mode]);
        panel.setStroke(dp(1),color);
        band.setBackground(panel);
        band.setPadding(dp(12),dp(6),dp(7),dp(6));
        TextView status=label(band,badge,18,color);
        status.setTypeface(null,android.graphics.Typeface.BOLD);
        stretch(status);
        compact(band,getString(R.string.why),v->{
            int reason=new int[]{R.string.ex_device,R.string.ex_live,R.string.ex_text,R.string.ex_history,R.string.recent_help}[p.mode];
            String explanation=getString(reason);
            if(p.mode==HISTORY)explanation=detail.getText()+"\n\n"+explanation;
            new AlertDialog.Builder(this).setTitle(badge).setMessage(explanation)
                .setPositiveButton(R.string.ok,null).show();
        });
        String check="";
        if(p.mode!=TEXT){
            check=V4.join(getString(R.string.code,p.code),
                new java.text.SimpleDateFormat("MM-dd HH:mm:ss",Locale.ROOT).format(new Date(p.time)));
        }
        report=getString(R.string.unsigned)+"\n"+badge+"\n"+check+"\n"+device+"\n"+clean(info);
        LinearLayout cards=row(); cards.setPadding(0,dp(6),0,dp(5));
        metric(cards,getString(R.string.life_a),p.a,false);
        metric(cards,getString(R.string.life_b),p.b,false);
        metric(cards,getString(R.string.reserve),p.e,true);
        boolean missing=p.a<0||p.b<0||p.e<0;
        int noteId=!missing?R.string.note:p.mode==DIRECT?(p.denied?R.string.denied:R.string.partial):
            x!=null&&x.restricted?R.string.blocked_report:R.string.incomplete;
        String note=getString(noteId);
        label(root,note,13,missing?amber:muted);
        report+="\n"+note;
        if(!check.isEmpty())label(root,check,13,muted);
        if(p.mode==SCRIPT||p.mode==RECENT){
            LinearLayout bottom=row();
            bottom.setPadding(0,dp(8),0,0);
            action(bottom,getString(R.string.again),v->challenge(true));
        }
        String updates="github.com/retro-citizen/FlashScope/releases";
        LinearLayout link=new LinearLayout(this);
        link.setOrientation(LinearLayout.VERTICAL);
        link.setGravity(Gravity.CENTER);
        root.addView(link,-1,-2);
        TextView caption=label(link,getString(R.string.updates),13,mint);
        caption.setGravity(Gravity.CENTER);
        TextView address=label(link,updates,13,mint);
        address.setGravity(Gravity.CENTER);
        link.setPadding(0,dp(12),0,dp(12));
        link.setFocusable(true);
        link.setOnFocusChangeListener((v,f)->{
            caption.setTextColor(f?white:mint);
            address.setTextColor(f?white:mint);
        });
        link.setOnClickListener(v->{
            try{
                startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://"+updates)));
            }catch(android.content.ActivityNotFoundException e){
                getSystemService(ClipboardManager.class).setPrimaryClip(
                    ClipData.newPlainText("FlashScope","https://"+updates));
                message(getString(R.string.link_copied));
            }
        });
    }
}
