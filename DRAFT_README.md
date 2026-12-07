# 프라메이슨 (PMS)

스케일 모델 동호회를 위한 **Discord 연동 포털**입니다.
회원 포트폴리오(모델러·작품) 관리가 메인이고, Discord에 올라온 사진을 모아 Instagram·X에 예약 발행하는 SNS 운영 기능이 함께 들어 있습니다.

> 1인 개발, 실제 동호회에서 운영 중인 서비스입니다.
> 기술을 폭넓게 쓰되 **실제로 필요한 근거가 있을 때만** 도입하는 것을 원칙으로 했습니다.

---

## 주요 기능

### 포트폴리오
- **Discord OAuth2 로그인** — 동호회 길드 멤버만 로그인 가능, 로그인 시 회원 정보 동기화
- **모델러 프로필** — 장르·작업 유형·의뢰 상태·작업 단가·연락처, 공개/비공개 설정
- **작품 등록** — 사진 1~30장(대표 1장), 완성 연월, 판매 상태, 관련 링크
  - 브라우저에서 미리 2048px로 줄여 업로드하고, 서버가 표시용(2048)·썸네일(600)로 리사이즈해 Cloudflare R2에 저장
  - **Discord 포럼에서 가져오기** — 봇 토큰으로 Discord REST를 호출해 내가 쓴 글의 사진만 골라 등록
  - **외부 사이트(MMZ) 가져오기** — 북마클릿으로 이미지 URL을 수집하면 서버가 내려받아 등록
- **목록·검색** — QueryDSL 기반 동적 필터(닉네임/연락처 검색, 장르, 작업 유형, 의뢰 상태)

### SNS 운영
- **사진 자동 수집** — Discord 채널에 사진이 올라오면 봇이 감지 → Kafka → web이 R2 업로드 후 초안 포스트 생성
- **콘텐츠 작성 보조** — Groq LLM으로 해시태그 추천 (프롬프트는 DB 설정이라 재배포 없이 튜닝)
- **예약 발행** — 설정한 시각에 Instagram·X 동시 발행
  - Instagram: 컨테이너 생성 → 처리 상태 폴링 → 발행 → permalink 조회, 카루셀 지원
  - X: OAuth 1.0a HMAC-SHA1 서명을 직접 구현해 미디어 업로드 → 트윗 생성
  - 플랫폼별 권장 크기로 리사이즈, Instagram 허용 비율(4:5 ~ 1.91:1)을 벗어나면 잘라내지 않고 여백 패딩
- **실패 추적** — 외부 API 실패 시 원본 응답 바디까지 DB 로그로 남기고 화면에서 바로 확인

### 운영 관리
- API 키·발행 시각 등 설정을 DB에서 관리하는 설정 화면
- Instagram 토큰 상태 점검 및 만료 임박 시 자동 갱신
- Discord 봇 시작/종료/재시작 원격 제어 (Kafka 명령)
- 관리자 정의 커스텀 메뉴

---

## 아키텍처

```mermaid
flowchart LR
    subgraph Discord
        CH[사진 채널]
        FORUM[작품 포럼]
    end

    subgraph App["홈서버 (k3s)"]
        BOT[discord-bot<br/>JDA · WebSocket 상시 연결]
        KAFKA[(Kafka)]
        WEB[web<br/>Spring Boot]
        PG[(PostgreSQL)]
    end

    R2[(Cloudflare R2)]
    IG[Instagram Graph API]
    X[X API]
    GROQ[Groq LLM]
    USER((사용자))

    CH -- 사진 업로드 감지 --> BOT
    BOT -- PhotoUploadRequested --> KAFKA
    KAFKA --> WEB
    WEB -- DiscordBotConnectCommand --> KAFKA
    KAFKA --> BOT
    WEB -- REST 조회 --> FORUM
    WEB --> PG
    WEB --> R2
    WEB --> IG
    WEB --> X
    WEB --> GROQ
    USER -- Cloudflare Tunnel --> WEB
```

