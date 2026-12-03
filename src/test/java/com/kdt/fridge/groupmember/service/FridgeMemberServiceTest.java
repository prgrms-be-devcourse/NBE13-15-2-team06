package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.fridgeGroup.repository.FridgeGroupRepository;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.dto.FridgeMemberResponse;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.notification.service.NotificationSettingManager;
import com.kdt.fridge.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// FridgeMemberService 단위 테스트: 목록 조회, 냉장고 나가기, 강퇴, 권한 변경, 슈퍼관리자 위임 (DB 없이 Mock으로 검사)
@ExtendWith(MockitoExtension.class)
class FridgeMemberServiceTest {

    private static final Long FRIDGE_ID = 10L;
    private static final Long ME = 1L;        // 로그인한 사용자 ID
    private static final Long OTHER = 2L;     // 다른 사용자 ID
    private static final Long THIRD = 3L;     // 세 번째 사용자 ID

    @Mock private FridgeMemberRepository fridgeMemberRepository;
    @Mock private FridgeMemberValidator fridgeMemberValidator;
    @Mock private FridgeGroupRepository fridgeGroupRepository;
    @Mock private NotificationSettingManager notificationSettingManager;

    @InjectMocks
    private FridgeMemberService service;      // 위 가짜 4개를 생성자에 꽂아서 진짜 서비스를 만든다

    private final FridgeGroup fridge = mock(FridgeGroup.class);

    // ───────────────────────── 테스트 재료(픽스처) 만드는 도우미 ─────────────────────────

    // id와 닉네임만 대답하는 가짜 User
    private static User user(Long id) {
        User user = mock(User.class);
        lenient().when(user.getId()).thenReturn(id);                // lenient: 이 테스트에서 안 쓰여도 에러 내지 마
        lenient().when(user.getNickname()).thenReturn("user" + id);
        return user;
    }

    // 진짜 FridgeMember 엔티티. id는 DB가 붙여 주는 값이라 리플렉션으로 강제로 넣는다.
    private FridgeMember member(Long memberId, Long userId, MemberRole role) {
        FridgeMember m = switch (role) {
            case SUPER_ADMIN -> FridgeMember.createSuperAdmin(fridge, user(userId));
            case ADMIN -> FridgeMember.createAdmin(fridge, user(userId));
            case MEMBER -> FridgeMember.createMember(fridge, user(userId));
        };
        ReflectionTestUtils.setField(m, "id", memberId);
        return m;
    }

    // ───────────────────────────────── 구성원 목록 조회 ─────────────────────────────────

    @Nested
    @DisplayName("getMembers: 구성원 목록 조회")
    class GetMembers {

