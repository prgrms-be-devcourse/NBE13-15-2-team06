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

// 참여 신청: 신청, 대기 목록 조회, 수락, 거절
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JoinRequestService {
    private final JoinRequestRepository joinRequestRepository;
    private final FridgeMemberRepository fridgeMemberRepository;
    private final UserRepository userRepository;
    private final FridgeMemberValidator fridgeMemberValidator;
    private final NotificationSettingManager notificationSettingManager;

    // 초대 코드로 참여 신청 (이미 구성원/중복 신청이면 예외)
    @Transactional
    public JoinRequestResponse requestJoin(String inviteCode, Long loginUserId) {
        FridgeGroup fridge = fridgeMemberValidator.lockFridgeByInviteCode(inviteCode);

        if (fridgeMemberRepository.existsByFridgeIdAndUserId(fridge.getId(), loginUserId)) {
            throw new BusinessException(ErrorCode.ALREADY_FRIDGE_MEMBER);
        }

        if (joinRequestRepository.existsByFridgeIdAndUserIdAndStatus(
                fridge.getId(), loginUserId, JoinRequestStatus.PENDING)) {
            throw new BusinessException(ErrorCode.DUPLICATE_JOIN_REQUEST);
        }

        User user = userRepository.findById(loginUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        JoinRequest joinRequest = joinRequestRepository.save(JoinRequest.create(fridge, user));
        return JoinRequestResponse.from(joinRequest);
    }

    // 대기 중인 신청 목록 조회 (없는 냉장고면 404, 관리자 이상만)
    public List<JoinRequestResponse> getPendingRequests(Long fridgeId, Long loginUserId) {
        fridgeMemberValidator.validateFridgeExists(fridgeId);
        fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        return joinRequestRepository
                .findAllByFridgeIdAndStatusOrderByRequestedAtAsc(fridgeId, JoinRequestStatus.PENDING)
                .stream()
                .map(JoinRequestResponse::from)
                .toList();
    }

    // 신청 수락 + 일반 구성원 등록 (관리자 이상만)
    @Transactional
    public JoinRequestApproveResponse approve(Long fridgeId, Long requestId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        JoinRequest joinRequest = findRequest(fridgeId, requestId);

        joinRequest.approve();

        if (fridgeMemberRepository.existsByFridgeIdAndUserId(fridgeId, joinRequest.getUser().getId())) {
            throw new BusinessException(ErrorCode.ALREADY_FRIDGE_MEMBER);
        }

        FridgeMember member;
        try {
            member = fridgeMemberRepository.saveAndFlush(
                    FridgeMember.createMember(joinRequest.getFridge(), joinRequest.getUser())
            );
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.ALREADY_FRIDGE_MEMBER);
        }

        notificationSettingManager.createSetting(joinRequest.getUser().getId(), fridgeId);
        return JoinRequestApproveResponse.of(joinRequest, member);
    }

    // 신청 거절 (관리자 이상만)
    @Transactional
    public JoinRequestResponse reject(Long fridgeId, Long requestId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        JoinRequest joinRequest = findRequest(fridgeId, requestId);

        joinRequest.reject();

        return JoinRequestResponse.from(joinRequest);
    }

    // 해당 냉장고 소속 신청 조회
    private JoinRequest findRequest(Long fridgeId, Long requestId) {
        return joinRequestRepository.findByIdAndFridgeId(requestId, fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.JOIN_REQUEST_NOT_FOUND));
    }
}