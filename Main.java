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
    private static final String[] LANGS={"","zh","en"};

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
        String[] labels={getString(R.string.automatic),getString(R.string.chinese),"English"};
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
        t.setPadding(dp(16),dp(10),dp(16),dp(10)); t.setFocusable(true);
        t.setOnFocusChangeListener((v,b)->v.setBackground(box(b?0xff37566a:0xff203a40)));
        t.setOnClickListener(click);
    }
    void stretch(View t){t.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(0xff0d161f);
        ScrollView scroll=new ScrollView(this); scroll.setBackgroundColor(0xff0d161f);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(14),dp(20),dp(22)); scroll.addView(root); setContentView(scroll);
        if(b!=null&&b.getString("uri")!=null)load(Uri.parse(b.getString("uri")));
        else scan();
    }
    static class Probe {
        V4 imported;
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
            for(String n:new String[]{"1d84000.ufshc","1d84000.ufs","1da4000.ufshc","112b0000.ufshci","14700000.ufs"})
                paths.add(bus+n+"/");
            for(String p:paths){
                String h=p+"health_descriptor/";
                a=number(read(h+"life_time_estimation_a")); b=number(read(h+"life_time_estimation_b"));
                e=number(read(h+"eol_info")); if(e<0)e=number(read(h+"pre_eol_info"));
                if(a<0&&b<0&&e<0)continue;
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
    Uri last;
    final String[] scripts={"flash_probe.sh","run_flash_probe.sh"};
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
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
                if(Build.VERSION.SDK_INT>=29)new Thread(this::export).start();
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
    synchronized void export(){
        ContentResolver cr=getContentResolver();
        List<Uri> created=new ArrayList<>();
        try{
            for(String name:scripts){
                ContentValues values=new ContentValues();
                values.put("_display_name",name); values.put("relative_path","Download/");
                values.put("mime_type","application/octet-stream"); values.put("is_pending",1);
                Uri uri=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
                if(uri==null)throw new IOException();
                created.add(uri);
                try(android.database.Cursor c=cr.query(uri,new String[]{"_display_name"},null,null,null)){
                    if(c==null||!c.moveToFirst()||!name.equals(c.getString(0)))throw new IOException();
                }
                write(uri,name);
            }
            ContentValues ready=new ContentValues(); ready.put("is_pending",0);
            for(Uri u:created)if(cr.update(u,ready,null,null)!=1)throw new IOException();
            message(getString(R.string.exported)+" "+done());
        }catch(Exception ex){
            for(Uri u:created)try{cr.delete(u,null,null);}catch(RuntimeException ignored){}
            message(getString(R.string.export_error));
        }
    }
    void load(Uri uri){
        new Thread(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException();
                V4 x=V4.parse(in); Probe p=new Probe();
                p.imported=x; p.a=x.a;p.b=x.b;p.e=x.e;p.type=x.type;p.info=x.info;p.source=x.source;
                runOnUiThread(()->{last=uri;render(p);});
            }catch(Exception ex){
                runOnUiThread(()->{if(root.getChildCount()==0)scan();});
                message(getString(R.string.import_error));
            }
        }).start();
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(!"content".equals(uri.getScheme()))return;
        if(code==10)load(uri);
        else if(code==20||code==21)new Thread(()->{
            try{
                write(uri,scripts[code-20]);
                if(code==20)runOnUiThread(()->choose(1));else message(done());
            }catch(Exception ex){message(getString(R.string.save_error));}
        }).start();
    }
    void scan(){
        last=null;
        root.removeAllViews(); label(root,getString(R.string.scanning),18,mint);
        new Thread(()->{Probe p=new Probe(); p.scan(); runOnUiThread(()->render(p));}).start();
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
        c.setBackground(box(0xff192835)); c.setPadding(dp(12),dp(10),dp(10),dp(10));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1); lp.setMarginEnd(dp(5)); cards.addView(c,lp);
        String raw=v<0?"—":String.format(Locale.ROOT,"0x%02X",v);
        String value=describe(v,eol);
        label(c,name,13,muted); label(c,value,16,v>=1&&v<=(eol?1:7)?mint:amber); label(c,raw,13,muted);
        report+="\n"+name+"  "+value+"  "+raw;
    }
    void render(Probe p){
        root.removeAllViews();
        LinearLayout head=row(); stretch(label(head,getString(R.string.brand),15,mint));
        V4 x=p.imported;
        action(head,getString(R.string.language),v->chooseLanguage());
        head.addView(new Space(this),dp(8),1);
        action(head,x==null?getString(R.string.scan):getString(R.string.back),v->scan());
        String model=x==null?Build.MODEL:(x.model.isEmpty()?getString(R.string.unknown_model):x.model);
        String device=V4.join(x==null?model:getString(R.string.report_title,model),
                p.type.isEmpty()?getString(R.string.storage):p.type);
        label(root,device,23,white);
        String date=x==null?p.date:x.date;
        String info=V4.join("Android "+Build.VERSION.RELEASE,getString(R.string.direct),p.info);
        if(x!=null)info=V4.join("Android "+x.android,x.soc,x.ram.isEmpty()?"":getString(R.string.memory,x.ram),x.info);
        if(!date.isEmpty())info=V4.join(info,getString(R.string.date_code,date));
        label(root,info,13,muted);
        report=device+"\n"+info;
        if(x!=null){
            String origin=V4.join(getString(R.string.imported),x.time,x.model.isEmpty()||Build.MODEL.equals(x.model)?"":getString(R.string.different));
            label(root,origin,13,amber); report+="\n"+origin;
        }
        LinearLayout cards=row(); cards.setPadding(0,dp(12),0,dp(10));
        metric(cards,getString(R.string.life_a),p.a,false); metric(cards,getString(R.string.life_b),p.b,false); metric(cards,getString(R.string.reserve),p.e,true);
        boolean missing=p.a<0||p.b<0||p.e<0;
        String note=missing?(x!=null?getString(x.restricted?R.string.blocked_report:R.string.incomplete):(p.denied?getString(R.string.denied):getString(R.string.partial))):
            getString(R.string.note);
        label(root,note,14,missing?amber:muted);
        report+="\n"+note+"\n"+p.source;
        LinearLayout tools=row(); tools.setPadding(0,dp(8),0,0);
        action(tools,getString(R.string.scripts),v->guide());
        stretch(label(tools,"",12,muted));
        action(tools,getString(R.string.import_report),v->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),10));
        LinearLayout foot=row(); foot.setPadding(0,dp(10),0,0);
        stretch(label(foot,p.source.isEmpty()?getString(R.string.offline):p.source,11,muted));
        action(foot,getString(R.string.copy),v->{
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name),report));
            if(Build.VERSION.SDK_INT<33)Toast.makeText(this,getString(R.string.copied),Toast.LENGTH_SHORT).show();
        });
    }
}