### 모듈화된 모놀리스 + 부분 분리

1인 개발·낮은 트래픽 환경에서 풀 MSA는 과설계라고 판단했습니다.
**실행 모델이 다른 컴포넌트만 별도 배포 단위로 분리**하고, 나머지는 Gradle 모듈로 경계만 나눴습니다.

| 모듈 | 종류 | 역할 |
|---|---|---|
| `web` | 배포 단위 | 포털 셸 — 인증, 화면, 설정, 봇 제어. DB 쓰기의 단일 책임자 |
| `discord-bot` | 배포 단위 | JDA 기반 봇. 사진 감지 후 첨부 URL만 Kafka로 전달 |
| `core` | 라이브러리 | 공통 도메인 — 회원, 설정, 에러 로그, R2 클라이언트, QueryDSL 설정 |
| `sns` | 라이브러리 | 포스트·사진, Instagram/X/Groq 연동, 이미지 리사이즈, 예약 발행 |
| `portfolio` | 라이브러리 | 모델러·작품, Discord/MMZ 사진 가져오기 |
| `common` | 라이브러리 | web ↔ bot 공유 Kafka 이벤트 DTO만 보유 |

**의존 방향**: `web → sns → core`, `web → portfolio → core`
기능 모듈끼리는 서로의 엔티티·Repository에 직접 접근하지 않고, 모듈 경계를 넘는 참조는 ID로만 합니다.

---

## 설계 결정

**봇을 분리한 이유**
봇은 WebSocket을 상시 유지하고, web은 요청-응답 + 스케줄러로 동작합니다.
같이 두면 web 배포 때마다 봇 연결이 끊기고, web을 스케일아웃하면 봇이 중복 실행됩니다.

**봇이 R2에 직접 올리지 않는 이유**
봇은 Discord CDN URL만 Kafka로 넘기고 업로드는 web이 합니다.
그래서 스토리지 자격증명은 web(DB)에만 있고, DB 쓰기도 web 한 곳으로 모여 정합성 문제가 생기지 않습니다.

**Kafka 멱등 처리**
`discordMessageId`를 Post의 unique 키로 둬서 이벤트가 재전송되어도 포스트가 중복 생성되지 않습니다.
한 메시지에 사진이 여러 장이면 카루셀 한 건으로 묶습니다.

**동적 설정 기반 스케줄러**
발행 시각이 DB 설정값이라 고정 cron 대신 매분 "설정 시각이 지났고 오늘 아직 안 돌았는가"를 확인합니다.
설정을 바꾸면 재시작 없이 바로 반영됩니다.

**로그는 별도 트랜잭션으로**
에러 로그는 `REQUIRES_NEW`로 커밋해서, 발행 트랜잭션이 롤백되어도 실패 원인은 남습니다.

**R2 정리는 커밋 이후에**
작품 사진을 교체·삭제할 때 R2 객체는 DB 커밋이 끝난 뒤에 지웁니다.
롤백되면 새로 올린 파일을 지워서 DB와 스토리지가 어긋나지 않게 했습니다.

**공개 이미지 엔드포인트**
Instagram은 `image_url`을 받아 자기 서버가 직접 이미지를 가져갑니다.
그래서 R2 원본을 그 자리에서 리사이즈해 응답하는 무인증 엔드포인트를 따로 두고, 그 경로만 Security 허용 목록에 넣었습니다.

---

## 기술 스택

