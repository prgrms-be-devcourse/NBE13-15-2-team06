package com.kdt.fridge.groupmember.repository;

import com.kdt.fridge.groupmember.entity.JoinRequest;
import com.kdt.fridge.groupmember.entity.JoinRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * <p><b>[학습 순서 10/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [리포지토리] 참여 신청(JoinRequest)을 DB에서 저장/조회하는 창구.
 *
 * <p>리포지토리(Repository)란? DB와 직접 대화하는 계층이다. SQL을 직접 쓰지 않아도 된다.
 * {@code JpaRepository<JoinRequest, Long>}를 상속하면 save(저장), findById(조회), delete(삭제) 같은
 * 기본 기능이 공짜로 생긴다. (Long은 PK 타입)
 *
 * <p>아래 메서드들은 구현 코드가 없다! Spring Data JPA가 "메서드 이름"을 해석해서 SQL을 자동으로 만든다.
 * 예) findByIdAndFridgeId → {@code WHERE id = ? AND group_id = ?}
 *
 * <p>호출 위치: {@link com.kdt.fridge.groupmember.service.JoinRequestService}
 */
public interface JoinRequestRepository extends JpaRepository<JoinRequest, Long> {
    /**
     * "이 냉장고에, 이 사용자가, 이 상태로 낸 신청이 있나?" → true/false.
     * 참여 신청 시 PENDING 상태의 신청이 이미 있는지 확인해 "중복 신청"을 막는 데 쓴다.
     * (exists로 시작하면 존재 여부만 가볍게 확인한다.)
     */
    boolean existsByFridgeIdAndUserIdAndStatus(Long fridgeId, Long userId, JoinRequestStatus status);

    /**
     * 특정 냉장고의 특정 상태 신청들을 "신청 시각 오름차순(오래된 것부터)"으로 조회한다.
     * 이름 읽는 법: findAll(전부 찾기) + ByFridgeId(냉장고로) + AndStatus(상태로) + OrderByRequestedAtAsc(신청시각 오름차순)
     * 운영자가 보는 "대기 중인 신청 목록" 화면에 사용한다.
     */
    List<JoinRequest> findAllByFridgeIdAndStatusOrderByRequestedAtAsc(Long fridgeId, JoinRequestStatus status);

    /**
     * 신청 ID로 찾되, "지정한 냉장고에 속한 신청"일 때만 찾는다. (없으면 Optional.empty)
     * 다른 냉장고의 신청 ID를 몰래 넣어서 남의 냉장고 신청을 처리하는 것(권한 우회)을 막는다.
     */
    Optional<JoinRequest> findByIdAndFridgeId(Long requestId, Long fridgeId);
}
