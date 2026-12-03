package com.kdt.fridge.global.security;

import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * 로그인·회원가입 시도 횟수를 Redis에 세서 제한한다.
 *
 * auth:login-fail:account:{email} → 계정별 실패 횟수 (TTL: 제한 시간)
 * auth:login-fail:ip:{ip}         → IP별 실패 횟수
 * auth:signup:ip:{ip}             → IP별 가입 시도 횟수
 *
 * 계정 키는 가입 여부와 상관없이 입력한 이메일로 센다. 그래서 없는 이메일이든 있는 이메일이든
 * 같은 횟수에서 같은 응답(429)으로 막혀서, 차단 여부로 가입 여부를 알아낼 수 없다.
 */
@Component
public class LoginAttemptLimiter {

    private static final String ACCOUNT_FAIL_KEY = "auth:login-fail:account:";
    private static final String IP_FAIL_KEY = "auth:login-fail:ip:";
    private static final String SIGNUP_IP_KEY = "auth:signup:ip:";

    // 처음 올릴 때만 만료 시간을 건다. 시도할 때마다 만료가 늘어나지 않도록(고정 창).
    private static final RedisScript<Long> INCREMENT_SCRIPT = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
              redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return count
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final int maxFailuresPerAccount;
    private final int maxFailuresPerIp;
    private final Duration loginWindow;
    private final int maxSignupsPerIp;
    private final Duration signupWindow;

    public LoginAttemptLimiter(StringRedisTemplate redisTemplate,
                               @Value("${auth.login-limit.max-failures-per-account:5}") int maxFailuresPerAccount,
                               @Value("${auth.login-limit.max-failures-per-ip:20}") int maxFailuresPerIp,
                               @Value("${auth.login-limit.window-minutes:15}") long loginWindowMinutes,
                               @Value("${auth.signup-limit.max-attempts-per-ip:10}") int maxSignupsPerIp,
                               @Value("${auth.signup-limit.window-minutes:60}") long signupWindowMinutes) {
        this.redisTemplate = redisTemplate;
        this.maxFailuresPerAccount = maxFailuresPerAccount;
        this.maxFailuresPerIp = maxFailuresPerIp;
        this.loginWindow = Duration.ofMinutes(loginWindowMinutes);
        this.maxSignupsPerIp = maxSignupsPerIp;
        this.signupWindow = Duration.ofMinutes(signupWindowMinutes);
    }

    // 비밀번호를 확인하기 전에 부른다. 이미 한도를 넘었으면 BCrypt 검증까지 가지 않는다.
    public void checkLoginAllowed(String email, String ip) {
        if (count(ACCOUNT_FAIL_KEY + normalize(email)) >= maxFailuresPerAccount
                || count(IP_FAIL_KEY + ip) >= maxFailuresPerIp) {
            throw new BusinessException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS);
        }
    }

    public void recordLoginFailure(String email, String ip) {
        increment(ACCOUNT_FAIL_KEY + normalize(email), loginWindow);
        increment(IP_FAIL_KEY + ip, loginWindow);
    }

    // 로그인에 성공하면 그 계정의 실패 횟수만 지운다. IP 횟수는 여러 계정을 번갈아 시도하는 경우를 막기 위해 둔다.
    public void resetLoginFailures(String email) {
        redisTemplate.delete(ACCOUNT_FAIL_KEY + normalize(email));
    }

    // 가입은 성공·실패와 상관없이 시도 자체를 센다. 이메일을 바꿔 가며 가입 여부를 대량으로 확인하는 것을 늦춘다.
    public void checkSignupAllowed(String ip) {
        if (increment(SIGNUP_IP_KEY + ip, signupWindow) > maxSignupsPerIp) {
            throw new BusinessException(ErrorCode.TOO_MANY_SIGNUP_ATTEMPTS);
        }
    }

    private long count(String key) {
        String value = redisTemplate.opsForValue().get(key);
        return value == null ? 0 : Long.parseLong(value);
    }

    private long increment(String key, Duration window) {
        Long count = redisTemplate.execute(INCREMENT_SCRIPT, List.of(key), String.valueOf(window.toMillis()));
        return count == null ? 0 : count;
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}