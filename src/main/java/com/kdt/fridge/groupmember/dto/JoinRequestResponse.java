package com.kdt.fridge.groupmember.dto;

import com.kdt.fridge.groupmember.entity.JoinRequest;
import com.kdt.fridge.groupmember.entity.JoinRequestStatus;

import java.time.LocalDateTime;

/**
 * <p><b>[학습 순서 8/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [응답 DTO] 참여 신청 "한 건"의 정보를 클라이언트에게 돌려줄 때 쓰는 그릇.
 *
 * <p>사용되는 곳 (세 군데에서 공통 사용):
 * <ul>
 *   <li>참여 신청 직후 → 방금 만들어진 신청 정보</li>
 *   <li>운영자의 대기 신청 목록 조회 → 이 객체의 리스트</li>
 *   <li>신청 거절 결과 → 거절된 신청 정보</li>
 * </ul>
 *
 * <p>응답 JSON 예시:
 * <pre>
 *   { "requestId": 7, "fridgeId": 10, "fridgeName": "우리집 냉장고", "userId": 5, "nickname": "철수",
 *     "status": "PENDING", "requestedAt": "2026-11-02T09:00:00", "decidedAt": null }
 * </pre>
 *
 * @param requestId   참여 신청 ID
 * @param fridgeId    신청 대상 냉장고 ID
 * @param fridgeName  신청 대상 냉장고 이름
 * @param userId      신청자 사용자 ID
 * @param nickname    신청자 닉네임
 * @param status      신청 상태(PENDING/APPROVED/REJECTED)
 * @param requestedAt 신청한 시각
 * @param decidedAt   수락/거절된 시각. 아직 대기 중이면 null
 */
public record JoinRequestResponse(

        Long requestId,

        Long fridgeId,
        String fridgeName,

        Long userId,
        String nickname,

        JoinRequestStatus status,

        LocalDateTime requestedAt,

        LocalDateTime decidedAt
) {
    /**
     * 엔티티(JoinRequest)를 응답 DTO로 변환한다.
     * 냉장고 이름, 사용자 닉네임을 꺼내려고 연관 엔티티(LAZY)에 접근하므로
     * 반드시 트랜잭션 안(서비스 메서드 내부)에서 호출해야 한다.
     */
    public static JoinRequestResponse from(JoinRequest joinRequest) {
        return new JoinRequestResponse(
                joinRequest.getId(),

                joinRequest.getFridge().getId(),
                joinRequest.getFridge().getName(),
                joinRequest.getUser().getId(),
                joinRequest.getUser().getNickname(),
                joinRequest.getStatus(),
                joinRequest.getRequestedAt(),
                joinRequest.getDecidedAt()
        );
    }
}
