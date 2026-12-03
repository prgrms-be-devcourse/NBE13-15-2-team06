# 냉장고를 부탁해

프로그래머스 백엔드 데브코스 2차 프로젝트 · 6팀

**냉장고를 부탁해**는 냉장고에 어떤 식재료가 얼마나 남아 있고 무엇을 먼저 써야 하는지 확인하는 서비스입니다. 자취방, 셰어하우스, 기숙사처럼 냉장고를 함께 쓰는 환경에서 구성원이 재고를 확인하고, 식재료를 사용한 만큼 수량을 차감할 수 있습니다.

## 주요 기능

| 영역 | 구현 기능 |
| --- | --- |
| 인증 및 계정 | 이메일 회원가입과 로그인, 카카오 로그인, 프로필 조회, 닉네임 및 비밀번호 변경, JWT 재발급과 로그아웃 |
| 냉장고 및 구성원 | 냉장고 생성·조회·수정·삭제, 초대 코드로 가입 신청, 관리자 승인·거절, 구성원 역할 변경·제외 및 자진 탈퇴, 슈퍼관리자 권한 위임 |
| 식재료 | 등록·목록·상세 조회, 기본 정보·메모·공용 여부 수정, 이름 검색, 유통기한 임박 필터, 유통기한·등록일 정렬 |
| 재고 및 변경 이력 | 일부 소비, 전량 소비·폐기 처리, 식재료별·냉장고별 변경 이력 조회, 소비 완료 식재료 자동 삭제 |
| 유통기한 알림 | 식재료별 임박 알림과 유통기한 당일 알림, 전체·냉장고별 알림의 커서 기반 조회와 읽음 처리, 냉장고별 알림 설정과 사용자별 분 단위 수신 시각 설정 |

### 공용 냉장고 이용 흐름

1. 냉장고를 만든 사람은 슈퍼관리자(`SUPER_ADMIN`)가 됩니다. 관리자(`ADMIN`)와 슈퍼관리자는 초대 코드를 공유할 수 있습니다.
2. 초대 코드를 받은 사용자가 가입을 신청하면 관리자 또는 슈퍼관리자가 승인하거나 거절할 수 있습니다.
3. 구성원은 냉장고에 식재료를 등록하고 개인용 또는 공용으로 설정합니다.
4. 그룹 구성원은 공용 식재료를 소비할 수 있고, 개인 식재료는 소유자가 소비할 수 있습니다. 공용 식재료의 기본 정보·메모·공용 여부 변경과 폐기는 관리자 또는 슈퍼관리자가 처리합니다.
5. 소비 수량만큼 재고가 줄고, 남은 수량이 0이면 상태가 `CONSUMED`로 바뀝니다. 구성원은 변경 이력에서 소비·폐기 내역을 확인할 수 있습니다.

냉장고 삭제, 관리자와 일반 구성원 간 역할 변경, 슈퍼관리자 권한 위임은 슈퍼관리자만 할 수 있습니다. 권한을 넘겨받은 구성원은 슈퍼관리자가 되고, 기존 슈퍼관리자는 관리자가 됩니다.

## 기술 스택

| 영역 | 기술 |
| --- | --- |
| 백엔드 | Java 21, Spring Boot 4.2.0, Spring MVC, Spring Data JPA, Spring Security |
| 데이터 저장소 | MySQL, Redis |
| 인증 | JWT(JJWT 0.12.6), Kakao OAuth 2.0 |
| 프론트엔드 | React 18, Vite 6.4.6, React Router 7.18.6 |
| 빌드 및 API 문서 | Gradle Wrapper, springdoc-openapi, Swagger UI |
| 모니터링 | Spring Boot Actuator, Micrometer, Prometheus, Grafana (선택) |

React 개발 서버는 `/api` 요청을 Spring Boot 서버로 전달합니다. Spring Boot는 사용자·냉장고·식재료·변경 이력·알림을 MySQL에 저장합니다. Redis에는 인증 세션과 카카오 로그인 과정에서 사용하는 일회용 `state` 정보 등을 저장합니다.

## 구현 상세

### 소비 요청 재전송으로 인한 재고 중복 차감 방지

수량을 차감한 뒤 응답이 유실되면 클라이언트가 같은 소비 요청을 다시 보낼 수 있습니다. 소비 API는 선택 헤더 `Idempotency-Key`를 받아 재시도 시 수량 차감과 이력 기록이 반복되지 않도록 처리합니다.

- **최초 요청**에서 식재료 행에 쓰기 잠금을 걸고, 수량 차감·변경 이력 기록·응답 저장을 한 트랜잭션에서 처리합니다.
- **같은 키와 같은 수량**으로 재요청하면 저장된 응답을 반환합니다. 예를 들어 달걀 5개 중 2개를 소비한 요청을 재전송해도 잔량은 3개이고 소비 이력은 한 건입니다.
- **같은 키에 다른 수량**을 보내면 `409 Conflict`를 반환합니다. 키는 그룹·식재료·사용자 단위로 구분합니다.

