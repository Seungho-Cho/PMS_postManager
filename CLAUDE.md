
# CLAUDE.md

Behavioral guidelines to reduce common LLM coding mistakes. Merge with project-specific instructions as needed.

**Tradeoff:** These guidelines bias toward caution over speed. For trivial tasks, use judgment.

## 1. Think Before Coding

**Don't assume. Don't hide confusion. Surface tradeoffs.**

Before implementing:
- State your assumptions explicitly. If uncertain, ask.
- If multiple interpretations exist, present them - don't pick silently.
- If a simpler approach exists, say so. Push back when warranted.
- If something is unclear, stop. Name what's confusing. Ask.

## 2. Simplicity First

**Minimum code that solves the problem. Nothing speculative.**

- No features beyond what was asked.
- No abstractions for single-use code.
- No "flexibility" or "configurability" that wasn't requested.
- No error handling for impossible scenarios.
- If you write 200 lines and it could be 50, rewrite it.

Ask yourself: "Would a senior engineer say this is overcomplicated?" If yes, simplify.

## 3. Surgical Changes

**Touch only what you must. Clean up only your own mess.**

When editing existing code:
- Don't "improve" adjacent code, comments, or formatting.
- Don't refactor things that aren't broken.
- Match existing style, even if you'd do it differently.
- If you notice unrelated dead code, mention it - don't delete it.

When your changes create orphans:
- Remove imports/variables/functions that YOUR changes made unused.
- Don't remove pre-existing dead code unless asked.

The test: Every changed line should trace directly to the user's request.

## 4. Goal-Driven Execution

**Define success criteria. Loop until verified.**

Transform tasks into verifiable goals:
- "Add validation" → "Write tests for invalid inputs, then make them pass"
- "Fix the bug" → "Write a test that reproduces it, then make it pass"
- "Refactor X" → "Ensure tests pass before and after"

For multi-step tasks, state a brief plan:
```
1. [Step] → verify: [check]
2. [Step] → verify: [check]
3. [Step] → verify: [check]
```

Strong success criteria let you loop independently. Weak criteria ("make it work") require constant clarification.

---

**These guidelines are working if:** fewer unnecessary changes in diffs, fewer rewrites due to overcomplication, and clarifying questions come before implementation rather than after mistakes.

---------------------------------

# 프로젝트 기획

## 1. 프로젝트 개요
스케일 모델 동호회 Discord와 연동되는 웹 앱.
Discord에 올라온 사진을 자동 수집해 외부 스토리지에 저장하고,
웹앱에서 콘텐츠를 작성해 SNS(Instagram, X)에 동시 포스팅하는 스케줄링 시스템.

### 핵심 플로우
1. Discord 특정 채널에 사진 업로드
2. Discord 봇이 사진 첨부파일 URL을 감지해 web으로 전달 → web이 Cloudflare R2 업로드 (원본 + 썸네일)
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

### 서비스 구성 (배포 단위 2개 + 라이브러리 모듈)
동호회 포털 방향(포트폴리오 관리가 메인, SNS 관리는 서브 기능, 향후 기능 모듈 추가)에 맞춰
"한 웹에서 관리"를 유지하되 기능별로 Gradle 모듈을 나눈 모듈러 모놀리스 구조.

- **web** (배포 단위, Spring Boot 실행 모듈, `com.mason.web`): 포털 셸. `WebApplication`, 인증(`auth`), 홈, 커스텀 메뉴(`menu`), 봇 제어(`discordbot`), 설정 화면/API 컨트롤러(`web.config`), 공통 레이아웃·정적 자원, `application.yml`. DB 쓰기 단일 책임자(기능 모듈이 모두 이 프로세스 안에서 동작)
  - 기능 모듈이 `com.mason.*` 각자 패키지에 있어서 `scanBasePackages`/`@AutoConfigurationPackage`/`@ConfigurationPropertiesScan`을 `com.mason`으로 넓혀둠
- **core** (라이브러리, `com.mason.core`): 여러 기능 모듈이 공유하는 공통 도메인 — 설정(`app_configs`, `core.config`), 에러 로그(`app_logs`, `core.log`), 회원(`members`, `core.member`)
  - 회원(`Member`)은 Discord OAuth 로그인 시점(`DiscordOAuth2UserService.loadUser`, 길드 멤버 확인 통과 후)에 `MemberService.syncOnLogin()`으로 생성/갱신(닉네임·아바타·lastLoginAt), `memberId`를 OAuth2User attributes에 넣어 컨트롤러가 `@AuthenticationPrincipal`에서 바로 사용. 기능 모듈은 `memberId`로만 참조
  - 동시 로그인 INSERT 경합은 `discord_user_id` unique + 재조회로 처리(그래서 `syncOnLogin`은 메서드 전체를 한 트랜잭션으로 묶지 않음)
  - **세션이 web 프로세스 메모리 저장이라 재배포 시 전원 재로그인 → "로그인한 사용자는 항상 Member 행이 있다"가 성립.** Redis 세션 저장으로 바꾸면 이 가정이 깨지므로, 그때는 현재 사용자 조회 시 없으면 생성하는 보완 로직이 필요
