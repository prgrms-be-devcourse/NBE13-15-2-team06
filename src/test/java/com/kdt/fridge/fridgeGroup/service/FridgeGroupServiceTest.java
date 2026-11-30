package com.kdt.fridge.fridgeGroup.service;

import com.kdt.fridge.fridgeGroup.dto.FridgeCreateRequest;
import com.kdt.fridge.fridgeGroup.dto.FridgeResponse;
import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.fridgeGroup.repository.FridgeGroupRepository;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.notification.service.NotificationSettingManager;
import com.kdt.fridge.user.entity.User;
import com.kdt.fridge.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// B-2: 초대 코드 UNIQUE 충돌 시 재시도
@ExtendWith(MockitoExtension.class)
class FridgeGroupServiceTest {

    private static final long USER_ID = 7L;

    @Mock
    private FridgeGroupRepository fridgeGroupRepository;
    @Mock
    private FridgeMemberRepository fridgeMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private NotificationSettingManager notificationSettingManager;
    @Mock
    private PlatformTransactionManager transactionManager;

    private FridgeGroupService service;

    @BeforeEach
    void setUp() {
        service = new FridgeGroupService(fridgeGroupRepository, fridgeMemberRepository, userRepository,
                notificationSettingManager, new TransactionTemplate(transactionManager));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(mock(User.class)));
    }

    @Test
    void 초대코드가_충돌하면_새_트랜잭션으로_다시_시도한다() {
        when(fridgeGroupRepository.save(any(FridgeGroup.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'invite_code'"))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FridgeResponse response = service.create(USER_ID, new FridgeCreateRequest("우리집"));

        assertNotNull(response);
        verify(fridgeGroupRepository, times(2)).save(any(FridgeGroup.class));
        verify(transactionManager, times(1)).rollback(any());   // 실패한 시도는 롤백
        verify(transactionManager, times(1)).commit(any());     // 성공한 시도만 커밋
    }

    @Test
    void 계속_충돌하면_정해진_횟수만_시도하고_포기한다() {
        when(fridgeGroupRepository.save(any(FridgeGroup.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'invite_code'"));

        assertThrows(RuntimeException.class,
                () -> service.create(USER_ID, new FridgeCreateRequest("우리집")));

        verify(fridgeGroupRepository, times(FridgeGroupService.MAX_INVITE_CODE_ATTEMPTS))
                .save(any(FridgeGroup.class));
    }
}
