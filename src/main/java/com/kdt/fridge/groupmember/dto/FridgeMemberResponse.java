package com.kdt.fridge.groupmember.dto;

import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;

import java.time.LocalDateTime;

/**
 * <p><b>[학습 순서 7/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [응답 DTO] 냉장고 구성원 "한 명"의 정보를 클라이언트에게 돌려줄 때 쓰는 그릇.
 *
 * <p>사용되는 곳: 구성원 목록 조회(여러 명 → 이 객체의 리스트), 구성원 권한 변경 결과(한 명).
 *
 * <p>왜 엔티티를 그대로 안 돌려주나? 엔티티에는 냉장고·사용자 객체 전체가 얽혀 있어
 * 불필요한 정보가 노출되거나 순환 참조 문제가 생길 수 있다. 필요한 값만 골라 담은 DTO로 변환해서 응답한다.
 *
 * <p>응답 JSON 예시:
 * <pre>
 *   { "memberId": 2, "userId": 5, "nickname": "철수", "role": "MEMBER", "joinedAt": "2026-11-02T09:30:00" }
 * </pre>
 *
 * @param memberId 구성원(FridgeMember) 레코드 ID. 강퇴·권한 변경 API의 경로({memberId})에 쓰는 값 (사용자 ID와 다름!)
 * @param userId   해당 구성원의 사용자 ID
 * @param nickname 사용자 닉네임
 * @param role     냉장고 내 역할(ADMIN/MEMBER)
 * @param joinedAt 냉장고에 가입한 시각
 */
public record FridgeMemberResponse(

        Long memberId,

        Long userId,

        String nickname,

        MemberRole role,

        LocalDateTime joinedAt
) {
    /**
     * 엔티티(FridgeMember)를 응답 DTO로 변환하는 정적 메서드. ({@code FridgeMemberResponse.from(member)}로 사용)
     *
     * <p>주의: member.getUser()는 지연 로딩(LAZY)이라, 이 시점에 DB 조회가 일어날 수 있다.
     * 그래서 반드시 트랜잭션이 열려 있는 서비스 메서드 안에서 호출해야 한다.
     * (트랜잭션 밖에서 호출하면 LazyInitializationException 오류가 난다.)
     */
    public static FridgeMemberResponse from(FridgeMember member) {
        return new FridgeMemberResponse(
                member.getId(),

                member.getUser().getId(),
                member.getUser().getNickname(),
                member.getRole(),
                member.getJoinedAt()
        );
    }
}
