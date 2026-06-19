# 프로젝트 기획

## 1. 프로젝트 개요
스케일 모델 동호회 Discord와 연동되는 웹 앱.
Discord에 올라온 사진을 자동 수집해 외부 스토리지에 저장하고,
웹앱에서 콘텐츠를 작성해 SNS(Instagram, X)에 동시 포스팅하는 스케줄링 시스템.

### 핵심 플로우
1. Discord 특정 채널에 사진 업로드
2. Discord 봇이 사진 첨부파일 URL을 감지해 api로 전달 → api가 Cloudflare R2 업로드 (원본 + 썸네일)
3. 웹앱에서 업로드된 사진 기반으로 포스팅 콘텐츠 작성
   - 태그 추천
   - 영문 번역 (Groq Free API)
4. 스케줄링하여 Instagram + X 동시 포스팅
5. Discord 계정 연동(OAuth2)으로 웹앱 계정 관리
6. 각종 API 키 값 관리

### 목적
7년차 백엔드 개발자 포트폴리오용. 사용 가능한 기술을 최대한 폭넓게,
하지만 과설계 없이 실용적인 근거를 가지고 적용.

---

## 2. 프로젝트명 후보

| 컨셉 | 후보 | 비고 |
|---|---|---|
| 스케일모델 컨셉 | Diorama | 미니어처 작품을 전시하는 장면 → 프로젝트 성격과 부합 |
| 스케일모델 컨셉 | Scaler | 스케일 모델 + 확장/처리 의미 중복 |
| 스케일모델 컨셉 | ModelDock | 모형을 정박/보관하는 공간 뉘앙스 |
| 기능 직관형 | PicRelay | 사진 중계 의미가 명확, 기술 문서에 적합 |
| 기능 직관형 | SnapBridge | Discord-SNS를 잇는 다리 |
| 감성/브랜드형 | Modelog | Model + Log, 모형 기록 |
| 감성/브랜드형 | Kitfolio | Kit + Portfolio |
| 감성/브랜드형 | Plamo | プラモ, 모형 동호인들에게 익숙한 단어 |

**추천**: Modelog 또는 Diorama (서비스명 전체) / PicRelay, SnapBridge (내부 모듈·아키텍처용)

현재 Gradle 프로젝트명은 `mason_insta` (group: `com.mason`) — 추후 변경 가능.

---

## 3. 아키텍처 방향

### 풀 MSA 지양 → "모듈화된 모놀리스 + 부분 분리"
1인 개발 + 낮은 트래픽 환경에서 풀 MSA는 오버엔지니어링.
실행 모델이 다른 컴포넌트만 분리하는 것이 합리적.

### 서비스 구성 (2개 + 공통 모듈)
- **api**: REST API, 인증, 도메인 로직 전부 (Post/Photo/Tag), 예약 발행 스케줄링(`@Scheduled`), DB 쓰기 단일 책임자
  - 도메인 모듈: 사용자/인증, 포스팅(Post/Photo), 태그 추천(Groq), Instagram 연동, 커스텀 메뉴("바로가기"), 설정 관리(app_configs), 스케줄링(예정)
- **discord-bot**: JDA 기반, 상시 WebSocket 연결 유지, 특정 채널 사진 업로드 감지 → 첨부파일 URL을 Kafka로 전달 (R2 업로드는 직접 하지 않음, 자격증명을 들고 있지 않음)
- **common**: 두 서비스가 공유하는 라이브러리 모듈 (도메인 로직 없음). 현재는 Kafka 이벤트 DTO만 가짐
  - R2(`com.mason.api.r2`), Groq(`com.mason.api.groq`), Instagram Graph API(`com.mason.api.instagram`) 클라이언트는 모두 `api`에서만 쓰는 단순 HTTP 호출이라 `common`으로 분리하지 않고 `api` 내부에 위치 — 두 번째 사용처가 생기면 그때 `common`으로 끌어올린다. X API(`com.mason.api.x`)도 같은 이유로 같은 위치에 만들 예정이나 아직 미구현
