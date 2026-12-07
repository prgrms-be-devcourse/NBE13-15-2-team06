# 냉장고를 부탁해

프로그래머스 백엔드 데브코스 2차 프로젝트 · 6팀

**냉장고를 부탁해**는 냉장고에 어떤 식재료가 얼마나 남아 있고 무엇을 먼저 써야 하는지 확인하는 서비스입니다. 자취방, 셰어하우스, 기숙사처럼 냉장고를 함께 쓰는 환경에서 구성원이 재고를 확인하고, 식재료를 사용한 만큼 수량을 차감할 수 있습니다.

![우리집 냉장고의 식재료 목록과 등록 화면](./fridge-overview.png)

## 주요 기능

| 영역 | 구현 기능 |
| --- | --- |
| 인증 및 계정 | 이메일 회원가입과 로그인, 카카오 로그인, 프로필 조회, 닉네임 및 비밀번호 변경, JWT 재발급과 로그아웃 |
| 냉장고 및 구성원 | 냉장고 생성·조회·수정·삭제, 초대 코드로 가입 신청, 관리자 승인·거절, 구성원 역할 변경·내보내기 및 냉장고 나가기, 슈퍼관리자 권한 위임 |
| 식재료 | 등록·목록·상세 조회, 기본 정보·메모·공용 여부 수정, 이름 검색, 유통기한 임박 필터, 유통기한·등록일 정렬 |
| 재고 및 변경 이력 | 일부 소비, 전량 소비·폐기 처리, 식재료별·냉장고별 변경 이력 조회, 소비 완료 식재료 자동 삭제 |
| 유통기한 알림 | 식재료별 임박 알림과 유통기한 당일 알림, 전체·냉장고별 알림의 커서 기반 조회와 읽음 처리, 냉장고별 알림 설정과 사용자별 분 단위 수신 시각 설정 |

### 식재료 소비와 변경 이력

공용 달걀 1개를 소비하면 수량이 0개로 바뀌고, 소비한 사람과 수량이 기록됩니다.

![달걀 소비 완료 상태와 수량 변경 이력](./ingredient-consumption.png)

### 공용 냉장고 이용 흐름

1. 냉장고를 만든 사람은 슈퍼관리자(`SUPER_ADMIN`)가 됩니다. 관리자(`ADMIN`)와 슈퍼관리자는 초대 코드를 공유할 수 있습니다.
2. 초대 코드를 받은 사용자가 가입을 신청하면 관리자 또는 슈퍼관리자가 승인하거나 거절할 수 있습니다.
3. 구성원은 냉장고에 식재료를 등록하고 개인용 또는 공용으로 설정합니다.
4. 그룹 구성원은 공용 식재료를 소비할 수 있고, 개인 식재료는 소유자가 소비할 수 있습니다. 공용 식재료의 기본 정보·메모·공용 여부 변경과 폐기는 관리자 또는 슈퍼관리자가 처리합니다.
5. 소비 수량만큼 재고가 줄고, 남은 수량이 0이면 상태가 `CONSUMED`로 바뀝니다. 구성원은 변경 이력에서 소비·폐기 내역을 확인할 수 있습니다.

### 냉장고 역할과 권한

| 기능 | 슈퍼관리자 `SUPER_ADMIN` | 관리자 `ADMIN` | 멤버 `MEMBER` |
| --- | :---: | :---: | :---: |
| 구성원 목록, 식재료 등록·조회, 공용 식재료 소비 | ✓ | ✓ | ✓ |
| 냉장고 이름 수정, 초대 코드 조회, 가입 신청 승인·거절 | ✓ | ✓ | |
| 공용 식재료 기본 정보·메모·공용 여부 변경 및 폐기 | ✓ | ✓ | |
| 일반 멤버 내보내기 | ✓ | ✓ | |
| 관리자 내보내기, 관리자와 멤버 간 역할 변경, 냉장고 삭제, 슈퍼관리자 위임 | ✓ | | |

