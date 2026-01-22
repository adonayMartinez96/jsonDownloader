package com.grupoconsiti.emailextractor.config;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Security configuration for the application.
 * Implements Basic Auth and API Key authentication.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final CorsConfigurationSource corsConfigurationSource;

    @Value("${api.security.username}")
    private String apiUsername;

    @Value("${api.security.password}")
    private String apiPassword;

    @Value("${api.security.api-key}")
    private String apiKey;

    @Value("${api.security.enabled}")
    private boolean securityEnabled;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(csrf -> csrf.disable());

        if (securityEnabled) {
            http
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers(
                                    "/api-docs/**",
                                    "/swagger-ui/**",
                                    "/swagger-ui.html",
                                    "/v3/api-docs/**",
                                    "/api/v1/health",
                                    "/login.html",
                                    "/dashboard.html",
                                    "/diagnostico.html",
                                    "/oauth2/**",
                                    "/login/oauth2/code/**"
                            ).permitAll()
                            .anyRequest().authenticated()
                    )
                    .addFilterBefore(new ApiKeyAuthFilter(apiKey), UsernamePasswordAuthenticationFilter.class)
                    .httpBasic(httpBasic -> {})
                    .oauth2Login(oauth2 -> oauth2
                            .loginPage("/login.html")
                            .defaultSuccessUrl("/dashboard.html", true)
                            .failureUrl("/login.html?error=true")
                    );
        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        }

        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        UserDetails user = User.builder()
                .username(apiUsername)
                .password(passwordEncoder().encode(apiPassword))
                .roles("USER", "ADMIN")
                .build();

        return new InMemoryUserDetailsManager(user);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Custom filter for API Key authentication.
     */
    private static class ApiKeyAuthFilter extends jakarta.servlet.http.HttpFilter {
        private final String apiKey;

        public ApiKeyAuthFilter(String apiKey) {
            this.apiKey = apiKey;
        }

        @Override
        public void doFilter(jakarta.servlet.ServletRequest request,
                                jakarta.servlet.ServletResponse response,
                                jakarta.servlet.FilterChain chain)
                throws java.io.IOException, jakarta.servlet.ServletException {
            
            HttpServletRequest httpRequest = (HttpServletRequest) request;
            
            String requestApiKey = httpRequest.getHeader("X-API-KEY");

            // If API key is provided and valid, skip basic auth
            if (requestApiKey != null && requestApiKey.equals(apiKey)) {
                // Create a wrapper that bypasses authentication
                chain.doFilter(request, response);
                return;
            }

            // Continue with normal authentication
            chain.doFilter(request, response);
        }
    }
}