- 통신: Kafka로 비동기 처리 (아래 "포스팅 생성 플로우" 참고), 나머지(예약 발행 등)는 api 내부에서 처리
- DB: PostgreSQL, `api`만 접근 (다른 서비스는 직접 DB를 건드리지 않음)

### 분리 이유 (면접 답변 포인트)
- MSA 철학이 아니라 **운영상 필요**가 있는 컴포넌트만 분리
  - 봇(상시 WebSocket 연결) vs API(요청-응답 + 스케줄러) 실행 모델 차이
  - 배포 시 봇 연결 끊김 방지, API 스케일아웃 시 봇 중복 실행 방지
- 별도 서비스로 분리할 운영상 근거가 없는 부분(이미지 처리/SNS 포스팅 실행/번역 호출)은 굳이 쪼개지 않고 `api` 내부 스케줄러 + `api` 내부 외부 클라이언트로 처리
  - 외부 클라이언트는 전부 `api`에서만 쓰여서 `common`으로 공유할 이유가 없고, DB 쓰기 책임도 `api`로 단일화되어 정합성 문제를 피함
- R2 자격증명은 DB(`api`)에만 저장 — discord-bot은 R2 업로드를 직접 하지 않고 Discord CDN URL만 전달하므로 비밀키를 공유할 필요가 없음

### 포스팅 생성 플로우 (Discord 사진 업로드 → Post 생성)
1. discord-bot이 특정 채널 메시지의 첨부파일(사진)을 감지 — 한 메시지에 여러 장이면 카루셀로 간주, `discordMessageId`가 그룹 키
2. discord-bot이 Kafka에 발행: `PhotoUploadRequested { discordMessageId, discordChannelId, uploaderDiscordId, attachmentUrls[] }`
3. api가 이 이벤트를 구독 → 각 URL을 다운로드 → `api` 내부 R2 클라이언트로 원본 업로드 + Thumbnailator로 썸네일 생성 후 업로드
4. api가 R2 URL 기반으로 `Photo`를 생성(N장), `discordMessageId`로 `Post`를 생성(DRAFT 상태)하고 `addPhoto()`로 연결 후 저장
   - `discordMessageId`는 `Post`의 unique 컬럼 — Kafka 재전송으로 인한 중복 생성을 멱등하게 방지
5. **(예정/미구현)** Post 생성이 정상 완료되면 api가 `PostCreated { discordMessageId, postEditUrl }`를 Kafka로 역방향 발행 → discord-bot이 원본 메시지에 "포스트 수정하기" 링크가 달린 버튼(JDA Link Button)을 답글로 추가
   - 이 단계가 추가되면 Kafka 통신이 `discord-bot → api` 단방향에서 양방향으로 바뀜

---

## 4. 기술 스택

### 4-1. 코어 프레임워크
- Spring Boot 3.x (최신 3.5.x 계열) — 단, 현재 build.gradle은 4.1.0으로 설정되어 있음 (확인 필요)
- Java 21 LTS
- Virtual Threads 활성화 (Spring Boot 3.2+) — I/O 바운드 외부 호출 多 → 명확한 도입 근거
- Java 21 최신 문법: record, sealed class, pattern matching

### 4-2. 데이터 계층
- PostgreSQL (메인 DB)
- Spring Data JPA + QueryDSL
- Redis
  - 캐싱
  - Discord 연동 토큰 저장
  - 스케줄링 분산 락 (Redisson)
  - 외부 API 레이트리밋 카운터

### 4-3. 비동기/메시징 (핵심 차별점)
- Kafka
  - discord-bot → api: `PhotoUploadRequested` (Discord 사진 첨부 감지 이벤트, R2 업로드는 api가 수신 후 처리)
  - api → discord-bot: `DiscordBotConnectCommand` (시작/종료/재시작 지시)
- 스케줄링: api 내부에서 Spring `@Scheduled`로 예약 발행 대상 조회 → api 내부 외부 클라이언트 호출 → 필요시 Quartz로 확장

