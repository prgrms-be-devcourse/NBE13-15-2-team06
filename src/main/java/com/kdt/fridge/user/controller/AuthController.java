package com.kdt.fridge.user.controller;

import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.global.response.ApiResponse;
import com.kdt.fridge.global.security.AuthCookies;
import com.kdt.fridge.user.dto.*;
import com.kdt.fridge.user.service.AuthResult;
import com.kdt.fridge.user.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth", description = "회원가입 · 로그인 · 토큰 재발급")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    /**
     * 쿠키만으로 동작하는 재발급 요청에 붙여야 하는 헤더.
     * 다른 사이트의 폼이나 링크는 이 헤더를 붙일 수 없고, 스크립트로 붙이려면 CORS 사전 요청에서 막힌다.
     * (refresh_token 쿠키의 SameSite=Strict와 함께 쓰는 CSRF 방어)
     */
    public static final String CSRF_HEADER = "X-Requested-With";
    public static final String CSRF_HEADER_VALUE = "XMLHttpRequest";

    private final AuthService authService;
    private final AuthCookies authCookies;

    @Operation(summary = "회원가입", description = "이메일·비밀번호로 가입. 이미 가입된 이메일은 불가. 같은 IP에서 너무 많이 시도하면 잠시 막힘(429)")
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<SignupResponse>> signup(@Valid @RequestBody SignupRequest request,
                                                              HttpServletRequest httpRequest) {
        SignupResponse response = authService.signup(request, httpRequest.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(HttpStatus.CREATED, "회원가입이 완료되었습니다.", response));
    }

    @Operation(summary = "로그인",
            description = "이메일·비밀번호로 로그인. 액세스 토큰은 본문으로, 리프레시 토큰은 HttpOnly 쿠키로 발급. "
                    + "같은 계정·IP로 여러 번 틀리면 잠시 막힘(429)")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request,
                                                            HttpServletRequest httpRequest) {
        AuthResult<LoginResponse> result = authService.login(request, httpRequest.getRemoteAddr());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken()))
                .body(ApiResponse.of(HttpStatus.OK, "로그인에 성공했습니다.", result.response()));
    }

    @Operation(summary = "토큰 재발급",
            description = "refresh_token 쿠키로 액세스 토큰과 리프레시 토큰을 새로 발급. 사용한 리프레시 토큰은 더 이상 쓸 수 없음. "
                    + "X-Requested-With: XMLHttpRequest 헤더 필수")
    @PostMapping("/reissue")
    public ResponseEntity<ApiResponse<TokenReissueResponse>> reissue(
            @Parameter(hidden = true) @CookieValue(name = AuthCookies.REFRESH_TOKEN, required = false) String refreshToken,
            @Parameter(description = "XMLHttpRequest") @RequestHeader(name = CSRF_HEADER, required = false) String csrfHeader,
            HttpServletResponse httpResponse) {
        if (!CSRF_HEADER_VALUE.equals(csrfHeader)) {
            throw new BusinessException(ErrorCode.CSRF_HEADER_MISSING);
        }

        AuthResult<TokenReissueResponse> result;
        try {
            result = authService.reissue(refreshToken);
        } catch (RuntimeException e) {
            // 쓸 수 없는 쿠키는 지워서, 다음 화면 로드 때 같은 실패를 되풀이하지 않게 한다.
            // 쿠키 없이 온 요청에는 삭제 쿠키를 보내지 않는다. 그 사이 다른 요청(로그인)이 새로 심은 쿠키를
            // 늦게 도착한 이 응답이 지워 버리는 일을 막기 위해서다.
            if (refreshToken != null) {
                httpResponse.addHeader(HttpHeaders.SET_COOKIE, authCookies.clearRefreshToken().toString());
            }
            throw e;
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken()))
                .body(ApiResponse.of(HttpStatus.OK, "토큰을 재발급했습니다.", result.response()));
    }

    @Operation(summary = "로그아웃",
            description = "현재 기기의 세션을 지워 이 기기에서 발급된 액세스 토큰을 모두 즉시 무효화하고 리프레시 토큰 쿠키를 삭제. 다른 기기의 로그인은 유지")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        authService.logout(authorization);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookies.clearRefreshToken().toString())
                .build();
    }

    @Operation(summary = "카카오 로그인 시작",
            description = "한 번만 쓸 수 있는 state를 발급해 HttpOnly 쿠키로 내려주고, state가 붙은 카카오 로그인 주소를 돌려줌. 프론트는 이 주소로 이동")
    @GetMapping("/kakao/authorize-url")
    public ResponseEntity<ApiResponse<KakaoAuthorizeUrlResponse>> kakaoAuthorizeUrl() {
        AuthService.KakaoAuthorizeStart start = authService.startKakaoLogin();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookies.kakaoState(start.state(), AuthService.KAKAO_STATE_TTL).toString())
                .body(ApiResponse.of(HttpStatus.OK, "카카오 로그인 주소를 만들었습니다.",
                        new KakaoAuthorizeUrlResponse(start.authorizeUrl())));
    }

    @Operation(summary = "카카오 로그인",
            description = "카카오 인가 코드와 state로 로그인. state가 브라우저 쿠키와 다르거나, 만료됐거나, 이미 쓴 값이면 거부. "
                    + "처음이면 자동 가입. 리프레시 토큰은 HttpOnly 쿠키로 발급")
    @PostMapping("/kakao")
    public ResponseEntity<ApiResponse<KakaoLoginResponse>> kakaoLogin(
            @Valid @RequestBody KakaoLoginRequest request,
            @Parameter(hidden = true) @CookieValue(name = AuthCookies.KAKAO_STATE, required = false) String stateCookie,
            HttpServletResponse httpResponse) {
        // 성공하든 실패하든 state 쿠키는 이번 한 번으로 끝낸다.
        String clearState = authCookies.clearKakaoState().toString();

        AuthResult<KakaoLoginResponse> result;
        try {
            result = authService.kakaoLogin(request, stateCookie);
        } catch (RuntimeException e) {
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, clearState);
            throw e;
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearState, refreshCookie(result.refreshToken()))
                .body(ApiResponse.of(HttpStatus.OK, "카카오 로그인에 성공했습니다.", result.response()));
    }

    private String refreshCookie(String refreshToken) {
        return authCookies.refreshToken(refreshToken, authService.refreshTokenTtl()).toString();
    }
}