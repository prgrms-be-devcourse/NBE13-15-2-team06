package com.kdt.fridge.groupmember.dto;

import com.kdt.fridge.groupmember.entity.MemberRole;
import jakarta.validation.constraints.NotNull;

// 구성원 역할 변경 요청
public record MemberRoleUpdateRequest(

        @NotNull(message = "변경할 역할을 입력해 주세요.")
        MemberRole role
) {
}
