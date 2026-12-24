package local.flashscope;

import java.util.*;
import java.io.*;

final class V4 {
    String date="", model="", android="?", time="", soc="", ram="", type="", info="", source="";
    int a=-1,b=-1,e=-1;
    static int hex(String s){
        return s.matches("(?i)(0x)?[0-9a-f]{1,2}") ? Integer.parseInt(s.replaceFirst("(?i)^0x",""),16):-1;
    }
    static String get(Map<String,String> map,String key){
        String s=map.get(key);
        return s==null||s.startsWith("[")?"":s;
    }
    static String join(String... parts){
        StringJoiner j=new StringJoiner("  ·  ");
        for(String s:parts)if(!s.isEmpty())j.add(s);
        return j.toString();
    }
    static V4 parse(InputStream in)throws IOException {
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        byte[] data=new byte[4096];
        int n;
        while((n=in.read(data))!=-1){
            if(buf.size()+n>524288)throw new IOException("报告超过 512 KB");
            buf.write(data,0,n);
        }
        String text=buf.toString("UTF-8").replaceFirst("^\uFEFF","").trim();
        String[] lines=text.split("\\r?\\n");
        if(!lines[0].equals("===== UNIVERSAL ANDROID FLASH PROBE v4.0 =====")||
           !lines[lines.length-1].equals("===== END ====="))throw new IOException("请选择完整的 flash_probe v4 报告");
        V4 r=new V4();
        if(lines[1].length()<96)r.time=lines[1].trim();
        List<Map<String,String>> candidates=new ArrayList<>();
        Map<String,String> block=null;
        boolean device=false,memory=false;
        for(String line:lines){
            if(line.startsWith("=====")||line.startsWith("--- ")){
                device=line.equals("===== DEVICE / FIRMWARE =====");
                memory=line.equals("===== MEMORY =====");
                block=null;
                if(line.matches("===== UFS CONTROLLER [0-9]+ =====|--- mmcblk[0-9]+ ---")){
                    block=new HashMap<>(); candidates.add(block);
                    block.put("_type",line.startsWith("---")?"eMMC":"UFS");
                }
                continue;
            }
            if(memory && line.matches("MemTotal:\\s+[0-9]{1,12} kB"))
                r.ram=String.format(Locale.ROOT,"%.1f GiB",Long.parseLong(line.split("\\s+")[1])/1048576.0);
            int i=line.indexOf(" = ");
            if(i<1||line.length()>512)continue;
            String key=line.substring(0,i),value=line.substring(i+3).trim();
            if(device&&!value.isEmpty()){
                if(key.equals("ro.product.model"))r.model=value;
                if(key.equals("ro.build.version.release"))r.android=value;
                if(key.equals("ro.soc.model"))r.soc=value;
            }
            if(block!=null&&!key.startsWith("_"))block.put(key,value);
        }
        int best=-1;
        for(Map<String,String> m:candidates){
            boolean mmc="eMMC".equals(m.get("_type"));
            if(mmc&&(!"MMC".equals(m.get("card_type"))||"1".equals(m.get("removable"))))continue;
            String[] life=get(m,"life_time").split("\\s+");
            int a=hex(mmc?life[0]:get(m,"life_time_estimation_a"));
            int b=hex(mmc?(life.length==2?life[1]:""):get(m,"life_time_estimation_b"));
            int e=hex(get(m,mmc?"pre_eol_info":"eol_info"));
            String name=get(m,mmc?"name":"product_name");
            int score=(a>=0?4:0)+(b>=0?4:0)+(e>=0?4:0)+(name.isEmpty()?0:1);
            if(score<=best)continue;
            best=score;
            r.a=a;r.b=b;r.e=e;r.source=get(m,"path");r.type=m.get("_type");
            String version=get(m,"specification_version");
            if(!mmc&&version.matches("0x0[1-9][0-9]0"))r.type+=" "+version.charAt(3)+"."+version.charAt(4);
            r.date=get(m,mmc?"date":"manufacturing_date");
            r.info=join(get(m,mmc?"manfid":"manufacturer_name"),name);
        }
        if(best<0)throw new IOException("报告未识别到 UFS 或内置 eMMC");
        return r;
    }
}
