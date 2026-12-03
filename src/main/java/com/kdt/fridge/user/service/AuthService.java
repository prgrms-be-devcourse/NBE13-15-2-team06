package com.kdt.fridge.user.service;

import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.global.security.IssuedTokens;
import com.kdt.fridge.global.security.JwtProvider;
import com.kdt.fridge.global.security.LoginAttemptLimiter;
import com.kdt.fridge.global.security.OAuthStateStore;
import com.kdt.fridge.global.security.RedisTokenStore;
import com.kdt.fridge.global.security.RotationResult;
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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String KAKAO = "kakao";
    // 카카오 로그인 화면에서 머무를 수 있는 시간. 이 안에 콜백이 와야 한다.
    public static final Duration KAKAO_STATE_TTL = Duration.ofMinutes(5);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RedisTokenStore tokenStore;
    private final KakaoOAuthClient kakaoOAuthClient;
    private final OAuthStateStore oAuthStateStore;
    private final LoginAttemptLimiter loginAttemptLimiter;

    // 없는 계정에도 같은 비용의 BCrypt 검증을 하기 위한 값. 처음 쓸 때 한 번만 만든다.
    private volatile String dummyPasswordHash;

    @Transactional
    public SignupResponse signup(SignupRequest request, String clientIp) {
        loginAttemptLimiter.checkSignupAllowed(clientIp);

        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        User user = User.createLocal(request.email(), passwordEncoder.encode(request.password()));
        userRepository.save(user);

        return SignupResponse.from(user);
    }

    /**
     * 일부러 @Transactional을 붙이지 않는다. 붙이면(NOT_SUPPORTED 포함) BCrypt 검증 동안 DB 커넥션을 잡고 있게 된다.
     *
     * 계정이 없을 때도, 비밀번호가 없는 카카오 계정일 때도 BCrypt 검증을 한 번 해서
     * 응답 시간으로 가입 여부를 알아내기 어렵게 한다. 실패 응답은 항상 LOGIN_FAILED 하나다.
     */
    public AuthResult<LoginResponse> login(LoginRequest request, String clientIp) {
        loginAttemptLimiter.checkLoginAllowed(request.email(), clientIp);

        Optional<User> found = userRepository.findByEmail(request.email());
        String passwordHash = found.map(User::getPassword).orElse(null);

        boolean matches = passwordEncoder.matches(
                request.password(), passwordHash != null ? passwordHash : dummyPasswordHash());

        if (found.isEmpty() || passwordHash == null || !matches) {
            loginAttemptLimiter.recordLoginFailure(request.email(), clientIp);
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }

        loginAttemptLimiter.resetLoginFailures(request.email());

        User user = found.get();
        IssuedTokens tokens = issueTokens(user.getId());
        return new AuthResult<>(
                LoginResponse.of(user, tokens.accessToken(), jwtProvider.getAccessTokenExpirationSeconds()),
                tokens.refreshToken());
    }

    // 로그인 시작: 한 번만 쓸 수 있는 state를 만들어 Redis에 두고, 카카오 로그인 주소에 붙인다.
    public KakaoAuthorizeStart startKakaoLogin() {
        String state = oAuthStateStore.issue(KAKAO, KAKAO_STATE_TTL);
        return new KakaoAuthorizeStart(state, kakaoOAuthClient.buildAuthorizeUrl(state));
    }

    /**
     * 콜백 처리. 인가 코드를 카카오에 보내기 전에 state를 확인한다.
     * 1) 브라우저 쿠키의 state와 콜백으로 돌아온 state가 같은지 → 이 브라우저에서 시작한 로그인인지
     * 2) Redis에 남아 있는지(꺼내면서 지움) → 만료되지 않았고 처음 쓰는지
     *
     * 카카오 API를 기다리는 동안 DB 커넥션을 잡지 않도록 트랜잭션을 걸지 않는다.
     */
    public AuthResult<KakaoLoginResponse> kakaoLogin(KakaoLoginRequest request, String stateCookie) {
        if (!sameValue(stateCookie, request.state()) || !oAuthStateStore.consume(request.state(), KAKAO)) {
            throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
        }

        Long kakaoId = kakaoOAuthClient.getKakaoId(request.authorizationCode());

        Optional<User> existingUser = userRepository.findByKakaoId(kakaoId);
        boolean isNewUser = existingUser.isEmpty();
        User user = existingUser.orElseGet(() -> userRepository.save(User.createKakao(kakaoId)));

        IssuedTokens tokens = issueTokens(user.getId());
        return new AuthResult<>(
                KakaoLoginResponse.of(user, tokens.accessToken(), jwtProvider.getAccessTokenExpirationSeconds(), isNewUser),
                tokens.refreshToken());
    }

    /**
     * 쿠키의 Refresh Token으로 새 토큰 한 쌍을 발급한다(Rotation).
     * 비교·교체·만료 연장은 Redis 스크립트 하나로 처리한다(RedisTokenStore.rotate).
     * 이미 교체된 예전 Refresh Token이 들어오면 탈취로 보고 그 세션을 끊는다.
     */
    public AuthResult<TokenReissueResponse> reissue(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        Claims claims;
        try {
            claims = jwtProvider.parseRefreshToken(refreshToken);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        Long userId = jwtProvider.getUserId(claims);
        String sessionId = jwtProvider.getSessionId(claims);
        String newRefreshTokenId = UUID.randomUUID().toString();

        RotationResult result = tokenStore.rotate(
                userId, sessionId, claims.getId(), newRefreshTokenId, jwtProvider.getRefreshTokenTtl());

        switch (result) {
            case SESSION_NOT_FOUND -> throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
            case REUSED -> throw new BusinessException(ErrorCode.REFRESH_TOKEN_REUSED);
            case ROTATED -> { }
        }

        String accessToken = jwtProvider.createAccessToken(userId, sessionId);
        String newRefreshToken = jwtProvider.createRefreshToken(userId, sessionId, newRefreshTokenId);
        return new AuthResult<>(
                TokenReissueResponse.of(accessToken, jwtProvider.getAccessTokenExpirationSeconds()),
                newRefreshToken);
    }

    /**
     * 지금 기기의 세션을 지운다. 세션이 없어지면 그 세션으로 발급된 Access Token도 전부 바로 막힌다.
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
    }

    public Duration refreshTokenTtl() {
        return jwtProvider.getRefreshTokenTtl();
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

    private String dummyPasswordHash() {
        if (dummyPasswordHash == null) {
            dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
        }
        return dummyPasswordHash;
    }

    // 비교에 걸리는 시간으로 값을 알아낼 수 없게 끝까지 비교한다.
    private static boolean sameValue(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public record KakaoAuthorizeStart(String state, String authorizeUrl) {
    }
}