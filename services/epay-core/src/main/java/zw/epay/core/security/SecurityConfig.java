package zw.epay.core.security;

import jakarta.servlet.DispatcherType;
import org.springframework.core.annotation.Order;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * JwtAuthFilter is a Spring bean, so Spring Boot would also register it as a plain servlet
     * filter that runs before (and outside) the Spring Security chain. It must only run inside the
     * security chain, where it is added explicitly below.
     */
    @Bean
    FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterServletRegistration(JwtAuthFilter filter) {
        FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /**
     * Authentication endpoints are completely outside the JWT/security chain.
     * This prevents an anonymous login/register request from ever reaching
     * authentication/authorization filters and eliminates the recurring 403.
     */
    @Bean
    @Order(1)
    SecurityFilterChain authenticationSecurityChain(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/api/v1/auth/**")
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .anyRequest().permitAll())
                .build();
    }

    /**
     * All non-authentication API endpoints require a valid active JWT session.
     */
    @Bean
    @Order(2)
    SecurityFilterChain apiSecurityChain(HttpSecurity http, JwtAuthFilter jwt) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request,response,ex) -> writeProblem(request, response, 401, "UNAUTHORIZED"))
                        .accessDeniedHandler((request,response,ex) -> writeProblem(request, response, 403, "FORBIDDEN"))
                )
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        // Keep public auth routes explicitly accessible even if future matcher ordering changes.
                        .requestMatchers("/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/**").permitAll()
                        // Settlement creates and finalizes financial batches; customers must never access it.
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/settlement/**").hasAnyRole("ADMIN", "OPERATIONS")
                        // Provider configuration and risk decisions are privileged operational functions.
                        .requestMatchers("/api/v1/providers").hasAnyRole("ADMIN", "OPERATIONS")
                        .requestMatchers("/api/v1/providers/transactions").hasAnyRole("ADMIN", "OPERATIONS")
                        .requestMatchers("/api/v1/risk/**").hasAnyRole("ADMIN", "RISK", "OPERATIONS")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /** Security errors use the same RFC 9457 problem format as the rest of the API. */
    static void writeProblem(jakarta.servlet.http.HttpServletRequest request,
                             jakarta.servlet.http.HttpServletResponse response,
                             int status, String code) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        String requestId = zw.epay.core.web.RequestIdFilter.current(request);
        String title = "UNAUTHORIZED".equals(code) ? "Unauthorized" : "Forbidden";
        response.getWriter().write("{\"type\":\"https://docs.epay.co.zw/errors/" + code.toLowerCase()
                + "\",\"title\":\"" + title + "\",\"status\":" + status + ",\"code\":\"" + code
                + "\",\"request_id\":" + (requestId == null ? "null" : "\"" + requestId + "\"")
                + ",\"error\":\"" + code + "\"}");
    }
}
