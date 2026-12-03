package com.kdt.fridge.groupmember.entity;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 냉장고 구성원 (사용자-냉장고 소속 관계와 역할)
@Entity
@Table(
        name = "group_members",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"group_id", "user_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FridgeMember {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private FridgeGroup fridge;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MemberRole role;

    @Column(nullable = false)
    private LocalDateTime joinedAt;

    private FridgeMember(FridgeGroup fridge, User user, MemberRole role) {
        this.fridge = fridge;
        this.user = user;
        this.role = role;
        this.joinedAt = LocalDateTime.now();
    }

    // 슈퍼관리자 구성원 생성 (냉장고 생성자)
    public static FridgeMember createSuperAdmin(FridgeGroup fridge, User user) {
        return new FridgeMember(fridge, user, MemberRole.SUPER_ADMIN);
    }

    // 관리자 구성원 생성 (테스트용)
    public static FridgeMember createAdmin(FridgeGroup fridge, User user) {
        return new FridgeMember(fridge, user, MemberRole.ADMIN);
    }

    // 일반 구성원 생성 (참여 신청 수락 시)
    public static FridgeMember createMember(FridgeGroup fridge, User user) {
        return new FridgeMember(fridge, user, MemberRole.MEMBER);
    }

    // 역할 변경
    public void changeRole(MemberRole role) {
        this.role = role;
    }

    // 관리자 이상인지 (관리자 또는 슈퍼관리자)
    public boolean isAdmin() {
        return this.role == MemberRole.ADMIN || this.role == MemberRole.SUPER_ADMIN;
    }

    // 슈퍼관리자인지
    public boolean isSuperAdmin() {
        return this.role == MemberRole.SUPER_ADMIN;
    }
}