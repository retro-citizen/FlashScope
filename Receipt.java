package local.flashscope;

import java.io.*;
import java.security.*;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Minimal, versioned, local-install receipt. Never trust keys supplied by a file. */
final class Receipt {
    static final String PREFIX="FlashScope/1\n";
    static final int MAX=4096;
    final String origin, model, type, code;
    final int a,b,e;
    final long time;

    Receipt(String origin,String model,String type,String code,long time,int a,int b,int e){
        if(!origin.matches("device|script") || !code.matches("[0-9]{6}") ||
           !type.matches("UFS( [0-9]\\.[0-9])?|eMMC|") ||
           model.length()>128 || Pattern.compile("[\\p{C}\\p{Zl}\\p{Zp}]").matcher(model).find() ||
           time<=0 || a< -1 || a>255 || b< -1 || b>255 || e< -1 || e>255)
            throw new IllegalArgumentException();
        this.origin=origin;this.model=model;this.type=type;this.code=code;this.time=time;
        this.a=a;this.b=b;this.e=e;
    }

    private String body(){
        return PREFIX+origin+"\n"+model+"\n"+type+"\n"+code+"\n"+time+"\n"+a+"\n"+b+"\n"+e+"\n";
    }
    byte[] sign(PrivateKey key)throws GeneralSecurityException{
        Signature s=Signature.getInstance("SHA256withECDSA");
        s.initSign(key);
        s.update(body().getBytes(StandardCharsets.UTF_8));
        return (body()+Base64.getEncoder().encodeToString(s.sign())).getBytes(StandardCharsets.UTF_8);
    }
    static Receipt verify(byte[] raw,PublicKey key)throws GeneralSecurityException,IOException{
        if(raw.length>MAX || key==null)throw new IOException();
        String all=new String(raw,StandardCharsets.UTF_8);
        String[] f=all.split("\n",-1);
        if(f.length!=10 || !all.startsWith(PREFIX))throw new IOException();
        try{
            Receipt r=new Receipt(f[1],f[2],f[3],f[4],Long.parseLong(f[5]),
                    Integer.parseInt(f[6]),Integer.parseInt(f[7]),Integer.parseInt(f[8]));
            byte[] signature=Base64.getDecoder().decode(f[9]);
            String canonical=r.body()+Base64.getEncoder().encodeToString(signature);
            if(!java.util.Arrays.equals(raw,canonical.getBytes(StandardCharsets.UTF_8)))throw new IOException();
            Signature s=Signature.getInstance("SHA256withECDSA");
            s.initVerify(key);
            s.update(r.body().getBytes(StandardCharsets.UTF_8));
            if(!s.verify(signature))throw new IOException();
            return r;
        }catch(IllegalArgumentException ex){throw new IOException(ex);}
    }
}
