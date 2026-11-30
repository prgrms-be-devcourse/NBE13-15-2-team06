package com.kdt.fridge.groupmember.entity;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * <p><b>[학습 순서 3/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [엔티티] "어떤 사용자가 어떤 냉장고의 구성원이다"라는 사실 하나를 DB 한 줄(row)로 저장하는 클래스.
 *
 * <p>엔티티(Entity)란? DB 테이블 한 개와 1:1로 대응되는 자바 클래스다.
 * 이 클래스의 객체 하나 = {@code group_members} 테이블의 행 하나이다.
 *
 * <p>왜 필요한가? 사용자(User)와 냉장고(FridgeGroup)는 "다대다(N:M)" 관계다.
 * (한 사용자가 여러 냉장고에 속할 수 있고, 한 냉장고에도 여러 사용자가 속한다.)
 * 다대다는 중간 테이블이 필요한데, 그 중간 테이블이 바로 이 클래스이며
 * 단순 연결뿐 아니라 "역할(role)"과 "가입 시각(joinedAt)"도 함께 담는다.
 *
 * <p>테이블 모양 예시:
 * <pre>
 *   id | group_id(냉장고) | user_id(사용자) | role   | joined_at
 *   ---+------------------+-----------------+--------+--------------------
 *    1 |        10        |        1        | ADMIN  | 2026-11-01 10:00
 *    2 |        10        |        2        | MEMBER | 2026-11-02 09:30
 * </pre>
 *
 * <p>{@code (group_id, user_id)} 유니크 제약: 같은 사용자가 같은 냉장고에 두 번 가입하는 것을
 * 자바 코드가 실수해도 DB가 최종적으로 막아 준다. (안전장치)
 *
 * <p>이 객체가 만들어지는 시점:
 * <ul>
 *   <li>냉장고 생성 시 → {@link #createAdmin} (만든 사람이 첫 운영자)</li>
 *   <li>참여 신청 수락 시 → {@link #createMember} (JoinRequestService.approve)</li>
 * </ul>
 */
@Entity // 이 클래스는 DB 테이블과 연결된 엔티티라고 JPA에게 알린다.
@Table(
        name = "group_members", // 실제 DB 테이블 이름
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"group_id", "user_id"} // 이 두 컬럼 조합은 중복될 수 없다.
        )
)
@Getter // 모든 필드의 getXxx() 메서드를 롬복이 자동 생성한다. (setter는 일부러 만들지 않음 → 함부로 값 변경 방지)
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA가 내부적으로 쓰는 기본 생성자. 외부에서는 못 쓰게 protected.
public class FridgeMember {
    // 구성원 레코드의 PK(기본키). 주의: 사용자 ID가 아니라 "이 소속 관계 한 건"의 번호이다.
    // 강퇴·권한 변경 API의 memberId가 바로 이 값이다.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // DB가 자동으로 1, 2, 3... 번호를 붙여 준다.
    private Long id;

    // 소속된 냉장고. DB에는 group_id 컬럼(외래키)으로 저장된다.
    // LAZY(지연 로딩): 이 필드를 실제로 사용할 때까지는 냉장고 정보를 DB에서 가져오지 않는다. (성능 절약)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private FridgeGroup fridge;

    // 소속된 사용자. DB에는 user_id 컬럼(외래키)으로 저장된다. 마찬가지로 지연 로딩.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 이 냉장고 안에서의 역할(ADMIN/MEMBER).
    // EnumType.STRING: DB에 숫자(0,1)가 아니라 "ADMIN" 같은 글자로 저장 → 나중에 enum 순서가 바뀌어도 안전하다.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberRole role;

    // 가입 시각. 객체가 만들어지는 순간 자동으로 기록되며, 구성원 목록을 "가입 순"으로 보여줄 때 기준이 된다.
    @Column(nullable = false)
    private LocalDateTime joinedAt;

    /**
     * [private 생성자] 밖에서 {@code new FridgeMember(...)}로 마음대로 만들지 못하게 막아 둔다.
     * 대신 아래의 {@link #createAdmin}, {@link #createMember}만 쓰게 해서
     * "역할을 빼먹고 만드는 실수"를 방지한다. 가입 시각은 여기서 현재 시각으로 자동 설정된다.
     */
    private FridgeMember(FridgeGroup fridge, User user, MemberRole role) {
        this.fridge = fridge;
        this.user = user;
        this.role = role;
        this.joinedAt = LocalDateTime.now();
    }

    /**
     * [정적 팩토리 메서드] 운영자(ADMIN) 구성원을 만든다.
     * 냉장고를 새로 만든 사용자를 "첫 운영자"로 등록할 때 사용한다.
     * (주의: 만들기만 할 뿐 DB 저장은 호출한 쪽에서 repository.save로 한다.)
     */
    public static FridgeMember createAdmin(FridgeGroup fridge, User user) {
        return new FridgeMember(fridge, user, MemberRole.ADMIN);
    }

    /**
     * [정적 팩토리 메서드] 일반 구성원(MEMBER)을 만든다.
     * 참여 신청이 수락되어 새 식구가 들어올 때 사용한다.
     */
    public static FridgeMember createMember(FridgeGroup fridge, User user) {
        return new FridgeMember(fridge, user, MemberRole.MEMBER);
    }

    /**
     * 구성원의 역할을 바꾼다. (예: MEMBER → ADMIN 승급, ADMIN → MEMBER 강등)
     *
     * <p>참고: 이 메서드는 값만 바꾼다. "마지막 운영자는 강등 불가" 같은 업무 규칙은
     * 엔티티가 아니라 서비스 계층(FridgeMemberService)에서 먼저 검사한다.
     * 트랜잭션 안에서 값이 바뀌면 JPA가 알아서 UPDATE 쿼리를 날린다(더티 체킹).
     */
    public void changeRole(MemberRole role) {
        this.role = role;
    }

    /**
     * 이 구성원이 운영자(ADMIN)인지 true/false로 알려 준다.
     * {@code member.getRole() == MemberRole.ADMIN}을 매번 쓰는 대신 {@code member.isAdmin()}으로 읽기 쉽게 쓴다.
     */
    public boolean isAdmin() {
        return this.role == MemberRole.ADMIN;
    }
}
