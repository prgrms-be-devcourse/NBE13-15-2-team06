package com.kdt.fridge.groupmember.service;

import com.kdt.fridge.fridgeGroup.entity.FridgeGroup;
import com.kdt.fridge.global.exception.BusinessException;
import com.kdt.fridge.global.exception.ErrorCode;
import com.kdt.fridge.groupmember.entity.FridgeMember;
import com.kdt.fridge.groupmember.entity.MemberRole;
import com.kdt.fridge.groupmember.repository.FridgeMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * <p><b>[학습 순서 12/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [검증 도우미] "이 사람이 이 일을 해도 되는가?"를 검사하는 공통 도구 모음.
 *
 * <p>왜 따로 뺐나? FridgeMemberService(구성원 관리)와 JoinRequestService(참여 신청) 두 곳에서
 * 똑같은 검사(구성원인가? 운영자인가? 마지막 운영자인가?)를 해야 한다.
 * 같은 코드를 두 번 쓰면 수정할 때 하나를 빼먹기 쉬우므로, 한곳에 모아 재사용한다.
 *
 * <p>사용 방식: 조건을 만족하면 값을 돌려주거나 조용히 넘어가고,
 * 만족하지 못하면 {@link BusinessException}(업무 규칙 위반 예외)을 던져 작업을 즉시 중단시킨다.
 * 던져진 예외는 전역 예외 처리기가 받아 클라이언트에게 오류 응답으로 바꿔 준다.
 *
 * <p>검사 메서드들의 관계:
 * <pre>
 *   getMember (구성원인가?)  ←──  getAdmin (구성원이면서 운영자인가?)이 내부에서 재사용
 *   lockFridge / lockFridgeByInviteCode : 동시성 문제를 막기 위한 잠금 (검사가 아니라 "순서 줄 세우기")
 *   validateNotLastAdmin : 운영자가 마지막 1명이 아닌지 검사
 * </pre>
 *
 * <p>@Component: 스프링이 객체를 하나 만들어 관리하며, 필요한 곳에 자동으로 주입해 준다.
 * @RequiredArgsConstructor: final 필드(repository)를 받는 생성자를 롬복이 만들어 준다. (의존성 주입)
 */
@Component
@RequiredArgsConstructor
public class FridgeMemberValidator {
    private final FridgeMemberRepository fridgeMemberRepository;

    /**
     * 냉장고 행에 잠금을 건다. 같은 냉장고의 구성원 변경 작업이 "한 번에 하나씩"만 실행되도록 줄 세운다.
     *
     * <p>★ 반드시 쓰기 메서드의 "첫 줄"에서 호출해야 한다.
     * 이유: 잠금 전에 먼저 데이터를 조회하면, 잠금을 기다리는 동안 다른 요청이 데이터를 바꿔서
     * 내가 읽은 값이 "옛날 값"이 되어 버린다. 잠그고 → 그 다음에 읽어야 최신 값으로 검사할 수 있다.
     */
    public void lockFridge(Long fridgeId) {
        fridgeMemberRepository.lockFridgeById(fridgeId);
    }

    /**
     * 초대 코드로 냉장고를 찾으면서 동시에 잠근다.
     * 코드에 해당하는 냉장고가 없으면 {@code INVALID_INVITE_CODE} 예외를 던진다.
     * (orElseThrow: Optional에 값이 없으면 지정한 예외를 던진다.)
     */
    public FridgeGroup lockFridgeByInviteCode(String inviteCode) {
        return fridgeMemberRepository.lockFridgeByInviteCode(inviteCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INVITE_CODE));
    }

    /**
     * "이 사용자가 이 냉장고의 구성원인가?" 검사 후 구성원 엔티티를 돌려준다.
     * 구성원이 아니면 {@code NOT_FRIDGE_MEMBER} 예외를 던진다.
     */
    public FridgeMember getMember(Long fridgeId, Long userId) {
        return fridgeMemberRepository.findByFridgeIdAndUserId(fridgeId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FRIDGE_MEMBER));
    }

    /**
     * "이 사용자가 이 냉장고의 운영자인가?" 검사 후 구성원 엔티티를 돌려준다.
     * <ol>
     *   <li>구성원이 아니면 → {@code NOT_FRIDGE_MEMBER} (getMember가 던짐)</li>
     *   <li>구성원이지만 운영자가 아니면 → {@code NOT_FRIDGE_ADMIN}</li>
     *   <li>운영자이면 → 구성원 엔티티 반환</li>
     * </ol>
     */
    public FridgeMember getAdmin(Long fridgeId, Long userId) {
        FridgeMember member = getMember(fridgeId, userId);

        if (!member.isAdmin()) {
            throw new BusinessException(ErrorCode.NOT_FRIDGE_ADMIN);
        }
        return member;
    }

    /**
     * 마지막 운영자를 보호한다. 운영자가 0명인 냉장고는 아무도 관리할 수 없게 되기 때문이다.
     * 현재 운영자 수가 1명 이하이면 {@code LAST_ADMIN_REQUIRED} 예외를 던진다.
     * ("이 사람을 빼거나 강등하려는데, 그러면 운영자가 사라지지 않나?"를 확인하는 용도)
     *
     * <p>호출 전에 {@link #lockFridge}로 잠금을 먼저 잡아야, 동시 요청이 있어도 운영자 수를 정확히 셀 수 있다.
     */
    public void validateNotLastAdmin(Long fridgeId) {
        long adminCount = fridgeMemberRepository.countByFridgeIdAndRole(fridgeId, MemberRole.ADMIN);
        if (adminCount <= 1) {
            throw new BusinessException(ErrorCode.LAST_ADMIN_REQUIRED);
        }
    }
}
