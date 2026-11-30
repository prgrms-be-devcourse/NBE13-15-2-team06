/**
 * [groupmember 패키지] 냉장고의 "구성원 관리"와 "참여 신청"을 담당하는 패키지.
 *
 * <h2>이 패키지가 하는 일 (한 줄 요약)</h2>
 * 냉장고에 누가 속해 있는지(구성원), 각자의 역할이 무엇인지(운영자/일반),
 * 새로 들어오고 싶은 사람의 신청(참여 신청)을 받고 수락/거절하는 기능을 제공한다.
 *
 * <h2>폴더 구조</h2>
 * <pre>
 *   entity     : DB 테이블과 1:1로 대응되는 클래스 (데이터의 "모양")
 *   dto        : 클라이언트와 주고받는 요청/응답 상자
 *   repository : DB에 저장/조회하는 창구
 *   service    : 업무 규칙을 처리하는 두뇌 (+ 권한 검사 도구 Validator)
 *   controller : HTTP 요청을 받는 입구 (API 주소가 정의된 곳)
 * </pre>
 *
 * <h2>요청이 흐르는 길</h2>
 * <pre>
 *   클라이언트 ─▶ Controller ─▶ Service ─▶ (Validator 검사) ─▶ Repository ─▶ DB
 *                   ◀─ DTO 응답 ◀─ 엔티티를 DTO로 변환 ◀──────────────────┘
 * </pre>
 *
 * <h2>추천 공부 순서 (아래 → 위, 재료부터 조립품 순으로)</h2>
 * 앞 단계에서 배운 것이 뒤 단계의 재료가 되므로, 번호 순서대로 읽으면 모르는 용어가 거의 안 나온다.
 * 각 클래스 Javadoc 맨 위에도 {@code [학습 순서 N/16]}이 적혀 있다.
 *
 * <pre>
 *  ── 1단계: 데이터가 어떻게 생겼나 (entity) ──────────────────────────
 *   1.  MemberRole              역할 2가지(ADMIN/MEMBER). 가장 단순해서 워밍업용
 *   2.  JoinRequestStatus       신청 상태 3가지(PENDING/APPROVED/REJECTED)와 상태 변화
 *   3.  FridgeMember            "누가 어느 냉장고 구성원인가" 한 줄 = 이 패키지의 핵심 데이터
 *   4.  JoinRequest             "참여 신청서" 한 건. 상태 변경 규칙(approve/reject)이 들어 있음
 *
 *  ── 2단계: 밖과 어떤 데이터를 주고받나 (dto) ────────────────────────
 *   5.  FridgeJoinRequest       참여 신청 요청 (초대 코드 하나)
 *   6.  MemberRoleUpdateRequest 권한 변경 요청 (새 역할 하나)
 *   7.  FridgeMemberResponse    구성원 한 명 응답
 *   8.  JoinRequestResponse     신청 한 건 응답
 *   9.  JoinRequestApproveResponse 수락 결과 응답 (신청 + 새 구성원)
 *
 *  ── 3단계: DB에서 어떻게 꺼내나 (repository) ────────────────────────
 *   10. JoinRequestRepository   메서드 이름만으로 쿼리가 만들어지는 기본 예제 (쉬움)
 *   11. FridgeMemberRepository  위와 같지만 "비관적 락"(동시성 제어)이 추가됨 (조금 어려움)
 *
 *  ── 4단계: 업무 규칙은 무엇인가 (service) ───────────────────────────
 *   12. FridgeMemberValidator   "구성원인가? 운영자인가? 마지막 운영자인가?" 검사 도구
 *   13. FridgeMemberService     조회/탈퇴/강퇴/권한 변경. 변경 메서드의 공통 패턴(잠금→권한→규칙→변경)
 *   14. JoinRequestService      신청 → 수락/거절 전체 흐름. 가장 복잡하니 마지막에!
 *
 *  ── 5단계: API는 어떻게 노출되나 (controller) ───────────────────────
 *   15. FridgeMemberController  구성원 API 4개의 주소와 응답 코드
 *   16. JoinRequestController   참여 신청 API 4개의 주소와 응답 코드
 * </pre>
 *
 * <h2>시간이 없다면 이 3개만이라도</h2>
 * 3번 {@code FridgeMember} → 13번 {@code FridgeMemberService} → 15번 {@code FridgeMemberController}.
 * (데이터 → 규칙 → 주소, 한 줄기 흐름을 가장 빨리 이해할 수 있다.)
 *
 * <h2>다른 방법: 위에서 아래로 (Top-down)</h2>
 * "화면에서 버튼을 누르면 무슨 일이 일어나지?"가 궁금하다면 거꾸로 읽어도 좋다.
 * 15 Controller에서 API를 하나 고르고 → 호출하는 Service 메서드로 → 그 안의 Validator/Repository로 → 엔티티 순으로
 * 따라 내려가면 한 기능의 전체 흐름이 한 번에 보인다.
 */
package com.kdt.fridge.groupmember;