### 4-4. 외부 연동
- Discord: JDA 라이브러리 (discord-bot에서만 사용)
- Discord OAuth2: Spring Security OAuth2 Client (api)
- Cloudflare R2: AWS SDK for Java (S3 호환) — `api`에서만 호출 (`com.mason.api.r2`), discord-bot은 R2를 직접 다루지 않음
- 썸네일 생성: Thumbnailator (경량 라이브러리, api에서만 사용)
- Instagram: `com.mason.api.instagram` — "Instagram API with Instagram Login" 토큰(`IGAA` 접두사) 기준
  - `InstagramClient`: `graph.instagram.com`에 `/me` 호출로 토큰 유효성 확인(`graph.facebook.com`의 `debug_token`은 이 토큰 타입엔 안 먹힘), `/refresh_access_token`으로 만료 전 토큰 수동 갱신(앱시크릿 불필요)
  - `InstagramKeyService`: `app_configs`의 `instagram.api.access.token` 조회/검증/갱신. 실제 만료 시각을 조회하는 API가 없어서 `app_configs.updated_at` + 60일을 추정치로 노출
  - 설정 화면에 상태 점(초록/노랑/빨강) + "다시 확인"/"수동 갱신" 버튼으로 노출
  - **(미구현)** 실제 게시(Content Publish) 기능, 자동 갱신 스케줄러
- Groq: `com.mason.api.groq` — `GroqClient`(Chat Completions 단순 HTTP 호출) + `TagSuggestionService`(포스트 제목/캡션 기반 해시태그 추천)
  - API 키/모델명/베이스 프롬프트 전부 `app_configs`(`groq.api.key`, `groq.llm.model`, `groq.base.prompt`)에서 읽어와 코드 재배포 없이 프롬프트 튜닝 가능
- X API 클라이언트는 `api` 내부(`com.mason.api.x`)에 위치할 예정 — **아직 미구현**
- 위 클라이언트들은 api에서만 쓰는 단순 HTTP 호출이라 `common`으로 분리하지 않음
- HTTP 클라이언트: WebClient / RestClient (현재는 Spring 6 `RestClient`만 사용 중)
- 장애 대응: Resilience4j (재시도, 서킷브레이커, 레이트리밋) — **아직 미적용**, 대상은 Instagram Graph API, X API, Groq API

### 4-5. 인증/보안
- Spring Security 6.x
- Discord OAuth2 (메인 로그인 수단)
- API 키 관리: AES 암호화 후 DB 저장 + 환경변수 분리
- (여유시) HashiCorp Vault — 시크릿 관리 외부화

### 4-6. API 문서/검증
- SpringDoc OpenAPI (Swagger UI)
- Bean Validation (Jakarta Validation)

### 4-7. 테스트
- JUnit 5 + Mockito
- Testcontainers (PostgreSQL/Redis/Kafka 통합 테스트)
- MockWebServer / WireMock (외부 API 모킹 — 타임아웃, 5xx, 레이트리밋 시나리오 검증)

### 4-8. 관찰성 (적정화 버전)
**필수**
- Actuator + Micrometer (Resilience4j 서킷브레이커 상태, 외부 API 호출 메트릭 자동 노출)
- 구조화 로깅 (Logback JSON)

**여유 있으면**
- Prometheus + Grafana (외부 API별 성공률/응답시간/서킷브레이커 오픈 횟수 대시보드)

**생략 / 향후계획으로만 언급**
- 분산 추적 (Zipkin/Tempo) — 서비스 2개 규모에선 효용 낮음
- ELK 풀스택 — 리소스 부담 大

### 4-9. 인프라/CI-CD
- Docker (멀티스테이지 빌드)
- Kubernetes (홈서버 k3s)
- GitHub Actions (빌드/테스트/이미지 빌드)
- ArgoCD (GitOps 배포, 서비스 2개 → 멀티 앱 관리)
- Helm 차트 (배포 설정 관리)