위임 시 권한을 넘겨받은 구성원이 슈퍼관리자가 되고 기존 슈퍼관리자는 관리자가 됩니다. 다른 구성원이 남아 있는 냉장고에서 슈퍼관리자가 나가려면 먼저 권한을 위임해야 합니다. 마지막 구성원이 나가면 냉장고도 삭제됩니다.

표는 서버의 권한 기준입니다. React 화면은 슈퍼관리자에게 관리 메뉴를 표시합니다. 일부 버튼은 관리자에게도 표시되며, 실행 권한은 서버에서 확인합니다. 슈퍼관리자 위임은 아래 API 문서의 엔드포인트를 사용합니다.

그룹 구성원은 같은 냉장고의 개인 식재료도 조회할 수 있습니다. 개인 식재료의 소비와 기본 정보 수정은 소유자만 할 수 있고, 메모·공용 여부 변경 및 폐기는 소유자와 관리자 이상이 할 수 있습니다.

## 기술 스택

| 영역 | 기술 |
| --- | --- |
| 백엔드 | Java 21, Spring Boot 4.2.0, Spring MVC, Spring Data JPA, Spring Security |
| 데이터 저장소 | MySQL, Redis |
| 인증 | JWT(JJWT 0.12.6), Kakao OAuth 2.0 |
| 프론트엔드 | React 18, Vite 6.4.6, React Router 7.18.6 |
| 빌드 및 API 문서 | Gradle Wrapper, springdoc-openapi, Swagger UI |
| 모니터링 | Prometheus, Grafana |

React 개발 서버는 `/api` 요청을 Spring Boot 서버로 전달합니다. Spring Boot는 사용자·냉장고·식재료·변경 이력·알림을 MySQL에 저장합니다. Redis에는 인증 세션과 카카오 로그인 과정에서 사용하는 일회용 `state` 정보 등을 저장합니다.

## 구현 상세

### 소비 요청 재전송으로 인한 재고 중복 차감 방지

수량을 차감한 뒤 응답이 유실되면 클라이언트가 같은 소비 요청을 다시 보낼 수 있습니다. 소비 API는 선택 헤더 `Idempotency-Key`를 받아 재시도 시 수량 차감과 이력 기록이 반복되지 않도록 처리합니다.

- **최초 요청**에서 식재료 행에 쓰기 잠금을 걸고, 수량 차감·변경 이력 기록·응답 저장을 한 트랜잭션에서 처리합니다.
- **같은 키와 같은 수량**으로 재요청하면 저장된 응답을 반환합니다. 예를 들어 달걀 5개 중 2개를 소비한 요청을 재전송해도 잔량은 3개이고 소비 이력은 한 건입니다.
- **같은 키에 다른 수량**을 보내면 `409 Conflict`를 반환합니다. 키는 그룹·식재료·사용자 단위로 구분합니다.

React 화면은 새 소비 요청마다 `Idempotency-Key`를 발급하고, 응답을 기다리는 동안 소비 버튼을 비활성화합니다. 성공 응답을 받으면 남은 수량을 화면에 반영하고 키를 폐기합니다. 다음 소비에는 새 키를 사용합니다.

네트워크 끊김, 시간 초과, 서버 오류(5xx)로 처리 결과를 확인할 수 없으면 키와 요청 수량을 `sessionStorage`에 보관합니다. 사용자가 ‘다시 보내기’를 누르면 같은 키와 수량을 전송합니다. 서버에 이미 처리한 기록이 있으면 최초 응답을 반환하므로 수량 차감과 변경 이력 기록은 한 번만 반영됩니다.

- **코드 위치** · [IngredientController.consume()](src/main/java/com/kdt/fridge/ingredient/controller/IngredientController.java) → [IngredientService.consume()](src/main/java/com/kdt/fridge/ingredient/service/IngredientService.java)
- **검증 방법** · [IngredientServiceTest](src/test/java/com/kdt/fridge/ingredient/service/IngredientServiceTest.java)의 `같은_키를_재시도하면_소비_완료_상태에서도_첫_응답을_재사용한다` 테스트에서 첫 응답 재사용과 이력 1회 기록을 확인합니다. API에서 같은 `Idempotency-Key`로 수량만 바꾸면 `409 Conflict`가 반환되고 재고와 이력이 그대로여야 합니다.

