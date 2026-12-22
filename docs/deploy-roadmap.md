# 배포 전환 로드맵 (compose → k3s + Argo CD)

현재 운영 방식(미니PC의 `deploy/prod/docker-compose.yml`)은 마지막 전환 단계 전까지 그대로 둔다.
각 단계는 "완료 기준"을 확인한 뒤 다음 단계로 넘어가고, 끝나면 체크박스와 "현재 상태"를 갱신한다.

## 현재 상태 (2026-12-07)
- 이미지: Docker Hub `csh628/pms-portal-web`, `csh628/pms-portal-bot` — `latest` 태그만, 수동 빌드·push
- 운영: 미니PC(Windows Server)에서 compose로 kafka / postgres / web / discord-bot 실행
- CI 없음 (`.github/` 없음)

## 결정 사항
- 레지스트리: Docker Hub 유지 (2026-12-07). 자체 레지스트리는 보류 — GitHub 호스팅 러너에서 Cloudflare Tunnel 경유 push 시 요청 본문 100MB 제한에 걸릴 수 있고, 미니PC가 이미지 공급의 단일 장애점이 됨. 필요해지면 self-hosted 러너 + 내부망 `registry:2`로 재검토

## 브랜치·환경 전략 (2026-12-07 추가)
- `master` = 운영, `dev` = 개발 환경 (기본 브랜치명은 `main`이 아니라 `master`)
- 이미지 태그 규칙 — dev 빌드가 운영 `latest`를 덮어쓰지 않도록 분리
  | 브랜치 | 태그 |
  |---|---|
  | `master` | `latest`, `sha-<7자리>` |
  | `dev` | `dev`, `dev-sha-<7자리>` |
- dev 환경은 운영 자원과 완전히 분리 (`app_configs`가 DB에 있으므로 "DB 분리"가 곧 외부 연동 분리)
  - DB: 별도 볼륨/DB. 운영 DB 복제본을 쓸 경우 아래 연동 값을 반드시 교체한 뒤 기동
  - Discord: 테스트용 Application/서버 (로컬용과 공유 가능). 운영 봇 토큰을 쓰면 이벤트 중복 수신
  - R2: 별도 버킷 (`r2.bucket`, `r2.public-base-url`). 같은 버킷이면 작품 수정·삭제 시 커밋 후 정리 로직이 운영 객체를 지울 수 있음 (`member/{memberId}/...` 키가 겹침)
  - Instagram/X/Groq 키: dev DB에 넣지 않음
  - 예약 발행 스케줄러: `app.scheduler.enabled=false` (현재 `application-prod.yml`만 true이므로 dev는 prod 프로파일을 쓰면 안 됨 → `application-dev.yml` 신설 또는 env로 false 지정)
  - Kafka: 별도 브로커 (같은 브로커·같은 컨슈머 그룹 `api`면 운영 이벤트를 dev가 가져감)
  - OAuth 리다이렉트: dev 주소를 테스트 Discord Application에 등록, `APP_BASE_URL`도 dev 주소
- 미정
  - [ ] dev 배포 대상: (A) 미니PC에 compose 별도 스택 / (B) k3s의 첫 배포 대상으로 사용(4~5단계 검증 = dev 환경 구축)
  - [ ] dev 외부 주소 (예: Cloudflare Tunnel에 `dev.` 호스트 추가) 또는 내부 전용
  - [ ] compose 단계에서의 dev 배포 방식: 서버에서 수동 `pull && up` / Watchtower / self-hosted 러너 (GitHub 호스팅 러너는 미니PC로 인바운드 접속 불가)

## 단계

### [x] 1. 애플리케이션 컨테이너화
- `web/Dockerfile`, `discord-bot/Dockerfile` (멀티스테이지) — 완료

