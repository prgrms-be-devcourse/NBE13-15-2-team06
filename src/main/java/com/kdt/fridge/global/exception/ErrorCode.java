package com.kdt.fridge.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "입력값이 올바르지 않습니다."),

    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED", "이메일 또는 비밀번호가 일치하지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "인증이 필요합니다."),

    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "존재하지 않는 회원입니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "DUPLICATE_EMAIL", "이미 사용 중인 이메일입니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "DUPLICATE_NICKNAME", "이미 사용 중인 닉네임입니다."),

    //알림 에러코드
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND", "존재하지 않는 알림입니다."),
    NOTIFICATION_ACCESS_DENIED(HttpStatus.FORBIDDEN, "NOTIFICATION_ACCESS_DENIED", "본인 알림이 아닙니다."),
    NOTIFICATION_SETTING_NOT_FOUND(HttpStatus.NOT_FOUND, "NOTIFICATION_SETTING_NOT_FOUND", "알림 설정이 존재하지 않습니다."),
    NOTIFICATION_GROUP_REQUIRED(HttpStatus.CONFLICT, "NOTIFICATION_GROUP_REQUIRED", "소속된 그룹이 있어야 설정할 수 있습니다."),
    NOTIFICATION_INVALID_TIME(HttpStatus.BAD_REQUEST,"NOTIFICATION_INVALID_TIME", "입력할 수 없는 알림 시간입니다."),

    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH", "현재 비밀번호가 일치하지 않습니다."),
    SAME_PASSWORD(HttpStatus.BAD_REQUEST, "SAME_PASSWORD", "새 비밀번호가 현재 비밀번호와 같습니다."),
    PASSWORD_NOT_SET(HttpStatus.BAD_REQUEST, "PASSWORD_NOT_SET", "비밀번호가 없는 계정입니다."),

