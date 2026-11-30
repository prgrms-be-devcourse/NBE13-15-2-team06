package com.kdt.fridge.groupmember.dto;

import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.JoinRequest;
import com.kdt.fridge.groupmember.entity.JoinRequestStatus;
import com.kdt.fridge.groupmember.entity.MemberRole;

import java.time.LocalDateTime;

/**
 * <p><b>[학습 순서 9/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [응답 DTO] 참여 신청을 "수락"한 결과를 돌려줄 때 쓰는 그릇.
 *
 * <p>수락은 두 가지 일이 한꺼번에 일어난다.
 * <ol>
 *   <li>신청서(JoinRequest)의 상태가 APPROVED로 바뀜</li>
 *   <li>신청자가 새 구성원(FridgeMember)으로 만들어짐</li>
 * </ol>
 * 그래서 이 DTO는 두 결과(신청 정보 + 새 구성원 정보)를 한 번에 담아 돌려준다.
 *
 * @param requestId 처리된 참여 신청 ID
 * @param status    신청 상태 (수락 직후이므로 항상 APPROVED)
 * @param memberId  새로 생성된 구성원(FridgeMember) ID
 * @param userId    새 구성원의 사용자 ID
 * @param role      새 구성원의 역할 (수락 시 항상 MEMBER)
 * @param decidedAt 수락 처리된 시각
 */
public record JoinRequestApproveResponse(

        Long requestId,

        JoinRequestStatus status,

        Long memberId,

        Long userId,

        MemberRole role,

        LocalDateTime decidedAt
) {
    /**
     * 수락된 신청서와 새로 만들어진 구성원 엔티티를 합쳐 응답 DTO를 만든다.
     * (user 정보에 접근하므로 트랜잭션 안에서 호출해야 한다.)
     */
    public static JoinRequestApproveResponse of(JoinRequest joinRequest, FridgeMember member) {
        return new JoinRequestApproveResponse(
                joinRequest.getId(),
                joinRequest.getStatus(),
                member.getId(),
                member.getUser().getId(),
                member.getRole(),
                joinRequest.getDecidedAt()
        );
    }
}
