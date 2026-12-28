-- 로그인 수단(user_identity) 테이블 추가
-- 계정 하나에 카카오와 구글을 함께 연결하기 위해 추가한다 (계정 1 : 로그인 수단 N).
-- 팀·라인업은 계정(users)에 붙고, 카카오·구글은 그 계정에 들어가는 로그인 수단이다.
--
-- 규칙
--   (provider, provider_id) 유일: 카카오·구글 계정 하나는 한 사용자에게만 연결된다.
--   (user_id, provider) 유일: 한 사용자에 카카오 1개, 구글 1개까지.
--   사용자를 삭제(탈퇴·계정 합치기)하면 로그인 수단도 CASCADE로 함께 지워진다.
--
-- 기존 사용자는 users.provider / provider_id를 그대로 옮긴다.
--   이메일 로그인(provider='local', provider_id 없음) 사용자는 옮기지 않는다. 이메일 로그인은 막혀 있다.
--   linked_at은 가입 시각(created_at, UTC로 저장된 TIMESTAMP)으로 채운다.
-- users.provider / provider_id는 지우지 않는다. 새 코드가 안정된 뒤 별도 마이그레이션으로 정리한다.
--
-- 순서: 이 SQL을 운영 DB에 먼저 실행한 뒤 새 코드를 배포한다.
--   테이블만 추가하므로 지금 서버는 그대로 동작한다.
--   단, 실행부터 새 코드 배포 전까지 가입한 사용자는 이 테이블에 행이 없다.
--   새 코드를 배포한 직후 아래 "기존 사용자 옮기기" INSERT만 한 번 더 실행한다 (여러 번 실행해도 안전).

BEGIN;

CREATE TABLE public.user_identity (
    identity_id bigserial PRIMARY KEY,
    user_id     uuid NOT NULL REFERENCES public.users(user_id) ON DELETE CASCADE,
    provider    character varying(20)  NOT NULL,
    provider_id character varying(255) NOT NULL,
    email       character varying(255),
    linked_at   timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT user_identity_provider_key UNIQUE (provider, provider_id),
    CONSTRAINT user_identity_user_provider_key UNIQUE (user_id, provider)
);

-- Supabase Data API(anon 키)로 읽지 못하게 막는다. 서버는 소유자(postgres)로 접속해 영향 없다
ALTER TABLE public.user_identity ENABLE ROW LEVEL SECURITY;

-- 기존 사용자 옮기기
INSERT INTO public.user_identity (user_id, provider, provider_id, email, linked_at)
SELECT user_id, provider, provider_id, email, created_at AT TIME ZONE 'UTC'
FROM public.users
WHERE provider_id IS NOT NULL
ON CONFLICT DO NOTHING;

COMMIT;

-- 확인: 두 숫자가 같아야 한다
-- SELECT (SELECT count(*) FROM public.users WHERE provider_id IS NOT NULL) AS users,
--        (SELECT count(*) FROM public.user_identity) AS identities;

-- 되돌리기 (필요할 때만)
-- DROP TABLE public.user_identity;
