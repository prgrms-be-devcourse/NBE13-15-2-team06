package com.kdt.fridge.groupmember.entity;

/**
 * <p><b>[학습 순서 2/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [참여 신청 상태 enum] 참여 신청이 지금 어떤 단계인지를 나타낸다.
 *
 * <p>상태 변화 흐름 (한 번 바뀌면 되돌릴 수 없다):
 * <pre>
 *                  ┌── 운영자가 수락 ──▶ APPROVED (구성원이 됨)
 *   PENDING(대기) ─┤
 *                  └── 운영자가 거절 ──▶ REJECTED (구성원이 되지 않음)
 * </pre>
 * 이 규칙은 {@link JoinRequest#approve()}, {@link JoinRequest#reject()}가 지킨다.
 */
public enum JoinRequestStatus {
    // 대기 중: 사용자가 신청만 했고, 운영자가 아직 아무 처리도 하지 않은 상태. (신청 직후의 기본값)
    PENDING,

    // 수락됨: 운영자가 수락해서 신청자가 냉장고 구성원이 된 상태.
    APPROVED,

    // 거절됨: 운영자가 거절해서 신청자가 구성원이 되지 못한 상태.
    REJECTED
}
