package com.kdt.fridge.global.security;

// Refresh Token 교체(Rotation) 결과
public enum RotationResult {
    ROTATED,            // 저장된 id와 같아서 새 id로 바꿈
    SESSION_NOT_FOUND,  // 세션이 없음: 로그아웃·비밀번호 변경·기간 만료
    REUSED              // 이미 교체된 예전 토큰이 다시 들어옴 → 세션을 끊었음
}