- **sns** (라이브러리, `com.mason.sns`): SNS 포스팅 기능 — 포스팅(Post/Photo), 사진 수집 Kafka 리스너(`photoupload`), 태그 추천(Groq), Instagram/X 연동, R2, 이미지 리사이징, 예약 발행(`PostScheduler`). 포스트 화면 템플릿(`templates/post/`)/JS(`posts.js`, `post-detail.js`)도 이 모듈이 소유
- **portfolio** (라이브러리, `com.mason.portfolio`): 회원 포트폴리오 — 엔티티: `Modeler`(memberId unique, 사용자가 직접 등록, visibility PUBLIC/PRIVATE, 작품 0개여도 공개면 목록 노출) + `ModelerAward` + `ModelerPriceItem`((modeler, work_type) unique라 교체 시 같은 유형은 제자리 수정 — Hibernate flush가 INSERT를 DELETE보다 먼저 해서) + `ModelerContact`(연락처 자식 테이블, (modeler, contact_type) unique, 행이 있으면 공개, DISCORD도 값을 저장(등록 화면이 회원의 Discord 계정명을 기본값으로 채움, 값 없이 저장된 예전 행만 응답 시 Member 계정명으로 대체). 종류 추가는 `ContactType` enum + 화면 `PF_CONTACT_DEFS`만 수정, 목록 "@주소" 검색 대상). 장르/작업 유형 등은 enum(장르 추가는 재배포). 화면 — 모델러 목록(`/portfolio`)/모델러 상세/전체 작품 목록(`/portfolio/works`)/작품 상세(비로그인 공개), 모델러 정보 수정·작품 등록(`/portfolio/me/**`, 로그인 필요). **모델러는 API 연결 완료**(`ModelerRestController`: `GET /api/portfolio/modelers`(공개, QueryDSL 필터 — 닉네임/연락처 값 검색·장르·작업 유형·의뢰 상태) / `GET /api/portfolio/modelers/{id}`(비공개는 본인 외 404) / `GET·POST·PUT /api/portfolio/me/modeler`(등록 전이면 GET 204, 회원당 1개)). API는 enum 코드, 화면은 라벨 → `common.js`의 `fromApiModeler`/`toModelerRequest`가 변환. 로그인 회원은 `@CurrentMemberId Long`(어노테이션 core, 리졸버 web — portfolio가 Security에 의존하지 않게). **작품 엔티티 구현됨**(`Work` + `WorkPhoto` + `work_genres`: 완성 연월은 `YearMonth`(`yyyy-MM`), 판매 NONE/ON/SOLD(판매 안 함이면 가격·비공개 비움, 가격 비공개면 금액 미저장), 다른 사람에게는 작품·모델러 페이지 모두 공개일 때만 노출. 사진 1~30장·대표 정확히 1장(`replacePhotos`: 남는 사진은 같은 객체 유지, 빠진 사진 반환 → 커밋 후 R2 정리). R2엔 리사이즈본만(표시용 긴 변 2048 + 썸네일 600, 원본 미보관) `member/{memberId}/works/{uuid}.jpg`. 업로드는 등록 시 한 번에 전송(브라우저에서 먼저 2048로 줄여 요청 크기 제한 내로). 모델러 카드 썸네일은 최신 공개 작품 3개(대표작 지정 기능은 보류). 작품 수정·삭제는 등록 화면 재사용 예정. 제조사는 자동완성 없이 자유 입력. 관련 링크는 `WorkLink` `@Embeddable` 값 컬렉션(`work_links`: url 500·title 100(빈 값 null)·`@OrderColumn` sort_order, 작품당 최대 10개, 항상 통째 교체) — 식별자/참조가 필요 없어 별도 엔티티로 두지 않음. url은 상세에서 href로 쓰므로 `http(s)://`만 허용, 사이트 이름(MMZ·네이버 블로그 등)은 저장하지 않고 화면(`common.js`의 `pfLinkSite`)이 주소로 판별). **작품 API·화면 연결 완료**(샘플 데이터 제거. 등록 화면은 `/portfolio/me/works/{id}/edit`로 수정 모드 재사용 + 삭제, 새 사진은 `pfResizeForUpload`로 브라우저에서 2048px로 줄여 전송, MMZ는 원본 URL을 서버가 내려받음(링크는 "mmz 링크 복사" 북마클릿으로 수집 — 코드는 `static/js/portfolio/mmz-bookmarklet.js`의 `MMZ_BOOKMARKLET` 한 곳, 작품 등록 화면의 설치 가이드 모달(디자인과 동일한 단계별 그림)이 끌어다 놓기 버튼·설치 코드 복사에 사용), 디스코드 가져오기는 `com.mason.portfolio.discord` — web이 봇 토큰(`discord.bot.token`)으로 Discord REST를 직접 호출(봇 프로세스·Kafka 미경유)해 `discord.work-channel-id` 포럼에서 내가 쓴(owner_id) 글 목록·글의 내 이미지 첨부를 조회(`GET /api/portfolio/me/discord-posts[/{threadId}]`, 남의 글/다른 채널이면 404), 고른 사진은 MMZ처럼 원본 URL을 등록 요청에 실어 서버가 내려받음(디스코드 CDN URL은 서명 만료가 있어 모달에서 고른 뒤 오래 두면 실패 가능). 작품 상세에 본인이면 "작품 수정" 링크 — 디자인에 없던 진입점). 모델러 상세의 "메이슨 오픈카톡으로 상담하기" 주소는 `app_configs`의 `web.kakaotalk.url`(뷰 컨트롤러가 `findValue`로 읽어 페이지에 실음, 없으면 버튼 숨김)(저장 버튼은 "서버 미연결" 안내), 대표작 썸네일은 작품 기능과 함께 구현 예정. 프로필 사진: `POST /api/portfolio/me/modeler/avatar`(multipart) → `ModelerAvatarService`가 400x400 정사각형 JPEG로 잘라 R2 `member/{memberId}/`에 업로드, DB엔 객체 키(`avatarKey`)만 저장하고 응답 시 `r2.public-base-url`과 조합(R2 설정 없으면 사진 없이 표시). 이전 사진은 커밋 후 삭제, 롤백되면 새로 올린 사진 삭제. 등록 화면은 정보 저장 → 사진 업로드 순서. 색상은 기존 `--color-*` 토큰, 클래스는 `pf-` 접두사(`static/css/portfolio.css`)
- **discord-bot** (배포 단위): JDA 기반, 상시 WebSocket 연결 유지, 특정 채널 사진 업로드 감지 → 첨부파일 URL을 Kafka로 전달 (R2 업로드는 직접 하지 않음, 자격증명을 들고 있지 않음)
- **common** (라이브러리): web과 discord-bot이 공유하는 Kafka 이벤트 DTO만 가짐 (도메인 로직 없음)
- 모듈 의존 방향: `web → sns → core`, `web → portfolio → core`, `web → core`. 기능 모듈끼리는 서로의 Repository/엔티티에 직접 접근하지 않고, 필요하면 공개 서비스나 `ApplicationEvent`로 통신. 모듈 경계를 넘는 엔티티 참조는 ID로만
  - Groq/Instagram/X 클라이언트는 sns에서만 쓰여서 sns 내부에 둠 — 두 번째 사용처(다른 기능 모듈)가 생기면 그때 `core`로 끌어올린다. **R2는 portfolio(프로필 사진)가 두 번째 사용처가 되어 `core.r2`로 이동** (`R2Client`는 `AutoCloseable` — 새 코드는 try-with-resources로 닫음, 기존 sns 리스너는 아직 안 닫음)
