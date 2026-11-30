package com.kdt.fridge.fridgeGroup.service;

import com.kdt.fridge.fridgeGroup.dto.*;
import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.fridgeGroup.repository.FridgeGroupRepository;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository.FridgeMemberCount;
import com.kdt.fridge.notification.service.NotificationSettingManager;
import com.kdt.fridge.user.entity.User;
import com.kdt.fridge.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;


@Service
@RequiredArgsConstructor
public class FridgeGroupService {

    private final FridgeGroupRepository fridgeGroupRepository;
    private final FridgeMemberRepository fridgeMemberRepository;
    private final UserRepository userRepository;
    private final NotificationSettingManager notificationSettingManager;
    private final TransactionTemplate transactionTemplate;

    static final int MAX_INVITE_CODE_ATTEMPTS = 3;

    //냉장고 생성
    //초대 코드가 UNIQUE 제약에 걸리면 새 코드로 다시 시도한다.
    //여기에는 @Transactional을 붙이지 않는다: 제약 위반이 난 트랜잭션은 rollback-only라
    //재시도는 트랜잭션 바깥에서, 시도마다 새 트랜잭션(transactionTemplate)으로 해야 한다.
    public FridgeResponse create(Long userId, FridgeCreateRequest request) {
        // 3번 반복된 뒤 500으로 나간다. 구분이 필요해지면 원인 예외의 제약 이름을 확인한다.
        DataIntegrityViolationException last = null;
        for (int attempt = 0; attempt < MAX_INVITE_CODE_ATTEMPTS; attempt++) {
            try {
                return transactionTemplate.execute(status -> createOnce(userId, request));
            } catch (DataIntegrityViolationException e) {
                last = e;
            }
        }
        throw last;
    }

    //시도 1번. 냉장고를 만든 사람이 admin이 되며, 냉장고와 멤버 저장을 한 트랜잭션으로 묶음
    private FridgeResponse createOnce(Long userId, FridgeCreateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        String inviteCode = UUID.randomUUID().toString().substring(0, 8);
        FridgeGroup fridge = fridgeGroupRepository.save(new FridgeGroup(request.name().trim(), inviteCode));

        fridgeMemberRepository.save(FridgeMember.createAdmin(fridge, user));
        notificationSettingManager.createSetting(userId, fridge.getId());

        return FridgeResponse.from(fridge, MemberRole.ADMIN.name(), 1L);
    }

    //내가 속한 냉장고 목록
    //group_members에서 출발해 냉장고와 내 역할을 함께 얻는다.
    //쿼리는 냉장고 수와 무관하게 2번: 멤버+냉장고 조회 1번, 구성원 수 집계 1번.
    @Transactional(readOnly = true)
    public List<FridgeSummaryResponse> getMyAllFridges(Long userId) {
        List<FridgeMember> members = fridgeMemberRepository.findWithFridgeByUserId(userId);

        List<Long> fridgeIds = members.stream()
                .map(member -> member.getFridge().getId())
                .toList();

        Map<Long, Long> memberCounts = fridgeMemberRepository.countByFridgeIds(fridgeIds).stream()
                .collect(Collectors.toMap(FridgeMemberCount::getFridgeId, FridgeMemberCount::getMemberCount));

        return members.stream()
                .map(member -> FridgeSummaryResponse.from(
                        member.getFridge(),
                        member.getRole().name(),
                        memberCounts.get(member.getFridge().getId())))
                .toList();
    }

    //냉장도 상세정보
    @Transactional(readOnly = true)
    public FridgeResponse getFridge(Long userId, Long fridgeId) {
        FridgeGroup fridge = fridgeGroupRepository.findById(fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIDGE_NOT_FOUND));

        FridgeMember member = fridgeMemberRepository.findByFridgeIdAndUserId(fridgeId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));

        return FridgeResponse.from(fridge, member.getRole().name(),
                fridgeMemberRepository.countByFridgeId(fridgeId));
    }

    // 냉장고 이름 수정. ADMIN만 가능하다.
    // save를 호출하지 않아도 트랜잭션이 끝날 때 변경이 반영된다.

    @Transactional
    public FridgeResponse updateName(Long userId, Long fridgeId, FridgeUpdateRequest request) {

        FridgeGroup fridge = fridgeGroupRepository.findById(fridgeId)
                .orElseThrow(()-> new BusinessException(ErrorCode.FRIDGE_NOT_FOUND));

        FridgeMember member = fridgeMemberRepository.findByFridgeIdAndUserId(fridgeId, userId)
                .orElseThrow(()-> new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));

        if(member.getRole() != MemberRole.ADMIN ){
            throw new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN);
        }

        fridge.updateName(request.name().trim());
        return FridgeResponse.from(fridge,member.getRole().name()
                ,fridgeMemberRepository.countByFridgeId(fridgeId));
    }

    //냉장고 초대 코드 ADMIN만 가능하다
    @Transactional(readOnly = true)
    public InviteCodeResponse getInviteCode(Long userId, Long fridgeId) {
        FridgeGroup fridge = fridgeGroupRepository.findById(fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIDGE_NOT_FOUND));

        FridgeMember member = fridgeMemberRepository.findByFridgeIdAndUserId(fridgeId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));

        if (member.getRole() != MemberRole.ADMIN) {
            throw new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN);
        }

        return InviteCodeResponse.from(fridge);
    }

    // 냉장고 삭제. ADMIN만 가능하다.
    // 구성원을 먼저 삭제해야 삭제된 냉장고를 참조한다는 Hibernate 예외가 나지 않는다.
    // 식재료, 식재료 이력, 참여 신청, 알림, 알림 설정은 DB의 ON DELETE CASCADE로 함께 삭제된다.
    @Transactional
    public void delete(Long userId, Long fridgeId) {
        FridgeGroup fridge = fridgeMemberRepository.lockFridgeById(fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIDGE_NOT_FOUND));

        FridgeMember member = fridgeMemberRepository.findByFridgeIdAndUserId(fridgeId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));

        if (member.getRole() != MemberRole.ADMIN) {
            throw new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN);
        }

        fridgeMemberRepository.deleteAll(fridgeMemberRepository.findAllByFridgeId(fridgeId));
        fridgeGroupRepository.delete(fridge);
    }
}
