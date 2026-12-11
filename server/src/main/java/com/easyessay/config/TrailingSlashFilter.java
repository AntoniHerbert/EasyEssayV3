package com.easyessay.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TrailingSlashFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/api/") && uri.length() > "/api/".length() && uri.endsWith("/")) {
            chain.doFilter(new StrippedRequest(request), response);
            return;
        }
        chain.doFilter(request, response);
    }

    private static final class StrippedRequest extends HttpServletRequestWrapper {
        StrippedRequest(HttpServletRequest request) { super(request); }

        private static String strip(String s) {
            return (s != null && s.length() > 1 && s.endsWith("/")) ? s.substring(0, s.length() - 1) : s;
        }

        @Override public String getRequestURI() { return strip(super.getRequestURI()); }

        @Override public String getServletPath() { return strip(super.getServletPath()); }

        @Override public StringBuffer getRequestURL() {
            StringBuffer url = super.getRequestURL();
            if (url != null && url.length() > 1 && url.charAt(url.length() - 1) == '/') url.setLength(url.length() - 1);
            return url;
        }
    }
}
