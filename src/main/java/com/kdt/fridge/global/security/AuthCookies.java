package com.kdt.fridge.global.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class AuthCookies {

    public static final String REFRESH_TOKEN = "refresh_token";
    public static final String KAKAO_STATE = "kakao_oauth_state";

    private static final String REFRESH_TOKEN_PATH = "/api/v1/auth";
    private static final String KAKAO_STATE_PATH = "/api/v1/auth/kakao";

    private final boolean secure;

    public AuthCookies(@Value("${auth.cookie.secure:true}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie refreshToken(String refreshToken, Duration maxAge) {
        return build(REFRESH_TOKEN, refreshToken, REFRESH_TOKEN_PATH, "Strict", maxAge);
    }

    public ResponseCookie clearRefreshToken() {
        return build(REFRESH_TOKEN, "", REFRESH_TOKEN_PATH, "Strict", Duration.ZERO);
    }

    public ResponseCookie kakaoState(String state, Duration maxAge) {
        return build(KAKAO_STATE, state, KAKAO_STATE_PATH, "Lax", maxAge);
    }

    public ResponseCookie clearKakaoState() {
        return build(KAKAO_STATE, "", KAKAO_STATE_PATH, "Lax", Duration.ZERO);
    }

    private ResponseCookie build(String name, String value, String path, String sameSite, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}