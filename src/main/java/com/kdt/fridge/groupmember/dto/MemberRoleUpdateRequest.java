package com.kdt.fridge.groupmember.dto;

import com.kdt.fridge.groupmember.entity.MemberRole;
import jakarta.validation.constraints.NotNull;

/**
 * <p><b>[학습 순서 6/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [요청 DTO] "구성원 권한 변경" API를 호출할 때 보내는 JSON 본문을 담는 그릇.
 *
 * <p>요청 예시 (PATCH /api/v1/fridges/10/members/2/role):
 * <pre>
 *   { "role": "ADMIN" }
 * </pre>
 * role에는 "ADMIN" 또는 "MEMBER"만 올 수 있다. (그 외 문자열이면 JSON 변환 단계에서 오류)
 *
 * @param role 대상 구성원에게 새로 부여할 역할. null이면 검증 단계에서 거부된다.
 */
public record MemberRoleUpdateRequest(

        // @NotNull: 값이 아예 없는(null) 요청을 막는다. 위반 시 아래 메시지가 오류로 전달된다.
        @NotNull(message = "변경할 역할을 입력해 주세요.")
        MemberRole role
) {
}
