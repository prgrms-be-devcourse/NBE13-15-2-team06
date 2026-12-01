package com.kdt.fridge.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;
    private final RedisTokenStore tokenStore;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = JwtProvider.resolveToken(request.getHeader("Authorization"));

        if (token != null) {
            try {
                Claims claims = jwtProvider.parseAccessToken(token);

                if (tokenStore.isBlacklisted(claims.getId())) {
                    log.debug("로그아웃된 Access Token으로 요청: userId={}", claims.getSubject());
                    SecurityContextHolder.clearContext();
                } else {
                    // 다른 도메인 컨트롤러는 @AuthenticationPrincipal Long userId로 받으므로 principal은 그대로 회원 id
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(jwtProvider.getUserId(claims), null, List.of());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException e) {
                log.warn("JWT 검증 실패: {}", e.getMessage());
                SecurityContextHolder.clearContext();
            } catch (DataAccessException e) {
                // Redis가 꺼져 있으면 블랙리스트를 확인할 수 없으므로 인증하지 않는다(401).
                log.error("Redis에 연결할 수 없어 인증을 처리하지 못했습니다: {}", e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }
}