package zw.epay.core.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class TokenService {
    private final SecretKey key;
    private final long seconds;

    public TokenService(
            @Value("${epay.jwt.secret}") String secret,
            @Value("${epay.jwt.access-expiration-seconds:900}") long seconds) {
        if (secret.length() < 32) {
            throw new IllegalArgumentException("EPAY_JWT_SECRET must be at least 32 characters");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.seconds = seconds;
    }

    public String issue(String userNumber, String sessionReference) {
        Date now = new Date();
        return Jwts.builder()
                .subject(userNumber)
                .claim("sid", sessionReference)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + seconds * 1000))
                .signWith(key)
                .compact();
    }

    public String subject(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    public String sessionReference(String token) {
        Object sid = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get("sid");
        if (sid == null || sid.toString().isBlank()) {
            throw new IllegalArgumentException("SESSION_REFERENCE_MISSING");
        }
        return sid.toString();
    }
    public String sessionReference(String token) { Object value = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().get("sid"); return value == null ? null : value.toString(); }
}
