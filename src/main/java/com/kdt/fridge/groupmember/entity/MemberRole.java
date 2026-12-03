package com.kdt.fridge.groupmember.entity;

// 냉장고 내 구성원 역할
// SUPER_ADMIN: 슈퍼관리자 (냉장고당 1명, 관리자 권한 부여·회수, 위임, 냉장고 삭제, 관리자 강퇴)
// ADMIN: 관리자 (참여 신청 처리, 일반 멤버 강퇴, 이름 변경, 초대 코드, 공동 식재료 관리)
// MEMBER: 일반 구성원
public enum MemberRole {
    SUPER_ADMIN,

    ADMIN,

    MEMBER
}