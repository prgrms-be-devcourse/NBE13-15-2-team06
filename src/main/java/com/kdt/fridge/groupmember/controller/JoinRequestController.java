package com.kdt.fridge.groupmember.controller;

import com.kdt.fridge.global.response.ApiResponse;
import com.kdt.fridge.groupmember.dto.FridgeJoinRequest;
import com.kdt.fridge.groupmember.dto.JoinRequestApproveResponse;
import com.kdt.fridge.groupmember.dto.JoinRequestResponse;
import com.kdt.fridge.groupmember.service.JoinRequestService;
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
 * <p><b>[학습 순서 16/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [컨트롤러] 냉장고 "참여 신청" API의 입구. HTTP 요청을 받아 서비스에 넘기고 결과를 응답으로 돌려준다.
 * (실제 검사와 처리는 전부 {@link JoinRequestService}가 한다. 컨트롤러는 전달만 한다.)
 *
 * <p>제공하는 API 한눈에 보기:
 * <pre>
 *   POST /api/v1/fridge-join-requests                                  참여 신청           (로그인한 누구나)
 *   GET  /api/v1/fridges/{fridgeId}/join-requests                      대기 신청 목록      (운영자)
 *   POST /api/v1/fridges/{fridgeId}/join-requests/{requestId}/approve  신청 수락           (운영자)
 *   POST /api/v1/fridges/{fridgeId}/join-requests/{requestId}/reject   신청 거절           (운영자)
 * </pre>
 *
 * <p>사용자 시나리오 속 호출 순서:
 * <pre>
 *   [철수]   POST   /fridge-join-requests  { inviteCode }  → 201, 신청 생성(PENDING)
 *   [운영자] GET    /fridges/10/join-requests               → 대기 목록에서 철수의 신청 확인
 *   [운영자] POST   /fridges/10/join-requests/7/approve     → 수락, 철수가 구성원이 됨
 *            (또는)  /fridges/10/join-requests/7/reject      → 거절
 * </pre>
 *
 * <p>클래스 위에 공통 {@code @RequestMapping}이 없는 이유: 신청 생성은 {@code /fridge-join-requests},
 * 나머지는 {@code /fridges/{fridgeId}/join-requests}로 주소의 뿌리가 서로 달라서,
 * 메서드마다 전체 경로를 직접 적었다.
 */
@RestController // JSON 응답을 주는 API 컨트롤러
@RequiredArgsConstructor // 서비스 주입용 생성자 자동 생성
@Tag(name = "JoinRequest", description = "냉장고 참여 신청") // Swagger 문서의 그룹 이름
public class JoinRequestController {
    private final JoinRequestService joinRequestService;

    /**
     * [POST] 초대 코드로 냉장고 참여를 "신청"한다.
     * 코드가 틀리거나, 이미 구성원이거나, 대기 중인 신청이 있으면 실패한다. (판단은 서비스가 함)
     * 성공하면 만들어진 신청 정보를 201 Created(새로 생성됨)로 돌려준다.
     *
     * <p>{@code @RequestBody @Valid}: 요청 JSON({"inviteCode": "..."})을 객체로 바꾸고 비어 있지 않은지 먼저 검사한다.
     * <br>{@code @AuthenticationPrincipal}: 토큰으로 인증된 로그인 사용자의 ID (클라이언트가 위조할 수 없음).
     */
    @Operation(summary = "참여 신청", description = "초대 코드로 냉장고 참여 신청. 이미 구성원이거나 대기 중인 신청이 있으면 불가")
    @PostMapping("/api/v1/fridge-join-requests")
    public ResponseEntity<ApiResponse<JoinRequestResponse>> requestJoin(
            @RequestBody @Valid FridgeJoinRequest request,
            @AuthenticationPrincipal Long loginUserId
    ) {
        JoinRequestResponse response = joinRequestService.requestJoin(request.inviteCode(), loginUserId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(HttpStatus.CREATED, "참여 신청이 접수되었습니다.", response));
    }

    /**
     * [GET] 해당 냉장고에 들어온 "대기(PENDING)" 신청들을 신청 시각 순으로 조회한다. 운영자만 호출할 수 있다.
     * (운영자 여부 검사는 서비스가 한다. 일반 구성원이 호출하면 오류가 반환된다.)
     */
    @Operation(summary = "참여 신청 목록 조회", description = "대기 중인 신청을 신청 순으로 조회. 운영자(ADMIN)만 가능")
    @GetMapping("/api/v1/fridges/{fridgeId}/join-requests")
    public ResponseEntity<ApiResponse<List<JoinRequestResponse>>> getPendingRequests(
            @PathVariable Long fridgeId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        List<JoinRequestResponse> requests = joinRequestService.getPendingRequests(fridgeId, loginUserId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "참여 신청 목록을 조회했습니다.", requests));
    }

    /**
     * [POST] 참여 신청을 "수락"한다. 신청 상태를 APPROVED로 바꾸고 신청자를 일반 구성원(MEMBER)으로 추가한다.
     * 운영자만 호출할 수 있으며, 신청 결과와 새 구성원 정보를 함께 200 OK로 돌려준다.
     *
     * <p>왜 POST인가? 단순 조회/삭제가 아니라 "수락"이라는 동작(상태 변경 + 구성원 생성)을 실행하는 요청이라서
     * 주소 끝에 동작 이름(/approve)을 붙여 표현했다.
     */
    @Operation(summary = "참여 신청 수락", description = "신청자를 일반 구성원으로 추가. 운영자(ADMIN)만 가능")
    @PostMapping("/api/v1/fridges/{fridgeId}/join-requests/{requestId}/approve")
    public ResponseEntity<ApiResponse<JoinRequestApproveResponse>> approve(
            @PathVariable Long fridgeId,
            @PathVariable Long requestId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        JoinRequestApproveResponse response = joinRequestService.approve(fridgeId, requestId, loginUserId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "참여 신청을 수락했습니다.", response));
    }

    /**
     * [POST] 참여 신청을 "거절"한다. 신청 상태만 REJECTED로 바꾸며 구성원은 추가되지 않는다.
     * 운영자만 호출할 수 있고, 거절된 신청 정보를 200 OK로 돌려준다.
     */
    @Operation(summary = "참여 신청 거절", description = "운영자(ADMIN)만 가능")
    @PostMapping("/api/v1/fridges/{fridgeId}/join-requests/{requestId}/reject")
    public ResponseEntity<ApiResponse<JoinRequestResponse>> reject(
            @PathVariable Long fridgeId,
            @PathVariable Long requestId,
            @AuthenticationPrincipal Long loginUserId
    ) {
        JoinRequestResponse response = joinRequestService.reject(fridgeId, requestId, loginUserId);
        return ResponseEntity.ok(ApiResponse.of(HttpStatus.OK, "참여 신청을 거절했습니다.", response));
    }
}
