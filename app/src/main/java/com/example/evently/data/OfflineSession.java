package com.example.evently.data;

import android.content.SharedPreferences;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class OfflineSession {
    private static final String EMAIL="offline_login_email",UID="offline_login_uid",SALT="offline_login_salt",VERIFIER="offline_login_verifier";
    private static final String NAME="offline_last_name",ROLE="offline_last_role";
    private OfflineSession() {}
    public static void remember(SharedPreferences p,String email,String uid,String password,String name,String role){
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        p.edit().putString(EMAIL,normalize(email)).putString(UID,uid).putString(SALT,Base64.getEncoder().encodeToString(salt))
                .putString(VERIFIER,Base64.getEncoder().encodeToString(derive(password,salt))).putString(NAME,name).putString(ROLE,sanitizeRole(role)).commit();
    }
    public static boolean canLogin(SharedPreferences p,String email,String uid,String password){
        if(uid==null||!uid.equals(p.getString(UID,null))||!normalize(email).equals(p.getString(EMAIL,null)))return false;
        try{return MessageDigest.isEqual(Base64.getDecoder().decode(p.getString(VERIFIER,"")),derive(password,Base64.getDecoder().decode(p.getString(SALT,""))));}catch(RuntimeException e){return false;}
    }
    public static String name(SharedPreferences p){return p.getString(NAME,"Encore");}
    public static String role(SharedPreferences p){return sanitizeRole(p.getString(ROLE,"user"));}
    public static void updateProfile(SharedPreferences p,String name,String role){p.edit().putString(NAME,name).putString(ROLE,sanitizeRole(role)).commit();}
    public static void clear(SharedPreferences p){p.edit().remove(EMAIL).remove(UID).remove(SALT).remove(VERIFIER).commit();}
    private static byte[] derive(String password,byte[] salt){PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,120000,256);try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}catch(Exception e){throw new IllegalStateException(e);}finally{spec.clearPassword();}}
    private static String normalize(String email){return email==null?"":email.trim().toLowerCase(Locale.ROOT);}
    private static String sanitizeRole(String role){return "admin".equals(role)||"security".equals(role)?role:"user";}
}
