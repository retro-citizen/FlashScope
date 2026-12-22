package local.flashscope;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class Check {
    static V4 sample(String s)throws IOException{
        return V4.parse(new ByteArrayInputStream(("===== UNIVERSAL ANDROID FLASH PROBE v4.0 =====\n"+
            "test\n"+s).getBytes(StandardCharsets.UTF_8)));
    }
    public static void main(String[] args)throws Exception{
        File[] files=new File(args[0]).listFiles((d,n)->n.endsWith("report.txt"));
        if(files==null||files.length!=7)throw new AssertionError();
        for(File f:files)try(InputStream in=new FileInputStream(f)){
            V4 x=V4.parse(in);
            int expected=f.getName().startsWith("RGDDS")?3:1;
            System.out.println(x.model+" "+x.type+" "+x.info+" "+x.a+"/"+x.b+"/"+x.e);
            if(!x.type.startsWith("UFS")||x.a!=expected||x.b!=expected||x.e!=1||x.info.isEmpty())throw new AssertionError(f);
        }
        String sd="--- mmcblk0 ---\ncard_type = SD\nlife_time = 0x01 0x01\n";
        String mmc="--- mmcblk1 ---\ncard_type = MMC\nlife_time = 0x0A 0x0B\npre_eol_info = 0x03\n";
        V4 x=sample(sd+mmc+"===== END =====");
        if(!x.type.equals("eMMC")||x.a!=10||x.b!=11||x.e!=3)throw new AssertionError();
        for(String invalid:new String[]{sd+"===== END =====",mmc,"not a report"}){
            try{sample(invalid);throw new AssertionError();}catch(IOException expected){}
        }
        if(sample("===== UFS CONTROLLER 1 =====\neol_info = [UNAVAILABLE]\n===== END =====").e!=-1)
            throw new AssertionError();
        System.out.println("OK");
    }
}
