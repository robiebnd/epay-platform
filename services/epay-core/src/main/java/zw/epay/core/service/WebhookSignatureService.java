package zw.epay.core.service;
import org.springframework.stereotype.Service; import javax.crypto.Mac; import javax.crypto.spec.SecretKeySpec; import java.nio.charset.StandardCharsets; import java.util.HexFormat;
@Service public class WebhookSignatureService {
 public String sign(String payload,String secret){try{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException("WEBHOOK_SIGNATURE_FAILED",e);}}
 public boolean verify(String payload,String secret,String signature){return java.security.MessageDigest.isEqual(sign(payload,secret).getBytes(StandardCharsets.UTF_8),signature==null?new byte[0]:signature.getBytes(StandardCharsets.UTF_8));}
}