| 영역 | 기술 |
|---|---|
| Language / Framework | Java 21, Spring Boot 4, Spring Security (OAuth2 Client), Spring Data JPA |
| Data | PostgreSQL 16, QueryDSL (OpenFeign fork) |
| Messaging | Apache Kafka (KRaft) |
| Storage | Cloudflare R2 (AWS SDK S3 호환) |
| External API | Discord (JDA, REST, OAuth2), Instagram Graph API, X API (OAuth 1.0a), Groq |
| Image | Thumbnailator |
| Frontend | Thymeleaf SSR + Vanilla JS, CSS 변수 기반 라이트/다크 테마 |
| Docs | SpringDoc OpenAPI |
| Test | JUnit 5, Mockito, Testcontainers (PostgreSQL), MockMvc |
| Infra | Docker (멀티스테이지), GitHub Actions, k3s, Argo CD, Cloudflare Tunnel |

---

## 배포 파이프라인

```mermaid
flowchart LR
    DEV[git push] --> GHA[GitHub Actions<br/>빌드 · 테스트 · 이미지 빌드]
    GHA --> REG[(Container Registry)]
    GHA -- 이미지 태그 갱신 --> MANI[배포 매니페스트]
    MANI --> ARGO[Argo CD<br/>GitOps 동기화]
    REG --> ARGO
    subgraph Home["홈서버 (미니 PC)"]
        ARGO --> K3S[k3s<br/>web · discord-bot · Kafka · PostgreSQL]
        CFD[cloudflared]
    end
    K3S --- CFD
    CFD -- Cloudflare Tunnel --> CF[Cloudflare Edge] --> USER((사용자))
```

1. **GitHub Actions** — push 시 Gradle 빌드·테스트 후 `web`, `discord-bot` 이미지를 멀티스테이지 Dockerfile로 빌드해 레지스트리에 푸시
2. **미니 PC 홈서버** — k3s 단일 노드 클러스터
3. **Argo CD** — 매니페스트 변경을 감지해 클러스터 상태를 Git과 맞춤(GitOps)
4. **Deploy** — web, discord-bot을 각각 독립 애플리케이션으로 배포. 봇은 web 배포와 무관하게 연결 유지
5. **Cloudflare Tunnel** — 홈서버의 포트를 공인 IP로 열지 않고, `cloudflared`가 바깥으로 연결을 맺어 외부 트래픽을 받음. HTTPS·도메인은 Cloudflare가 처리

설정은 환경변수 이름만 앱이 알고 값 주입 방식은 모르게 해서, compose의 env 파일에서 k8s Secret/ConfigMap으로 바꿀 때 앱 코드는 수정하지 않았습니다.

---

## 로컬 실행

필요: JDK 21, Docker

```bash
# 1. 환경 파일 준비
cp .env.local.example .env.local                                      # 테스트용 Discord 앱 값 입력
cp deploy/local/seed/local-seed.example.sql deploy/local/seed/local-seed.sql   # Discord·R2 설정 입력

# 2. 인프라(Kafka, PostgreSQL) 기동
./scripts/compose.sh local up -d --wait kafka postgres

# 3. 애플리케이션 실행 (또는 IntelliJ의 .run 구성 사용)
./gradlew :web:bootRun
./gradlew :discord-bot:bootRun

# 전체를 컨테이너로 띄우기
./scripts/compose.sh local up -d --build
```

- 로컬 프로파일에서는 예약 발행 스케줄러가 꺼져 있어 실제 SNS 계정에 발행되지 않습니다.
- 운영 봇과 이벤트가 겹치지 않도록 로컬은 별도의 테스트용 Discord 서버·봇을 사용합니다.

```bash
./gradlew test   # Testcontainers 사용 — Docker 필요
```

---

## 프로젝트 구조

```
├── web/            # 실행 모듈 (포털 셸, 인증, 화면, 설정)
├── discord-bot/    # 실행 모듈 (JDA 봇)
├── core/           # 회원 · 설정 · 로그 · R2
├── sns/            # SNS 포스팅 · 예약 발행
├── portfolio/      # 모델러 · 작품
├── common/         # Kafka 이벤트 DTO
├── deploy/         # 로컬 시드 데이터
├── scripts/        # compose 실행 스크립트
└── docker-compose*.yml
```