### 소비 완료 식재료 자동 삭제

서버는 1분 간격으로 소비 완료(`CONSUMED`) 식재료를 확인합니다. 마지막 소비 이력으로부터 3일이 지난 식재료를 실행당 최대 500건씩 삭제합니다. 소비 이력이 없는 기존 데이터는 `updated_at`을 기준으로 판단하며, 두 시각이 모두 없으면 삭제 대상에서 제외합니다.

식재료가 삭제되면 연결된 변경 이력, 알림, 소비 중복 요청 기록도 함께 삭제됩니다. 서버 시작 후 첫 실행부터 기존 데이터에도 같은 기준이 적용됩니다.

- **코드 위치** · [ConsumedIngredientCleanupScheduler.deleteExpiredConsumedIngredients()](src/main/java/com/kdt/fridge/ingredient/scheduler/ConsumedIngredientCleanupScheduler.java) → [IngredientRepository.deleteConsumedThrough()](src/main/java/com/kdt/fridge/ingredient/repository/IngredientRepository.java)
- **시간 기준** · 삭제 시각은 서버 JVM의 기본 시간대를 따릅니다. 아래 절차를 KST로 재현하려면 백엔드 JVM을 `-Duser.timezone=Asia/Seoul`로 실행합니다.
- **3일 경계 검증** · 로컬 DB에서 전량 소비한 테스트 식재료 두 건을 준비합니다. 각 식재료의 마지막 `CONSUME` 이력(`ingredient_histories.created_at`)을 KST 현재 시각 기준으로 하나는 **3일 2분 전**, 다른 하나는 **3일보다 2분 덜 지난 시각**으로 바꿉니다. 약 1분 뒤 다음 스케줄러 실행을 확인하면 첫 번째 식재료와 연결된 기록은 삭제되고 두 번째 식재료는 남아 있어야 합니다. 두 번째도 3일에 도달하면 다음 실행에서 삭제됩니다.

### 인증 토큰 재발급 및 로그아웃

로그인 시 서버는 액세스 토큰을 응답 본문에, 리프레시 토큰을 `HttpOnly` 쿠키에 담아 전달합니다. 프론트엔드는 액세스 토큰을 메모리에 보관합니다. 인증 요청이 `401`을 받으면 재발급을 시도하고, 성공하면 원래 요청을 한 번 다시 보냅니다.

`POST /api/v1/auth/reissue`는 리프레시 토큰 쿠키와 `X-Requested-With: XMLHttpRequest` 헤더를 사용하며 요청 본문은 비워 둡니다. 서버는 액세스 토큰에 연결된 Redis 세션이 유효한지 확인합니다. 로그아웃으로 세션이 삭제되면 액세스 토큰의 유효 시간이 남아 있어도 사용할 수 없습니다.

카카오 로그인은 백엔드에서 인가 주소와 일회용 `state`를 발급받아 시작합니다. 콜백에서 `state`를 검증한 뒤 카카오 인가 코드를 교환합니다.

- **코드 위치** · [AuthController](src/main/java/com/kdt/fridge/user/controller/AuthController.java)와 [AuthService](src/main/java/com/kdt/fridge/user/service/AuthService.java)의 `reissue()`, `logout()`
- **검증 방법** · 로그인에서 받은 리프레시 쿠키와 `X-Requested-With: XMLHttpRequest` 헤더로 재발급을 요청합니다. 응답은 `200 OK`이며 새 토큰으로 보호된 API에 접근할 수 있어야 합니다. 해당 토큰으로 로그아웃하면 `204 No Content`가 반환되고, 같은 토큰으로 보호된 API를 다시 호출하면 `401 Unauthorized`가 반환되어야 합니다.

