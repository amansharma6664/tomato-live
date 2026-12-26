package com.tomato.live.common;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Fixed one-minute window, only on login/register and AI support. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final Map<String, Integer> hits = new ConcurrentHashMap<>();
    private long minute;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        int limit = path.startsWith("/api/auth/") ? 20 : path.equals("/api/support/ask") ? 10 : 0;
        if (limit > 0) {
            String caller = path.startsWith("/api/auth/") ? req.getRemoteAddr()
                    : String.valueOf(req.getHeader("Authorization"));
            if (count(path + "|" + caller) > limit) {
                res.setStatus(429);
                res.setHeader("Retry-After", "60");
                res.setContentType("application/json");
                res.getWriter().write("{\"error\":{\"code\":\"RATE_LIMITED\","
                        + "\"message\":\"Too many requests, retry in a minute\",\"details\":{}}}");
                return;
            }
        }
        chain.doFilter(req, res);
    }

    private synchronized int count(String key) {
        long now = System.currentTimeMillis() / 60_000;
        if (now != minute) {
            minute = now;
            hits.clear();
        }
        return hits.merge(key, 1, Integer::sum);
    }
}
