-- 포메이션 수정 시각(updated_at) 추가
-- 포메이션 목록을 "최근 수정순"으로 보여 주고 페이지 단위(무한 스크롤)로 내려주기 위해 추가한다.
-- 초기값은 created_at과 같고, 이후 포메이션을 수정(이름·배치·심판·경기 일정)할 때마다 서버가 현재 시각으로 갱신한다.
--
-- 타입은 match_at처럼 TIMESTAMPTZ다 (서버 시간대와 상관없이 같은 시점을 저장).
-- created_at(TIMESTAMP, 시간대 없음)은 UTC 기준으로 저장되어 있으므로 AT TIME ZONE 'UTC'로 변환해 복사한다.
--
-- 순서: 이 SQL을 운영 DB에 먼저 실행한 뒤 새 코드를 배포한다.
--   DEFAULT now()가 있어 이전 코드가 포메이션을 만들어도 값이 채워지므로, 지금 서버는 그대로 동작한다.
--   반대로 새 코드를 먼저 배포하면 updated_at 컬럼이 없어 포메이션 조회가 실패한다.
-- 팀당 포메이션이 최대 100개라 정렬용 인덱스는 따로 만들지 않는다.

BEGIN;

ALTER TABLE public.formation ADD COLUMN updated_at timestamp with time zone;
UPDATE public.formation SET updated_at = created_at AT TIME ZONE 'UTC';
ALTER TABLE public.formation ALTER COLUMN updated_at SET DEFAULT now();
ALTER TABLE public.formation ALTER COLUMN updated_at SET NOT NULL;

COMMIT;

-- 되돌리기 (필요할 때만)
-- ALTER TABLE public.formation DROP COLUMN updated_at;
