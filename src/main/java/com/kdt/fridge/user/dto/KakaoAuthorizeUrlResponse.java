package com.kdt.fridge.user.dto;

// 프론트는 이 주소로 이동하기만 하면 된다. state는 주소와 HttpOnly 쿠키에 함께 들어 있다.
public record KakaoAuthorizeUrlResponse(String authorizeUrl) {
}