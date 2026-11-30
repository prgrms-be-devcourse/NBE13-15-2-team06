package com.kdt.fridge.groupmember.repository;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * <p><b>[학습 순서 11/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [리포지토리] 냉장고 구성원(FridgeMember)을 DB에서 저장/조회/삭제하는 창구.
 *
 * <p>대부분은 "메서드 이름 = 쿼리"인 Spring Data JPA 방식(이름만 쓰면 SQL이 자동 생성됨)이다.
 * 여기에 더해, 여러 사람이 동시에 구성원을 바꿔도 데이터가 꼬이지 않게 하는
 * "냉장고 행 잠금(비관적 락)" 쿼리 두 개가 들어 있다.
 *
 * <p>호출 위치: FridgeMemberService, JoinRequestService, FridgeMemberValidator
 */
public interface FridgeMemberRepository extends JpaRepository<FridgeMember, Long> {
    /**
     * 냉장고의 모든 구성원을 순서 없이 조회한다.
     */
    List<FridgeMember> findAllByFridgeId(Long fridgeId);

    /**
     * 냉장고의 구성원을 "가입 시각 오름차순(먼저 가입한 사람 먼저)"으로 조회한다.
     * 가입 시각이 완전히 같을 때는 id 오름차순으로 한 번 더 정렬해서, 항상 같은 순서가 나오도록 고정한다.
     * 구성원 목록 조회 API에서 사용한다.
     */
    List<FridgeMember> findAllByFridgeIdOrderByJoinedAtAscIdAsc(Long fridgeId);

    /**
     * 사용자가 해당 냉장고의 구성원인지 true/false로 확인한다.
     * 이미 구성원인 사람이 또 신청하거나, 또 수락되는 것을 막는 데 쓴다.
     */
    boolean existsByFridgeIdAndUserId(Long fridgeId, Long userId);

    /**
     * 냉장고 + 사용자로 구성원 레코드를 찾는다. (없으면 Optional.empty)
     * "이 로그인 사용자가 이 냉장고의 구성원인가? 역할은 뭔가?"를 확인할 때 사용한다.
     */
    Optional<FridgeMember> findByFridgeIdAndUserId(Long fridgeId, Long userId);

    /**
     * 구성원 ID로 찾되, "지정한 냉장고 소속"일 때만 찾는다.
     * 강퇴·권한 변경의 대상을 찾을 때 쓰며, 다른 냉장고의 구성원 ID를 넣어 조작하는 것을 막아 준다.
     */
    Optional<FridgeMember> findByIdAndFridgeId(Long memberId, Long fridgeId);

    /**
     * 냉장고에서 특정 역할을 가진 구성원이 몇 명인지 센다.
     * 예) ADMIN 수 = 1이면 "마지막 운영자"이므로 탈퇴/강등을 막아야 한다는 판단에 쓴다.
     */
    long countByFridgeIdAndRole(Long fridgeId, MemberRole role);

    /**
     * [비관적 락] 냉장고 ID로 냉장고 행을 조회하면서 "쓰기 잠금"을 건다. (SQL: SELECT ... FOR UPDATE)
     *
     * <p>왜 필요한가? 운영자 A, B가 동시에 "서로를 강등"하면 둘 다 "아직 다른 운영자가 있네"라고 판단해서
     * 둘 다 통과 → 운영자가 0명이 되는 사고가 날 수 있다.
     * 먼저 온 요청이 냉장고 행을 잠그면, 나중에 온 요청은 앞 요청이 끝날 때까지(트랜잭션 종료) 기다린다.
     * → 같은 냉장고에 대한 구성원 변경이 "한 번에 하나씩 순서대로" 처리된다.
     *
     * <p>잠금은 트랜잭션이 끝나면(커밋/롤백) 자동으로 풀린다.
     * 구성원 탈퇴·강퇴·권한 변경·신청 수락/거절에서 사용한다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE) // 쓰기 잠금: 잠금이 풀릴 때까지 다른 트랜잭션은 이 행을 못 건드린다.
    @Query("select f from FridgeGroup f where f.id = :fridgeId") // 직접 작성한 JPQL(객체 대상 쿼리)
    Optional<FridgeGroup> lockFridgeById(@Param("fridgeId") Long fridgeId);

    /**
     * [비관적 락] 초대 코드로 냉장고를 찾으면서 동시에 잠금을 건다. 코드에 해당하는 냉장고가 없으면 빈 Optional.
     * 같은 냉장고에 여러 사람이 동시에 신청할 때 "중복 신청 검사"가 뚫리지 않도록 순서대로 처리하게 한다.
     * 참여 신청(requestJoin)에서 사용한다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FridgeGroup f where f.inviteCode = :inviteCode")
    Optional<FridgeGroup> lockFridgeByInviteCode(@Param("inviteCode") String inviteCode);

    /**
     * 사용자가 속한 모든 냉장고의 구성원 레코드를 조회한다. ("내 냉장고 목록"을 만들 때 쓰인다.)
     * 냉장고를 fetch join으로 함께 가져와 멤버마다 냉장고를 따로 조회하지 않는다.
     */
    @Query("select m from FridgeMember m join fetch m.fridge where m.user.id = :userId")
    List<FridgeMember> findWithFridgeByUserId(@Param("userId") Long userId);

    /**
     * 냉장고의 전체 구성원 수를 센다.
     * 탈퇴하려는 사람이 "마지막 한 명"인지(수 == 1) 판단해, 그렇다면 냉장고 자체를 삭제하는 데 쓴다.
     */
    long countByFridgeId(Long fridgeId);

    // 여러 냉장고의 구성원 수를 쿼리 한 번으로 센다. 목록 조회에서 냉장고마다 count를 보내지 않기 위함.
    @Query("select m.fridge.id as fridgeId, count(m) as memberCount "
            + "from FridgeMember m where m.fridge.id in :fridgeIds group by m.fridge.id")
    List<FridgeMemberCount> countByFridgeIds(@Param("fridgeIds") List<Long> fridgeIds);

    interface FridgeMemberCount {
        Long getFridgeId();

        Long getMemberCount();
    }

    //알림 전송 확인용 매서드
    List<FridgeMember> findAllByFridgeIdInAndRole(Collection<Long> fridgeIds, MemberRole role);
}