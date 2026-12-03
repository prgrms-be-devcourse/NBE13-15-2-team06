package com.kdt.fridge.user.dto;

// 재발급하면 Access Token은 본문으로, 새 Refresh Token은 쿠키로 준다(Rotation).
public record TokenReissueResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {

    public static TokenReissueResponse of(String accessToken, long expiresIn) {
        return new TokenReissueResponse(accessToken, "Bearer", expiresIn);
    }
}