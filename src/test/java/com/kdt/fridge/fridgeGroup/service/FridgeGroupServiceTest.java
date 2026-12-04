package com.kdt.fridge.fridgeGroup.service;

import com.kdt.fridge.fridgeGroup.dto.FridgeCreateRequest;
import com.kdt.fridge.fridgeGroup.dto.FridgeResponse;
import com.kdt.fridge.fridgeGroup.dto.FridgeUpdateRequest;
import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.fridgeGroup.repository.FridgeGroupRepository;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.notification.service.NotificationSettingManager;
import com.kdt.fridge.user.entity.User;
import com.kdt.fridge.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

class FridgeGroupServiceTest {

    private static final long USER_ID = 7L;
    private static final long FRIDGE_ID = 1L;

    private FridgeGroupRepository fridgeGroupRepository;
    private FridgeMemberRepository fridgeMemberRepository;
    private UserRepository userRepository;
    private FridgeGroupService service;

    // 각 테스트 직전에 실행된다. 리포지토리는 가짜, 서비스만 진짜.
    @BeforeEach
    void setUp() {
        fridgeGroupRepository = mock(FridgeGroupRepository.class);
        fridgeMemberRepository = mock(FridgeMemberRepository.class);
        userRepository = mock(UserRepository.class);
        service = new FridgeGroupService(
                fridgeGroupRepository,
                fridgeMemberRepository,
                userRepository,
                mock(NotificationSettingManager.class),
                new TransactionTemplate(mock(PlatformTransactionManager.class)));
    }

    @Test
    void NotFoundFridgeUpdateTest() {
        //냉장고가 없을시 오류 발생
        given(fridgeGroupRepository.findById(99L)).willReturn(Optional.empty());
        BusinessException e = assertThrows(BusinessException.class, ()->
                service.updateName(USER_ID,99L,new FridgeUpdateRequest("new name")));

        assertEquals(ErrorCode.FRIDGE_NOT_FOUND,e.getErrorCode());
        verifyNoInteractions(fridgeMemberRepository);
    }

    @Test
    void NotAdminFridgeUpdateTest(){
        // 준비: 냉장고는 있고, 요청한 사람은 MEMBER 역할의 구성원이다
        FridgeGroup fridge = new FridgeGroup("우리집", "abcd1234");
        FridgeMember member = FridgeMember.createMember(fridge, mock(User.class));
        given(fridgeGroupRepository.findById(FRIDGE_ID)).willReturn(Optional.of(fridge));
        given(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID))
                .willReturn(Optional.of(member));

        BusinessException e = assertThrows(BusinessException.class, () ->
                service.updateName(USER_ID,FRIDGE_ID,new FridgeUpdateRequest("new name")));