//식재료 에러코드

    INGREDIENT_GROUP_MEMBER_REQUIRED(
            HttpStatus.FORBIDDEN, "INGREDIENT_GROUP_MEMBER_REQUIRED",
            "냉장고 그룹 구성원이 아닙니다."),
    INGREDIENT_NOT_FOUND(
            HttpStatus.NOT_FOUND, "INGREDIENT_NOT_FOUND",
            "식재료를 찾을 수 없습니다."),
    INGREDIENT_CONSUMPTION_FORBIDDEN(
            HttpStatus.FORBIDDEN, "INGREDIENT_CONSUMPTION_FORBIDDEN",
            "이 식재료를 소비할 권한이 없습니다."),
    INGREDIENT_INVALID_IDEMPOTENCY_KEY(
            HttpStatus.BAD_REQUEST, "INGREDIENT_INVALID_IDEMPOTENCY_KEY",
            "요청 키는 영문, 숫자, 점, 밑줄, 하이픈으로 이루어진 1~128자여야 합니다."),
    INGREDIENT_IDEMPOTENCY_KEY_CONFLICT(
            HttpStatus.CONFLICT, "INGREDIENT_IDEMPOTENCY_KEY_CONFLICT",
            "같은 요청 키로 다른 수량을 소비할 수 없습니다."),
    INGREDIENT_NOT_STORED(
            HttpStatus.CONFLICT, "INGREDIENT_NOT_STORED",
            "보관 중인 식재료만 소비할 수 있습니다."),
    INGREDIENT_INSUFFICIENT_QUANTITY(
            HttpStatus.CONFLICT, "INGREDIENT_INSUFFICIENT_QUANTITY",
            "남은 수량보다 많이 소비할 수 없습니다."),
    INGREDIENT_STATUS_UPDATE_FORBIDDEN(
            HttpStatus.FORBIDDEN, "INGREDIENT_STATUS_UPDATE_FORBIDDEN",
            "이 식재료의 상태를 변경할 권한이 없습니다."),
    INGREDIENT_INVALID_STATUS_TRANSITION(
            HttpStatus.CONFLICT, "INGREDIENT_INVALID_STATUS_TRANSITION",
            "현재 상태에서 요청한 상태로 변경할 수 없습니다."),
    INGREDIENT_INVALID_STORED_QUANTITY(
            HttpStatus.CONFLICT, "INGREDIENT_INVALID_STORED_QUANTITY",
            "저장된 식재료 수량이 올바르지 않습니다."),
    INGREDIENT_INVALID_EXPIRING_WITHIN_DAYS(
            HttpStatus.BAD_REQUEST, "INGREDIENT_INVALID_EXPIRING_WITHIN_DAYS",
            "유통기한 조회 일수는 0 이상이어야 합니다."),
    INGREDIENT_INVALID_SORT_FORMAT(
            HttpStatus.BAD_REQUEST, "INGREDIENT_INVALID_SORT_FORMAT",
            "정렬은 필드,방향 형식으로 입력해주세요."),
    INGREDIENT_INVALID_SORT_FIELD(
            HttpStatus.BAD_REQUEST, "INGREDIENT_INVALID_SORT_FIELD",
            "정렬 필드는 expiresAt 또는 createdAt이어야 합니다."),
    INGREDIENT_INVALID_SORT_DIRECTION(
            HttpStatus.BAD_REQUEST, "INGREDIENT_INVALID_SORT_DIRECTION",
            "정렬 방향은 asc 또는 desc여야 합니다."),
    INGREDIENT_UPDATE_FORBIDDEN(
            HttpStatus.FORBIDDEN, "INGREDIENT_UPDATE_FORBIDDEN",
            "이 식재료를 수정할 권한이 없습니다."),
    INGREDIENT_BLANK_NAME(
            HttpStatus.BAD_REQUEST, "INGREDIENT_BLANK_NAME",
            "식재료 이름은 공백일 수 없습니다."),
    INGREDIENT_INVALID_EXPIRATION_DATE(
            HttpStatus.BAD_REQUEST, "INGREDIENT_INVALID_EXPIRATION_DATE",
            "유통기한은 구매일보다 빠를 수 없습니다."),

    INGREDIENT_MEMO_UPDATE_FORBIDDEN(
            HttpStatus.FORBIDDEN, "INGREDIENT_MEMO_UPDATE_FORBIDDEN",
            "이 식재료의 메모를 수정할 권한이 없습니다."),
    INGREDIENT_OWNERSHIP_UPDATE_FORBIDDEN(
            HttpStatus.FORBIDDEN, "INGREDIENT_OWNERSHIP_UPDATE_FORBIDDEN",
            "이 식재료의 공동 여부를 변경할 권한이 없습니다."),

    //냉장고 관리 에러코드
    FRIDGE_NOT_FOUND(HttpStatus.NOT_FOUND, "FRIDGE_NOT_FOUND", "냉장고를 찾을 수 없습니다."),
    NOT_FRIDGE_MEMBER(HttpStatus.FORBIDDEN, "NOT_FRIDGE_MEMBER", "해당 냉장고의 구성원이 아닙니다."),
    NOT_FRIDGE_ADMIN(HttpStatus.FORBIDDEN, "NOT_FRIDGE_ADMIN", "해당 냉장고의 관리자가 아닙니다."),

    //카카오 로그인 에러코드
    KAKAO_AUTH_FAILED(HttpStatus.BAD_REQUEST, "KAKAO_AUTH_FAILED", "카카오 인증에 실패했습니다. 다시 로그인해 주세요."),
    KAKAO_SERVER_ERROR(HttpStatus.BAD_GATEWAY, "KAKAO_SERVER_ERROR", "카카오 서버와 통신 중 오류가 발생했습니다."),

    // 구성원 관리 에러코드
    ALREADY_FRIDGE_MEMBER(HttpStatus.CONFLICT, "ALREADY_FRIDGE_MEMBER", "이미 냉장고 구성원입니다."),
    CANNOT_KICK_SELF(HttpStatus.BAD_REQUEST, "CANNOT_KICK_SELF", "자기 자신은 강퇴할 수 없습니다. 냉장고 나가기를 이용해 주세요."),
    DUPLICATE_JOIN_REQUEST(HttpStatus.CONFLICT, "DUPLICATE_JOIN_REQUEST", "이미 처리 대기 중인 참여 신청이 있습니다."),
    INVALID_INVITE_CODE(HttpStatus.NOT_FOUND, "INVALID_INVITE_CODE", "유효하지 않은 초대 코드입니다."),
    JOIN_REQUEST_ALREADY_PROCESSED(HttpStatus.CONFLICT, "JOIN_REQUEST_ALREADY_PROCESSED", "이미 처리된 참여 신청입니다."),
    JOIN_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "JOIN_REQUEST_NOT_FOUND", "참여 신청을 찾을 수 없습니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "해당 구성원을 찾을 수 없습니다."),

    // 슈퍼관리자 에러코드
    NOT_SUPER_ADMIN(HttpStatus.FORBIDDEN, "NOT_SUPER_ADMIN", "슈퍼관리자만 할 수 있습니다."),
    CANNOT_KICK_SUPER_ADMIN(HttpStatus.FORBIDDEN, "CANNOT_KICK_SUPER_ADMIN", "슈퍼관리자는 강퇴할 수 없습니다."),
    CANNOT_CHANGE_SUPER_ADMIN_ROLE(HttpStatus.BAD_REQUEST, "CANNOT_CHANGE_SUPER_ADMIN_ROLE", "슈퍼관리자 역할은 위임으로만 바꿀 수 있습니다."),
    CANNOT_TRANSFER_TO_SELF(HttpStatus.BAD_REQUEST, "CANNOT_TRANSFER_TO_SELF", "이미 슈퍼관리자입니다. 다른 구성원에게 위임해 주세요."),
    SUPER_ADMIN_TRANSFER_REQUIRED(HttpStatus.CONFLICT, "SUPER_ADMIN_TRANSFER_REQUIRED", "슈퍼관리자는 다른 구성원에게 슈퍼관리자를 넘긴 뒤 냉장고를 나갈 수 있습니다."),

    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "로그인이 만료되었습니다. 다시 로그인해 주세요."),
    REFRESH_TOKEN_REUSED(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_REUSED", "이미 사용된 토큰입니다. 보안을 위해 다시 로그인해 주세요."),
    AUTH_STORE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_STORE_UNAVAILABLE", "인증 서버에 일시적으로 연결할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    INVALID_OAUTH_STATE(HttpStatus.BAD_REQUEST, "INVALID_OAUTH_STATE", "로그인 요청이 만료됐거나 올바르지 않습니다. 처음부터 다시 로그인해 주세요."),
    CSRF_HEADER_MISSING(HttpStatus.FORBIDDEN, "CSRF_HEADER_MISSING", "허용되지 않은 요청입니다."),
    TOO_MANY_LOGIN_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_LOGIN_ATTEMPTS", "로그인 시도가 너무 많습니다. 잠시 후 다시 시도해 주세요."),
    TOO_MANY_SIGNUP_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_SIGNUP_ATTEMPTS", "가입 시도가 너무 많습니다. 잠시 후 다시 시도해 주세요.");


    private final HttpStatus status;
    private final String code;
    private final String message;
}