### [ ] 2. CI: GitHub Actions로 이미지 빌드·push
- push 시 web/bot 이미지를 빌드해 Docker Hub에 올림
- 태그: 위 "브랜치·환경 전략"의 규칙. `master`는 `latest` + `sha-<커밋 7자리>` (Argo CD는 매니페스트 변경으로 배포를 감지하므로 `latest`만으로는 배포가 안 일어남)
- Docker Hub 액세스 토큰은 GitHub Secrets에 저장
- 완료 기준: 커밋하면 Docker Hub에 sha 태그 이미지가 생긴다. 기존 compose 운영은 `latest`로 그대로 동작

### [ ] 3. k3s 환경 준비
- Hyper-V에 Linux VM(Ubuntu Server 등) 생성 → k3s 단일 노드 설치
- Windows에서 `kubectl` 접근 (kubeconfig 복사, 서버 주소를 VM IP로 수정)
- 완료 기준: `kubectl get nodes` → Ready

### [ ] 4. 매니페스트 작성 + 수동 배포 (Argo CD 없이)
- 위치: `deploy/k8s/` (같은 저장소)
- 리소스 배치 (초기안)
  - Kafka: 클러스터 안으로 이동 (단일 브로커 StatefulSet + PVC). compose의 Kafka를 VM에서 쓰려면 advertised listener를 호스트 IP로 바꿔야 해서 오히려 번거로움. 데이터는 이벤트와 컨슈머 오프셋뿐이라 이전 부담이 작음
  - Postgres: 처음엔 호스트 compose에 그대로 두고 클러스터에서 호스트 IP로 접속 (prod compose에 5432 포트를 VM 네트워크 쪽으로만 노출 + 방화벽). 클러스터 이전은 7단계 이후 선택
  - web: Deployment + Service + Ingress(k3s 기본 Traefik). ConfigMap(일반 설정) / Secret(DB 비밀번호, Discord OAuth 값)
  - discord-bot: Deployment `replicas: 1`, `strategy: Recreate` — RollingUpdate면 교체 중 봇 2개가 동시에 접속함
- Secret은 이 단계에선 `kubectl create secret`으로 수동 생성 (Git에 넣지 않음)
- 완료 기준: 클러스터의 web이 DB·Kafka에 붙고, 봇이 사진 이벤트를 web으로 전달하는 흐름이 동작. 단, 운영 봇과 같은 토큰을 쓰면 이벤트를 중복 수신하므로 검증은 테스트 Discord 값으로 하거나 compose 쪽 봇을 잠시 내린 상태에서 진행

### [ ] 5. Argo CD 도입
- 클러스터에 Argo CD 설치, GUI 접속
- Application 분리: `pms-infra`(kafka) / `pms-web` / `pms-bot` — 봇은 web 배포와 독립적으로 동기화
- 완료 기준: `deploy/k8s/`를 Git에서 수정하면 Argo CD가 감지해 반영

### [ ] 6. 자동 배포 연결 + 트래픽 전환
- Actions가 이미지 push 후 `deploy/k8s/`의 이미지 태그를 sha로 갱신해 커밋
  - 같은 저장소라 이 커밋이 다시 CI를 돌리지 않도록 `paths-ignore: deploy/k8s/**` 또는 `[skip ci]` 사용
- Argo CD 자동 Sync 활성화
- 전환: compose의 web/bot 중지 → 현재 외부 노출 경로(app.plamason.party)의 대상을 클러스터 Ingress로 변경
- 완료 기준: 코드 push만으로 운영 사이트까지 반영. 롤백은 Argo CD에서 이전 리비전으로

### [ ] 7. 정리·보강
- Secret → Sealed Secrets로 Git 관리
- Argo CD Application 정의도 YAML로 Git에 (App of Apps)
- Actuator 도입 후 liveness/readiness probe, 리소스 requests/limits 설정 (CLAUDE.md TODO의 Actuator 항목과 연결)
- 매니페스트를 Helm 차트로 전환 (CLAUDE.md 4-9 계획)
- README "배포 파이프라인" 섹션을 실제 구성에 맞게 갱신
- (선택) Postgres 클러스터 이전 — pg_dump/restore, PVC, 백업 방식 결정 후