        assertEquals(ErrorCode.NOT_FRIDGE_ADMIN,e.getErrorCode());
        assertEquals("우리집", fridge.getName());
    }

    @Test
    void NotFridgeMember() {
        FridgeGroup myFridge = new FridgeGroup("내가 소속된 냉장고", "abc123");
        FridgeGroup otherFridge = new FridgeGroup("내가 소속되지 않은 냉장고", "xyz789");
        long otherFridgeId = FRIDGE_ID + 1;

        // 나는 1번 냉장고의 구성원이다
        given(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID))
                .willReturn(Optional.of(FridgeMember.createMember(myFridge, mock(User.class))));
        // 2번 냉장고는 존재하지만, 나는 구성원이 아니다
        given(fridgeGroupRepository.findById(otherFridgeId)).willReturn(Optional.of(otherFridge));
        given(fridgeMemberRepository.findByFridgeIdAndUserId(otherFridgeId, USER_ID))
                .willReturn(Optional.empty());

        BusinessException e = assertThrows(BusinessException.class, () ->
                service.updateName(USER_ID, otherFridgeId, new FridgeUpdateRequest("new name")));

        assertEquals(ErrorCode.NOT_FRIDGE_MEMBER, e.getErrorCode());
        assertEquals("내가 소속되지 않은 냉장고", otherFridge.getName());
    }

    @Test
    void AdminUpdateFridge(){
        FridgeGroup fridgeGroup = new FridgeGroup("내가 만든 냉장고","123456");

        given(fridgeGroupRepository.findById(FRIDGE_ID)).willReturn(Optional.of(fridgeGroup));
        given(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID,USER_ID))
                .willReturn(Optional.of(FridgeMember.createAdmin(fridgeGroup,mock(User.class))));

        FridgeResponse response = service.updateName(USER_ID, FRIDGE_ID, new FridgeUpdateRequest("new name"));

        assertEquals("new name", response.name());
        assertEquals("ADMIN", response.myRole());
        assertEquals("new name", fridgeGroup.getName());
    }

    @Test
    void CreateFridgePersonIsSuperAdmin(){
        // 준비: 사용자는 존재하고, 저장은 받은 객체를 그대로 돌려준다
        given(userRepository.findById(USER_ID)).willReturn(Optional.of(mock(User.class)));
        given(fridgeGroupRepository.save(any(FridgeGroup.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        FridgeResponse response = service.create(USER_ID,new FridgeCreateRequest("냉장고"));

        assertEquals("SUPER_ADMIN",response.myRole());
        // 검증: 냉장고를 만든 사람은 슈퍼관리자로 저장된다
        ArgumentCaptor<FridgeMember> captor = ArgumentCaptor.forClass(FridgeMember.class);
        verify(fridgeMemberRepository).save(captor.capture());
        assertTrue(captor.getValue().isSuperAdmin());
    }

    @Test
    void inviteCodeLengthTest(){
        //냉장고 그룸을 생성해서 만듬 있어야 됨
        given(userRepository.findById(USER_ID)).willReturn(Optional.of(mock(User.class)));
        given(fridgeGroupRepository.save(any(FridgeGroup.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        FridgeResponse response = service.create(USER_ID,new FridgeCreateRequest("냉장고"));

        ArgumentCaptor<FridgeGroup> captor = ArgumentCaptor.forClass(FridgeGroup.class);
        verify(fridgeGroupRepository).save(captor.capture());
        assertEquals(8,captor.getValue().getInviteCode().length());
    }

    @Test
    void SuperAdminCanUpdateFridgeName(){
        // 슈퍼관리자도 이름 수정 가능
        FridgeGroup fridgeGroup = new FridgeGroup("내가 만든 냉장고","123456");
        given(fridgeGroupRepository.findById(FRIDGE_ID)).willReturn(Optional.of(fridgeGroup));
        given(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID,USER_ID))
                .willReturn(Optional.of(FridgeMember.createSuperAdmin(fridgeGroup,mock(User.class))));

        FridgeResponse response = service.updateName(USER_ID, FRIDGE_ID, new FridgeUpdateRequest("new name"));

        assertEquals("new name", fridgeGroup.getName());
        assertEquals("SUPER_ADMIN", response.myRole());
    }

    @Test
    void AdminCannotDeleteFridge(){
        // 관리자는 냉장고 삭제 불가 → NOT_SUPER_ADMIN, 아무것도 지우지 않음
        FridgeGroup fridge = new FridgeGroup("우리집", "abcd1234");
        given(fridgeMemberRepository.lockFridgeById(FRIDGE_ID)).willReturn(Optional.of(fridge));
        given(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID))
                .willReturn(Optional.of(FridgeMember.createAdmin(fridge, mock(User.class))));

        BusinessException e = assertThrows(BusinessException.class, () -> service.delete(USER_ID, FRIDGE_ID));

        assertEquals(ErrorCode.NOT_SUPER_ADMIN, e.getErrorCode());
        verify(fridgeGroupRepository, never()).delete(any(FridgeGroup.class));
    }

    @Test
    void SuperAdminDeletesFridge(){
        // 슈퍼관리자는 냉장고 삭제 가능
        FridgeGroup fridge = new FridgeGroup("우리집", "abcd1234");
        given(fridgeMemberRepository.lockFridgeById(FRIDGE_ID)).willReturn(Optional.of(fridge));
        given(fridgeMemberRepository.findByFridgeIdAndUserId(FRIDGE_ID, USER_ID))
                .willReturn(Optional.of(FridgeMember.createSuperAdmin(fridge, mock(User.class))));

        service.delete(USER_ID, FRIDGE_ID);

        verify(fridgeGroupRepository).delete(fridge);
    }
}
