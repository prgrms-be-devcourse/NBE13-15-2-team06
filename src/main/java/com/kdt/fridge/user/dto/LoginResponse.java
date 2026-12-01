package com.kdt.fridge.user.dto;

import com.kdt.fridge.global.security.IssuedTokens;
import com.kdt.fridge.user.entity.User;

public record LoginResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        Long userId,
        String nickname,
        boolean nicknameRequired
) {

    public static LoginResponse of(User user, IssuedTokens tokens, long expiresIn) {
        return new LoginResponse(
                tokens.accessToken(),
                tokens.refreshToken(),
                "Bearer",
                expiresIn,
                user.getId(),
                user.getNickname(),
                user.isNicknameRequired()
        );
    }
}