package com.kdt.fridge.groupmember.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * <p><b>[학습 순서 5/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [요청 DTO] 클라이언트(프론트)가 "참여 신청" API를 호출할 때 보내는 JSON 본문을 담는 그릇.
 *
 * <p>DTO(Data Transfer Object)란? 계층 사이(클라이언트 ↔ 서버)에서 데이터를 주고받기 위한 단순한 상자이다.
 * DB 엔티티를 그대로 노출하지 않고, 필요한 값만 골라 받고 내보내기 위해 사용한다.
 * 여기서는 자바 {@code record}를 써서, 값 저장 + getter 등이 자동으로 만들어진다.
 *
 * <p>요청 예시 (POST /api/v1/fridge-join-requests):
 * <pre>
 *   { "inviteCode": "ABC123" }
 * </pre>
 *
 * <p>흐름: JSON → (컨트롤러가 이 record로 변환 + @Valid 검증) → 서비스에 inviteCode 전달
 *
 * @param inviteCode 참여할 냉장고의 초대 코드. 비어 있거나 공백뿐이면 컨트롤러 진입 전에 400 오류로 거부된다.
 */
public record FridgeJoinRequest(

        // @NotBlank: null, "", "   "(공백만) 모두 허용하지 않는다. 위반 시 아래 메시지가 오류로 전달된다.
        @NotBlank(message = "초대 코드를 입력해 주세요.")
        String inviteCode
) {
}
