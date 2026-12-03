package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.fridgeGroup.repository.FridgeGroupRepository;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 구성원/관리자/슈퍼관리자 권한 검증
@Component
@RequiredArgsConstructor
public class FridgeMemberValidator {
    private final FridgeMemberRepository fridgeMemberRepository;
    private final FridgeGroupRepository fridgeGroupRepository;

    // 냉장고 락 (변경 메서드 첫 줄에서 호출, 없는 냉장고면 404)
    public void lockFridge(Long fridgeId) {
        fridgeMemberRepository.lockFridgeById(fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIDGE_NOT_FOUND));
    }

    // 냉장고 존재 확인 (조회 메서드용, 없으면 404)
    public void validateFridgeExists(Long fridgeId) {
        if (!fridgeGroupRepository.existsById(fridgeId)) {
            throw new BusinessException(ErrorCode.FRIDGE_NOT_FOUND);
        }
    }

    // 초대 코드로 냉장고 조회 + 락 (없으면 예외)
    public FridgeGroup lockFridgeByInviteCode(String inviteCode) {
        return fridgeMemberRepository.lockFridgeByInviteCode(inviteCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INVITE_CODE));
    }

    // 구성원 조회 (아니면 예외)
    public FridgeMember getMember(Long fridgeId, Long userId) {
        return fridgeMemberRepository.findByFridgeIdAndUserId(fridgeId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));
    }

    // 관리자 이상 조회 (관리자 또는 슈퍼관리자, 아니면 예외)
    public FridgeMember getAdmin(Long fridgeId, Long userId) {
        FridgeMember member = getMember(fridgeId, userId);

        if (!member.isAdmin()) {
            throw new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN);
        }
        return member;
    }

    // 슈퍼관리자 조회 (아니면 예외)
    public FridgeMember getSuperAdmin(Long fridgeId, Long userId) {
        FridgeMember member = getMember(fridgeId, userId);

        if (!member.isSuperAdmin()) {
            throw new BusinessException(ErrorCode.NOT_SUPER_ADMIN);
        }
        return member;
    }
}