package zw.epay.core.service;
import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.domain.*; import zw.epay.core.repository.*; import java.security.SecureRandom; import java.time.*; import java.util.*;
@Service public class SessionService {
 private final SessionRepository sessions; private final DeviceRepository devices; private final long expirySeconds; private final SecureRandom random=new SecureRandom();
 public SessionService(SessionRepository sessions,DeviceRepository devices,@Value("$"+"{epay.jwt.expiration-seconds:3600}") long expirySeconds){this.sessions=sessions;this.devices=devices;this.expirySeconds=expirySeconds;}
 @Transactional public Device ensureDevice(UUID userId,String identifier,String fingerprint,String platform,String model,String osVersion,String appVersion){
  if(identifier==null||identifier.isBlank())throw new IllegalArgumentException("DEVICE_IDENTIFIER_REQUIRED");
  var d=devices.findByUserIdAndDeviceIdentifier(userId,identifier).orElseGet(()->devices.save(new Device(userId,identifier,fingerprint,platform,model,osVersion,appVersion)));
  d.touch(); return devices.save(d);
 }
 @Transactional public Session create(UUID userId,String identifier,String fingerprint,String platform,String model,String osVersion,String appVersion){
  var d=ensureDevice(userId,identifier,fingerprint,platform,model,osVersion,appVersion);
  if(!d.isTrusted())throw new IllegalArgumentException("DEVICE_NOT_TRUSTED");
  byte[] b=new byte[24];random.nextBytes(b);String ref="SES-"+Base64.getUrlEncoder().withoutPadding().encodeToString(b);
  return sessions.save(new Session(userId,d.getId(),ref,OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(expirySeconds)));
 }
 @Transactional(readOnly=true) public boolean active(String reference){return reference!=null&&!reference.isBlank()&&sessions.findBySessionReference(reference).map(s->"ACTIVE".equals(s.getStatus())&&!s.getExpiresAt().isBefore(OffsetDateTime.now(ZoneOffset.UTC))).orElse(false);}
 @Transactional public void revoke(String reference){sessions.findBySessionReference(reference).ifPresent(s->{s.revoke();sessions.save(s);});}
}
