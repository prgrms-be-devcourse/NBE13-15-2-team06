package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.dto.JoinRequestApproveResponse;
import com.kdt.fridge.groupmember.dto.JoinRequestResponse;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.JoinRequest;
import com.kdt.fridge.groupmember.entity.JoinRequestStatus;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.groupmember.repository.JoinRequestRepository;
import com.kdt.fridge.notification.service.NotificationSettingManager;
import com.kdt.fridge.user.entity.User;
import com.kdt.fridge.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// JoinRequestService 단위 테스트: 참여 신청, 대기 목록 조회, 수락, 거절
@ExtendWith(MockitoExtension.class)
class JoinRequestServiceTest {

    private static final Long FRIDGE_ID = 10L;
    private static final Long ADMIN = 1L;        // 냉장고 관리자 사용자 ID
    private static final Long APPLICANT = 5L;    // 신청자 사용자 ID
    private static final String CODE = "ABC123"; // 초대 코드

    @Mock private JoinRequestRepository joinRequestRepository;
    @Mock private FridgeMemberRepository fridgeMemberRepository;
    @Mock private UserRepository userRepository;
    @Mock private FridgeMemberValidator fridgeMemberValidator;
    @Mock private NotificationSettingManager notificationSettingManager;

    @InjectMocks
    private JoinRequestService service;

    private FridgeGroup fridge;
    private User applicant;

    @BeforeEach
    void setUp() {
        // DTO 변환(JoinRequestResponse.from)이 냉장고 id/이름, 사용자 id/닉네임을 꺼내 쓰므로 미리 대답을 정해 둔다
        fridge = mock(FridgeGroup.class);
        lenient().when(fridge.getId()).thenReturn(FRIDGE_ID);
        lenient().when(fridge.getName()).thenReturn("우리집 냉장고");

        applicant = mock(User.class);
        lenient().when(applicant.getId()).thenReturn(APPLICANT);
        lenient().when(applicant.getNickname()).thenReturn("철수");
    }

    // PENDING 상태의 진짜 신청서 엔티티 (id는 리플렉션으로 주입)
    private JoinRequest pendingRequest(Long requestId) {
        JoinRequest request = JoinRequest.create(fridge, applicant);
        ReflectionTestUtils.setField(request, "id", requestId);
        return request;
    }

    // ───────────────────────────────── 참여 신청 ─────────────────────────────────

    @Nested
    @DisplayName("requestJoin: 초대 코드로 참여 신청")
    class RequestJoin {

        @Test
        void 조건을_모두_통과하면_PENDING_신청서가_저장된다() {
            when(fridgeMemberValidator.lockFridgeByInviteCode(CODE)).thenReturn(fridge);
            when(fridgeMemberRepository.existsByFridgeIdAndUserId(FRIDGE_ID, APPLICANT)).thenReturn(false);
            when(joinRequestRepository.existsByFridgeIdAndUserIdAndStatus(FRIDGE_ID, APPLICANT, JoinRequestStatus.PENDING))
                    .thenReturn(false);
            when(userRepository.findById(APPLICANT)).thenReturn(Optional.of(applicant));
            // save(x)를 부르면 받은 x를 그대로 돌려준다 (진짜 DB처럼 흉내)
            when(joinRequestRepository.save(any(JoinRequest.class))).thenAnswer(inv -> inv.getArgument(0));

            JoinRequestResponse response = service.requestJoin(CODE, APPLICANT);

            assertThat(response.status()).isEqualTo(JoinRequestStatus.PENDING);
            assertThat(response.fridgeId()).isEqualTo(FRIDGE_ID);
            assertThat(response.userId()).isEqualTo(APPLICANT);
            assertThat(response.decidedAt()).isNull();              // 아직 처리 전
        }

        @Test
        void 초대_코드가_틀리면_INVALID_INVITE_CODE() {
            when(fridgeMemberValidator.lockFridgeByInviteCode("WRONG"))
                    .thenThrow(new BusinessException(ErrorCode.INVALID_INVITE_CODE));

            assertThatThrownBy(() -> service.requestJoin("WRONG", APPLICANT))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INVITE_CODE);

            verify(joinRequestRepository, never()).save(any());
        }

        @Test
        void 이미_구성원이면_ALREADY_FRIDGE_MEMBER() {
            when(fridgeMemberValidator.lockFridgeByInviteCode(CODE)).thenReturn(fridge);
            when(fridgeMemberRepository.existsByFridgeIdAndUserId(FRIDGE_ID, APPLICANT)).thenReturn(true);

            assertThatThrownBy(() -> service.requestJoin(CODE, APPLICANT))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.ALREADY_FRIDGE_MEMBER);

