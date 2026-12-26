-- 용병(게스트 선수) 추가
-- 용병은 player 테이블에 is_guest = true로 저장한다. 등번호가 없고(NULL), 팀당 최대 10명이다.
-- 정규 선수는 지금처럼 등번호가 반드시 있고(1~99, 팀 안에서 중복 불가), 팀당 최대 30명이다. 인원은 따로 센다.
-- 같은 테이블이라 포메이션 배치(formation_player)·썸네일·삭제는 그대로 동작하고,
-- 나중에 용병을 정규 선수로 바꿀 때도 player_id가 유지되어 배치 기록이 이어진다.
--
-- 순서: 이 SQL을 운영 DB에 먼저 실행한 뒤 새 코드를 배포한다.
--   지금 서버(이전 코드)는 이 변경 후에도 그대로 동작한다. is_guest는 기본값 false이고,
--   이전 코드는 항상 등번호를 넣기 때문이다. 반대로 새 코드를 먼저 배포하면 is_guest 컬럼이 없어 선수 조회가 실패한다.
--
-- UNIQUE (team_id, back_number)는 NULL끼리 중복으로 보지 않으므로 등번호 없는 용병이 여러 명이어도 된다.
-- player_back_number_check(1~99)는 NULL이면 통과한다.

BEGIN;

ALTER TABLE public.player ADD COLUMN is_guest boolean DEFAULT false NOT NULL;
ALTER TABLE public.player ALTER COLUMN back_number DROP NOT NULL;
-- 용병은 등번호가 없어야 하고, 정규 선수는 반드시 있어야 한다
ALTER TABLE public.player ADD CONSTRAINT player_guest_back_number_check CHECK (is_guest = (back_number IS NULL));

COMMIT;

-- 되돌리기 (필요할 때만. 용병이 있으면 먼저 지워야 NOT NULL을 다시 걸 수 있다)
-- BEGIN;
-- DELETE FROM public.player WHERE is_guest;
-- ALTER TABLE public.player DROP CONSTRAINT player_guest_back_number_check;
-- ALTER TABLE public.player ALTER COLUMN back_number SET NOT NULL;
-- ALTER TABLE public.player DROP COLUMN is_guest;
-- COMMIT;
