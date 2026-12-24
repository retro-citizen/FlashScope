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
        String blocked="===== UFS CONTROLLER 1 =====\neol_info = [UNAVAILABLE]\n"+
                "--- mmcblk0 ---\npath = /sys/devices/platform/bootdevice/mmc_host/mmc0/mmc0:0001/block/mmcblk0\n"+
                "card_type = [UNAVAILABLE]\nlife_time = [UNAVAILABLE] Permission denied\n";
        x=sample(blocked+"===== END =====");
        if(!x.type.equals("eMMC")||!x.restricted||x.a!=-1||x.b!=-1||x.e!=-1)throw new AssertionError();
        String vendor="boot_life_time_est_typ_a = 0x03\nboot_life_time_est_typ_b = 02\nboot_pre_eol_info = 01\n";
        if(sample(blocked+vendor+"===== END =====").a!=-1)throw new AssertionError();
        x=sample(blocked+"userdata_mmc = 1\n"+vendor+"===== END =====");
        if(x.a!=3||x.b!=2||x.e!=1)throw new AssertionError();
        if(sample(blocked+"card_type = SD\n"+vendor+"===== END =====").type.equals("eMMC"))throw new AssertionError();
        System.out.println("OK");
    }
}