        @Test
        void 구성원이면_가입순_목록을_DTO로_돌려준다() {
            FridgeMember me = member(100L, ME, MemberRole.SUPER_ADMIN);
            FridgeMember other = member(101L, OTHER, MemberRole.MEMBER);
            when(fridgeMemberValidator.getMember(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.findAllByFridgeIdOrderByJoinedAtAscIdAsc(FRIDGE_ID))
                    .thenReturn(List.of(me, other));

            List<FridgeMemberResponse> result = service.getMembers(FRIDGE_ID, ME);

            assertThat(result).hasSize(2);
            assertThat(result.get(0).role()).isEqualTo(MemberRole.SUPER_ADMIN);
            assertThat(result.get(1).userId()).isEqualTo(OTHER);
            assertThat(result.get(1).nickname()).isEqualTo("user2");
        }

        @Test
        void 구성원이_아니면_NOT_FRIDGE_MEMBER_목록은_조회하지_않는다() {
            when(fridgeMemberValidator.getMember(FRIDGE_ID, ME))
                    .thenThrow(new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));

            assertThatThrownBy(() -> service.getMembers(FRIDGE_ID, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_MEMBER);

            verify(fridgeMemberRepository, never()).findAllByFridgeIdOrderByJoinedAtAscIdAsc(anyLong());
        }

        @Test
        void 없는_냉장고면_FRIDGE_NOT_FOUND_구성원_검사까지_가지_않는다() {
            doThrow(new BusinessException(ErrorCode.FRIDGE_NOT_FOUND))
                    .when(fridgeMemberValidator).validateFridgeExists(FRIDGE_ID);

            assertThatThrownBy(() -> service.getMembers(FRIDGE_ID, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.FRIDGE_NOT_FOUND);

            verify(fridgeMemberValidator, never()).getMember(anyLong(), anyLong()); // 403 판단까지 안 감
        }
    }

    // ───────────────────────────────── 냉장고 나가기 ─────────────────────────────────

    @Nested
    @DisplayName("leave: 냉장고 나가기")
    class Leave {

        @Test
        void 일반_구성원이_나가면_알림설정도_삭제된다() {
            FridgeMember me = member(100L, ME, MemberRole.MEMBER);
            when(fridgeMemberValidator.getMember(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.countByFridgeId(FRIDGE_ID)).thenReturn(3L);

            service.leave(FRIDGE_ID, ME);

            verify(fridgeMemberRepository).delete(me);
            verify(notificationSettingManager).deleteSetting(ME, FRIDGE_ID);
            verify(fridgeGroupRepository, never()).deleteById(anyLong()); // 냉장고는 남아 있어야 함
        }

        @Test
        void 관리자도_자유롭게_나갈_수_있다() {
            FridgeMember me = member(100L, ME, MemberRole.ADMIN);
            when(fridgeMemberValidator.getMember(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.countByFridgeId(FRIDGE_ID)).thenReturn(3L);

            service.leave(FRIDGE_ID, ME);

            verify(fridgeMemberRepository).delete(me);
            verify(notificationSettingManager).deleteSetting(ME, FRIDGE_ID);
        }

        @Test
        void 슈퍼관리자는_다른_구성원이_있으면_위임_전엔_나갈_수_없다() {
            FridgeMember me = member(100L, ME, MemberRole.SUPER_ADMIN);
            when(fridgeMemberValidator.getMember(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.countByFridgeId(FRIDGE_ID)).thenReturn(2L);

            assertThatThrownBy(() -> service.leave(FRIDGE_ID, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.SUPER_ADMIN_TRANSFER_REQUIRED);

            verify(fridgeMemberRepository, never()).delete(any(FridgeMember.class));
            verify(notificationSettingManager, never()).deleteSetting(anyLong(), anyLong());
        }

        @Test
        void 혼자_남은_슈퍼관리자가_나가면_냉장고도_삭제된다() {
            FridgeMember me = member(100L, ME, MemberRole.SUPER_ADMIN);
            when(fridgeMemberValidator.getMember(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.countByFridgeId(FRIDGE_ID)).thenReturn(1L);

            service.leave(FRIDGE_ID, ME);

            // 순서까지 검사: 잠금 → 구성원 삭제 → 냉장고 삭제 (FK 때문에 자식인 구성원을 먼저 지워야 함)
            InOrder order = inOrder(fridgeMemberValidator, fridgeMemberRepository, fridgeGroupRepository);
            order.verify(fridgeMemberValidator).lockFridge(FRIDGE_ID);
            order.verify(fridgeMemberRepository).delete(me);
            order.verify(fridgeGroupRepository).deleteById(FRIDGE_ID);
        }

        @Test
        void 구성원이_아니면_NOT_FRIDGE_MEMBER() {
            when(fridgeMemberValidator.getMember(FRIDGE_ID, ME))
                    .thenThrow(new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));

            assertThatThrownBy(() -> service.leave(FRIDGE_ID, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_MEMBER);

            verify(fridgeMemberRepository, never()).delete(any(FridgeMember.class));
        }

        @Test
        void 없는_냉장고면_FRIDGE_NOT_FOUND() {
            doThrow(new BusinessException(ErrorCode.FRIDGE_NOT_FOUND))
                    .when(fridgeMemberValidator).lockFridge(FRIDGE_ID);

            assertThatThrownBy(() -> service.leave(FRIDGE_ID, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.FRIDGE_NOT_FOUND);

            verify(fridgeMemberValidator, never()).getMember(anyLong(), anyLong());
        }
    }

    // ───────────────────────────────── 강퇴 ─────────────────────────────────

    @Nested
    @DisplayName("kick: 구성원 강퇴")
    class Kick {

        @Test
        void 관리자는_일반_멤버를_강퇴하고_그_사람의_알림설정을_삭제한다() {
            FridgeMember admin = member(100L, ME, MemberRole.ADMIN);
            FridgeMember target = member(101L, OTHER, MemberRole.MEMBER);
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, ME)).thenReturn(admin);
            when(fridgeMemberRepository.findByIdAndFridgeId(101L, FRIDGE_ID)).thenReturn(Optional.of(target));

            service.kick(FRIDGE_ID, 101L, ME);

            verify(fridgeMemberValidator).lockFridge(FRIDGE_ID);
            verify(fridgeMemberRepository).delete(target);
            verify(notificationSettingManager).deleteSetting(OTHER, FRIDGE_ID); // 강퇴당한 사람(OTHER)의 설정
        }

        @Test
        void 슈퍼관리자는_관리자를_강퇴할_수_있다() {
            FridgeMember superAdmin = member(100L, ME, MemberRole.SUPER_ADMIN);
            FridgeMember target = member(101L, OTHER, MemberRole.ADMIN);
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, ME)).thenReturn(superAdmin);
            when(fridgeMemberRepository.findByIdAndFridgeId(101L, FRIDGE_ID)).thenReturn(Optional.of(target));

            service.kick(FRIDGE_ID, 101L, ME);

            verify(fridgeMemberRepository).delete(target);
        }

        @Test
        void 관리자는_다른_관리자를_강퇴할_수_없다_NOT_SUPER_ADMIN() {
            FridgeMember admin = member(100L, ME, MemberRole.ADMIN);
            FridgeMember target = member(101L, OTHER, MemberRole.ADMIN);
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, ME)).thenReturn(admin);
            when(fridgeMemberRepository.findByIdAndFridgeId(101L, FRIDGE_ID)).thenReturn(Optional.of(target));

            assertThatThrownBy(() -> service.kick(FRIDGE_ID, 101L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_SUPER_ADMIN);

            verify(fridgeMemberRepository, never()).delete(any(FridgeMember.class));
        }

        @Test
        void 관리자는_슈퍼관리자를_강퇴할_수_없다_CANNOT_KICK_SUPER_ADMIN() {
            FridgeMember admin = member(100L, ME, MemberRole.ADMIN);
            FridgeMember superAdmin = member(101L, OTHER, MemberRole.SUPER_ADMIN);
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, ME)).thenReturn(admin);
            when(fridgeMemberRepository.findByIdAndFridgeId(101L, FRIDGE_ID)).thenReturn(Optional.of(superAdmin));

            assertThatThrownBy(() -> service.kick(FRIDGE_ID, 101L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.CANNOT_KICK_SUPER_ADMIN);

            verify(fridgeMemberRepository, never()).delete(any(FridgeMember.class));
        }

        @Test
        void 자기_자신은_강퇴할_수_없다_CANNOT_KICK_SELF() {
            FridgeMember superAdmin = member(100L, ME, MemberRole.SUPER_ADMIN);
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, ME)).thenReturn(superAdmin);
            when(fridgeMemberRepository.findByIdAndFridgeId(100L, FRIDGE_ID)).thenReturn(Optional.of(superAdmin));

            assertThatThrownBy(() -> service.kick(FRIDGE_ID, 100L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.CANNOT_KICK_SELF);

            verify(fridgeMemberRepository, never()).delete(any(FridgeMember.class));
        }

        @Test
        void 일반_멤버는_강퇴할_수_없다_NOT_FRIDGE_ADMIN() {
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, ME))
                    .thenThrow(new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN));

