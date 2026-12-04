package com.kdt.fridge.groupmember.repository;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

// 구성원 저장소
public interface FridgeMemberRepository extends JpaRepository<FridgeMember, Long> {
    // 냉장고 전체 구성원 조회
    List<FridgeMember> findAllByFridgeId(Long fridgeId);

    // 가입 순 구성원 목록 조회 (회원 정보도 한 번에 조회해 N+1 방지)
    @EntityGraph(attributePaths = "user")
    List<FridgeMember> findAllByFridgeIdOrderByJoinedAtAscIdAsc(Long fridgeId);

    // 구성원 여부 확인
    boolean existsByFridgeIdAndUserId(Long fridgeId, Long userId);

    // 냉장고 + 사용자로 구성원 조회
    Optional<FridgeMember> findByFridgeIdAndUserId(Long fridgeId, Long userId);

    // 해당 냉장고 소속 구성원 조회
    Optional<FridgeMember> findByIdAndFridgeId(Long memberId, Long fridgeId);

    // 냉장고 행 비관적 락 (구성원 변경 동시성 제어)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FridgeGroup f where f.id = :fridgeId")
    Optional<FridgeGroup> lockFridgeById(@Param("fridgeId") Long fridgeId);

    // 초대 코드로 냉장고 조회 + 락
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FridgeGroup f where f.inviteCode = :inviteCode")
    Optional<FridgeGroup> lockFridgeByInviteCode(@Param("inviteCode") String inviteCode);

    // 사용자가 속한 구성원 목록 (냉장고 fetch join)
    @Query("select m from FridgeMember m join fetch m.fridge where m.user.id = :userId")
    List<FridgeMember> findWithFridgeByUserId(@Param("userId") Long userId);

    // 냉장고 구성원 수
    long countByFridgeId(Long fridgeId);

    // 여러 냉장고의 구성원 수 일괄 조회
    @Query("select m.fridge.id as fridgeId, count(m) as memberCount "
            + "from FridgeMember m where m.fridge.id in :fridgeIds group by m.fridge.id")
    List<FridgeMemberCount> countByFridgeIds(@Param("fridgeIds") List<Long> fridgeIds);

    interface FridgeMemberCount {
        Long getFridgeId();

        Long getMemberCount();
    }

    // 냉장고들에서 지정한 역할들에 해당하는 구성원 조회 (알림 대상용: 관리자 + 슈퍼관리자)
    List<FridgeMember> findAllByFridgeIdInAndRoleIn(Collection<Long> fridgeIds, Collection<MemberRole> roles);
}