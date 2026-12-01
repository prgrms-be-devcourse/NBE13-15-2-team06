package com.kdt.fridge.global.security;

// 로그인·재발급 때 함께 만들어지는 토큰 한 쌍
public record IssuedTokens(String accessToken, String refreshToken) {
}