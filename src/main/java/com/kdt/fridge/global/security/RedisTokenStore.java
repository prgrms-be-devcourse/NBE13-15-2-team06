package com.kdt.fridge.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;

/**
 * 인증 관련 데이터를 Redis에 저장한다. 날아가도 다시 로그인하면 되는 데이터만 둔다.
 *
 * auth:session:{sessionId}      → 현재 유효한 Refresh Token의 id   (TTL: Refresh Token 유효 기간)
 * auth:user-sessions:{userId}   → 그 회원의 세션 id 목록(Set)       (비밀번호 변경 시 전체 로그아웃용)
 * auth:blacklist:{accessTokenId} → 로그아웃한 Access Token        (TTL: 토큰의 남은 유효 시간)
 */
@Component
@RequiredArgsConstructor
public class RedisTokenStore {

    private static final String SESSION_KEY = "auth:session:";
    private static final String USER_SESSIONS_KEY = "auth:user-sessions:";
    private static final String BLACKLIST_KEY = "auth:blacklist:";

    private final StringRedisTemplate redisTemplate;

    public void saveSession(Long userId, String sessionId, String refreshTokenId, Duration ttl) {
        redisTemplate.opsForValue().set(SESSION_KEY + sessionId, refreshTokenId, ttl);

        String userSessionsKey = USER_SESSIONS_KEY + userId;
        redisTemplate.opsForSet().add(userSessionsKey, sessionId);
        redisTemplate.expire(userSessionsKey, ttl);
    }

    /**
     * 세션의 Refresh Token id를 새 값으로 바꾸고, 바꾸기 전 값을 돌려준다.
     * 읽기와 쓰기를 GETSET 한 번으로 처리해서, 같은 토큰으로 동시에 재발급해도 한 요청만 이전 값을 맞힌다.
     * 세션이 없으면(만료·로그아웃) null.
     */
    public String rotate(Long userId, String sessionId, String newRefreshTokenId, Duration ttl) {
        String sessionKey = SESSION_KEY + sessionId;
        String previous = redisTemplate.opsForValue().getAndSet(sessionKey, newRefreshTokenId);

        if (previous == null) {
            // 없는 세션에 GETSET을 하면 키가 새로 생기므로 바로 지운다.
            redisTemplate.delete(sessionKey);
            return null;
        }

        redisTemplate.expire(sessionKey, ttl);
        redisTemplate.expire(USER_SESSIONS_KEY + userId, ttl);
        return previous;
    }

    public void removeSession(Long userId, String sessionId) {
        redisTemplate.delete(SESSION_KEY + sessionId);
        redisTemplate.opsForSet().remove(USER_SESSIONS_KEY + userId, sessionId);
    }

    public void removeAllSessions(Long userId) {
        String userSessionsKey = USER_SESSIONS_KEY + userId;
        Set<String> sessionIds = redisTemplate.opsForSet().members(userSessionsKey);

        if (sessionIds != null) {
            sessionIds.forEach(sessionId -> redisTemplate.delete(SESSION_KEY + sessionId));
        }
        redisTemplate.delete(userSessionsKey);
    }

    public void blacklist(String accessTokenId, Duration remainingTime) {
        if (remainingTime.isZero() || remainingTime.isNegative()) {
            return; // 이미 만료된 토큰은 막을 필요가 없다.
        }
        redisTemplate.opsForValue().set(BLACKLIST_KEY + accessTokenId, "logout", remainingTime);
    }

    public boolean isBlacklisted(String accessTokenId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_KEY + accessTokenId));
    }
}