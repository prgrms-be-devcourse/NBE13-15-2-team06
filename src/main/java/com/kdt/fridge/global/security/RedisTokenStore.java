package com.kdt.fridge.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * 로그인 세션을 Redis에 저장한다. 날아가도 다시 로그인하면 되는 데이터만 둔다.
 *
 * auth:session:{sessionId}     → 현재 유효한 Refresh Token의 id (TTL: Refresh Token 유효 기간)
 * auth:user-sessions:{userId}  → 그 회원의 세션 id 목록(Set)     (비밀번호 변경 시 전체 로그아웃용)
 *
 * 세션 키가 있는 동안만 그 세션의 Access Token이 통과한다(JwtAuthenticationFilter).
 * 그래서 세션을 지우면 그 세션으로 발급된 Access Token도 만료 전이라도 바로 막힌다.
 */
@Component
@RequiredArgsConstructor
public class RedisTokenStore {

    private static final String SESSION_KEY = "auth:session:";
    private static final String USER_SESSIONS_KEY = "auth:user-sessions:";

    /**
     * 비교·교체·만료 연장을 한 번에 처리한다. Redis는 스크립트를 실행하는 동안 다른 명령을 끼워 넣지 않으므로
     * 검증과 교체 사이에 세션 값이 바뀌는 일이 없다.
     *
     * KEYS[1] 세션 키, KEYS[2] 회원별 세션 목록 키
     * ARGV[1] 요청에 들어온 Refresh Token id, ARGV[2] 새 id, ARGV[3] 세션 id, ARGV[4] TTL(ms)
     */
    private static final RedisScript<String> ROTATE_SCRIPT = new DefaultRedisScript<>("""
            local current = redis.call('GET', KEYS[1])
            if not current then
              return 'SESSION_NOT_FOUND'
            end
            if current ~= ARGV[1] then
              redis.call('DEL', KEYS[1])
              redis.call('SREM', KEYS[2], ARGV[3])
              return 'REUSED'
            end
            redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[4])
            redis.call('PEXPIRE', KEYS[2], ARGV[4])
            return 'ROTATED'
            """, String.class);

    private final StringRedisTemplate redisTemplate;

    public void saveSession(Long userId, String sessionId, String refreshTokenId, Duration ttl) {
        redisTemplate.opsForValue().set(SESSION_KEY + sessionId, refreshTokenId, ttl);

        String userSessionsKey = USER_SESSIONS_KEY + userId;
        redisTemplate.opsForSet().add(userSessionsKey, sessionId);
        redisTemplate.expire(userSessionsKey, ttl);
    }

    // 로그아웃·비밀번호 변경·재사용 감지로 지워진 세션이면 false
    public boolean isSessionActive(String sessionId) {
        if (sessionId == null) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(SESSION_KEY + sessionId));
    }

    /**
     * 요청에 들어온 Refresh Token id가 저장된 값과 같을 때만 새 id로 바꾼다.
     * 다르면 이미 교체된 토큰이 다시 쓰인 것이므로 같은 스크립트 안에서 세션을 지운다.
     */
    public RotationResult rotate(Long userId, String sessionId,
                                 String presentedRefreshTokenId, String newRefreshTokenId, Duration ttl) {
        String result = redisTemplate.execute(
                ROTATE_SCRIPT,
                List.of(SESSION_KEY + sessionId, USER_SESSIONS_KEY + userId),
                presentedRefreshTokenId,
                newRefreshTokenId,
                sessionId,
                String.valueOf(ttl.toMillis())
        );
        return RotationResult.valueOf(result);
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
}