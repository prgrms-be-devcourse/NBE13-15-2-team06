package com.kdt.fridge.groupmember.entity;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * <p><b>[학습 순서 4/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [엔티티] "누가 어떤 냉장고에 들어오고 싶다고 신청했다"는 기록 한 건을 DB에 저장하는 클래스.
 * ({@code join_requests} 테이블의 행 하나 = 이 객체 하나)
 *
 * <p>전체 흐름에서의 위치:
 * <pre>
 *   사용자: 초대 코드 입력 ──▶ JoinRequest 생성 (status = PENDING, 대기)
 *                                   │
 *            운영자가 신청 목록 확인 ┤
 *                                   ├─ 수락 ──▶ status = APPROVED + FridgeMember(구성원) 생성
 *                                   └─ 거절 ──▶ status = REJECTED
 * </pre>
 *
 * <p>핵심 규칙: 한 번 처리(수락/거절)된 신청은 다시 처리할 수 없다.
 * 이 규칙을 {@link #validatePending()}이 엔티티 안에서 직접 지킨다.
 *
 * <p>주의: 수락해도 "구성원 추가"는 이 클래스가 하지 않는다.
 * 이 클래스는 신청서의 상태만 관리하고, 구성원 추가는 JoinRequestService가 맡는다. (역할 분리)
 */
@Entity
@Table(name = "join_requests") // 실제 DB 테이블 이름
@Getter // getXxx() 자동 생성
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA 전용 기본 생성자 (외부 사용 금지)
public class JoinRequest {
    // 참여 신청 한 건의 PK(번호). DB가 자동으로 증가시켜 준다.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 참여를 신청한 대상 냉장고. (지연 로딩: 실제로 쓸 때 DB에서 가져옴)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private FridgeGroup fridge;

    // 참여를 신청한 사용자. (지연 로딩)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 신청의 현재 상태(PENDING/APPROVED/REJECTED). DB에는 글자 그대로 저장한다.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JoinRequestStatus status;

    // 신청이 접수된 시각. 객체 생성 시 자동 기록되며, 운영자의 대기 목록을 "오래된 순"으로 보여줄 때 쓴다.
    @Column(nullable = false)
    private LocalDateTime requestedAt;

    // 수락/거절이 처리된 시각. 아직 대기 중(PENDING)이면 null(비어 있음)이다.
    private LocalDateTime decidedAt;

    /**
     * [private 생성자] 외부에서 직접 new 하지 못하게 막는다.
     * 어떻게 만들어도 항상 "PENDING 상태 + 현재 시각"으로 시작하도록 보장한다.
     */
    private JoinRequest(FridgeGroup fridge, User user) {
        this.fridge = fridge;
        this.user = user;
        this.status = JoinRequestStatus.PENDING;
        this.requestedAt = LocalDateTime.now();
    }

    /**
     * [정적 팩토리 메서드] 대기(PENDING) 상태의 새 참여 신청을 만든다.
     * (만들기만 할 뿐, DB 저장은 서비스에서 repository.save로 한다.)
     */
    public static JoinRequest create(FridgeGroup fridge, User user) {
        return new JoinRequest(fridge, user);
    }

    /**
     * 신청을 "수락됨(APPROVED)"으로 바꾸고 처리 시각을 기록한다.
     * 순서: ① 아직 PENDING인지 검사 → ② 상태 변경 → ③ 처리 시각 기록.
     * 이미 처리된 신청이면 {@code JOIN_REQUEST_ALREADY_PROCESSED} 예외가 발생한다.
     * (구성원 추가는 여기서 하지 않고 서비스가 따로 한다.)
     */
    public void approve() {
        validatePending();
        this.status = JoinRequestStatus.APPROVED;
        this.decidedAt = LocalDateTime.now();
    }

    /**
     * 신청을 "거절됨(REJECTED)"으로 바꾸고 처리 시각을 기록한다.
     * 이미 처리된 신청이면 {@code JOIN_REQUEST_ALREADY_PROCESSED} 예외가 발생한다.
     */
    public void reject() {
        validatePending();
        this.status = JoinRequestStatus.REJECTED;
        this.decidedAt = LocalDateTime.now();
    }

    /**
     * 신청이 아직 대기(PENDING) 상태인지 검사한다.
     * 수락/거절 두 메서드가 공통으로 쓰는 검사로, 같은 신청을 두 번 처리(예: 수락 후 또 거절)하는 것을 막는다.
     * PENDING이 아니면 예외를 던져 작업을 중단시킨다.
     */
    private void validatePending() {
        if (this.status != JoinRequestStatus.PENDING) {
            throw new BusinessException(ErrorCode.JOIN_REQUEST_ALREADY_PROCESSED);
        }
    }
}
