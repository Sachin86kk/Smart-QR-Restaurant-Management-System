package com.tableflow;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.stereotype.Service;
@Service
public class SessionSecurity {
 static final String BOOKED="This table is already booked by some other person. You can't order from this table. Please scan the available QR code to order.";
 private final RestaurantRepository db;
 private static final SecureRandom RNG=new SecureRandom();
 SessionSecurity(RestaurantRepository db){this.db=db;}
 static long now(){return java.time.Instant.now().getEpochSecond();}
 static String token(){byte[] b=new byte[24];RNG.nextBytes(b);return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
 static String salt(){byte[] b=new byte[16];RNG.nextBytes(b);return HexFormat.of().formatHex(b);}
 static String hash(String password,String salt){try{var spec=new PBEKeySpec(password.toCharArray(),salt.getBytes(StandardCharsets.UTF_8),180000,256);try{return HexFormat.of().formatHex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());}finally{spec.clearPassword();}}catch(GeneralSecurityException e){throw new IllegalStateException(e);}}
 static boolean eq(String a,String b){return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));}
 static long n(Map<String,Object> m,String key){return ((Number)m.get(key)).longValue();}
 static String s(Map<String,Object> m,String key){return String.valueOf(m.get(key));}
 static ApiException fail(int code,String msg){return new ApiException(code,msg);}
 String bearer(String auth){return auth!=null&&auth.startsWith("Bearer ")?auth.substring(7):"";}
 String staff(String auth,String... allowed){var row=db.one("SELECT role FROM sessions WHERE token=? AND expires>?",bearer(auth),now());if(row==null)throw fail(401,"Please sign in");String role=s(row,"role");if(!List.of(allowed).contains(role))throw fail(403,"Permission denied");return role;}
 Map<String,Object> owner(long table){return db.one("SELECT guest_token,locked_at FROM table_locks WHERE table_id=?",table);}
 Map<String,Object> lock(long table,String token){var lock=owner(table);if(lock!=null&&!eq(s(lock,"guest_token"),token))throw fail(423,BOOKED);return lock;}
 Map<String,Object> guest(String token){var g=db.one("SELECT g.*,t.label,t.active,t.activation_required,t.token AS current_token FROM guests g JOIN tables t ON g.table_id=t.id WHERE g.token=?",token);if(g==null||n(g,"active")!=1||!s(g,"qr_token").equals(s(g,"current_token")))throw fail(401,"Dining session ended or expired. Please scan the table QR again.");var l=lock(n(g,"table_id"),token);if(l==null&&n(g,"activation_required")==1)throw fail(428,"Ask your waiter for a dining activation code");if(l==null&&n(g,"expires")<=now())throw fail(401,"Dining session expired. Please scan the table QR again.");return g;}
}
