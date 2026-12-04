package com.kdt.fridge.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

/**
 * 카카오 로그인 state를 발급하고 한 번만 쓰게 한다.
 *
 * auth:oauth-state:{state} → "kakao" (TTL: 로그인 시작부터 콜백까지 허용하는 시간)
 *
 * 같은 값을 HttpOnly 쿠키로도 내려서, 콜백을 처리할 때 "이 브라우저에서 시작한 로그인인지"(쿠키 일치),
 * "만료되지 않았는지"(TTL), "처음 쓰는지"(GETDEL)를 모두 확인한다.
 */
@Component
@RequiredArgsConstructor
public class OAuthStateStore {

    private static final String STATE_KEY = "auth:oauth-state:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;

    public String issue(String provider, Duration ttl) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        redisTemplate.opsForValue().set(STATE_KEY + state, provider, ttl);
        return state;
    }

    // 꺼내면서 지운다. 만료됐거나 이미 쓴 state면 false
    public boolean consume(String state, String provider) {
        if (state == null || state.isBlank()) {
            return false;
        }
        String stored = redisTemplate.opsForValue().getAndDelete(STATE_KEY + state);
        return provider.equals(stored);
    }
}