React 화면은 새 소비 요청마다 `Idempotency-Key`를 발급하고, 응답을 기다리는 동안 소비 버튼을 비활성화합니다. 성공 응답을 받으면 남은 수량을 화면에 반영하고 키를 폐기합니다. 다음 소비에는 새 키를 사용합니다.

네트워크 끊김, 시간 초과, 서버 오류(5xx)로 처리 결과를 확인할 수 없으면 키와 요청 수량을 `sessionStorage`에 보관합니다. 사용자가 ‘다시 보내기’를 누르면 같은 키와 수량을 전송합니다. 서버에 이미 처리한 기록이 있으면 최초 응답을 반환하므로 수량 차감과 변경 이력 기록은 한 번만 반영됩니다.

### 인증 토큰 재발급 및 로그아웃

로그인 시 서버는 액세스 토큰을 응답 본문에, 리프레시 토큰을 `HttpOnly` 쿠키에 담아 전달합니다. 프론트엔드는 액세스 토큰을 메모리에 보관합니다. 인증 요청이 `401`을 받으면 재발급을 시도하고, 성공하면 원래 요청을 한 번 다시 보냅니다.

`POST /api/v1/auth/reissue`는 리프레시 토큰 쿠키와 `X-Requested-With: XMLHttpRequest` 헤더를 사용하며 요청 본문은 비워 둡니다. 서버는 액세스 토큰에 연결된 Redis 세션이 유효한지 확인합니다. 로그아웃으로 세션이 삭제되면 액세스 토큰의 유효 시간이 남아 있어도 사용할 수 없습니다.

카카오 로그인은 백엔드에서 인가 주소와 일회용 `state`를 발급받아 시작합니다. 콜백에서 `state`를 검증한 뒤 카카오 인가 코드를 교환합니다.

### 유통기한 알림 생성과 중복 방지

스케줄러는 매분 실행됩니다. 보관 중인 식재료를 대상으로 사용자가 설정한 수신 시각에 임박 알림과 유통기한 당일 알림을 생성합니다. 임박 알림에는 식재료별 `notifyDaysBefore`를 적용하며, 값이 없으면 기본값인 3일을 사용합니다.

사용자·식재료·알림 유형·유통기한 조합으로 기존 알림을 확인하며, MySQL의 유니크 제약도 같은 조합으로 중복 저장을 막습니다. 식재료가 소비 완료되거나 폐기되면 기존 알림을 삭제합니다. 유통기한이 바뀌면 기존 알림을 삭제하고 이후 스케줄러가 새 기준을 적용합니다.

### 알림 목록의 커서 기반 조회

전체·냉장고별 알림 API는 알림 ID 오름차순으로 반환합니다. 화면에서 ‘알림 더 보기’를 누르면 직전 응답의 `nextCursor`를 보내고, 서버는 그 값보다 큰 ID의 알림을 조회합니다.

### 알림 목록의 커서 기반 조회

최신순 알림을 조회하는 사이에 새 알림이 들어오면, 건너뛸 개수로 다음 페이지를 찾는 방식에서는 이미 본 알림이 다시 나올 수 있습니다. 현재 전체·냉장고별 알림 API는 마지막으로 본 알림 ID보다 작은 ID를 조회합니다. 화면의 ‘알림 더 보기’는 응답의 `nextCursor`를 다음 요청에 사용합니다.

## ERD

![냉장고를 부탁해 ERD](./erd.png)

ERD는 [schema.sql](src/main/resources/db/schema.sql)의 테이블 9개와 기본 키, 외래 키, 유니크 제약을 표시합니다. `notifications.updated_at`은 `DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP`이며, `expires_at`은 사용자·식재료·알림 유형과 함께 알림 중복 방지용 유니크 키에 포함됩니다.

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
| 변경 이력 | `GET /api/v1/groups/{groupId}/histories` | 냉장고별 변경 이력 조회 |
| 알림 | `GET /api/v1/notifications` | 내 전체 알림 목록 조회 |
| 알림 | `GET /api/v1/fridges/{fridgeId}/notifications` | 특정 냉장고에서 받은 내 알림 목록 조회 |

식재료 API의 `groupId`와 냉장고 API의 `fridgeId`에는 같은 냉장고 ID를 사용합니다. 예를 들어 목록 조회에 `?expiringWithinDays=3&sort=expiresAt,asc`를 붙이면 오늘부터 3일 뒤까지 유통기한이 도래하는 식재료를 유통기한이 빠른 순서로 조회합니다.

알림 목록의 첫 요청에서는 `cursor`를 생략합니다. 응답의 `hasNext`가 `true`이면 `nextCursor`를 다음 요청의 `cursor`에 넣습니다. `size`의 기본값은 20개이며 최대 50개까지 조회할 수 있습니다.

## 로컬 실행

### 1. MySQL과 Redis 준비

JDK 21, MySQL, Redis가 필요합니다. 프론트엔드까지 실행하려면 Node.js와 npm도 준비합니다.

