package com.kdt.fridge.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;

/**
 * Access Token과 Refresh Token을 만들고 검증한다.
 *
 * 두 토큰 모두 sid(세션 id) 클레임을 가진다. 세션은 "한 기기에서의 로그인 한 번"이고,
 * Redis에 세션별 Refresh Token이 저장된다. 로그아웃할 때 Access Token의 sid로
 * 지금 기기의 Refresh Token만 골라 지울 수 있다.
 */
@Component
public class JwtProvider {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_SESSION_ID = "sid";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long accessTokenExpiration;
    private final long refreshTokenExpiration;

    public JwtProvider(@Value("${jwt.secret}") String secret,
                       @Value("${jwt.access-token-expiration}") long accessTokenExpiration,
                       @Value("${jwt.refresh-token-expiration}") long refreshTokenExpiration) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    // jti는 Access Token마다 새로 만든다. 로그아웃 시 블랙리스트 키로 쓴다.
    public String createAccessToken(Long userId, String sessionId) {
        Date now = new Date();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .claim(CLAIM_SESSION_ID, sessionId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessTokenExpiration))
                .signWith(key)
                .compact();
    }

    // jti(refreshTokenId)는 Redis에 저장된 값과 비교해서, 이미 교체된 토큰의 재사용을 잡아낸다.
    public String createRefreshToken(Long userId, String sessionId, String refreshTokenId) {
        Date now = new Date();
        return Jwts.builder()
                .id(refreshTokenId)
                .subject(String.valueOf(userId))
                .claim(CLAIM_TYPE, TYPE_REFRESH)
                .claim(CLAIM_SESSION_ID, sessionId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + refreshTokenExpiration))
                .signWith(key)
                .compact();
    }

    // 서명이 틀리거나, 만료됐거나, Refresh Token을 Access Token 자리에 넣으면 JwtException
    public Claims parseAccessToken(String token) {
        return parse(token, TYPE_ACCESS);
    }

    public Claims parseRefreshToken(String token) {
        return parse(token, TYPE_REFRESH);
    }

    private Claims parse(String token, String expectedType) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (!expectedType.equals(claims.get(CLAIM_TYPE, String.class))) {
            throw new JwtException("토큰 종류가 올바르지 않습니다. 기대값: " + expectedType);
        }
        return claims;
    }

    public Long getUserId(Claims claims) {
        return Long.valueOf(claims.getSubject());
    }

    public String getSessionId(Claims claims) {
        return claims.get(CLAIM_SESSION_ID, String.class);
    }

    // 토큰이 만료되기까지 남은 시간. 블랙리스트 TTL로 쓴다.
    public Duration getRemainingTime(Claims claims) {
        long remaining = claims.getExpiration().getTime() - System.currentTimeMillis();
        return Duration.ofMillis(Math.max(remaining, 0));
    }

    public long getAccessTokenExpirationSeconds() {
        return accessTokenExpiration / 1000;
    }

    public Duration getRefreshTokenTtl() {
        return Duration.ofMillis(refreshTokenExpiration);
    }

    // "Bearer xxx" 헤더에서 토큰만 꺼낸다. 형식이 아니면 null
    public static String resolveToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return null;
        }
        return authorizationHeader.substring(BEARER_PREFIX.length());
    }
}