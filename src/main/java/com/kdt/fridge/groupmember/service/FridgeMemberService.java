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

/**
 * <p><b>[학습 순서 13/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [서비스] 냉장고 구성원 관리의 "업무 규칙(비즈니스 로직)"을 처리하는 클래스.
 * 기능: 구성원 목록 조회 / 본인 탈퇴 / 운영자의 강퇴 / 권한 변경.
 *
 * <p>계층 구조에서의 위치 (요청이 흐르는 방향):
 * <pre>
 *   클라이언트 ─▶ Controller(요청 받기·응답 만들기)
 *                    └▶ Service(여기! 규칙 검사 + 처리)
 *                          ├▶ Validator(권한·상태 검사 도구)
 *                          └▶ Repository(DB 읽기/쓰기)
 * </pre>
 *
 * <p>트랜잭션이란? "전부 성공하거나, 하나라도 실패하면 전부 취소"되는 작업 묶음이다.
 * 예) 구성원 삭제 + 냉장고 삭제 중 하나만 되고 멈추면 안 되므로 한 묶음으로 처리한다.
 * <ul>
 *   <li>클래스에 {@code @Transactional(readOnly = true)}: 기본값은 "읽기 전용"(조회만, 더 빠름).</li>
 *   <li>데이터를 바꾸는 메서드에는 {@code @Transactional}을 따로 붙여 "쓰기 가능"으로 덮어쓴다.</li>
 * </ul>
 *
 * <p>★ 변경 메서드(leave/kick/changeRole)의 공통 패턴:
 * <pre>
 *   ① 냉장고 잠금(lockFridge)  ← 항상 첫 줄! 동시에 들어온 요청을 한 줄로 세움
 *   ② 요청자 권한 검사 (구성원인가? 운영자인가?)
 *   ③ 대상 찾기 / 업무 규칙 검사 (마지막 운영자 보호 등)
 *   ④ 실제 변경 (삭제 또는 역할 변경)
 * </pre>
 */
@Service // 스프링이 관리하는 서비스 객체로 등록
@RequiredArgsConstructor // final 필드들을 주입받는 생성자 자동 생성
@Transactional(readOnly = true)
public class FridgeMemberService {
    private final FridgeMemberRepository fridgeMemberRepository; // 구성원 DB 접근
    private final FridgeMemberValidator fridgeMemberValidator;   // 권한/상태 검사 도구
    private final FridgeGroupRepository fridgeGroupRepository;   // 냉장고 DB 접근 (마지막 사람이 나갈 때 냉장고 삭제용)
    private final NotificationSettingManager notificationSettingManager; // 알림 설정 관리 (탈퇴·강퇴 시 그 냉장고의 알림 설정 삭제)

    /**
     * 냉장고 구성원 목록을 가입 순으로 조회한다. (읽기 전용이라 잠금 불필요)
     *
     * <p>흐름:
     * <ol>
     *   <li>조회자가 이 냉장고의 구성원인지 검사 (아니면 NOT_FRIDGE_MEMBER 예외 → 남의 냉장고 정보 열람 차단)</li>
     *   <li>가입 시각 순으로 구성원 엔티티들을 DB에서 조회</li>
     *   <li>각 엔티티를 응답용 DTO로 변환해 리스트로 반환</li>
     * </ol>
     */
    public List<FridgeMemberResponse> getMembers(Long fridgeId, Long loginUserId) {
        // ① 구성원 여부만 확인하면 되므로 반환값은 쓰지 않는다. (구성원이 아니면 여기서 예외로 중단)
        fridgeMemberValidator.getMember(fridgeId, loginUserId);

        // ② 조회 → ③ 엔티티를 DTO로 변환(map) → 리스트로 모으기(toList)
        return fridgeMemberRepository.findAllByFridgeIdOrderByJoinedAtAscIdAsc(fridgeId).stream()
                .map(FridgeMemberResponse::from)
                .toList();
    }

