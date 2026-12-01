package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.dto.JoinRequestApproveResponse;
import com.kdt.fridge.groupmember.dto.JoinRequestResponse;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.JoinRequest;
import com.kdt.fridge.groupmember.entity.JoinRequestStatus;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.groupmember.repository.JoinRequestRepository;
import com.kdt.fridge.notification.service.NotificationSettingManager;
import com.kdt.fridge.user.entity.User;
import com.kdt.fridge.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p><b>[학습 순서 14/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [서비스] 냉장고 "참여 신청"의 전체 업무 흐름(신청 → 조회 → 수락/거절)을 처리하는 클래스.
 *
 * <p>전체 시나리오 (사람 관점):
 * <pre>
 *   ① 사용자 철수: 친구에게 받은 초대 코드로 "참여 신청"          → requestJoin()
 *   ② 냉장고 운영자: "대기 중인 신청 목록"을 확인                  → getPendingRequests()
 *   ③ 운영자: 철수의 신청을 "수락" 또는 "거절"
 *        ├─ 수락 → 신청 상태 APPROVED + 철수가 MEMBER로 등록       → approve()
 *        └─ 거절 → 신청 상태 REJECTED (구성원 추가 없음)            → reject()
 * </pre>
 *
 * <p>트랜잭션 규칙은 FridgeMemberService와 같다: 클래스 기본은 읽기 전용,
 * 데이터를 바꾸는 메서드에만 {@code @Transactional}(쓰기 가능)을 붙였다.
 *
 * <p>냉장고 행 잠금을 써서, 같은 냉장고에 대한 신청/처리가 동시에 들어와도
 * "중복 신청", "이미 구성원인데 또 추가" 같은 불일치가 생기지 않게 한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JoinRequestService {
    private final JoinRequestRepository joinRequestRepository;   // 신청서 DB 접근
    private final FridgeMemberRepository fridgeMemberRepository; // 구성원 DB 접근
    private final UserRepository userRepository;                 // 사용자 DB 접근
    private final FridgeMemberValidator fridgeMemberValidator;   // 권한/상태 검사 도구
    private final NotificationSettingManager notificationSettingManager; // 알림 설정 관리 (수락 시 새 구성원의 알림 설정 생성)

    /**
     * 초대 코드로 참여를 "신청"한다. (신청자는 아직 구성원이 아닌 일반 사용자)
     *
     * <p>흐름:
     * <ol>
     * <li>초대 코드로 냉장고를 찾으며 잠근다. (코드가 틀리면 INVALID_INVITE_CODE)</li>
     * <li>이미 이 냉장고의 구성원이면 신청할 필요가 없으므로 ALREADY_FRIDGE_MEMBER.</li>
     * <li>이미 대기(PENDING) 중인 신청이 있으면 DUPLICATE_JOIN_REQUEST. (신청 도배 방지)</li>
     * <li>신청자 사용자 정보를 DB에서 조회한다. (없으면 USER_NOT_FOUND)</li>
     * <li>PENDING 상태의 신청서를 만들어 저장하고, 응답 DTO로 변환해 반환한다.</li>
     * </ol>
     *
     * @param inviteCode  참여하려는 냉장고의 초대 코드
     * @param loginUserId 신청하는 사용자(로그인한 사람)의 ID
     */
    @Transactional
    public JoinRequestResponse requestJoin(String inviteCode, Long loginUserId) {
        // ① 초대 코드로 냉장고 조회 + 잠금 (동시에 같은 사람이 두 번 신청해도 한 줄로 세워 중복 검사가 정확해짐)
        FridgeGroup fridge = fridgeMemberValidator.lockFridgeByInviteCode(inviteCode);

        // ② 이미 구성원이면 신청 불가
        if (fridgeMemberRepository.existsByFridgeIdAndUserId(fridge.getId(), loginUserId)) {
            throw new BusinessException(ErrorCode.ALREADY_FRIDGE_MEMBER);
        }

        // ③ 아직 처리되지 않은 내 신청이 있으면 중복 신청 불가
        if (joinRequestRepository.existsByFridgeIdAndUserIdAndStatus(
                fridge.getId(), loginUserId, JoinRequestStatus.PENDING)) {
            throw new BusinessException(ErrorCode.DUPLICATE_JOIN_REQUEST);
        }

        // ④ 신청자 엔티티 조회 (신청서에 "누가 신청했는지" 연결해야 하므로)
        User user = userRepository.findById(loginUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // ⑤ 신청서 생성(PENDING) → DB 저장 → 응답 DTO 변환
        JoinRequest joinRequest = joinRequestRepository.save(JoinRequest.create(fridge, user));
        return JoinRequestResponse.from(joinRequest);
    }

    /**
     * 냉장고의 "대기(PENDING) 중인 신청 목록"을 오래된 순으로 조회한다. (운영자 전용, 읽기 전용이라 잠금 없음)
     *
     * <p>흐름: 요청자가 운영자인지 검사(아니면 예외) → PENDING 신청을 신청 시각 순으로 조회 → DTO 리스트로 변환.
     */
    public List<JoinRequestResponse> getPendingRequests(Long fridgeId, Long loginUserId) {
        // 운영자가 아니면 여기서 예외가 나서 목록을 볼 수 없다.
        fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        return joinRequestRepository
                .findAllByFridgeIdAndStatusOrderByRequestedAtAsc(fridgeId, JoinRequestStatus.PENDING)
                .stream()
                .map(JoinRequestResponse::from)
                .toList();
    }

    /**
     * 참여 신청을 "수락"한다. 신청서 상태를 APPROVED로 바꾸고 신청자를 일반 구성원(MEMBER)으로 등록한다.
     *
     * <p>흐름:
     * <ol>
     *   <li>냉장고 잠금 (동시 처리 순서화)</li>
     *   <li>요청자가 운영자인지 확인</li>
     *   <li>신청서 조회 (이 냉장고의 신청이 아니면 JOIN_REQUEST_NOT_FOUND)</li>
     *   <li>신청서를 APPROVED로 변경 (이미 처리된 신청이면 예외)</li>
     *   <li>[1차 방어] 그 사이 이미 구성원이 됐는지 확인 → 맞으면 ALREADY_FRIDGE_MEMBER</li>
     *   <li>[2차 방어] 구성원 저장. 혹시 동시 요청으로 DB 유니크 제약을 어기면 그 오류도 ALREADY_FRIDGE_MEMBER로 통일</li>
     *   <li>새 구성원의 이 냉장고 알림 설정 생성</li>
     *   <li>신청 결과 + 새 구성원 정보를 DTO로 묶어 반환</li>
     * </ol>
     *
     * <p>왜 방어를 두 번 하나? ⑤의 사전 확인은 "대부분의 경우"를 걸러 깔끔한 오류 메시지를 주고,
     * ⑥의 예외 처리는 만에 하나 빈틈으로 중복이 시도돼도 DB 제약이 막아 준 뒤 같은 오류로 응답하기 위함이다.
     *
     * <p>{@code saveAndFlush}를 쓰는 이유: 일반 save는 DB 반영을 트랜잭션 끝으로 미룰 수 있어
     * 제약 위반이 try-catch 바깥(커밋 시점)에서 터진다. saveAndFlush는 즉시 DB에 반영하므로
     * 위반이 이 메서드 안에서 바로 발생해 catch로 잡을 수 있다.
     */
    @Transactional
    public JoinRequestApproveResponse approve(Long fridgeId, Long requestId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        JoinRequest joinRequest = findRequest(fridgeId, requestId);

        // 상태 변경: PENDING → APPROVED (이미 처리된 신청이면 여기서 예외)
        joinRequest.approve();

        // [1차 방어] 이미 구성원이면 중복 등록 불가
        if (fridgeMemberRepository.existsByFridgeIdAndUserId(fridgeId, joinRequest.getUser().getId())) {
            throw new BusinessException(ErrorCode.ALREADY_FRIDGE_MEMBER);
        }

        FridgeMember member;
        try {
            // 신청자를 MEMBER 역할의 구성원으로 즉시 저장
            member = fridgeMemberRepository.saveAndFlush(
                    FridgeMember.createMember(joinRequest.getFridge(), joinRequest.getUser())
            );
        } catch (DataIntegrityViolationException e) {
            // [2차 방어] DB 유니크 제약(group_id, user_id) 위반 = 이미 구성원
            throw new BusinessException(ErrorCode.ALREADY_FRIDGE_MEMBER);
        }

        // 새 구성원이 이 냉장고의 알림을 받을 수 있도록 알림 설정을 만든다 (구성원 저장이 성공한 뒤에만 실행)
        notificationSettingManager.createSetting(joinRequest.getUser().getId(), fridgeId);
        return JoinRequestApproveResponse.of(joinRequest, member);
    }

    /**
     * 참여 신청을 "거절"한다. 신청서 상태만 REJECTED로 바꾸고 구성원은 추가하지 않는다.
     *
     * <p>흐름: 냉장고 잠금 → 운영자 확인 → 신청서 조회 → REJECTED로 변경(이미 처리됐으면 예외) → 결과 반환.
     */
    @Transactional
    public JoinRequestResponse reject(Long fridgeId, Long requestId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        JoinRequest joinRequest = findRequest(fridgeId, requestId);

        // 상태만 바꾸면 끝. 별도 save가 필요 없다. (더티 체킹으로 트랜잭션 종료 시 자동 UPDATE)
        joinRequest.reject();

        return JoinRequestResponse.from(joinRequest);
    }

    /**
     * (내부 도우미) 신청 ID로 신청서를 찾되 "이 냉장고에 속한 신청"인지까지 확인한다.
     * 다른 냉장고의 신청 번호를 넣어 처리하는 것을 막는다. 없으면 {@code JOIN_REQUEST_NOT_FOUND} 예외.
     */
    private JoinRequest findRequest(Long fridgeId, Long requestId) {
        return joinRequestRepository.findByIdAndFridgeId(requestId, fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.JOIN_REQUEST_NOT_FOUND));
    }
}