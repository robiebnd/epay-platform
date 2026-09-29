package zw.epay.core.service;
import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.*; import zw.epay.core.repository.*; import java.security.SecureRandom; import java.time.*; import java.util.*;
@Service public class SessionService {
 private final SessionRepository sessions; private final DeviceRepository devices; private final long expirySeconds; private final long refreshExpirySeconds; private final SecureRandom random=new SecureRandom();
 public SessionService(SessionRepository sessions,DeviceRepository devices,@Value("$"+"{epay.session.expiration-seconds:2592000}") long expirySeconds,@Value("$"+"{epay.session.refresh-expiration-seconds:2592000}") long refreshExpirySeconds){this.sessions=sessions;this.devices=devices;this.expirySeconds=expirySeconds;this.refreshExpirySeconds=refreshExpirySeconds;}
 @Transactional public Device ensureDevice(UUID userId,String identifier,String fingerprint,String platform,String model,String osVersion,String appVersion){
  if(identifier==null||identifier.isBlank())throw new IllegalArgumentException("DEVICE_IDENTIFIER_REQUIRED");
  var d=devices.findByUserIdAndDeviceIdentifier(userId,identifier).orElseGet(()->devices.save(new Device(userId,identifier,fingerprint,platform,model,osVersion,appVersion)));
  d.touch(); return devices.save(d);
 }
 @Transactional public IssuedSession create(UUID userId,String identifier,String fingerprint,String platform,String model,String osVersion,String appVersion){
  var d=ensureDevice(userId,identifier,fingerprint,platform,model,osVersion,appVersion);
  if(!d.isTrusted())throw new IllegalArgumentException("DEVICE_NOT_TRUSTED");
  byte[] b=new byte[24];random.nextBytes(b);String ref="SES-"+Base64.getUrlEncoder().withoutPadding().encodeToString(b);
  var now=OffsetDateTime.now(ZoneOffset.UTC); var session=new Session(userId,d.getId(),ref,now.plusSeconds(expirySeconds)); String refresh=randomToken(); session.setRefreshToken(hash(refresh),now.plusSeconds(refreshExpirySeconds)); sessions.save(session); return new IssuedSession(session,refresh);
 }
 @Transactional
 public IssuedSession refresh(String refreshToken){
  if(refreshToken==null||refreshToken.isBlank())throw new IllegalArgumentException("REFRESH_TOKEN_REQUIRED");
  var s=sessions.findByRefreshTokenHashAndStatus(hash(refreshToken),"ACTIVE").orElseThrow(()->new IllegalArgumentException("INVALID_REFRESH_TOKEN"));
  var now=OffsetDateTime.now(ZoneOffset.UTC);
  if(s.getRefreshExpiresAt()==null||s.getRefreshExpiresAt().isBefore(now))throw new IllegalArgumentException("REFRESH_TOKEN_EXPIRED");
  var d=devices.findById(s.getDeviceId()).orElseThrow(()->new IllegalArgumentException("DEVICE_NOT_FOUND"));
  if(!d.isTrusted())throw new IllegalArgumentException("DEVICE_NOT_TRUSTED");
  String next=randomToken();s.setRefreshToken(hash(next),now.plusSeconds(refreshExpirySeconds));s.touch();sessions.save(s);return new IssuedSession(s,next);
 }
 @Transactional(readOnly=true) public boolean active(String reference){return reference!=null&&!reference.isBlank()&&sessions.findBySessionReference(reference).map(s->"ACTIVE".equals(s.getStatus())&&!s.getExpiresAt().isBefore(OffsetDateTime.now(ZoneOffset.UTC))).orElse(false);}
 private String randomToken(){byte[] b=new byte[48];random.nextBytes(b);return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
 private String hash(String value){try{var md=java.security.MessageDigest.getInstance("SHA-256");return java.util.HexFormat.of().formatHex(md.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 public record IssuedSession(Session session,String refreshToken){}
 @Transactional public void revoke(String reference){sessions.findBySessionReference(reference).ifPresent(s->{s.revoke();sessions.save(s);});}
}
