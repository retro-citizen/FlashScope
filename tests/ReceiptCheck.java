package local.flashscope;
import java.security.*;
import java.util.Arrays;

public class ReceiptCheck {
    static void reject(byte[] bytes,PublicKey key)throws Exception{
        try{ Receipt.verify(bytes,key); throw new AssertionError("Invalid receipt accepted"); }
        catch(GeneralSecurityException|java.io.IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        KeyPairGenerator g=KeyPairGenerator.getInstance("EC");
        g.initialize(256);
        KeyPair k=g.generateKeyPair(),other=g.generateKeyPair();
        for(String mode:new String[]{"device","script"}){
            byte[] data=new Receipt(mode,"Demo","UFS 3.1","012345",123456789L,5,1,-1).sign(k.getPrivate());
            Receipt r=Receipt.verify(data,k.getPublic());
            if(!mode.equals(r.origin)||r.a!=5||r.e!=-1||!"012345".equals(r.code))throw new AssertionError();
            reject(data,other.getPublic());
            reject(Arrays.copyOf(data,data.length-1),k.getPublic());
            for(int j=0;j<data.length;j++){
                data[j]^=1;
                reject(data,k.getPublic());
                data[j]^=1;
            }
        }
        System.out.println("Receipt round trips, byte edits, truncation and wrong key passed");
    }
}