            verify(joinRequestRepository, never()).save(any());
        }

        @Test
        void 대기_중인_신청이_있으면_DUPLICATE_JOIN_REQUEST() {
            when(fridgeMemberValidator.lockFridgeByInviteCode(CODE)).thenReturn(fridge);
            when(fridgeMemberRepository.existsByFridgeIdAndUserId(FRIDGE_ID, APPLICANT)).thenReturn(false);
            when(joinRequestRepository.existsByFridgeIdAndUserIdAndStatus(FRIDGE_ID, APPLICANT, JoinRequestStatus.PENDING))
                    .thenReturn(true);

            assertThatThrownBy(() -> service.requestJoin(CODE, APPLICANT))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_JOIN_REQUEST);

            verify(joinRequestRepository, never()).save(any());
        }

        @Test
        void 사용자가_없으면_USER_NOT_FOUND() {
            when(fridgeMemberValidator.lockFridgeByInviteCode(CODE)).thenReturn(fridge);
            when(fridgeMemberRepository.existsByFridgeIdAndUserId(FRIDGE_ID, APPLICANT)).thenReturn(false);
            when(joinRequestRepository.existsByFridgeIdAndUserIdAndStatus(FRIDGE_ID, APPLICANT, JoinRequestStatus.PENDING))
                    .thenReturn(false);
            when(userRepository.findById(APPLICANT)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.requestJoin(CODE, APPLICANT))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.USER_NOT_FOUND);
        }
    }

    // ───────────────────────────────── 대기 목록 조회 ─────────────────────────────────

    @Nested
    @DisplayName("getPendingRequests: 대기 중 신청 목록")
    class GetPendingRequests {

        @Test
        void 관리자는_대기_중인_신청_목록을_본다() {
            when(joinRequestRepository.findAllByFridgeIdAndStatusOrderByRequestedAtAsc(FRIDGE_ID, JoinRequestStatus.PENDING))
                    .thenReturn(List.of(pendingRequest(7L)));

            List<JoinRequestResponse> result = service.getPendingRequests(FRIDGE_ID, ADMIN);

            verify(fridgeMemberValidator).getAdmin(FRIDGE_ID, ADMIN);
            assertThat(result).hasSize(1);
            assertThat(result.get(0).requestId()).isEqualTo(7L);
            assertThat(result.get(0).nickname()).isEqualTo("철수");
        }

        @Test
        void 관리자가_아니면_NOT_FRIDGE_ADMIN() {
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, APPLICANT))
                    .thenThrow(new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN));

            assertThatThrownBy(() -> service.getPendingRequests(FRIDGE_ID, APPLICANT))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_ADMIN);

            verify(joinRequestRepository, never()).findAllByFridgeIdAndStatusOrderByRequestedAtAsc(anyLong(), any());
        }

        @Test
        void 없는_냉장고면_FRIDGE_NOT_FOUND() {
            doThrow(new BusinessException(ErrorCode.FRIDGE_NOT_FOUND))
                    .when(fridgeMemberValidator).validateFridgeExists(FRIDGE_ID);

            assertThatThrownBy(() -> service.getPendingRequests(FRIDGE_ID, ADMIN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.FRIDGE_NOT_FOUND);

            verify(fridgeMemberValidator, never()).getAdmin(anyLong(), anyLong()); // 403 판단까지 안 감
        }
    }

    // ───────────────────────────────── 수락 ─────────────────────────────────

    @Nested
    @DisplayName("approve: 참여 신청 수락")
    class Approve {

        @Test
        void 수락하면_APPROVED_MEMBER로_등록되고_알림설정이_생성된다() {
            JoinRequest request = pendingRequest(7L);
            when(joinRequestRepository.findByIdAndFridgeId(7L, FRIDGE_ID)).thenReturn(Optional.of(request));
            when(fridgeMemberRepository.existsByFridgeIdAndUserId(FRIDGE_ID, APPLICANT)).thenReturn(false);
            when(fridgeMemberRepository.saveAndFlush(any(FridgeMember.class))).thenAnswer(inv -> {
                FridgeMember saved = inv.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", 200L);   // DB가 id를 붙여 준 것처럼
                return saved;
            });

            JoinRequestApproveResponse response = service.approve(FRIDGE_ID, 7L, ADMIN);

            assertThat(request.getStatus()).isEqualTo(JoinRequestStatus.APPROVED);
            assertThat(request.getDecidedAt()).isNotNull();
            assertThat(response.memberId()).isEqualTo(200L);
            assertThat(response.role()).isEqualTo(MemberRole.MEMBER);   // 수락된 사람은 항상 MEMBER
            assertThat(response.userId()).isEqualTo(APPLICANT);
            verify(fridgeMemberValidator).lockFridge(FRIDGE_ID);
            verify(fridgeMemberValidator).getAdmin(FRIDGE_ID, ADMIN);
            verify(notificationSettingManager).createSetting(APPLICANT, FRIDGE_ID);
        }

        @Test
        void 다른_냉장고의_신청이거나_없으면_JOIN_REQUEST_NOT_FOUND() {
            when(joinRequestRepository.findByIdAndFridgeId(999L, FRIDGE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.approve(FRIDGE_ID, 999L, ADMIN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.JOIN_REQUEST_NOT_FOUND);
        }

        @Test
        void 이미_처리된_신청은_다시_수락할_수_없다_JOIN_REQUEST_ALREADY_PROCESSED() {
            JoinRequest request = pendingRequest(7L);
            request.reject();                                  // 이미 거절된 신청
            when(joinRequestRepository.findByIdAndFridgeId(7L, FRIDGE_ID)).thenReturn(Optional.of(request));

            assertThatThrownBy(() -> service.approve(FRIDGE_ID, 7L, ADMIN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.JOIN_REQUEST_ALREADY_PROCESSED);

            verify(fridgeMemberRepository, never()).saveAndFlush(any());
        }

        @Test
        void 그사이_이미_구성원이_됐으면_ALREADY_FRIDGE_MEMBER_1차방어() {
            when(joinRequestRepository.findByIdAndFridgeId(7L, FRIDGE_ID)).thenReturn(Optional.of(pendingRequest(7L)));
            when(fridgeMemberRepository.existsByFridgeIdAndUserId(FRIDGE_ID, APPLICANT)).thenReturn(true);

            assertThatThrownBy(() -> service.approve(FRIDGE_ID, 7L, ADMIN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.ALREADY_FRIDGE_MEMBER);

            verify(fridgeMemberRepository, never()).saveAndFlush(any());
            verify(notificationSettingManager, never()).createSetting(anyLong(), anyLong());
        }

        @Test
        void DB_유니크_제약에_걸려도_ALREADY_FRIDGE_MEMBER로_바꿔_응답한다_2차방어() {
            when(joinRequestRepository.findByIdAndFridgeId(7L, FRIDGE_ID)).thenReturn(Optional.of(pendingRequest(7L)));
            when(fridgeMemberRepository.existsByFridgeIdAndUserId(FRIDGE_ID, APPLICANT)).thenReturn(false);
            when(fridgeMemberRepository.saveAndFlush(any(FridgeMember.class)))
                    .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'group_id, user_id'"));

            assertThatThrownBy(() -> service.approve(FRIDGE_ID, 7L, ADMIN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.ALREADY_FRIDGE_MEMBER);

            verify(notificationSettingManager, never()).createSetting(anyLong(), anyLong()); // 저장 실패 → 알림 설정도 X
        }

        @Test
        void 관리자가_아니면_NOT_FRIDGE_ADMIN() {
            when(fridgeMemberValidator.getAdmin(FRIDGE_ID, APPLICANT))
                    .thenThrow(new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN));

            assertThatThrownBy(() -> service.approve(FRIDGE_ID, 7L, APPLICANT))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.NOT_FRIDGE_ADMIN);

            verify(fridgeMemberRepository, never()).saveAndFlush(any());
        }
    }

    // ───────────────────────────────── 거절 ─────────────────────────────────

    @Nested
    @DisplayName("reject: 참여 신청 거절")
    class Reject {

        @Test
        void 거절하면_REJECTED가_되고_구성원은_추가되지_않는다() {
            JoinRequest request = pendingRequest(7L);
            when(joinRequestRepository.findByIdAndFridgeId(7L, FRIDGE_ID)).thenReturn(Optional.of(request));

            JoinRequestResponse response = service.reject(FRIDGE_ID, 7L, ADMIN);

            assertThat(response.status()).isEqualTo(JoinRequestStatus.REJECTED);
            assertThat(response.decidedAt()).isNotNull();
            verify(fridgeMemberRepository, never()).saveAndFlush(any());
            verify(notificationSettingManager, never()).createSetting(anyLong(), anyLong());
        }

        @Test
        void 이미_수락된_신청은_거절할_수_없다_JOIN_REQUEST_ALREADY_PROCESSED() {
            JoinRequest request = pendingRequest(7L);
            request.approve();
            when(joinRequestRepository.findByIdAndFridgeId(7L, FRIDGE_ID)).thenReturn(Optional.of(request));

            assertThatThrownBy(() -> service.reject(FRIDGE_ID, 7L, ADMIN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.JOIN_REQUEST_ALREADY_PROCESSED);

            assertThat(request.getStatus()).isEqualTo(JoinRequestStatus.APPROVED); // 상태 그대로
        }
    }
}