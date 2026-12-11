package com.easyessay.config;

import com.easyessay.security.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.XXssProtectionHeaderWriter;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final CorsConfigurationSource corsConfigurationSource;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/health").permitAll()
                        .requestMatchers("/ws").permitAll()
                        .requestMatchers("/api/auth/signup", "/api/auth/login", "/api/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/communities", "/api/communities/",
                                "/api/communities/{id}",
                                "/api/communities/{id}/members",
                                "/api/communities/{id}/topics").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/topics/{id}", "/api/topics/{id}/submissions").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/explore/saved").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/explore", "/api/explore/", "/api/explore/{id}").permitAll()
                        .requestMatchers("/assets/**", "/index.html", "/favicon.ico", "/*.js", "/*.css", "/*.png", "/*.svg", "/*.ico").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll()
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            boolean hadToken = Boolean.TRUE.equals(request.getAttribute(JwtAuthFilter.INVALID_TOKEN_ATTR));
                            String msg = hadToken ? "Sessão inválida ou expirada" : "Não autorizado";
                            response.setStatus(401);
                            response.setContentType("application/json; charset=utf-8");
                            response.setCharacterEncoding("UTF-8");
                            response.getWriter().write("{\"error\":\"" + msg + "\"}");
                        })
                );

        http.headers(headers -> headers
                .contentTypeOptions(cto -> {})
                .frameOptions(fo -> fo.deny())
                .xssProtection(xss -> xss.headerValue(
                        XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK))
                .cacheControl(cc -> cc.disable())
                .httpStrictTransportSecurity(hsts -> hsts.disable())
        );

        http.addFilterAfter(RateLimitFilter.api(), CorsFilter.class);
        http.addFilterAfter(RateLimitFilter.createEssay(), AuthorizationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new ScryptPasswordEncoder();
    }
}
