package com.kdt.fridge.global.config;

import com.kdt.fridge.global.security.JwtAuthenticationEntryPoint;
import com.kdt.fridge.global.security.JwtAuthenticationFilter;
import com.kdt.fridge.global.security.JwtProvider;
import com.kdt.fridge.global.security.RedisTokenStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] SWAGGER_PATHS = {"/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"};

    private final JwtProvider jwtProvider;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final RedisTokenStore redisTokenStore;
    // 배포 환경에서는 SWAGGER_ENABLED=false로 문서 자체를 끄고, 경로도 인증 없이는 열지 않는다.
    private final boolean swaggerEnabled;

    public SecurityConfig(JwtProvider jwtProvider,
                          JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
                          RedisTokenStore redisTokenStore,
                          @Value("${springdoc.swagger-ui.enabled:true}") boolean swaggerEnabled) {
        this.jwtProvider = jwtProvider;
        this.jwtAuthenticationEntryPoint = jwtAuthenticationEntryPoint;
        this.redisTokenStore = redisTokenStore;
        this.swaggerEnabled = swaggerEnabled;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/api/v1/auth/signup", "/api/v1/auth/login", "/api/v1/auth/kakao",
                            "/api/v1/auth/kakao/authorize-url", "/api/v1/auth/reissue").permitAll();
                    // Swagger 경로는 문서가 켜져 있을 때(로컬·개발)만 허용
                    if (swaggerEnabled) {
                        auth.requestMatchers(SWAGGER_PATHS).permitAll();
                    }
                    auth.requestMatchers("/error").permitAll();
                    auth.requestMatchers("/actuator/health", "/actuator/prometheus").permitAll();
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                )
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider, redisTokenStore),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}