package com.oigit.admin.iam.infra.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oigit.admin.iam.app.AuthenticationOptions;
import com.oigit.admin.iam.infra.security.JwtAuthenticationFilter;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.validation.annotation.Validated;

@Configuration
@EnableConfigurationProperties({IamProperties.class, ClientIpProperties.class})
@Validated
public class IamSecurityConfig {

    private static final String[] PUBLIC_PATHS = {
        "/api/iam/auth/login",
        "/api/iam/auth/refresh",
        "/actuator/health",
        "/actuator/info",
        "/v3/api-docs",
        "/v3/api-docs/**",
        "/swagger-ui/**",
        "/doc.html",
        "/webjars/**",
        "/favicon.ico",
        "/local-files/**",
        "/api/test/**",
        "/test/**"
    };

    @Bean
    public SecurityFilterChain iamSecurityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            ObjectMapper objectMapper)
            throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                                        .permitAll()
                                        .requestMatchers(PUBLIC_PATHS)
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .exceptionHandling(
                        ex ->
                                ex.authenticationEntryPoint(
                                                (request, response, authException) ->
                                                        com.oigit.admin.iam.infra.security
                                                                .IamAccessDeniedHandler
                                                                .writeUnauthorized(
                                                                        objectMapper, response))
                                        .accessDeniedHandler(
                                                (request, response, accessDeniedException) ->
                                                        com.oigit.admin.iam.infra.security
                                                                .IamAccessDeniedHandler
                                                                .writeForbidden(
                                                                        objectMapper, response)))
                .addFilterBefore(
                        jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationOptions authenticationOptions(IamProperties properties, Environment environment) {
        String[] profiles = environment.getActiveProfiles();
        boolean devOnly = profiles.length == 1 && "dev".equals(profiles[0]);
        return new AuthenticationOptions(
                properties.getRefreshTokenTtlDays(),
                properties.getFailureDelayMillis(),
                !devOnly || properties.isEnforcePasswordChange());
    }

    @Bean
    public UserDetailsService iamUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException(username);
        };
    }
}
