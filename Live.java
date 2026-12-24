package local.flashscope;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import android.security.keystore.*;
import java.io.*;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.util.*;

/** One in-memory session. Process death, expiry and cancellation fail closed. */
public final class Live extends BroadcastReceiver {
    static final long TTL=180000;
    private static final String KEY="FlashScope.receipt.v1";
    static final SecureRandom RNG=new SecureRandom();
    static String code(){return String.format(Locale.ROOT,"%06d",RNG.nextInt(1000000));}
    static synchronized PrivateKey signer()throws GeneralSecurityException,IOException{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(!store.containsAlias(KEY)){
            KeyPairGenerator g=KeyPairGenerator.getInstance("EC","AndroidKeyStore");
            g.initialize(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256).build());
            g.generateKeyPair();
        }
        return (PrivateKey)store.getKey(KEY,null);
    }
    static PublicKey verifier()throws GeneralSecurityException,IOException{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.cert.Certificate cert=store.getCertificate(KEY);
        if(cert==null)throw new IOException();
        return cert.getPublicKey();
    }
    static final class Session {
        final String token,code;
        final long until=SystemClock.elapsedRealtime()+TTL;
        final String file,runner;
        V4 result;
        long received;
        final List<android.net.Uri> created=new java.util.concurrent.CopyOnWriteArrayList<>();
        Session(String code){
            this.code=code;
            byte[] entropy=new byte[24];
            RNG.nextBytes(entropy);
            token=Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
            String suffix=token.substring(0,8);
            file="fs_"+suffix+".sh";
            String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",java.util.Locale.ROOT)
                .format(new java.util.Date());
            runner="run_"+stamp+"_"+code+"_"+suffix+".sh";
        }
    }
    static Session current;
    static Main visible;
    // All session changes occur on the main looper. Only a shell/root tool
    // with DUMP can deliver the explicit broadcast. This does not attest its code.
    @Override public void onReceive(Context c, Intent i){
        Session s=current;
        if(s==null||s.result!=null||SystemClock.elapsedRealtime()>=s.until||
           !"local.flashscope.LIVE".equals(i.getAction()))return;
        try{
            if(!s.token.equals(i.getStringExtra("challenge")))return;
            String payload=i.getStringExtra("data");
            if(payload==null||payload.length()>65536)return;
            V4 x=V4.parse(new ByteArrayInputStream(Base64.getDecoder().decode(payload)));
            if(!android.os.Build.MODEL.equals(x.model)||SystemClock.elapsedRealtime()>=s.until)return;
            s.received=System.currentTimeMillis();
            s.result=x;
            if(visible!=null)visible.deliver();
        }catch(RuntimeException|IOException ignored){}
    }
}
