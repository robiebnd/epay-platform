package zw.epay.core.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.core.context.SecurityContextHolder;
import zw.epay.core.domain.IdentityUser;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.SessionService;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthFilterTest {

    private final TokenService tokens = mock(TokenService.class);
    private final SessionService sessions = mock(SessionService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final JwtAuthFilter filter = new JwtAuthFilter(tokens, sessions, users);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authorityComesFromPersistedUserTypeRatherThanTokenClaims() throws Exception {
        when(tokens.subject("valid-token")).thenReturn("USR-100");
        when(tokens.sessionReference("valid-token")).thenReturn("SES-100");
        when(sessions.active("SES-100")).thenReturn(true);
        when(users.findByUserNumber("USR-100"))
                .thenReturn(Optional.of(new IdentityUser("USR-100", "ADMIN", "ACTIVE")));

        var request = authorizedRequest("valid-token");
        var response = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertEquals("USR-100", authentication.getPrincipal());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
    }

    @Test
    void inactiveIdentityDoesNotReceiveAuthentication() throws Exception {
        when(tokens.subject("valid-token")).thenReturn("USR-101");
        when(tokens.sessionReference("valid-token")).thenReturn("SES-101");
        when(sessions.active("SES-101")).thenReturn(true);
        when(users.findByUserNumber("USR-101"))
                .thenReturn(Optional.of(new IdentityUser("USR-101", "ADMIN", "SUSPENDED")));

        filter.doFilter(authorizedRequest("valid-token"), new MockHttpServletResponse(),
                new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void revokedSessionDoesNotReceiveAuthentication() throws Exception {
        when(tokens.subject("valid-token")).thenReturn("USR-102");
        when(tokens.sessionReference("valid-token")).thenReturn("SES-102");
        when(sessions.active("SES-102")).thenReturn(false);

        filter.doFilter(authorizedRequest("valid-token"), new MockHttpServletResponse(),
                new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(users);
    }

    private MockHttpServletRequest authorizedRequest(String token) {
        var request = new MockHttpServletRequest("GET", "/api/v1/admin/overview");
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