    /**
     * 로그인한 사용자가 냉장고에서 "탈퇴"한다.
     *
     * <p>경우의 수:
     * <pre>
     *   내가 냉장고의 마지막 구성원인가?
     *     ├─ 예 → 나(구성원) 삭제 + 냉장고 자체 삭제   (아무도 없는 냉장고는 의미 없으므로)
     *     └─ 아니오
     *          ├─ 나는 운영자인가?
     *          │    ├─ 예 → 내가 마지막 운영자면 탈퇴 불가(예외), 아니면 탈퇴 가능
     *          │    └─ 아니오(일반 구성원) → 바로 탈퇴
     *          └─ 내 구성원 레코드만 삭제
     * </pre>
     */
    @Transactional
    public void leave(Long fridgeId, Long loginUserId) {
        // ① 잠금: 동시에 다른 사람이 나가거나 권한을 바꿔도 순서대로 처리되게 한다.
        fridgeMemberValidator.lockFridge(fridgeId);

        // ② 나의 구성원 레코드 조회 (구성원이 아니면 예외)
        FridgeMember me = fridgeMemberValidator.getMember(fridgeId, loginUserId);

        // ③ 마지막 구성원인 경우: 구성원 + 냉장고 삭제 후 종료
        //    (알림 설정은 냉장고가 지워질 때 DB의 ON DELETE CASCADE로 함께 삭제된다.)
        if (fridgeMemberRepository.countByFridgeId(fridgeId) == 1) {
            // 구성원을 먼저 삭제해야 삭제된 냉장고를 참조한다는 Hibernate 예외가 나지 않는다
            fridgeMemberRepository.delete(me);
            fridgeGroupRepository.deleteById(fridgeId);
            return;
        }

        // ④ 운영자라면 "마지막 운영자"인지 확인 (마지막이면 예외로 탈퇴 차단)
        if (me.isAdmin()) {
            fridgeMemberValidator.validateNotLastAdmin(fridgeId);
        }

        // ⑤ 모든 검사 통과 → 내 구성원 레코드 삭제 + 이 냉장고에 대한 내 알림 설정 삭제
        fridgeMemberRepository.delete(me);
        notificationSettingManager.deleteSetting(loginUserId, fridgeId);
    }

    /**
     * 운영자가 다른 구성원을 "강퇴"한다.
     *
     * <p>흐름: 냉장고 잠금 → 요청자가 운영자인지 확인 → 강퇴 대상이 이 냉장고 구성원인지 확인
     * → 대상이 나 자신이면 거부(CANNOT_KICK_SELF) → 대상 삭제 + 대상의 알림 설정 삭제.
     * (자기 자신을 내보내고 싶으면 강퇴가 아니라 '탈퇴'를 써야 한다.)
     *
     * @param memberId 강퇴할 대상의 "구성원 레코드 ID" (사용자 ID가 아님)
     */
    @Transactional
    public void kick(Long fridgeId, Long memberId, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        // 요청자가 운영자여야 한다. (일반 구성원이면 NOT_FRIDGE_ADMIN 예외)
        FridgeMember admin = fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        // 강퇴 대상 조회 (이 냉장고 소속이 아니거나 없으면 MEMBER_NOT_FOUND)
        FridgeMember target = findTarget(fridgeId, memberId);

        // 레코드 ID가 같으면 "나 자신"이다. 자기 자신 강퇴는 허용하지 않는다.
        if (target.getId().equals(admin.getId())) {
            throw new BusinessException(ErrorCode.CANNOT_KICK_SELF);
        }

        fridgeMemberRepository.delete(target);
        // 강퇴된 사람의 이 냉장고 알림 설정도 함께 삭제 (memberId가 아니라 사용자 ID로 지운다)
        notificationSettingManager.deleteSetting(target.getUser().getId(), fridgeId);
    }

    /**
     * 운영자가 구성원의 "역할"을 바꾼다. (MEMBER ↔ ADMIN)
     *
     * <p>흐름: 냉장고 잠금 → 요청자가 운영자인지 확인 → 대상 조회 →
     * "대상이 지금 운영자인데 MEMBER로 내리려는 경우"에만 마지막 운영자인지 검사 → 역할 변경 → 결과 반환.
     *
     * <p>※ 저장 코드(save)가 없는 이유: 트랜잭션 안에서 영속 상태(JPA가 관리 중인) 엔티티의 값을 바꾸면,
     * 트랜잭션이 끝날 때 JPA가 변경을 감지해 UPDATE를 자동 실행한다. 이를 "더티 체킹"이라 한다.
     *
     * @return 변경이 반영된 구성원 정보
     */
    @Transactional
    public FridgeMemberResponse changeRole(Long fridgeId, Long memberId, MemberRole newRole, Long loginUserId) {
        fridgeMemberValidator.lockFridge(fridgeId);

        // 요청자 권한 확인용. 반환값은 필요 없어서 변수에 담지 않는다.
        fridgeMemberValidator.getAdmin(fridgeId, loginUserId);

        FridgeMember target = findTarget(fridgeId, memberId);

        // 운영자를 일반 구성원으로 "강등"하는 경우만 위험하므로, 이때만 마지막 운영자 보호 검사를 한다.
        if (target.isAdmin() && newRole == MemberRole.MEMBER) {
            fridgeMemberValidator.validateNotLastAdmin(fridgeId);
        }

        target.changeRole(newRole); // 값 변경 → 트랜잭션 종료 시 DB에 자동 반영

        return FridgeMemberResponse.from(target);
    }

    /**
     * (내부 도우미) 구성원 ID로 대상 구성원을 찾는다. "이 냉장고 소속"인 경우에만 찾아 주므로
     * 다른 냉장고의 구성원을 건드리는 것을 막는다. 없으면 {@code MEMBER_NOT_FOUND} 예외.
     */
    private FridgeMember findTarget(Long fridgeId, Long memberId) {
        return fridgeMemberRepository.findByIdAndFridgeId(memberId, fridgeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }

}