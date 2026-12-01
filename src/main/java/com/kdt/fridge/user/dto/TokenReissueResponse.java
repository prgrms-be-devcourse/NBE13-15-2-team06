package com.kdt.fridge.user.dto;

import com.kdt.fridge.global.security.IssuedTokens;

// 재발급하면 Access Token과 Refresh Token을 둘 다 새로 준다(Rotation). 이전 Refresh Token은 더 이상 쓸 수 없다.
public record TokenReissueResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {

    public static TokenReissueResponse of(IssuedTokens tokens, long expiresIn) {
        return new TokenReissueResponse(tokens.accessToken(), tokens.refreshToken(), "Bearer", expiresIn);
    }
}