            assertThatThrownBy(() -> service.kick(FRIDGE_ID, 101L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_ADMIN);

            verify(fridgeMemberRepository, never()).delete(any(FridgeMember.class));
            verify(notificationSettingManager, never()).deleteSetting(anyLong(), anyLong());
        }

        @Test
        void 이_냉장고의_구성원이_아닌_memberId면_MEMBER_NOT_FOUND() {
            FridgeMember admin = member(100L, ME, MemberRole.ADMIN);
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, ME)).thenReturn(admin);
            when(fridgeMemberRepository.findByIdAndFridgeId(999L, FRIDGE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.kick(FRIDGE_ID, 999L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
        }

        @Test
        void 없는_냉장고면_FRIDGE_NOT_FOUND_아무것도_삭제하지_않는다() {
            doThrow(new BusinessException(ErrorCode.FRIDGE_NOT_FOUND))
                    .when(fridgeMemberValidator).lockFridge(FRIDGE_ID);

            assertThatThrownBy(() -> service.kick(FRIDGE_ID, 101L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.FRIDGE_NOT_FOUND);

            verify(fridgeMemberValidator, never()).getAdmin(anyLong(), anyLong());
            verify(fridgeMemberRepository, never()).delete(any(FridgeMember.class));
        }
    }

    // ───────────────────────────────── 권한 변경 ─────────────────────────────────

    @Nested
    @DisplayName("changeRole: 관리자 권한 부여 / 회수 (슈퍼관리자만)")
    class ChangeRole {

        @Test
        void 슈퍼관리자는_일반_멤버를_관리자로_올린다() {
            FridgeMember target = member(101L, OTHER, MemberRole.MEMBER);
            when(fridgeMemberRepository.findByIdAndFridgeId(101L, FRIDGE_ID)).thenReturn(Optional.of(target));

            FridgeMemberResponse response = service.changeRole(FRIDGE_ID, 101L, MemberRole.ADMIN, ME);

            assertThat(target.getRole()).isEqualTo(MemberRole.ADMIN);   // 엔티티 값이 바뀜 (→ 더티 체킹으로 UPDATE)
            assertThat(response.role()).isEqualTo(MemberRole.ADMIN);
            verify(fridgeMemberValidator).getSuperAdmin(FRIDGE_ID, ME);  // 요청자가 슈퍼관리자인지 검사했는지
        }

        @Test
        void 슈퍼관리자는_관리자를_일반_멤버로_내린다() {
            FridgeMember target = member(101L, OTHER, MemberRole.ADMIN);
            when(fridgeMemberRepository.findByIdAndFridgeId(101L, FRIDGE_ID)).thenReturn(Optional.of(target));

            service.changeRole(FRIDGE_ID, 101L, MemberRole.MEMBER, ME);

            assertThat(target.getRole()).isEqualTo(MemberRole.MEMBER);
        }

        @Test
        void 관리자는_권한을_바꿀_수_없다_NOT_SUPER_ADMIN() {
            when(fridgeMemberValidator.getSuperAdmin(FRIDGE_ID, ME))
                    .thenThrow(new BusinessException(ErrorCode.NOT_SUPER_ADMIN));

            assertThatThrownBy(() -> service.changeRole(FRIDGE_ID, 101L, MemberRole.ADMIN, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_SUPER_ADMIN);

            verify(fridgeMemberRepository, never()).findByIdAndFridgeId(anyLong(), anyLong());
        }

        @Test
        void SUPER_ADMIN으로_바꾸는_요청은_거부된다_위임_API를_써야_함() {
            assertThatThrownBy(() -> service.changeRole(FRIDGE_ID, 101L, MemberRole.SUPER_ADMIN, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.CANNOT_CHANGE_SUPER_ADMIN_ROLE);

            verify(fridgeMemberRepository, never()).findByIdAndFridgeId(anyLong(), anyLong());
        }

        @Test
        void 슈퍼관리자_자신의_역할은_바꿀_수_없고_그대로다() {
            FridgeMember superAdmin = member(100L, ME, MemberRole.SUPER_ADMIN);
            when(fridgeMemberRepository.findByIdAndFridgeId(100L, FRIDGE_ID)).thenReturn(Optional.of(superAdmin));

            assertThatThrownBy(() -> service.changeRole(FRIDGE_ID, 100L, MemberRole.MEMBER, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.CANNOT_CHANGE_SUPER_ADMIN_ROLE);

            assertThat(superAdmin.getRole()).isEqualTo(MemberRole.SUPER_ADMIN); // 예외가 났으니 값이 바뀌면 안 됨
        }

        @Test
        void 대상_구성원이_없으면_MEMBER_NOT_FOUND() {
            when(fridgeMemberRepository.findByIdAndFridgeId(999L, FRIDGE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.changeRole(FRIDGE_ID, 999L, MemberRole.ADMIN, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
        }
    }

    // ───────────────────────────────── 슈퍼관리자 위임 ─────────────────────────────────

    @Nested
    @DisplayName("transferSuperAdmin: 슈퍼관리자 위임")
    class TransferSuperAdmin {

        @Test
        void 위임하면_대상은_SUPER_ADMIN_나는_ADMIN이_된다() {
            FridgeMember me = member(100L, ME, MemberRole.SUPER_ADMIN);
            FridgeMember target = member(101L, OTHER, MemberRole.MEMBER);
            when(fridgeMemberValidator.getSuperAdmin(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.findByIdAndFridgeId(101L, FRIDGE_ID)).thenReturn(Optional.of(target));

            FridgeMemberResponse response = service.transferSuperAdmin(FRIDGE_ID, 101L, ME);

            assertThat(target.getRole()).isEqualTo(MemberRole.SUPER_ADMIN);
            assertThat(me.getRole()).isEqualTo(MemberRole.ADMIN);   // 슈퍼관리자는 항상 1명
            assertThat(response.memberId()).isEqualTo(101L);
            verify(fridgeMemberValidator).lockFridge(FRIDGE_ID);
        }

        @Test
        void 관리자에게도_위임할_수_있다() {
            FridgeMember me = member(100L, ME, MemberRole.SUPER_ADMIN);
            FridgeMember target = member(102L, THIRD, MemberRole.ADMIN);
            when(fridgeMemberValidator.getSuperAdmin(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.findByIdAndFridgeId(102L, FRIDGE_ID)).thenReturn(Optional.of(target));

            service.transferSuperAdmin(FRIDGE_ID, 102L, ME);

            assertThat(target.getRole()).isEqualTo(MemberRole.SUPER_ADMIN);
            assertThat(me.getRole()).isEqualTo(MemberRole.ADMIN);
        }

        @Test
        void 자기_자신에게는_위임할_수_없다_CANNOT_TRANSFER_TO_SELF() {
            FridgeMember me = member(100L, ME, MemberRole.SUPER_ADMIN);
            when(fridgeMemberValidator.getSuperAdmin(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.findByIdAndFridgeId(100L, FRIDGE_ID)).thenReturn(Optional.of(me));

            assertThatThrownBy(() -> service.transferSuperAdmin(FRIDGE_ID, 100L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.CANNOT_TRANSFER_TO_SELF);

            assertThat(me.getRole()).isEqualTo(MemberRole.SUPER_ADMIN);
        }

        @Test
        void 슈퍼관리자가_아니면_위임할_수_없다_NOT_SUPER_ADMIN() {
            when(fridgeMemberValidator.getSuperAdmin(FRIDGE_ID, ME))
                    .thenThrow(new BusinessException(ErrorCode.NOT_SUPER_ADMIN));

            assertThatThrownBy(() -> service.transferSuperAdmin(FRIDGE_ID, 101L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_SUPER_ADMIN);

            verify(fridgeMemberRepository, never()).findByIdAndFridgeId(anyLong(), anyLong());
        }

        @Test
        void 대상이_없으면_MEMBER_NOT_FOUND_내_역할도_그대로() {
            FridgeMember me = member(100L, ME, MemberRole.SUPER_ADMIN);
            when(fridgeMemberValidator.getSuperAdmin(FRIDGE_ID, ME)).thenReturn(me);
            when(fridgeMemberRepository.findByIdAndFridgeId(999L, FRIDGE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.transferSuperAdmin(FRIDGE_ID, 999L, ME))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.MEMBER_NOT_FOUND);

            assertThat(me.getRole()).isEqualTo(MemberRole.SUPER_ADMIN);
        }
    }
}