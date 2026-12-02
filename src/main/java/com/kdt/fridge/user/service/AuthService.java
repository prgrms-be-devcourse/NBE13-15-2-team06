package com.kdt.fridge.user.service;

import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.global.security.IssuedTokens;
import com.kdt.fridge.global.security.JwtProvider;
import com.kdt.fridge.global.security.RedisTokenStore;
import com.kdt.fridge.user.client.KakaoOAuthClient;
import com.kdt.fridge.user.dto.*;
import com.kdt.fridge.user.entity.User;
import com.kdt.fridge.user.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RedisTokenStore tokenStore;
    private final KakaoOAuthClient kakaoOAuthClient;

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        User user = User.createLocal(request.email(), passwordEncoder.encode(request.password()));
        userRepository.save(user);

        return SignupResponse.from(user);
    }

    // 일부러 @Transactional을 붙이지 않는다. 붙이면(NOT_SUPPORTED 포함) BCrypt 검증 동안 DB 커넥션을 잡고 있게 된다.
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

        if (user.getPassword() == null
                || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }

        IssuedTokens tokens = issueTokens(user.getId());
        return LoginResponse.of(user, tokens, jwtProvider.getAccessTokenExpirationSeconds());
    }

    @Transactional
    public KakaoLoginResponse kakaoLogin(KakaoLoginRequest request) {
        Long kakaoId = kakaoOAuthClient.getKakaoId(request.authorizationCode());

        Optional<User> existingUser = userRepository.findByKakaoId(kakaoId);
        boolean isNewUser = existingUser.isEmpty();
        User user = existingUser.orElseGet(() -> userRepository.save(User.createKakao(kakaoId)));

        IssuedTokens tokens = issueTokens(user.getId());
        return KakaoLoginResponse.of(user, tokens, jwtProvider.getAccessTokenExpirationSeconds(), isNewUser);
    }

    /**
     * Refresh Token으로 새 토큰 한 쌍을 발급한다(Rotation).
     * 이미 교체된 예전 Refresh Token이 들어오면 탈취로 보고 그 기기의 로그인을 끊는다.
     */
    public TokenReissueResponse reissue(TokenReissueRequest request) {
        Claims claims;
        try {
            claims = jwtProvider.parseRefreshToken(request.refreshToken());
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        Long userId = jwtProvider.getUserId(claims);
        String sessionId = jwtProvider.getSessionId(claims);
        String newRefreshTokenId = UUID.randomUUID().toString();

        String storedRefreshTokenId = tokenStore.rotate(
                userId, sessionId, newRefreshTokenId, jwtProvider.getRefreshTokenTtl());

        if (storedRefreshTokenId == null) {
            // 세션이 없음: 로그아웃했거나, 비밀번호를 바꿨거나, 기간이 지났음
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        if (!storedRefreshTokenId.equals(claims.getId())) {
            // 이미 새 토큰으로 바뀐 예전 토큰이 다시 쓰임 → 누군가 훔쳐 쓴 것으로 보고 세션을 끊는다.
            tokenStore.removeSession(userId, sessionId);
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_REUSED);
        }

        IssuedTokens tokens = new IssuedTokens(
                jwtProvider.createAccessToken(userId, sessionId),
                jwtProvider.createRefreshToken(userId, sessionId, newRefreshTokenId)
        );
        return TokenReissueResponse.of(tokens, jwtProvider.getAccessTokenExpirationSeconds());
    }

    /**
     * 지금 기기의 세션(Refresh Token)을 지우고, 지금 쓰던 Access Token은 남은 시간 동안 블랙리스트에 올린다.
     * 다른 기기의 로그인은 그대로 둔다.
     */
    public void logout(String authorizationHeader) {
        String accessToken = JwtProvider.resolveToken(authorizationHeader);
        if (accessToken == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        Claims claims;
        try {
            claims = jwtProvider.parseAccessToken(accessToken);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        tokenStore.removeSession(jwtProvider.getUserId(claims), jwtProvider.getSessionId(claims));
        tokenStore.blacklist(claims.getId(), jwtProvider.getRemainingTime(claims));
    }

    // 로그인할 때마다 새 세션(기기) 하나를 만들고 토큰 한 쌍을 발급한다.
    private IssuedTokens issueTokens(Long userId) {
        String sessionId = UUID.randomUUID().toString();
        String refreshTokenId = UUID.randomUUID().toString();

        tokenStore.saveSession(userId, sessionId, refreshTokenId, jwtProvider.getRefreshTokenTtl());

        return new IssuedTokens(
                jwtProvider.createAccessToken(userId, sessionId),
                jwtProvider.createRefreshToken(userId, sessionId, refreshTokenId)
        );
    }
}