- 라이브러리 모듈은 Boot 플러그인 없이 `java-library` + Boot BOM으로 구성 → Boot 플러그인이 자동으로 켜주던 `-parameters` 컴파일 옵션을 루트 `build.gradle`에서 전 모듈에 명시
- 통신: Kafka로 비동기 처리 (아래 "포스팅 생성 플로우" 참고), 나머지(예약 발행 등)는 web 프로세스 내부에서 처리. Kafka 컨슈머 그룹명은 기존 오프셋 승계를 위해 `api`로 유지
- DB: PostgreSQL, `web`만 접근 (discord-bot은 직접 DB를 건드리지 않음)

### 분리 이유 (면접 답변 포인트)
- MSA 철학이 아니라 **운영상 필요**가 있는 컴포넌트만 분리
  - 봇(상시 WebSocket 연결) vs API(요청-응답 + 스케줄러) 실행 모델 차이
  - 배포 시 봇 연결 끊김 방지, API 스케일아웃 시 봇 중복 실행 방지
- 별도 서비스로 분리할 운영상 근거가 없는 부분(이미지 처리/SNS 포스팅 실행/번역 호출)은 굳이 쪼개지 않고 `web` 내부 스케줄러 + `web` 내부 외부 클라이언트로 처리
  - 외부 클라이언트는 전부 `web`에서만 쓰여서 `common`으로 공유할 이유가 없고, DB 쓰기 책임도 `web`으로 단일화되어 정합성 문제를 피함
- R2 자격증명은 DB(`web`)에만 저장 — discord-bot은 R2 업로드를 직접 하지 않고 Discord CDN URL만 전달하므로 비밀키를 공유할 필요가 없음

### 포스팅 생성 플로우 (Discord 사진 업로드 → Post 생성)
1. discord-bot이 특정 채널 메시지의 첨부파일(사진)을 감지 — 한 메시지에 여러 장이면 카루셀로 간주, `discordMessageId`가 그룹 키
2. discord-bot이 Kafka에 발행: `PhotoUploadRequested { discordMessageId, discordChannelId, uploaderDiscordId, attachmentUrls[] }`
3. web이 이 이벤트를 구독 → 각 URL을 다운로드 → `web` 내부 R2 클라이언트로 원본 업로드 + Thumbnailator로 썸네일 생성 후 업로드
4. web이 R2 URL 기반으로 `Photo`를 생성(N장), `discordMessageId`로 `Post`를 생성(DRAFT 상태)하고 `addPhoto()`로 연결 후 저장
   - `discordMessageId`는 `Post`의 unique 컬럼 — Kafka 재전송으로 인한 중복 생성을 멱등하게 방지
5. **(예정/미구현)** Post 생성이 정상 완료되면 web이 `PostCreated { discordMessageId, postEditUrl }`를 Kafka로 역방향 발행 → discord-bot이 원본 메시지에 "포스트 수정하기" 링크가 달린 버튼(JDA Link Button)을 답글로 추가
   - 이 단계가 추가되면 Kafka 통신이 `discord-bot → web` 단방향에서 양방향으로 바뀜

---

## 4. 기술 스택

### 4-1. 코어 프레임워크
- Spring Boot 3.x (최신 3.5.x 계열) — 단, 현재 build.gradle은 4.1.0으로 설정되어 있음 (확인 필요)
- Java 21 LTS
- Virtual Threads 활성화 (Spring Boot 3.2+) — I/O 바운드 외부 호출 多 → 명확한 도입 근거
- Java 21 최신 문법: record, sealed class, pattern matching

