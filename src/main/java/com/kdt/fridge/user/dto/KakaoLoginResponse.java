package com.kdt.fridge.user.dto;

import com.kdt.fridge.global.security.IssuedTokens;
import com.kdt.fridge.user.entity.User;

public record KakaoLoginResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        Long userId,
        boolean isNewUser,
        String nickname,
        boolean nicknameRequired
) {

    public static KakaoLoginResponse of(User user, IssuedTokens tokens, long expiresIn, boolean isNewUser) {
        return new KakaoLoginResponse(
                tokens.accessToken(),
                tokens.refreshToken(),
                "Bearer",
                expiresIn,
                user.getId(),
                isNewUser,
                user.getNickname(),
                user.isNicknameRequired()
        );
    }
}