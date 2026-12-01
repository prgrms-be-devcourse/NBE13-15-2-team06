package com.kdt.fridge.user.controller;

import com.kdt.fridge.global.response.ApiResponse;
import com.kdt.fridge.user.dto.*;
import com.kdt.fridge.user.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name ="Auth", description = "회원가입 · 로그인 · 토큰 재발급")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "회원가입", description = "이메일·비밀번호로 가입. 이미 가입된 이메일은 불가")
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<SignupResponse>> signup(@Valid @RequestBody SignupRequest request) {
        SignupResponse response = authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(HttpStatus.CREATED, "회원가입이 완료되었습니다.", response));
    }

    @Operation(summary = "로그인", description = "이메일·비밀번호로 로그인하고 액세스 토큰·리프레시 토큰 발급")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "로그인에 성공했습니다.", response));
    }

    @Operation(summary = "토큰 재발급",
            description = "리프레시 토큰으로 액세스 토큰과 리프레시 토큰을 새로 발급. 사용한 리프레시 토큰은 더 이상 쓸 수 없음")
    @PostMapping("/reissue")
    public ResponseEntity<ApiResponse<TokenReissueResponse>> reissue(
            @Valid @RequestBody TokenReissueRequest request) {
        TokenReissueResponse response = authService.reissue(request);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "토큰을 재발급했습니다.", response));
    }

    @Operation(summary = "로그아웃",
            description = "현재 기기의 리프레시 토큰을 삭제하고, 사용 중인 액세스 토큰을 즉시 무효화. 다른 기기의 로그인은 유지")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        authService.logout(authorization);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "카카오 로그인", description = "카카오 인가 코드로 로그인하고 액세스 토큰·리프레시 토큰 발급. 처음이면 자동 가입")
    @PostMapping("/kakao")
    public ResponseEntity<ApiResponse<KakaoLoginResponse>> kakaoLogin(
            @Valid @RequestBody KakaoLoginRequest request) {
        KakaoLoginResponse response = authService.kakaoLogin(request);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "카카오 로그인에 성공했습니다.", response));
    }
}