-- 로컬 app_configs 시드 템플릿.
-- 복사해서 같은 폴더에 local-seed.sql 로 저장 후 값 채우기 (local-seed.sql은 gitignore).
-- web 기동 시마다 실행되지만 이미 있는 키는 건드리지 않음(ON CONFLICT DO NOTHING) → 화면에서 바꾼 값이 유지됨.
-- 값을 비워둔 행은 지우거나 주석 처리할 것 (빈 값으로 들어가면 해당 연동이 실패함).
--
-- ⚠ 운영 값(특히 discord.bot.token, instagram/x 키)을 넣지 말 것.
--   같은 봇 토큰으로 로컬이 접속하면 운영 봇과 같은 이벤트를 중복 수신하고,
--   SNS 키는 실제 계정에 발행된다.

INSERT INTO app_configs (config_key, config_value, updated_at) VALUES
  -- 관리자 권한(ROLE_ADMIN)을 받을 본인 Discord 사용자 ID
  ('discord.admin-id',          '', now()),
  -- 테스트용 봇 토큰 / 테스트 서버의 사진 감시 채널 ID
  ('discord.bot.token',         '', now()),
  ('discord.watch-channel-id',  '', now()),
  -- 작품 사진 가져오기 대상 포럼 채널 ID (봇이 이 채널 읽기·메시지 기록 보기 권한 필요)
  ('discord.work-channel-id',   '', now()),
  -- R2: 사진 수집(Discord 업로드 → Post 생성)에 필수. 없으면 Post 생성 자체가 실패함.
  --     운영 버킷과 분리된 로컬용 버킷 + 그 버킷 전용 API 토큰 사용 권장
  ('r2.endpoint',               '', now()),
  ('r2.bucket',                 '', now()),
  ('r2.access-key',             '', now()),
  ('r2.secret-key',             '', now()),
  ('r2.public-base-url',        '', now()),
  -- 모델러 상세의 '메이슨 오픈카톡으로 상담하기' 버튼 (없으면 버튼 숨김)
  ('web.kakaotalk.url',         'https://pf.kakao.com/_WxbxlXX/chat', now())
  -- 필요할 때 추가 (테스트용 값만, 추가 시 윗줄 끝에 쉼표):
  -- ('groq.api.key', '', now()), ('groq.llm.model', '', now()), ('groq.base.prompt', '', now()),
  -- ('instagram.api.access.token', '', now()),
  -- ('x.api.key', '', now()), ('x.api.key.secret', '', now()),
  -- ('x.access.token', '', now()), ('x.access.token.secret', '', now()),
  -- ('web.schedule.post.time', '09:00', now())
ON CONFLICT (config_key) DO NOTHING;