### 4-2. 데이터 계층
- PostgreSQL (메인 DB)
- Spring Data JPA + QueryDSL (`io.github.openfeign.querydsl` 7.1 — com.querydsl 5.x는 업데이트 중단이라 OpenFeign 유지보수 포크 사용, 버전은 루트 `ext.querydslVersion`). `JPAQueryFactory` 빈은 core(`com.mason.core.querydsl`), Q클래스는 각 기능 모듈에서 생성. 동적 검색은 `XxxQueryRepository` + `XxxQueryRepositoryImpl`(Spring Data 프래그먼트) 패턴
- **"없을 수도 있는" 설정 조회는 `AppConfigService.findValue()`(Optional)** — `findByKey()`의 예외를 호출 측에서 잡아도 트랜잭션 안에서 던져진 순간 바깥 트랜잭션이 rollback-only가 되어 커밋 시 `UnexpectedRollbackException` (R2 미설정 상태에서 작품 목록이 실패했던 원인, 2026-11-30)
- **enum 컬럼 CHECK 제약 주의**: `@Enumerated(EnumType.STRING)` 컬럼에 Hibernate(7.4)가 Postgres 허용 값 CHECK 제약을 만들고, `ddl-auto: update`는 기존 제약을 고치지 않는다. `@JdbcTypeCode`/`columnDefinition`/`AttributeConverter` 모두 제약을 없애지 못함(2026-11-30 실측). 그래서 **enum 값을 추가해 배포할 때는 해당 컬럼 제약을 수동으로 갱신**:
  ```sql
  -- 제약 이름 확인: select conname, pg_get_constraintdef(oid) from pg_constraint where conrelid = 'modeler_genres'::regclass and contype = 'c';
  alter table modeler_genres drop constraint modeler_genres_genre_check;
  alter table modeler_genres add constraint modeler_genres_genre_check check (genre in ('AFV','AERO',...,'NEW_VALUE'));
  ```
  근본 해결은 Flyway 도입(스키마 변경을 마이그레이션으로 관리, 이후 `ddl-auto: validate`) — TODO
- springdoc 3.x 사용 (2.x는 Boot 3용 — QueryDSL이 클래스패스에 있으면 Spring Data 3 전용 클래스를 참조해 Boot 4에서 기동 실패)
- Redis
  - 캐싱
  - Discord 연동 토큰 저장
  - 스케줄링 분산 락 (Redisson)
  - 외부 API 레이트리밋 카운터

### 4-3. 비동기/메시징 (핵심 차별점)
- Kafka
  - discord-bot → web: `PhotoUploadRequested` (Discord 사진 첨부 감지 이벤트, R2 업로드는 web이 수신 후 처리)
  - web → discord-bot: `DiscordBotConnectCommand` (시작/종료/재시작 지시)
- 스케줄링: `com.mason.sns.post.PostScheduler` — `@Scheduled(fixedRate = 60_000)`로 매분 폴링
  - 발행 시각이 `app_configs`(`web.schedule.post.time`, `HH:mm`)에 저장된 동적 설정값이라, 고정 cron 대신 "현재 시각이 설정 시각을 지났는가 + 오늘 아직 안 돌았는가"를 매분 체크하는 방식을 씀 (설정 변경 시 재배포/재시작 없이 즉시 반영됨)
  - 시각이 되면 하루 1번만: Instagram 토큰 점검(예약 포스트가 없어도 항상 수행) → SCHEDULED 중 가장 오래된 포스트 1건을 Instagram·X **같은 포스트**에 동시 발행 → 둘 다 성공해야 `POSTED`, 하나라도 실패하면 `FAILED`로 재확정(성공한 쪽의 `instagramPostUrl`/`xPostUrl`은 남겨둬서 부분 성공 여부를 추적 가능)
  - "오늘 이미 실행했는지"는 인스턴스 메모리(`lastRunDate`)로만 관리 — 단일 인스턴스 가정이라 재시작 시 같은 날 중복 실행될 수 있는 한계 있음(낮은 트래픽 개인 프로젝트라 허용)
  - Instagram·X 각각 독립적인 `publishOldestScheduled()`(자체적으로 가장 오래된 포스트를 찾음, 설정 화면 수동 버튼용)와, 스케줄러가 미리 찾은 포스트를 받는 `publish(Post)`를 함께 제공

### 4-4. 외부 연동
- Discord: JDA 라이브러리 (discord-bot에서만 사용). 단순 조회(작품 사진 가져오기)는 web이 봇 토큰으로 Discord REST를 직접 호출
- Discord OAuth2: Spring Security OAuth2 Client (web)
- Cloudflare R2: AWS SDK for Java (S3 호환) — `com.mason.core.r2` (sns: Discord 사진 `photos/...`, portfolio: 프로필 사진 `member/{memberId}/avatar-{uuid}.jpg`), discord-bot은 R2를 직접 다루지 않음
- 썸네일 생성: Thumbnailator (경량 라이브러리, sns 모듈에서만 사용)
- Instagram: `com.mason.sns.instagram` — "Instagram API with Instagram Login" 토큰(`IGAA` 접두사) 기준
  - `InstagramClient`: `graph.instagram.com`에 `/me` 호출로 토큰 유효성 확인(`graph.facebook.com`의 `debug_token`은 이 토큰 타입엔 안 먹힘), `/refresh_access_token`으로 만료 전 토큰 수동 갱신(앱시크릿 불필요)
  - **게시(Content Publish) 구현됨**: `/me/media`로 미디어 컨테이너 생성(사진 1장은 단일 이미지, 2장 이상은 카루셀 — 자식 컨테이너부터 생성) → 컨테이너 생성이 비동기라 `status_code=FINISHED`가 될 때까지 폴링(`waitUntilContainerReady`, 2초 간격 최대 10회) → `/me/media_publish` 발행 → 결과 media id로 `permalink` 조회까지 `InstagramClient.publish()` 하나로 처리
  - `InstagramKeyService`: `app_configs`의 `instagram.api.access.token` 조회/검증/갱신. 실제 만료 시각을 조회하는 API가 없어서 `app_configs.updated_at` + 60일을 추정치로 노출
  - 설정 화면에 상태 점(초록/노랑/빨강) + "다시 확인"/"수동 갱신" 버튼으로 노출
  - 토큰 자동 갱신은 **전용 스케줄러 대신**, `InstagramPublishingService.ensureTokenFresh()`를 발행 스케줄러(`PostScheduler`)·수동 발행 버튼 호출 시점마다 같이 체크해서 만료 10일 이내면 그때 갱신하는 방식으로 구현
