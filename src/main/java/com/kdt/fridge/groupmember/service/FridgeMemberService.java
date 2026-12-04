package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.fridgeGroup.repository.FridgeGroupRepository;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.dto.FridgeMemberResponse;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.notification.service.NotificationSettingManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 구성원 관리: 목록 조회, 냉장고 나가기, 강퇴, 역할 변경, 슈퍼관리자 위임
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FridgeMemberService {
    private final FridgeMemberRepository fridgeMemberRepository;
    private final FridgeMemberValidator fridgeMemberValidator;
    private final FridgeGroupRepository fridgeGroupRepository;
    private final NotificationSettingManager notificationSettingManager;

    // 구성원 목록 조회 (없는 냉장고면 404, 구성원만 가능)
    public List<FridgeMemberResponse> getMembers(Long fridgeId, Long loginUserId) {
        fridgeMemberValidator.validateFridgeExists(fridgeId);
        fridgeMemberValidator.getMember(fridgeId, loginUserId);

        return fridgeMemberRepository.findAllByFridgeIdOrderByJoinedAtAscIdAsc(fridgeId).stream()
                .map(FridgeMemberResponse::from)
                .toList();
    }

    // 냉장고 나가기 (마지막 구성원이면 냉장고 삭제, 다른 구성원이 있으면 슈퍼관리자는 위임 후 나가기)
    @Transactional
    public void leave(Long fridgeId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        FridgeMember me = fridgeMemberValidator.getMember(fridgeId, loginUserId);

        if (fridgeMemberRepository.countByFridgeId(fridgeId) == 1) {
            fridgeMemberRepository.delete(me);
            fridgeGroupRepository.deleteById(fridgeId);
            return;
        }

        if (me.isSuperAdmin()) {
            throw new BusinessException(ErrorCode.SUPER_ADMIN_TRANSFER_REQUIRED);
        }

        fridgeMemberRepository.delete(me);
        notificationSettingManager.deleteSetting(loginUserId, fridgeId);
    }

    // 구성원 강퇴 (관리자 이상, 본인·슈퍼관리자 강퇴 불가, 관리자 강퇴는 슈퍼관리자만)
    @Transactional
    public void kick(Long fridgeId, Long memberId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        FridgeMember requester = fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        FridgeMember target = findTarget(fridgeId, memberId);

        if (target.getId().equals(requester.getId())) {
            throw new BusinessException(ErrorCode.CANNOT_KICK_SELF);
        }

        if (target.isSuperAdmin()) {
            throw new BusinessException(ErrorCode.CANNOT_KICK_SUPER_ADMIN);
        }

        if (target.isAdmin() && !requester.isSuperAdmin()) {
            throw new BusinessException(ErrorCode.NOT_SUPER_ADMIN);
        }

        fridgeMemberRepository.delete(target);
        notificationSettingManager.deleteSetting(target.getUser().getId(), fridgeId);
    }

    // 구성원 역할 변경 (슈퍼관리자만, ADMIN ↔ MEMBER만 가능)
    @Transactional
    public FridgeMemberResponse changeRole(Long fridgeId, Long memberId, MemberRole newRole, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        fridgeMemberValidator.getSuperAdmin(fridgeId, loginUserId);

        if (newRole == MemberRole.SUPER_ADMIN) {
            throw new BusinessException(ErrorCode.CANNOT_CHANGE_SUPER_ADMIN_ROLE);
        }

        FridgeMember target = findTarget(fridgeId, memberId);

        if (target.isSuperAdmin()) {
            throw new BusinessException(ErrorCode.CANNOT_CHANGE_SUPER_ADMIN_ROLE);
        }

        target.changeRole(newRole);

        return FridgeMemberResponse.from(target);
    }

    // 슈퍼관리자 위임 (슈퍼관리자만, 대상은 SUPER_ADMIN, 나는 ADMIN)
    @Transactional
    public FridgeMemberResponse transferSuperAdmin(Long fridgeId, Long memberId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        FridgeMember me = fridgeMemberValidator.getSuperAdmin(fridgeId, loginUserId);

        FridgeMember target = findTarget(fridgeId, memberId);

        if (target.getId().equals(me.getId())) {
            throw new BusinessException(ErrorCode.CANNOT_TRANSFER_TO_SELF);
        }

        target.changeRole(MemberRole.SUPER_ADMIN);
        me.changeRole(MemberRole.ADMIN);

        return FridgeMemberResponse.from(target);
    }

    // 해당 냉장고 소속 대상 구성원 조회
    private FridgeMember findTarget(Long fridgeId, Long memberId) {
        return fridgeMemberRepository.findByIdAndFridgeId(memberId, fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }

}