### 유통기한 알림 생성과 중복 방지

알림 스케줄러는 매분 실행되며, 날짜와 분 단위 수신 시각을 **한국 표준시(KST, `Asia/Seoul`)**로 비교합니다. 보관 중인 식재료에 대해 유통기한 `notifyDaysBefore`일 전(D−N)에 임박 알림(`EXPIRING_SOON`), 유통기한 당일(D−0)에 당일 알림(`EXPIRED`)을 생성합니다. `notifyDaysBefore`를 생략하면 기본값 3일을 적용합니다. 0으로 설정하면 당일 알림만 생성됩니다.

사용자·식재료·알림 유형·유통기한 조합으로 기존 알림을 확인하며, MySQL의 유니크 제약도 같은 조합으로 중복 저장을 막습니다. 식재료가 소비 완료되거나 폐기되면 기존 알림을 삭제합니다. 유통기한이 바뀌면 기존 알림을 삭제하고 이후 스케줄러가 새 기준을 적용합니다. 구성원이 냉장고에서 나가거나 내보내지면 해당 사용자의 냉장고별 설정과 알림도 삭제합니다.

- **코드 위치** · [NotificationScheduler](src/main/java/com/kdt/fridge/notification/scheduler/NotificationScheduler.java) → [NotificationService.sendNotifications()](src/main/java/com/kdt/fridge/notification/service/NotificationService.java)
- **단위 테스트** · [NotificationServiceTest](src/test/java/com/kdt/fridge/notification/service/NotificationServiceTest.java)의 `send_ownerExpired`, `send_customDaysSoon`에서 당일·임박 알림 유형을, `send_passesDefaultDays`에서 기본 일수 전달을, `send_alreadySent`에서 중복 저장 방지를 확인합니다.
- **수신 시각과 날짜 경계 검증**
  1. 테스트 계정의 냉장고 알림을 켭니다. 본인 소유의 `STORED` 식재료 네 건을 등록하고 유통기한을 KST 기준 **오늘**, **3일 뒤**, **4일 뒤**, **5일 뒤**로 지정합니다. 식재료 등록 API에서 5일 뒤 식재료에만 `notifyDaysBefore=5`를 보내고 나머지 세 건은 해당 필드를 생략합니다.
  2. `PATCH /api/v1/users/me/notification-time`으로 수신 시각을 현재 KST보다 몇 분 뒤로 설정합니다. 예를 들어 목표 시각이 오후 2시 5분이면 요청 본문에 `{"notifyTime":"14:05"}`를 보냅니다.
  3. 설정 시각 직전과 해당 분의 스케줄러 실행 직후에 `GET /api/v1/notifications` 또는 로컬 DB의 `notifications` 테이블을 조회합니다. 직전에는 네 식재료의 새 알림이 없어야 합니다. 실행 직후에는 오늘 만료 재료에 `EXPIRED` 1건, 3일 뒤와 5일 뒤 만료 재료에 `EXPIRING_SOON` 각 1건이 있어야 합니다. 4일 뒤 만료 재료의 알림은 이 시각에 생성되지 않으며, 다음 날 같은 수신 시각에 기본 D−3 조건을 충족합니다.

### 알림 목록의 커서 기반 조회

전체·냉장고별 알림 API는 알림 ID 오름차순으로 결과를 반환합니다. 화면에서 ‘알림 더 보기’를 누르면 직전 응답의 `nextCursor`를 보내고, 서버는 그 값보다 큰 ID의 알림을 조회합니다.

- **코드 위치** · [NotificationService](src/main/java/com/kdt/fridge/notification/service/NotificationService.java)의 `getAllNotifications()`, `getGroupNotifications()`
- **검증 방법** · 알림이 3건 이상인 계정으로 [notificationPage.http](src/test/http/notificationPage.http)의 커서 요청 두 개를 실행합니다. 두 번째 응답은 첫 응답의 `nextCursor`보다 큰 ID만 포함해야 합니다. 마지막 페이지에서는 `hasNext=false`, `nextCursor=null`이어야 합니다.