- X: `com.mason.sns.x` — OAuth 1.0a 사용자 컨텍스트(트윗 작성은 OAuth2 App-only로 불가능해서 1.0a 선택)
  - `XCredentials`/`XKeyService`: `app_configs`의 `x.api.key`/`x.api.key.secret`/`x.access.token`/`x.access.token.secret` 4종 로드. IG와 달리 만료/갱신 개념이 없어 상태 점검 로직 없음
  - `XOAuth1Signer`: Spring에 OAuth 1.0a 기본 지원이 없어 HMAC-SHA1 서명을 직접 구현 (`Authorization` 헤더 생성). 우리가 쓰는 두 호출(미디어 업로드의 multipart 바디, 트윗 생성의 JSON 바디)은 OAuth 1.0a 스펙상 서명 대상에서 제외되는 본문이라 서명에는 `oauth_*` 파라미터만 들어감
  - `XClient`: 미디어 업로드(`upload.twitter.com/1.1/media/upload.json`, multipart, 영상 미지원·사진만) → 트윗 생성(`api.twitter.com/2/tweets`, JSON) → `https://x.com/i/web/status/{id}` 형태로 permalink 구성까지 `publish()` 하나로 처리 (사용자명 조회 없이 permalink를 만들 수 있는 X의 `/i/web/status/` 경로를 이용)
- 이미지 리사이징: `com.mason.sns.image` — 원본을 그대로 발행하면 플랫폼이 재압축하며 화질 손실이 커서, 발행 전에 플랫폼별 권장 사이즈로 한 번 정리
  - `ImageResizer`: Thumbnailator 기반, 플랫폼별 최대 변 길이(Instagram 1080px, X 1200px) 박스에 맞춰 축소(업스케일 없음) + JPEG 품질 0.92로 재인코딩
  - `PhotoRenderService`/`PhotoRenderController`(`GET /image/photos/{photoId}?platform=`): R2 원본을 그 자리에서 리사이징해 응답하는 **무인증 공개 엔드포인트**. Instagram은 이 URL을 `image_url`로 전달받아 자기 서버가 직접 가져가고, X는 같은 리사이징 로직(`PhotoRenderService.render()`)을 애플리케이션 내부에서 직접 호출해 바이트를 얻어 업로드 — 결과를 R2에 다시 저장하지 않고 매 요청마다 즉석에서 계산
  - `SecurityConfig`에 `/image/**`를 정적 자원(`/images/**`)과 분리해 별도로 `permitAll` 등록 (외부 SNS 서버가 직접 호출하므로 인증 불가)
- Groq: `com.mason.sns.groq` — `GroqClient`(Chat Completions 단순 HTTP 호출) + `TagSuggestionService`(포스트 제목/캡션 기반 해시태그 추천)
  - API 키/모델명/베이스 프롬프트 전부 `app_configs`(`groq.api.key`, `groq.llm.model`, `groq.base.prompt`)에서 읽어와 코드 재배포 없이 프롬프트 튜닝 가능
- 에러 로그: `com.mason.core.log` — 외부 연동/스케줄러 실패를 DB(`app_logs`)에 남기는 범용 로그. `AppLog`(`source`/`targetId`/`message`/`detail`(텍스트, 원본 응답 바디나 스택트레이스) /`createdAt`), `source`는 `POST_SCHEDULER`/`INSTAGRAM`/`X`/`GROQ`/`DISCORD_BOT`/`SYSTEM`
  - `AppLogService.record(...)`: `@Transactional(REQUIRES_NEW)`로 별도 트랜잭션에 커밋 — 호출부(예: 발행 트랜잭션)가 실패해 롤백되어도 로그는 남아야 해서
  - 호출 지점: `InstagramPublishingService`/`XPublishingService`(발행 실패 시 API 원본 응답 바디까지 `detail`에 저장, 컨테이너 처리 오류 등 기존에 잡지 못했던 예외도 캐치해 `markFailed()` 처리), `PostScheduler`(Instagram 토큰 무효·전체 발행 실패 시 요약 로그), `PhotoUploadEventListener`(R2 업로드/Post 생성 실패 시 스택트레이스 기록 후 재throw — Kafka 재시도 동작은 그대로 유지), `TagSuggestionService`(Groq 호출 실패 시 기록 후 재throw)
  - 조회: `GET /api/posts/{id}/logs`(`PostRestController`, `targetId=postId`로 매칭) — `/posts` 목록 화면에서 "포스팅 실패" 배지 클릭 시 모달(`failureLogModal`)에서 source/message/시각/원본 응답을 바로 확인 가능 (기존 "추후 제공" 안내 문구였던 자리)
