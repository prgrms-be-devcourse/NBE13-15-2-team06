package com.kdt.fridge.user.dto;

import jakarta.validation.constraints.NotBlank;

public record KakaoLoginRequest(

        @NotBlank(message = "인가 코드를 입력해 주세요.")
        String authorizationCode,

        // 로그인을 시작할 때 서버가 발급한 값. 카카오가 콜백 주소에 그대로 붙여서 돌려준다.
        @NotBlank(message = "state 값이 없습니다. 처음부터 다시 로그인해 주세요.")
        String state
) {
}