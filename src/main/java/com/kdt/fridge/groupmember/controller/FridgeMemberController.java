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

/**
 * <p><b>[학습 순서 15/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [컨트롤러] 냉장고 "구성원 관리" API의 입구. 클라이언트(프론트)의 HTTP 요청을 가장 먼저 받는다.
 *
 * <p>컨트롤러의 역할은 딱 세 가지뿐이다. 실제 업무 규칙은 전부 서비스가 처리한다.
 * <ol>
 *   <li>요청 받기: URL 경로, 요청 본문(JSON), 로그인 사용자 정보를 꺼낸다.</li>
 *   <li>서비스 호출: 꺼낸 값을 서비스에 그대로 전달한다.</li>
 *   <li>응답 만들기: 서비스 결과를 HTTP 상태코드와 함께 JSON으로 돌려준다.</li>
 * </ol>
 *
 * <p>제공하는 API 한눈에 보기 (기본 경로: {@code /api/v1/fridges/{fridgeId}/members}):
 * <pre>
 *   GET    /                    구성원 목록 조회        (구성원)
 *   DELETE /me                  내가 냉장고 탈퇴        (구성원)
 *   DELETE /{memberId}          구성원 강퇴             (운영자)
 *   PATCH  /{memberId}/role     구성원 권한 변경        (운영자)
 * </pre>
 *
 * <p>요청 처리 흐름 예시 (강퇴):
 * <pre>
 *   DELETE /api/v1/fridges/10/members/2
 *     → 스프링 시큐리티가 토큰으로 로그인 사용자 확인
 *     → kick() 호출 (fridgeId=10, memberId=2, loginUserId=토큰의 사용자)
 *     → FridgeMemberService.kick()이 권한 검사 후 삭제
 *     → 204 No Content 응답
 * </pre>
 */
@RestController // JSON을 주고받는 API 컨트롤러라는 표시 (반환값이 화면이 아니라 JSON 본문이 됨)
@RequiredArgsConstructor // final 필드(서비스) 주입용 생성자 자동 생성
@RequestMapping("/api/v1/fridges/{fridgeId}/members") // 이 클래스 모든 API의 공통 주소 앞부분
@Tag(name = "Member", description = "냉장고 구성원 관리") // Swagger(API 문서)에서 묶어 보여줄 그룹 이름
public class FridgeMemberController {
    private final FridgeMemberService fridgeMemberService;

    /**
     * [GET] 구성원 목록 조회.
     * 해당 냉장고의 구성원만 호출할 수 있고(검사는 서비스가 함), 가입 순으로 정렬해 200 OK로 응답한다.
     *
     * <p>파라미터 설명:
     * <ul>
     *   <li>{@code @PathVariable fridgeId}: 주소의 {fridgeId} 자리에 들어온 값</li>
     *   <li>{@code @AuthenticationPrincipal loginUserId}: 로그인(토큰 인증)한 사용자의 ID. 클라이언트가 보내는 게 아니라
     *       서버가 인증 정보에서 꺼내므로 위조할 수 없다.</li>
     * </ul>
     */
    @Operation(summary = "구성원 목록 조회", description = "냉장고 구성원을 가입 순으로 조회. 구성원만 가능") // Swagger 문서용 설명
    @GetMapping
    public ResponseEntity<ApiResponse<List<FridgeMemberResponse>>> getMembers(
            @PathVariable Long fridgeId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        List<FridgeMemberResponse> members = fridgeMemberService.getMembers(fridgeId, loginUserId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "구성원 목록을 조회했습니다.", members));
    }

    /**
     * [DELETE] 로그인한 "본인"이 냉장고에서 탈퇴한다. 주소의 {@code /me}는 "나 자신"을 뜻한다.
     * 마지막 운영자는 탈퇴할 수 없고, 마지막 남은 구성원이 나가면 냉장고 자체가 삭제된다. (규칙은 서비스에 있음)
     * 성공하면 돌려줄 내용이 없으므로 본문 없이 204 No Content로 응답한다.
     */
    @Operation(summary = "냉장고 탈퇴", description = "본인이 냉장고에서 나감. 마지막 운영자(ADMIN)는 탈퇴 불가")
    @DeleteMapping("/me")
    public ResponseEntity<Void> leave(
            @PathVariable Long fridgeId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        fridgeMemberService.leave(fridgeId, loginUserId);
        return ResponseEntity.noContent().build();
    }

    /**
     * [DELETE] 운영자가 특정 구성원을 냉장고에서 "강퇴"한다.
     * 주소의 {@code memberId}는 사용자 ID가 아니라 "구성원 레코드 ID"이다. (구성원 목록 응답의 memberId 값)
     * 자기 자신은 강퇴할 수 없다. 성공 시 204 No Content.
     *
     * <p>참고: {@code /me}와 {@code /{memberId}}가 둘 다 DELETE인데 충돌하지 않는다.
     * 스프링은 글자가 정확히 일치하는 {@code /me}를 우선 매칭하기 때문이다.
     */
    @Operation(summary = "구성원 강퇴", description = "운영자(ADMIN)만 가능. 자기 자신은 강퇴 불가")
    @DeleteMapping("/{memberId}")
    public ResponseEntity<Void> kick(
            @PathVariable Long fridgeId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        fridgeMemberService.kick(fridgeId, memberId, loginUserId);
        return ResponseEntity.noContent().build();
    }

    /**
     * [PATCH] 운영자가 특정 구성원의 역할(ADMIN/MEMBER)을 변경한다. (PATCH = 일부 값만 수정)
     * 마지막 운영자를 일반 구성원으로 강등하는 요청은 거부된다. 성공 시 변경된 구성원 정보를 200 OK로 응답한다.
     *
     * <p>{@code @RequestBody}: 요청 본문의 JSON을 {@link MemberRoleUpdateRequest} 객체로 변환한다.
     * <br>{@code @Valid}: 그 객체의 검증 규칙(@NotNull 등)을 서비스 호출 전에 검사한다. 위반 시 400 오류.
     */
    @Operation(summary = "구성원 권한 변경", description = "운영자(ADMIN)만 가능. 마지막 운영자는 일반 구성원으로 변경 불가")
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
}