- 위 클라이언트들은 sns 모듈에서만 쓰는 단순 HTTP 호출이라 `common`으로 분리하지 않음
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
- **k8s 전환 진행 계획/현황: `docs/deploy-roadmap.md`** — 배포 관련 작업 전 확인, 단계 완료 시 체크박스·현재 상태 갱신
- **현재 실행 방식 (로컬/운영 분리, compose 기반)** — k8s 전환 전까지
  - `docker-compose.yml`(공통) + `docker-compose.{local,prod}.yml`(환경별 덮어쓰기), 실행은 항상 `./scripts/compose.sh <local|prod> <compose 인자>` (env 파일/compose 파일 조합을 감쌈)
    - local: Postgres 5432·Kafka 9092 호스트 노출(IDE 실행용), `SPRING_PROFILES_ACTIVE=local`, 시드 폴더 마운트
    - prod: `restart: unless-stopped`, `SPRING_PROFILES_ACTIVE=prod`
    - Postgres는 이름 고정 볼륨 `pms-pgdata` — 익명 볼륨이면 컨테이너 삭제 시 데이터가 고아가 됨. 로컬 백지화는 `./scripts/compose.sh local down -v`
  - 환경변수: `.env.local` / `.env.prod`(gitignore), 키 목록은 `.env.{local,prod}.example`로 커밋. 앱은 env 이름만 알고 값 주입 방식은 모름 → k8s 전환 시 Secret/ConfigMap으로 교체만 하면 됨. 루트 `.env`는 사용하지 않음
  - Spring 프로파일: `application.yml`(공통, env 참조만, 환경별 기본값 없음) / `application-local.yml`(IDE용 DB 기본값, 시드, DEBUG 로그) / `application-prod.yml`(스케줄러 on)
  - 예약 발행 스케줄러는 `app.scheduler.enabled=true`일 때만 빈 등록(`@ConditionalOnProperty`) — 기본 false, prod에서만 true. 로컬에서 실제 SNS 계정에 발행되는 사고 방지
  - 로컬 `app_configs` 시드: `deploy/local/seed/local-seed.sql`(gitignore, 템플릿은 `local-seed.example.sql`). Hibernate 테이블 생성 후 매 기동 시 `ON CONFLICT DO NOTHING`으로 실행 → 화면에서 바꾼 값 유지
  - **새 PC에서 repo 받은 뒤 로컬 셋업**: ① `.env.local.example` → `.env.local` 복사 후 테스트 Discord 값 채우기 ② `deploy/local/seed/local-seed.example.sql` → `local-seed.sql` 복사 후 필수값(Discord 3종 + R2 5종) 채우기 ③ IntelliJ Gradle Reload → 실행 구성 `Local` 폴더 사용
  - IntelliJ 실행 구성은 `.run/*.run.xml`로 커밋(IDE가 자동 로드). 비밀값은 넣지 않음(값은 전부 `.env.local`/시드에서 읽음). Shell 구성의 bash 경로는 Git for Windows 기본 경로(`C:/Program Files/Git/bin/bash.exe`) 고정 — `bash`로 두면 WSL bash가 잡힐 수 있어서
    - 1 Up(전체 컨테이너) / 2 Infra Up(kafka+postgres, `--wait`) / 3 PS / 4 Down / 5 Reset(`down -v`) / 6 Web·7 Bot(IDE 실행, 실행 전 2번 자동 수행, 포트 18181로 컨테이너와 같은 OAuth 리다이렉트 사용)
  - 개발 루프: 평소엔 인프라만 Docker + web/bot은 IDE(6·7번, 로그가 IDE 콘솔에 바로 나오고 디버깅 가능), 이미지/통합 확인 때만 1번. 컨테이너 로그는 IntelliJ Services 창(`Alt+8`, Docker 연결)에서 서비스별로 확인
  - local 프로파일은 `org.apache.kafka: WARN` — Kafka 클라이언트 INFO 로그(설정값 덤프 등)가 우리 로그를 묻어서
  - 로컬 Discord는 운영과 분리된 테스트용 Application/서버 사용 — 같은 봇 토큰으로 로컬이 접속하면 운영 봇과 이벤트를 중복 수신함 (봇 토큰은 web이 DB에서 읽어 Kafka로 봇에 전달하므로, 로컬 DB에 어떤 토큰이 있느냐가 곧 로컬 봇의 접속 대상)

### 4-10. 프론트엔드 / 어드민 UI
- Thymeleaf SSR + 순수 JS(번들러/프레임워크 없음), 페이지별 정적 JS 파일 분리
- 라이트/다크 모드: 다크가 기본(OS가 라이트 선호일 때만 라이트) + `localStorage` 수동 오버라이드, `<head>` 인라인 스크립트로 FOUC 방지, CSS 커스텀 프로퍼티(`--color-*`)로 전체 테마 전환
  - 브랜드 3색(2026-12-21 웹 메인 디자인): 블랙 `#141414` / 화이트 `#F3F1EC` / 시안 `#00FFF7`. 폰트 Noto Sans KR(본문)·Anton(번호)·JetBrains Mono(라벨), `themeInit`에서 Google Fonts 로드
  - 라이트에선 시안을 글자·가는 선으로 쓰지 않음 → `--color-primary`(글자·선·포커스)는 라이트에서 검정, 시안 면(주요 버튼·현재 메뉴)은 두 테마 공통 `--color-accent`/`--color-on-accent`
  - 워드마크는 `static/images/plamason_wordmark.png`(알파)를 CSS mask로 칠함(`--color-logo`) — 테마별 색 자동 전환