### 구성원과 가입 신청 목록의 추가 조회 방지

구성원과 가입 신청 목록을 응답으로 변환할 때 사용자 정보를 한 건씩 가져오면서 목록 크기에 따라 추가 쿼리가 발생했습니다. 두 목록에 `@EntityGraph`를 적용해 구성원 조회에서는 사용자를, 가입 신청 조회에서는 사용자와 냉장고를 목록과 함께 불러옵니다.

- **코드 위치** · [FridgeMemberRepository](src/main/java/com/kdt/fridge/groupmember/repository/FridgeMemberRepository.java)와 [JoinRequestRepository](src/main/java/com/kdt/fridge/groupmember/repository/JoinRequestRepository.java)의 목록 조회 메서드에 적용된 `@EntityGraph`
- **검증 방법** · 로컬에서 `LOGGING_LEVEL_ORG_HIBERNATE_SQL=DEBUG`를 설정해 서버를 실행합니다. 여러 건의 데이터로 [groupmember.http](src/test/http/groupmember.http)의 구성원·가입 신청 목록 요청을 보내고, 목록의 각 행마다 사용자나 냉장고를 읽는 SELECT가 반복되지 않는지 SQL 로그를 확인합니다.

## ERD

![냉장고를 부탁해 ERD](./erd.png)

현재 DB 스키마는 [schema.sql](src/main/resources/db/schema.sql)에 정의되어 있습니다. 사용자, 냉장고, 구성원, 가입 신청, 식재료, 변경 이력, 알림, 알림 설정, 소비 요청 기록까지 9개 테이블을 사용합니다. `notifications.updated_at`은 `DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP`이며, `expires_at`은 사용자·식재료·알림 유형과 함께 알림 중복 방지용 유니크 키에 포함됩니다.

## API 문서

