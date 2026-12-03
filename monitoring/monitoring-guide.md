# 모니터링 실행 가이드

스프링 서버의 상태(요청 수, 응답 시간, JVM 메모리, DB 커넥션)를 그래프로 보는 방법입니다.
처음 한 번 설정하는 데 10분쯤 걸립니다.

```
스프링 서버 (8080)  →  Prometheus (9090)  →  Grafana (3001)
  수치를 노출           15초마다 수집·저장      그래프로 표시
```

모니터링은 선택 사항입니다. 띄우지 않아도 서버 실행과 개발에는 영향이 없습니다.

## 준비물

- Docker Desktop 실행 중
- 이 브랜치의 코드 (Actuator 의존성과 설정이 들어 있음)
- 스프링 서버를 띄울 수 있는 상태 (MySQL, Redis 실행 중)

## 1. 스프링 서버 실행 후 확인

서버를 평소대로 실행하고 브라우저에서 아래 주소를 엽니다.

http://localhost:8080/actuator/prometheus

아래처럼 텍스트가 길게 나오면 성공입니다.

```
# HELP jvm_memory_used_bytes The amount of used memory
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap",id="G1 Eden Space"} 3.145728E7
```

## 2. Prometheus와 Grafana 실행

프로젝트 루트에서 실행합니다.

```
docker compose -f docker-compose.monitoring.yaml up -d
```

http://localhost:9090/targets 를 열어 `fridge` 항목이 **UP**(초록색)인지 확인합니다.
DOWN이면 1번의 스프링 서버가 떠 있는지 봅니다.

## 3. Grafana에 데이터 소스 등록

1. http://localhost:3001 에 접속합니다. 초기 계정은 `admin` / `admin`이고, 비밀번호 변경 화면은 Skip 해도 됩니다.
2. 왼쪽 메뉴 **Connections → Data sources → Add new data source → Prometheus**를 고릅니다.
3. URL에 `http://prometheus:9090`을 입력합니다. (`localhost`가 아닙니다. 아래 "자주 막히는 곳" 참고)
4. 맨 아래 **Save & test**를 눌러 초록색 성공 문구를 확인합니다.

## 4. 대시보드 가져오기

1. 왼쪽 메뉴 **Dashboards → New → Import**로 들어갑니다.
2. ID 칸에 `4701`(JVM Micrometer)을 넣고 **Load**를 누릅니다.
3. 맨 아래 **DS_PROMETHEUS** 드롭다운에서 `prometheus`를 **반드시 선택**합니다.
4. **Import**를 누릅니다.

## 5. 화면 맞추기

- 왼쪽 위 **Application**: `fridge`
- 오른쪽 위 기간: **Last 15 minutes**

Uptime, Heap used 등에 값이 채워지면 끝입니다.

## 끄고 켜기

```
docker compose -f docker-compose.monitoring.yaml stop     # 끄기 (설정 유지)
docker compose -f docker-compose.monitoring.yaml start    # 다시 켜기
```

`down`은 쓰지 마세요. Grafana 컨테이너가 지워지면서 3번과 4번의 설정이 사라집니다.

## 자주 막히는 곳

| 증상 | 원인 | 해결 |
| --- | --- | --- |
| `An error occurred within the plugin` | 데이터 소스의 URL이 비어 있음 (추가 버튼을 누르면 빈 것이 먼저 만들어짐) | Data sources에서 URL이 `http://prometheus:9090`인지 확인하고, 중복으로 생긴 것은 삭제 |
| 스프링 서버가 `Port 8080 was already in use`로 죽음 | 서버가 이미 떠 있음 | 실행 중인 서버를 먼저 중지 |
| 패널에 빨간 경고, `Datasource ${DS_PROMETHEUS} was not found` | 4번의 3단계에서 데이터 소스를 고르지 않음 | 대시보드를 지우고 4번을 다시 진행 |
| **Application** 드롭다운이 비어 있음 | `monitoring/prometheus.yml`의 `application: fridge` 라벨이 없거나 오타 | 파일을 확인하고 `docker compose -f docker-compose.monitoring.yaml restart prometheus` 후 F5 |
| 에러는 없는데 전부 No data | 조회 기간이 과거 구간으로 고정됨 | 기간을 **Last 15 minutes**로 변경 |
| 데이터 소스 **Save & test** 실패 | URL을 `http://localhost:9090`으로 입력 | `http://prometheus:9090`으로 변경. Grafana도 컨테이너 안에서 돌아서 `localhost`는 Grafana 자신을 가리킴 |
| 9090/targets에서 `fridge`가 DOWN | 스프링 서버가 꺼져 있음 | 서버 실행. Linux라면 `host.docker.internal`이 기본으로 잡히지 않으니 compose의 prometheus에 `extra_hosts: ["host.docker.internal:host-gateway"]` 추가 |
| `/actuator/health`가 DOWN | Redis 등 연결 대상이 꺼져 있음 | Redis 실행. 수치 수집에는 영향 없음 |

대시보드 없이 수집 여부만 확인하려면 Grafana의 **Explore**에서 아래 식을 실행합니다.

```
jvm_memory_used_bytes{application="fridge"}
```

## 이 기능을 위해 바뀐 파일

| 파일 | 내용 |
| --- | --- |
| `build.gradle` | `spring-boot-starter-actuator`, `micrometer-registry-prometheus` 추가 |
| `src/main/resources/application.yaml` | `health`, `prometheus` 엔드포인트만 노출 |
| `global/config/SecurityConfig.java` | `/actuator/health`, `/actuator/prometheus`를 인증 없이 허용 |
| `docker-compose.monitoring.yaml` | Prometheus, Grafana 컨테이너 |
| `monitoring/prometheus.yml` | 수집 대상과 `application` 라벨 |

## 주의

`/actuator/prometheus`는 서버 내부 정보를 보여주므로 인터넷에 공개하면 안 됩니다.
지금 설정은 로컬 개발용입니다. 배포할 때는 아래 환경 변수로 막습니다.

| 환경 변수 | 기본값 | 배포 시 |
| --- | --- | --- |
| `MANAGEMENT_PORT` | `8080` (API와 같은 포트) | 다른 포트(예: `9091`)로 지정하고 그 포트는 방화벽으로 외부 접근 차단 |
| `SWAGGER_ENABLED` | `true` | `false`로 지정해 Swagger 화면과 API 문서를 끔 |

Prometheus(9090)와 Grafana(3001)는 `127.0.0.1`에만 열려 있어 내 PC에서만 접속됩니다.