- 화면 디렉터리 구조: 실제로는 별도 관리자 권한 체크가 없어서(로그인만 하면 접근 가능) `posts`/`post-detail` 화면은 `templates/post/`, `static/js/posts.js`·`post-detail.js`로 두고(파일명에서 `admin-` 접두사 제거), 실제 운영 설정 화면(`/admin/configs`)만 `templates/admin/`에 남김
- 모바일 헤더: 720px 이하에서는 로고+햄버거 한 줄(`navbar-inner`)만 보이고, 메뉴/로그인/유저정보(`navbar-collapse`)는 클릭 시 펼쳐지는 드롭다운 패널로 전환 (`nav-dropdown.js`가 토글 처리). 데스크탑은 기존처럼 한 줄에 모두 노출
- 설정 관리(`/admin/configs`) 화면: 키-값 설정을 prefix(`discord.`, `groq.`, `instagram.`, `x.` 등) 기준 아코디언으로 그룹화
  - **예약 발행** 섹션: Instagram/X 수동 발행 버튼을 따로 둠(자동으로 둘 다 같이 발행하는 조합 로직은 `PostScheduler`에만 있고, 수동 버튼은 플랫폼별로 독립적으로 "가장 오래된 SCHEDULED 1건"을 그 플랫폼에만 발행)
- 포스트 목록(`/posts`)에 발행 결과 플랫폼 링크 노출: 상태 배지 옆에 Instagram/X 아이콘(simpleicons CDN) — 발행된 링크가 있으면 클릭 시 새 탭으로 이동(원형 배경 호버 효과), 없으면 반투명 비활성 표시. X 로고는 단색이라 다크모드에서 `filter: invert(1)`(`.icon-x-logo` 클래스, 포스트 수정 화면의 미리보기 탭 아이콘에도 동일 적용)
- **커스텀 메뉴("바로가기")**: `com.mason.web.menu` — 상단 네비게이션 드롭다운에 노출되는 관리자 정의 메뉴 항목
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
- [x] Instagram 실제 게시(Content Publish) 기능 구현 — `InstagramClient.publish()` (컨테이너 생성 → 상태 폴링 → 발행 → permalink 조회)
- [x] Instagram 토큰 자동 갱신 — 전용 스케줄러 대신 `ensureTokenFresh()`를 발행 스케줄러/수동 버튼 호출 시점마다 체크하는 방식으로 구현 (만료 10일 이내면 갱신)
- [x] X API 클라이언트 구현 (`com.mason.sns.x`) — OAuth 1.0a 직접 서명(`XOAuth1Signer`), 사진 발행까지 구현. 영상 업로드(청크 업로드)는 미구현, 레이트리밋 대응은 아직 없음
- [x] 예약 발행 스케줄링 구현 — `PostScheduler`(`@Scheduled(fixedRate=60_000)` 폴링), `web.schedule.post.time` 설정 시각에 하루 1번 Instagram+X 동시 발행, 둘 다 성공해야 `POSTED`
- [x] 발행 실패 원인 로그 — `com.mason.core.log`(`AppLog`/`AppLogService`)로 구현 완료. Instagram/X 발행 실패 시 API 원본 응답까지 저장, `GET /api/posts/{id}/logs`로 조회, `/posts` 목록의 "포스팅 실패" 배지 클릭 시 모달에서 확인 가능
- [ ] `PostScheduler`의 "오늘 이미 실행했는지" 가드가 인스턴스 메모리(`lastRunDate`)뿐이라, 재배포/재시작 시 같은 날 중복 실행될 수 있음 — 운영 규모가 커지면 DB나 Redis 기반으로 바꿀 것
- [ ] 사진 개수 제한 검증 — X는 트윗당 최대 4장(`XClient`/`XPublishingService`에 현재 검증 없음). Instagram 카루셀은 최대 10장. Post에 사진 추가 시점(또는 발행 시점)에 플랫폼별 상한 체크 필요
- [ ] Resilience4j 적용 — 대상이 Groq/Instagram Graph API/X API 3개로 확정됨, 아직 미적용
- [x] Gradle 멀티모듈 구조 (web / core / sns / discord-bot / common) — 완료 (2026-11-30 api 모듈을 web/core/sns로 분리)
- [x] 모노레포 결정 — 완료
- [x] Kafka 토픽 설계 — `PhotoUploadRequested`, `DiscordBotConnectCommand` 구현 완료, `PostCreated`(역방향)는 DTO만 정의되고 발행 로직은 미구현
- [ ] ERD 공식 다이어그램 — 엔티티 자체는 이미 구현됨(Post/Photo/AppConfig/CustomMenuItem), 별도 다이어그램 문서화는 아직 안 함
- [x] `ImageResizer`(`com.mason.sns.image.ImageResizer`) Instagram 비율 검증 추가 — 실제 발행 실패 사례(photo id=75, 675×1080/비율 0.625가 Instagram 허용 범위 4:5=0.8~1.91:1을 벗어나 컨테이너 생성이 `"Only photo or video can be accepted as media type"`(subcode 2207052)로 거부됨)를 계기로 `padToInstagramAspectRatio()` 구현. 크롭 대신 패딩을 택한 이유는 원본 내용을 잘라내지 않고 보존하기 위함이며, 배경색은 검은색(사용자 확인 완료, 2026-07-08) — Instagram Graph API는 범위를 벗어나면 자동 크롭 없이 컨테이너 생성 자체를 거부하고, 인스타그램 앱 자체도 지원 비율을 벗어난 사진에 흰/검정/블러 여백 옵션을 제공하는 것과 같은 방식

