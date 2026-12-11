package com.easyessay.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class RateLimitFilter extends OncePerRequestFilter {

    private final IpRateLimiter limiter;
    private final String message;
    private final boolean essayCreateOnly;

    private RateLimitFilter(IpRateLimiter limiter, String message, boolean essayCreateOnly) {
        this.limiter = limiter;
        this.message = message;
        this.essayCreateOnly = essayCreateOnly;
    }

    public static RateLimitFilter api() {
        return new RateLimitFilter(new IpRateLimiter(100.0 / 60.0, 100),
                "Muitas requisições. Acalme-se.", false);
    }

    public static RateLimitFilter createEssay() {
        return new RateLimitFilter(new IpRateLimiter(5.0 / (15 * 60.0), 5),
                "Você está criando muitas redações. Tente novamente mais tarde.", true);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!essayCreateOnly) return false;
        String uri = request.getRequestURI();
        return !("POST".equals(request.getMethod()) && ("/api/essays".equals(uri) || "/api/essays/".equals(uri)));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!limiter.allow(clientIp(request))) {
            response.setStatus(429);
            response.setContentType("application/json; charset=utf-8");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"message\":\"" + message + "\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private static final List<String> REMOTE_IP_HEADERS = List.of("X-Forwarded-For", "X-Real-IP");
    private static final Pattern IPV4 = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");
    private static final Pattern IPV6_CHARS = Pattern.compile("^[0-9A-Fa-f:.]+$");

    static String clientIp(HttpServletRequest request) {
        String remoteIp = request.getRemoteAddr();
        if (!isValidIp(remoteIp)) return "";
        if (isTrustedProxy(remoteIp)) {
            for (String header : REMOTE_IP_HEADERS) {
                String ip = validateHeader(request.getHeader(header));
                if (ip != null) return ip;
            }
        }
        return remoteIp;
    }

    private static String validateHeader(String header) {
        if (header == null || header.isEmpty()) return null;
        String[] items = header.split(",", -1);
        for (int i = items.length - 1; i >= 0; i--) {
            String ip = items[i].trim();
            if (!isValidIp(ip)) return null;
            if (i == 0 || !isTrustedProxy(ip)) return ip;
        }
        return null;
    }

    private static boolean isTrustedProxy(String ip) {
        return "127.0.0.1".equals(ip);
    }

    private static boolean isValidIp(String ip) {
        if (ip == null || ip.isEmpty()) return false;
        if (IPV4.matcher(ip).matches()) return true;
        return ip.indexOf(':') >= 0 && IPV6_CHARS.matcher(ip).matches();
    }

    static final class IpRateLimiter {
        private final double ratePerSecond;
        private final int burst;
        private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

        IpRateLimiter(double ratePerSecond, int burst) {
            this.ratePerSecond = ratePerSecond;
            this.burst = burst;
        }

        boolean allow(String ip) {
            return buckets.computeIfAbsent(ip, k -> new Bucket(burst)).allow(ratePerSecond, burst);
        }
    }

    private static final class Bucket {
        private double tokens;
        private long lastNanos;

        Bucket(int burst) {
            this.tokens = burst;
            this.lastNanos = System.nanoTime();
        }

        synchronized boolean allow(double ratePerSecond, int burst) {
            long now = System.nanoTime();
            double elapsedSec = (now - lastNanos) / 1_000_000_000.0;
            lastNanos = now;
            tokens = Math.min(burst, tokens + elapsedSec * ratePerSecond);
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return true;
            }
            return false;
        }
    }
}
