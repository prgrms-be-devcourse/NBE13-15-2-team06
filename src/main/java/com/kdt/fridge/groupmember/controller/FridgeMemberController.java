package com.kdt.fridge.groupmember.controller;

import com.kdt.fridge.global.response.ApiResponse;
import com.kdt.fridge.groupmember.dto.FridgeMemberResponse;
import com.kdt.fridge.groupmember.dto.MemberRoleUpdateRequest;
import com.kdt.fridge.groupmember.service.FridgeMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 구성원 관리 API
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/fridges/{fridgeId}/members")
@Tag(name = "Member", description = "냉장고 구성원 관리")
public class FridgeMemberController {
    private final FridgeMemberService fridgeMemberService;

    // 구성원 목록 조회
    @Operation(summary = "구성원 목록 조회", description = "냉장고 구성원을 가입 순으로 조회. 구성원만 가능")
    @GetMapping
    public ResponseEntity<ApiResponse<List<FridgeMemberResponse>>> getMembers(
            @PathVariable Long fridgeId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        List<FridgeMemberResponse> members = fridgeMemberService.getMembers(fridgeId, loginUserId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "구성원 목록을 조회했습니다.", members));
    }

    // 냉장고 나가기
    @Operation(summary = "냉장고 나가기", description = "본인이 냉장고에서 나감. 다른 구성원이 있으면 슈퍼관리자는 위임 후 나갈 수 있음. 마지막 구성원이면 냉장고 삭제")
    @DeleteMapping("/me")
    public ResponseEntity<Void> leave(
            @PathVariable Long fridgeId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        fridgeMemberService.leave(fridgeId, loginUserId);
        return ResponseEntity.noContent().build();
    }

    // 구성원 강퇴
    @Operation(summary = "구성원 강퇴", description = "관리자 이상 가능. 관리자는 일반 멤버만, 슈퍼관리자는 관리자·멤버 강퇴 가능. 본인·슈퍼관리자는 강퇴 불가")
    @DeleteMapping("/{memberId}")
    public ResponseEntity<Void> kick(
            @PathVariable Long fridgeId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        fridgeMemberService.kick(fridgeId, memberId, loginUserId);
        return ResponseEntity.noContent().build();
    }

    // 구성원 역할 변경
    @Operation(summary = "구성원 권한 변경", description = "슈퍼관리자만 가능. ADMIN ↔ MEMBER만 변경 가능 (SUPER_ADMIN은 위임으로만)")
    @PatchMapping("/{memberId}/role")
    public ResponseEntity<ApiResponse<FridgeMemberResponse>> changeRole(
            @PathVariable Long fridgeId,
            @PathVariable Long memberId,
            @RequestBody @Valid MemberRoleUpdateRequest request,
            @AuthenticationPrincipal Long loginUserId
    ) {
        FridgeMemberResponse response =
                fridgeMemberService.changeRole(fridgeId, memberId, request.role(), loginUserId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "구성원 권한을 변경했습니다.", response));
    }

    // 슈퍼관리자 위임
    @Operation(summary = "슈퍼관리자 위임", description = "슈퍼관리자만 가능. 대상은 SUPER_ADMIN, 기존 슈퍼관리자는 ADMIN이 됨. 자기 자신에게는 위임 불가")
    @PostMapping("/{memberId}/transfer-super-admin")
    public ResponseEntity<ApiResponse<FridgeMemberResponse>> transferSuperAdmin(
            @PathVariable Long fridgeId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        FridgeMemberResponse response = fridgeMemberService.transferSuperAdmin(fridgeId, memberId, loginUserId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "슈퍼관리자를 위임했습니다.", response));
    }
}