### 포트폴리오용 추가 적용 기술 (필수/여유 항목 중 미적용)
- [ ] Redis 적용 — 캐싱, Discord 연동 토큰 저장, 스케줄링 분산 락(Redisson, `PostScheduler`의 `lastRunDate` 인스턴스 메모리 가드를 대체), 외부 API 레이트리밋 카운터. 현재 `build.gradle`에 의존성 자체가 없음
- [ ] Virtual Threads 활성화 — `spring.threads.virtual.enabled=true` 미설정. I/O 바운드 외부 호출(Instagram/X/Groq) 多 근거로 도입
- [ ] Resilience4j 적용 — 대상 Groq/Instagram Graph API/X API 3개 확정, 아직 미적용 ([ ] 기존 항목과 동일, 위 203번 줄 참고)
- [ ] Actuator + Micrometer — 현재 `build.gradle`에 미포함. Resilience4j 서킷브레이커 상태, 외부 API 호출 메트릭 노출용
- [ ] 구조화 로깅(Logback JSON) — 현재 기본 로깅 포맷. `AppLog`(DB 저장, 비즈니스 실패 추적용)와는 별개로 운영 로그 자체의 구조화는 미적용
- [~] Testcontainers 기반 통합 테스트 — PostgreSQL 적용 시작(2026-11-30, `web/src/test/.../portfolio/ModelerApiIntegrationTest`: `@ServiceConnection` Postgres 16 + MockMvc + `oauth2Login().attributes(memberId)` + R2는 `@MockitoBean`, 테스트별 트랜잭션 롤백). Redis/Kafka 대상은 아직. 기존 `WebApplicationTests.contextLoads`는 통합 테스트와 확인 범위가 겹치고 DB 없이 실패해서 삭제(2026-11-30) → `./gradlew test` 전체 통과(Docker 필요)
- [x] QueryDSL — 포트폴리오 모델러/작품 목록 동적 필터용으로 도입 (2026-11-30)
- [ ] Prometheus + Grafana — 여유 있으면, 외부 API별 성공률/응답시간/서킷브레이커 오픈 횟수 대시보드
- [ ] HashiCorp Vault — 여유 있으면, 현재 API 키는 DB(`app_configs`)에 평문/AES 암호화 저장 방식

### UI/UX 개선 (2026-11-24 UI 리뷰 결과)
- [ ] `post-row-link`(`static/js/posts.js`) 키보드 접근성 — 실제 `<a>`가 아니라 `div[data-href]` + 클릭 핸들러(`handleGridClick`)라 Tab 포커스/Enter 진입/가운데클릭 새 탭이 불가능. `<a href="/posts/{id}">`로 감싸고 내부 상태뱃지 버튼만 `stopPropagation` 처리할 것
- [ ] 로딩/빈 상태 UI 부재 — `posts.js`의 `loadPosts()`, `admin-configs.js` 목록 로딩 등에서 fetch 중 스피너/스켈레톤 없음, 포스트 0개일 때 "포스트가 없습니다" 같은 빈 상태 메시지도 없음(빈 그리드만 표시)
- [ ] 포스트/캐러셀 이미지 `alt` 텍스트 누락 — `posts.js`/`post-detail.js`에서 썸네일·캐러셀 이미지가 전부 `alt=""`(장식 이미지 취급)라 실제 콘텐츠(제작자 업로드 사진)가 스크린리더에서 완전히 생략됨. `alt="${post.title} 사진"` 등으로 의미 부여 필요
- [ ] fetch 네트워크 에러 미처리 — `loadPosts`/`loadPost`/`handleSave` 등에서 `res.ok` 체크만 있고 `try/catch`가 없어, 오프라인 등으로 `fetch` 자체가 reject되면 사용자 피드백 없이 unhandled rejection만 발생
- [ ] `escapeHtml()` 중복 정의 — `posts.js`/`post-detail.js`/`admin-configs.js` 3곳에 동일 함수가 복붙되어 있음. 번들러가 없어도 공통 `common.js`로 추출해 먼저 로드하는 식으로 통합 가능
- [ ] `admin-configs.js`(512줄) 책임 분리 — 봇 제어/Instagram 상태/수동 발행/메뉴 관리/키-값 설정까지 한 파일에 섞여 있음. 기능이 더 늘기 전에 `admin-menu.js`/`admin-publish.js` 등으로 분리 고려
- [ ] 네이티브 `confirm()` 잔존 — 미리보기/실패로그는 커스텀 모달인데, 삭제 확인(`handleDelete`)·태그 경고(`handleSchedule`)·작성자 다름 경고(`loadPost`, 전부 `post-detail.js`)는 브라우저 네이티브 `confirm()`을 씀. 톤앤매너 일관성 위해 커스텀 confirm 모달로 교체 여지
- [ ] 연한 텍스트 색상 대비 확인 — `main.css`의 `--color-text-faint: #9ca3af`(라이트 모드, 흰 배경)가 작은 글씨(11~12px) 기준 WCAG AA(4.5:1) 미달 가능성 있음, contrast checker로 확인 필요