백엔드 실행 후 [Swagger UI](http://localhost:8080/swagger-ui/index.html)에서 요청과 응답 형식을 확인할 수 있습니다. 인증이 필요한 API에는 로그인으로 발급받은 액세스 토큰을 `Authorization: Bearer <access-token>` 헤더로 전달합니다. Swagger를 비활성화하려면 `SWAGGER_ENABLED=false`로 설정합니다.

| 영역 | 메서드 및 경로 | 기능 |
| --- | --- | --- |
| 인증 | `POST /api/v1/auth/login` | 이메일 로그인 |
| 인증 | `POST /api/v1/auth/reissue` | 액세스 토큰 재발급 |
| 카카오 로그인 | `GET /api/v1/auth/kakao/authorize-url` | 카카오 로그인 인가 주소 발급 |
| 냉장고 | `GET /api/v1/fridges` | 내 냉장고 목록 조회 |
| 가입 | `POST /api/v1/fridge-join-requests` | 초대 코드로 가입 신청 |
| 구성원 | `POST /api/v1/fridges/{fridgeId}/members/{memberId}/transfer-super-admin` | 슈퍼관리자 권한 위임 |
| 식재료 | `GET /api/v1/groups/{groupId}/ingredients` | 목록 조회·검색·필터·정렬 |
| 식재료 | `POST /api/v1/groups/{groupId}/ingredients` | 식재료 등록 |
| 소비 | `POST /api/v1/groups/{groupId}/ingredients/{ingredientId}/consumptions` | 지정 수량 소비 |
| 재고 상태 | `PATCH /api/v1/groups/{groupId}/ingredients/{ingredientId}/status` | 전량 소비 또는 폐기 |
| 변경 이력 | `GET /api/v1/groups/{groupId}/histories` | 냉장고별 변경 이력 조회 |
| 변경 이력 | `GET /api/v1/groups/{groupId}/ingredients/{ingredientId}/histories` | 식재료별 변경 이력 조회 |
| 알림 | `GET /api/v1/notifications` | 내 전체 알림 목록 조회 |
| 알림 | `GET /api/v1/fridges/{fridgeId}/notifications` | 특정 냉장고에서 받은 내 알림 목록 조회 |

식재료 API의 `groupId`와 냉장고 API의 `fridgeId`에는 같은 냉장고 ID를 사용합니다. 예를 들어 목록 조회에 `?expiringWithinDays=3&sort=expiresAt,asc`를 붙이면 오늘부터 3일 뒤까지 유통기한이 도래하는 식재료를 유통기한이 빠른 순서로 조회합니다.

알림 목록의 첫 요청에서는 `cursor`를 생략합니다. 응답의 `hasNext`가 `true`이면 `nextCursor`를 다음 요청의 `cursor`에 넣습니다. `size`의 기본값은 20개이며 최대 50개까지 조회할 수 있습니다.

## 로컬 실행

### 1. MySQL과 Redis 준비

JDK 21, MySQL, Redis가 필요합니다. 프론트엔드까지 실행하려면 Node.js와 npm도 준비합니다.

1. 초기 설치 시 MySQL에서 [schema.sql](src/main/resources/db/schema.sql)을 실행해 `fridge` 데이터베이스와 테이블을 생성합니다. 슈퍼관리자 도입 전에 생성한 로컬 냉장고 데이터를 계속 사용한다면 [migration-super-admin.sql](src/main/resources/db/migration-super-admin.sql)을 해당 DB에서 한 번 실행합니다.
2. 프로젝트 루트의 [.env.example](.env.example)을 복사해 `.env`를 만든 뒤 아래 값을 로컬 환경에 맞춰 설정합니다.
3. Redis를 실행하고 호스트와 포트를 확인합니다. 기본값은 `localhost:6379`입니다.

macOS·Linux에서는 `cp .env.example .env`, Windows PowerShell에서는 `Copy-Item .env.example .env`로 예제 파일을 복사할 수 있습니다.

| 환경 변수 | 설정 |
| --- | --- |
| `DB_URL` | 예시 `jdbc:mysql://localhost:3306/fridge`. MySQL을 3307에 연결했다면 포트를 3307로 지정합니다. |
| `DB_USERNAME`, `DB_PASSWORD` | 로컬 `fridge` 데이터베이스에 접근할 수 있는 계정 정보 |
| `JWT_SECRET` | Base64로 인코딩한 32바이트 이상의 랜덤 키. 예시 생성 명령은 `openssl rand -base64 32`입니다. |
| `REDIS_HOST`, `REDIS_PORT` | Redis의 호스트와 포트 |
| `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `KAKAO_REDIRECT_URI` | 카카오 로그인에 사용하는 REST API 키, 클라이언트 시크릿, 콜백 주소. 이메일 로그인만 사용할 때도 예제 파일의 환경 변수 항목을 유지합니다. |

### 2. 백엔드 실행

프로젝트 루트에서 실행합니다. 백엔드 주소는 [http://localhost:8080](http://localhost:8080)입니다.

```bash
./gradlew bootRun
```

Windows PowerShell에서는 `.\gradlew.bat bootRun`을 실행합니다.

### 3. 프론트엔드 실행

`package.json`은 `src/fridge-front`에 있습니다. 프로젝트 루트에서 아래 순서로 실행합니다.

```bash
cd src/fridge-front
npm ci
npm run dev
```

[http://localhost:3000](http://localhost:3000)에 접속합니다. 카카오 로그인을 사용하려면 백엔드 `.env`의 `KAKAO_REDIRECT_URI`를 Kakao Developers에 등록한 콜백 주소와 일치시킵니다. 로컬 프론트엔드의 콜백 주소는 `http://localhost:3000/oauth/kakao/callback`입니다. 프론트엔드는 백엔드에서 카카오 인가 주소를 받아 로그인 화면으로 이동합니다.

### 모니터링 (선택)

백엔드를 실행한 상태에서 프로젝트 루트에서 아래 명령을 실행합니다.

```bash
docker compose -f docker-compose.monitoring.yaml up -d
```

Spring Boot Actuator가 `/actuator/prometheus`에 서버 지표를 노출합니다. [Prometheus](http://localhost:9090)는 기본 설정에서 15초마다 지표를 수집합니다. Grafana 접속 주소는 [http://localhost:3001](http://localhost:3001)이며, 대시보드에서 요청 수, 응답 시간, JVM 메모리, DB 커넥션 등을 확인할 수 있습니다. 프론트엔드 개발 서버가 3000을 사용하므로 Docker Compose에서 Grafana 컨테이너의 3000 포트를 호스트의 3001에 연결합니다.

Actuator를 API 서버와 다른 포트에서 실행하려면 `MANAGEMENT_PORT`를 설정하고 [Prometheus 수집 설정](monitoring/prometheus.yml)의 대상 포트도 일치시킵니다. 데이터 소스와 대시보드 설정은 [모니터링 실행 가이드](monitoring/monitoring-guide.md)를 참고하세요.

- **설정 위치** · [docker-compose.monitoring.yaml](docker-compose.monitoring.yaml)과 [monitoring/prometheus.yml](monitoring/prometheus.yml)
- **검증 방법** · API를 몇 차례 호출한 뒤 [Prometheus Targets](http://localhost:9090/targets)에서 `fridge`가 `UP`인지 확인합니다. Grafana 대시보드에서 해당 요청의 지표가 표시되는지 확인합니다.

### 테스트

프로젝트 루트에서 `./gradlew test`를 실행합니다. Windows PowerShell에서는 `.\gradlew.bat test`를 사용합니다. 전체 애플리케이션 컨텍스트를 로드하는 테스트에는 위의 로컬 백엔드 설정이 필요합니다. 구성원·가입 신청 서비스의 단위 테스트만 실행할 때는 아래 명령을 사용합니다.

```bash
./gradlew test --tests 'com.kdt.fridge.groupmember.*'
```

구성원 역할과 가입 신청, 인증, 알림 API의 수동 확인 예제는 [HTTP 요청 파일](src/test/http/)에서 볼 수 있습니다.

## 팀원 및 담당 역할

| 팀원 | 담당 영역 | 주요 구현 |
| --- | --- | --- |
| [이재민](https://github.com/lasldl) | 인증·사용자, 프론트엔드 | 이메일·카카오 로그인, 사용자 프로필, JWT 및 Redis 세션 관리, 공통 응답·예외 처리, React 화면과 API 연결 |
| [차호준](https://github.com/rojuncha) | 냉장고 그룹, 냉장고별 변경 이력 | 냉장고 생성·조회·수정, 초대 코드, 냉장고 단위 변경 이력 조회·페이징, Swagger 설정, 모니터링, 트래픽 부하 테스트 |
| [박성훈](https://github.com/sunghun1101) | 그룹 구성원, 가입 신청 | 구성원 조회·역할 변경·제외·탈퇴, 가입 신청 승인·거절, 슈퍼관리자 위임 및 냉장고 삭제 권한 분리 |
| [한수빈](https://github.com/hsubin756-pixel) | 식재료, 식재료별 변경 이력 | 식재료 등록·조회·수정, 검색·정렬·임박 조회, 소비·폐기·공용 여부 변경, 식재료 단위 변경 이력, 소비 중복 차감 방지, 소비 완료 식재료 자동 삭제 |
| [정예나](https://github.com/nananatr1231) | 유통기한 알림 | 식재료별 임박 알림과 분 단위 스케줄러, 알림 설정·커서 기반 조회·읽음 처리, 알림 중복 생성 방지 및 정리 |

## 협업 방식

`main`을 통합 브랜치로 사용합니다. 도메인별 기능 브랜치에서 작업하고, 검토 가능한 변경 단위로 `main`에 PR을 올립니다. PR은 팀 협업 시간에 검토하며 병합은 지정된 담당자가 진행합니다.

커밋 메시지에는 변경 성격에 맞춰 `feat`, `fix`, `docs`, `refactor`, `chore` 접두사를 사용합니다.
