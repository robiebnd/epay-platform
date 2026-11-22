package zw.epay.core.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import zw.epay.core.config.ApiVersion;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Echoes the API version that served the request and rejects malformed version headers early. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ApiVersionHeaderFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requested = request.getHeader(ApiVersion.HEADER);
        String served;
        if (requested == null || requested.isBlank()) {
            served = "legacy";
        } else {
            try {
                served = LocalDate.parse(requested.trim()).toString();
            } catch (DateTimeParseException e) {
                response.setStatus(400);
                response.setContentType("application/problem+json");
                response.getWriter().write("{\"type\":\"https://docs.epay.co.zw/errors/invalid_api_version\","
                        + "\"title\":\"Invalid API version\",\"status\":400,\"code\":\"INVALID_API_VERSION\","
                        + "\"detail\":\"E-Pay-Version must be a date such as " + ApiVersion.LATEST + "\"}");
                return;
            }
        }
        response.setHeader(ApiVersion.HEADER, served);
        response.setHeader("E-Pay-Latest-Version", ApiVersion.LATEST.toString());
        chain.doFilter(request, response);
    }
}
