package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.fridgeGroup.repository.FridgeGroupRepository;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.user.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// FridgeMemberValidator 단위 테스트: 구성원/관리자/슈퍼관리자 검사, 없는 냉장고 404
@ExtendWith(MockitoExtension.class)
class FridgeMemberValidatorTest {

    private static final Long FRIDGE_ID = 10L;
    private static final Long USER_ID = 1L;

    @Mock private FridgeMemberRepository fridgeMemberRepository;
    @Mock private FridgeGroupRepository fridgeGroupRepository;   // validateFridgeExists에서 사용
    @InjectMocks private FridgeMemberValidator validator;

    private final FridgeGroup fridge = mock(FridgeGroup.class);
    private final User user = mock(User.class);

    @Test
    void 구성원이면_getMember가_구성원을_돌려준다() {
        FridgeMember member = FridgeMember.createMember(fridge, user);
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID)).thenReturn(Optional.of(member));

        assertThat(validator.getMember(FRIDGE_ID, USER_ID)).isSameAs(member);
    }

    @Test
    void 구성원이_아니면_getMember는_NOT_FRIDGE_MEMBER() {
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> validator.getMember(FRIDGE_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_MEMBER);
    }

    @Test
    void 일반_구성원이면_getAdmin은_NOT_FRIDGE_ADMIN() {
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID))
                .thenReturn(Optional.of(FridgeMember.createMember(fridge, user)));

        assertThatThrownBy(() -> validator.getAdmin(FRIDGE_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_ADMIN);
    }

    @Test
    void 관리자면_getAdmin이_구성원을_돌려준다() {
        FridgeMember admin = FridgeMember.createAdmin(fridge, user);
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID)).thenReturn(Optional.of(admin));

        assertThat(validator.getAdmin(FRIDGE_ID, USER_ID)).isSameAs(admin);
    }

    @Test
    void 슈퍼관리자도_getAdmin을_통과한다() {
        FridgeMember superAdmin = FridgeMember.createSuperAdmin(fridge, user);
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID)).thenReturn(Optional.of(superAdmin));

        assertThat(validator.getAdmin(FRIDGE_ID, USER_ID)).isSameAs(superAdmin);
    }

    @Test
    void 슈퍼관리자면_getSuperAdmin이_구성원을_돌려준다() {
        FridgeMember superAdmin = FridgeMember.createSuperAdmin(fridge, user);
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID)).thenReturn(Optional.of(superAdmin));

        assertThat(validator.getSuperAdmin(FRIDGE_ID, USER_ID)).isSameAs(superAdmin);
    }

    @Test
    void 관리자면_getSuperAdmin은_NOT_SUPER_ADMIN() {
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID))
                .thenReturn(Optional.of(FridgeMember.createAdmin(fridge, user)));

        assertThatThrownBy(() -> validator.getSuperAdmin(FRIDGE_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_SUPER_ADMIN);
    }

    @Test
    void 일반_구성원이면_getSuperAdmin은_NOT_SUPER_ADMIN() {
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID))
                .thenReturn(Optional.of(FridgeMember.createMember(fridge, user)));

        assertThatThrownBy(() -> validator.getSuperAdmin(FRIDGE_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_SUPER_ADMIN);
    }

    @Test
    void 구성원이_아니면_getSuperAdmin은_NOT_FRIDGE_MEMBER() {
        when(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> validator.getSuperAdmin(FRIDGE_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_MEMBER);
    }

    @Test
    void 초대_코드에_해당하는_냉장고가_없으면_INVALID_INVITE_CODE() {
        when(fridgeMemberRepository.lockFridgeByInviteCode("WRONG")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> validator.lockFridgeByInviteCode("WRONG"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INVITE_CODE);
    }

    // ───────────── 없는 냉장고 → 404 FRIDGE_NOT_FOUND ─────────────

    @Test
    void 잠글_냉장고가_없으면_FRIDGE_NOT_FOUND() {
        when(fridgeMemberRepository.lockFridgeById(FRIDGE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> validator.lockFridge(FRIDGE_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FRIDGE_NOT_FOUND);
    }

    @Test
    void 잠글_냉장고가_있으면_통과한다() {
        when(fridgeMemberRepository.lockFridgeById(FRIDGE_ID)).thenReturn(Optional.of(fridge));

        assertThatCode(() -> validator.lockFridge(FRIDGE_ID)).doesNotThrowAnyException();
    }

    @Test
    void 조회용_존재확인_냉장고가_없으면_FRIDGE_NOT_FOUND() {
        when(fridgeGroupRepository.existsById(FRIDGE_ID)).thenReturn(false);

        assertThatThrownBy(() -> validator.validateFridgeExists(FRIDGE_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FRIDGE_NOT_FOUND);
    }

    @Test
    void 조회용_존재확인_냉장고가_있으면_통과한다() {
        when(fridgeGroupRepository.existsById(FRIDGE_ID)).thenReturn(true);

        assertThatCode(() -> validator.validateFridgeExists(FRIDGE_ID)).doesNotThrowAnyException();
    }
}