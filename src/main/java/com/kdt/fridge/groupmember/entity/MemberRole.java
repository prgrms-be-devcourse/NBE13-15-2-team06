package com.kdt.fridge.groupmember.entity;

/**
 * <p><b>[학습 순서 1/16]</b> 전체 순서는 package-info.java 참고.
 *
 * [역할 enum] 냉장고 안에서 구성원이 가지는 "직책"을 나타낸다.
 *
 * <p>enum(열거형)이란? 미리 정해 둔 값들 중 하나만 고를 수 있게 만든 타입이다.
 * 여기서는 ADMIN 아니면 MEMBER, 딱 두 가지 값만 존재한다. ("manager", "Admin" 같은 오타가 들어올 수 없다.)
 *
 * <p>어디서 쓰이나?
 * <ul>
 *   <li>{@link FridgeMember#role} 필드에 저장되어 "이 사람이 이 냉장고에서 어떤 직책인지"를 기억한다.</li>
 *   <li>서비스 계층에서 "관리 기능을 해도 되는 사람인가?"를 판단할 때 사용한다.</li>
 * </ul>
 */
public enum MemberRole {
    // 운영자(관리자): 구성원 강퇴, 권한 변경, 참여 신청 수락/거절 같은 "관리 기능"을 쓸 수 있다.
    // 냉장고를 처음 만든 사람이 자동으로 첫 ADMIN이 된다.
    ADMIN,

    // 일반 구성원: 냉장고를 "이용"만 할 수 있고 관리 권한은 없다.
    // 참여 신청이 수락되어 들어온 사람은 기본적으로 MEMBER가 된다.
    MEMBER
}
