package org.example.e2eencryptedmediaserv.server.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A small in-process guard for password guessing. Production deployments with
 * multiple replicas should additionally enforce the same limit at the proxy/WAF.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final int MAX_ATTEMPTS = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final ConcurrentHashMap<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equalsIgnoreCase(request.getMethod())
                && ("/api/v1/auth/login".equals(request.getRequestURI())
                || "/api/v1/auth/register".equals(request.getRequestURI())));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String client = request.getRemoteAddr();
        Instant now = Instant.now();
        AttemptWindow window = attempts.compute(client, (ignored, previous) -> {
            if (previous == null || now.isAfter(previous.startedAt.plus(WINDOW))) {
                return new AttemptWindow(now, 1);
            }
            return new AttemptWindow(previous.startedAt, previous.count + 1);
        });

        if (window.count > MAX_ATTEMPTS) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many authentication attempts. Try again later.\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private record AttemptWindow(Instant startedAt, int count) {}
}
