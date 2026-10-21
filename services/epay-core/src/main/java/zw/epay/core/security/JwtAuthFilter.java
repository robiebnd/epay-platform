package zw.epay.core.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import zw.epay.core.domain.IdentityUser;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.SessionService;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final TokenService tokens;
    private final SessionService sessions;
    private final UserRepository users;

    public JwtAuthFilter(TokenService tokens, SessionService sessions, UserRepository users) {
        this.tokens = tokens;
        this.sessions = sessions;
        this.users = users;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.equals("/api/v1/auth/register")
                || path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/auth/device/verify")
                || path.equals("/api/v1/auth/refresh")
                || path.equals("/api/v1/auth/logout")
                || path.startsWith("/api/v1/auth/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            try {
                String token = header.substring(7);
                String subject = tokens.subject(token);
                String session = tokens.sessionReference(token);

                if (!sessions.active(session)) {
                    throw new IllegalArgumentException("SESSION_REVOKED");
                }

                IdentityUser user = users.findByUserNumber(subject)
                        .filter(candidate -> "ACTIVE".equalsIgnoreCase(candidate.getStatus()))
                        .orElseThrow(() -> new IllegalArgumentException("USER_INACTIVE_OR_NOT_FOUND"));

                String role = user.getUserType().trim().toUpperCase(Locale.ROOT);
                if (!role.matches("[A-Z][A-Z0-9_]{0,29}")) {
                    throw new IllegalArgumentException("INVALID_USER_ROLE");
                }

                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(
                                subject,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }

        chain.doFilter(request, response);
    }
}