### 4-10. 프론트엔드 / 어드민 UI
- Thymeleaf SSR + 순수 JS(번들러/프레임워크 없음), 페이지별 정적 JS 파일 분리
- 라이트/다크 모드: `prefers-color-scheme` 기본값 + `localStorage` 수동 오버라이드, `<head>` 인라인 스크립트로 FOUC 방지, CSS 커스텀 프로퍼티(`--color-*`)로 전체 테마 전환
- 설정 관리(`/admin/configs`) 화면: 키-값 설정을 prefix(`discord.`, `groq.`, `instagram.` 등) 기준 아코디언으로 그룹화
- **커스텀 메뉴("바로가기")**: `com.mason.api.menu` — 상단 네비게이션 드롭다운에 노출되는 관리자 정의 메뉴 항목
  - `CustomMenuItem` 엔티티: `label`/`type`(`URL`/`HTML`/`DIVIDER`)/`value`/`sortOrder`/`enabled`
  - `type=URL`은 클릭 시 "외부 연결 안내" 페이지(`/menu/{id}`)를 거쳐 새 탭으로 이동, `type=HTML`은 업로드한 HTML을 그 페이지에 그대로 렌더링(`th:utext`), `type=DIVIDER`는 드롭다운 구분선
  - 관리 화면에서 라벨/유형/값(HTML은 `.html` 파일 업로드 지원)/사용여부를 한 번에 편집 후 "전체 저장"(`PUT /api/custom-menu-items`, 배열 순서가 곧 `sortOrder`)으로 일괄 반영, 순서는 ▲▼ 버튼으로 변경(드래그앤드롭은 브라우저 호환성 문제로 폐기)
  - `enabled=false` 항목은 드롭다운엔 안 보이지만 관리 화면에는 계속 노출(삭제 없이 숨김)
  - 외부에서 업로드하는 HTML(예: 워터마크 도구, 명판 생성기 등 독립 웹앱)은 전역 선택자(`*`, `body`, `input` 등) 사용 시 사이트 전체 CSS를 오염시키므로, 삽입 전 항상 래퍼 클래스로 스코프 처리 필요
- 텍스트형 `app_configs`/`custom_menu_items` 값 컬럼은 Postgres에서 `@Lob` + Hibernate 조합 시 Large Object(`oid`)로 잘못 매핑될 수 있어, 순수 텍스트가 필요하면 `@Lob` 없이 `columnDefinition = "text"`만 사용

---

## 5. 우선순위 요약

| 구분 | 항목 |
|---|---|
| **필수** | Spring Boot 3 + Java 21(Virtual Threads), PostgreSQL/Redis, Kafka, Spring Security OAuth2(Discord), WebClient + Resilience4j, Testcontainers, Actuator+Micrometer, Docker/k8s + GitHub Actions + ArgoCD |
| **여유 있으면** | QueryDSL, Vault, Prometheus+Grafana, Quartz |
| **생략/향후계획** | 분산 추적, ELK 풀스택, 풀 MSA(서비스 디스커버리, API Gateway 등) |

---

## 6. 다음 단계 (TODO)
- [ ] 프로젝트명 최종 확정 + 도메인/GitHub organization 이름 가용성 확인
- [ ] Instagram 실제 게시(Content Publish) 기능 구현 — 현재는 토큰 검증/수동 갱신까지만 있음
- [ ] Instagram 토큰 자동 갱신 스케줄러 (`@Scheduled` + `app_configs.updated_at` 기준, 60일 만료 전 선제 갱신)
- [ ] X API 클라이언트 구현 (`com.mason.api.x`) — 정책 제약사항(앱 심사, 레이트리밋, 쓰기 권한) 사전조사 포함
- [ ] 예약 발행 스케줄링(`@Scheduled`) 구현 — Post 상태 `SCHEDULED` → 발행 시각에 Instagram/X 동시 포스팅
- [x] Gradle 멀티모듈 구조 (api / discord-bot / common) — 완료
- [x] 모노레포 결정 — 완료
- [x] Kafka 토픽 설계 — `PhotoUploadRequested`, `DiscordBotConnectCommand` 구현 완료, `PostCreated`(역방향)는 DTO만 정의되고 발행 로직은 미구현
- [ ] ERD 공식 다이어그램 — 엔티티 자체는 이미 구현됨(Post/Photo/AppConfig/CustomMenuItem), 별도 다이어그램 문서화는 아직 안 함
