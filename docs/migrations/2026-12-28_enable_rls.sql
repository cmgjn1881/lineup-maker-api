-- 모든 테이블에 Row Level Security(RLS) 켜기
-- Supabase는 public 스키마 테이블을 Data API(REST)로 자동 공개한다. RLS가 꺼져 있으면
-- 프로젝트 URL과 anon 키만으로 이메일·팀·선수 데이터를 읽고 쓸 수 있다.
-- 우리 클라이언트는 Data API를 쓰지 않으므로 정책 없이 RLS만 켜서 그 경로를 막는다.
--
-- 서버는 JDBC로 테이블 소유자(postgres) 계정으로 접속하고, 소유자는 RLS 검사를 받지 않아 영향이 없다.
--   확인(2026-12-28): 모든 테이블 소유자 postgres, 서버(PostgreSQL JDBC Driver) 접속 계정 postgres.
--   서버 접속 계정을 소유자가 아닌 계정으로 바꾸면 정책을 추가하거나 BYPASSRLS를 줘야 한다.
-- user_identity는 생성 시 Supabase SQL Editor에서 RLS를 함께 켰다 (2026-12-28_add_user_identity.sql).

ALTER TABLE public.users                     ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.team                      ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.player                    ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.formation                 ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.formation_player          ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.formation_quarter_referee ENABLE ROW LEVEL SECURITY;

-- 확인: 모두 true여야 한다
-- SELECT tablename, rowsecurity FROM pg_tables WHERE schemaname = 'public' ORDER BY 1;

-- 되돌리기 (필요할 때만): ENABLE을 DISABLE로 바꿔 실행한다
