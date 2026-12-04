package com.kdt.fridge.groupmember.repository;

import com.kdt.fridge.groupmember.entity.JoinRequest;
import com.kdt.fridge.groupmember.entity.JoinRequestStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

// 참여 신청 저장소
public interface JoinRequestRepository extends JpaRepository<JoinRequest, Long> {
    // 대기 중인 중복 신청 여부
    boolean existsByFridgeIdAndUserIdAndStatus(Long fridgeId, Long userId, JoinRequestStatus status);

    // 냉장고의 상태별 신청 목록 (오래된 순, 신청자·냉장고 정보도 한 번에 조회해 N+1 방지)
    @EntityGraph(attributePaths = {"user", "fridge"})
    List<JoinRequest> findAllByFridgeIdAndStatusOrderByRequestedAtAsc(Long fridgeId, JoinRequestStatus status);

    // 해당 냉장고 소속 신청 조회
    Optional<JoinRequest> findByIdAndFridgeId(Long requestId, Long fridgeId);
}