1. 실행 중인 MySQL에서 [schema.sql](src/main/resources/db/schema.sql)을 실행해 `fridge` 데이터베이스와 테이블을 생성합니다. 슈퍼관리자 도입 전에 생성한 로컬 냉장고 데이터를 계속 사용한다면 [migration-super-admin.sql](src/main/resources/db/migration-super-admin.sql)을 해당 DB에서 한 번 실행합니다.
2. 프로젝트 루트의 [.env.example](.env.example)을 복사해 `.env`를 만든 뒤 아래 값을 로컬 환경에 맞춰 설정합니다.
3. Redis를 실행하고 호스트와 포트를 확인합니다. 기본값은 `localhost:6379`입니다.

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

Spring Boot Actuator가 `/actuator/prometheus`에 서버 지표를 노출합니다. Prometheus가 15초마다 지표를 수집하고, Grafana에서 요청 수, 응답 시간, JVM 메모리, DB 커넥션 등을 확인할 수 있습니다.

로컬에서 Prometheus는 [http://localhost:9090](http://localhost:9090), Grafana는 [http://localhost:3001](http://localhost:3001)로 접속합니다. Actuator를 API 서버와 다른 포트에서 실행하려면 `MANAGEMENT_PORT`를 설정합니다. 실행 방법과 데이터 소스 설정은 [모니터링 실행 가이드](monitoring/monitoring-guide.md)를 참고하세요.

### 모니터링 (선택)

Spring Boot Actuator가 `/actuator/prometheus`에 서버 지표를 노출합니다. Prometheus가 15초마다 지표를 수집하고, Grafana에서 요청 수, 응답 시간, JVM 메모리, DB 커넥션 등을 확인할 수 있습니다.

Grafana와 프론트엔드 개발 서버는 기본으로 호스트 포트 `3000`을 사용합니다. 함께 실행할 때는 로컬의 `docker-compose.monitoring.yaml`에서 Grafana 포트 매핑을 `3001:3000`으로 바꾸고 `http://localhost:3001`로 접속합니다. 실행 방법과 데이터 소스 설정은 [모니터링 실행 가이드](monitoring/monitoring-guide.md)를 참고하세요.

### 테스트

프로젝트 루트에서 `./gradlew test`를 실행합니다. Windows PowerShell에서는 `.\gradlew.bat test`를 사용합니다. 전체 애플리케이션 컨텍스트를 로드하는 테스트에는 위의 로컬 백엔드 설정이 필요합니다.

## 팀원 및 담당 역할

| 팀원 | 담당 영역 | 주요 구현 |
| --- | --- | --- |
| [이재민](https://github.com/lasldl) | 인증·사용자, 프론트엔드 | 이메일·카카오 로그인, 사용자 프로필, JWT 및 Redis 세션 관리, 공통 응답·예외 처리, React 화면과 API 연결 |
| [차호준](https://github.com/rojuncha) | 냉장고 그룹, 냉장고별 변경 이력 | 냉장고 생성·조회·수정, 초대 코드, 냉장고 단위 변경 이력 조회·페이징, Swagger 설정 |
| [박성훈](https://github.com/sunghun1101) | 그룹 구성원, 가입 신청 | 구성원 조회·역할 변경·제외·탈퇴, 가입 신청 승인·거절, 슈퍼관리자 위임 및 냉장고 삭제 권한 분리 |
| [한수빈](https://github.com/hsubin756-pixel) | 식재료, 식재료별 변경 이력 | 식재료 등록·조회·수정, 검색·정렬·임박 조회, 소비·폐기·공용 여부 변경, 식재료 단위 변경 이력, 소비 중복 차감 방지, 소비 완료 식재료 자동 삭제 |
| [정예나](https://github.com/nananatr1231) | 유통기한 알림 | 식재료별 임박 알림과 분 단위 스케줄러, 알림 설정·커서 기반 조회·읽음 처리, 알림 중복 생성 방지 및 정리 |

## 협업 방식

`main`을 통합 브랜치로 사용합니다. 도메인별 기능 브랜치에서 작업하고, 검토 가능한 변경 단위로 `main`에 PR을 올립니다. PR은 팀 협업 시간에 검토하며 병합은 지정된 담당자가 진행합니다.

커밋 메시지에는 변경 성격에 맞춰 `feat`, `fix`, `docs`, `refactor`, `chore` 접두사를 사용합니다.

## 소비 완료 식재료 자동 삭제

서버는 1분 간격으로 소비 완료(`CONSUMED`) 식재료를 확인합니다. 마지막 소비 이력으로부터 3일이 지난 식재료를 실행당 최대 500건씩 삭제합니다. 소비 이력이 없는 기존 데이터는 `updated_at`을 기준으로 판단하며, 두 시각이 모두 없으면 삭제 대상에서 제외합니다.

식재료가 삭제되면 연결된 변경 이력, 알림, 소비 중복 요청 기록도 함께 삭제됩니다. 서버 시작 후 첫 실행부터 기존 데이터에도 같은 기준이 적용됩니다.