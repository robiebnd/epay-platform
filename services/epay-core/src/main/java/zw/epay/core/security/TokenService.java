package zw.epay.core.security;
import io.jsonwebtoken.*; import io.jsonwebtoken.security.Keys; import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets; import java.security.Key; import java.util.Date;
@Service public class TokenService {
 private final Key key; private final long seconds;
 public TokenService(@Value("${epay.jwt.secret}") String secret,@Value("${epay.jwt.expiration-seconds:3600}") long seconds){if(secret.length()<32)throw new IllegalArgumentException("EPAY_JWT_SECRET must be at least 32 characters");key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));this.seconds=seconds;}
 public String issue(String userNumber){Date now=new Date();return Jwts.builder().subject(userNumber).issuedAt(now).expiration(new Date(now.getTime()+seconds*1000)).signWith(key).compact();}
 public String subject(String token){return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject();}
}
