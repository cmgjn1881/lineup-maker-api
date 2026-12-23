-- 인덱스가 없던 외래 키 컬럼에 인덱스 추가
-- Postgres는 외래 키 컬럼에 인덱스를 자동으로 만들지 않는다. 부모 행을 지울 때(ON DELETE CASCADE)
-- 자식 테이블을 이 컬럼으로 찾는데, 인덱스가 없으면 테이블 전체를 훑는다.
-- 최대 규모(사용자 100명 × 팀 2개 × 포메이션 100개, 배치 88만 줄)로 로컬에서 측정한 결과:
--   회원 탈퇴 약 1.2초 → 약 9ms, 팀 삭제 약 600ms → 약 6ms, 선수 삭제 약 25ms → 약 2ms, 포메이션 목록 0.6ms → 0.1ms
--
-- 코드 변경 없이 언제든 실행할 수 있다 (엔티티 검증 ddl-auto=validate는 인덱스를 보지 않는다). 여러 번 실행해도 안전하다.
-- 데이터가 적을 때는 바로 끝난다. 데이터가 많아진 뒤라면 쓰기 잠금을 피하도록 각 줄을
-- CREATE INDEX CONCURRENTLY로 바꿔 한 줄씩 실행한다 (트랜잭션 안에서는 CONCURRENTLY를 쓸 수 없다).

CREATE INDEX IF NOT EXISTS idx_formation_player_player_id ON public.formation_player USING btree (player_id);
CREATE INDEX IF NOT EXISTS idx_formation_user_id_team_id ON public.formation USING btree (user_id, team_id);
CREATE INDEX IF NOT EXISTS idx_formation_team_id ON public.formation USING btree (team_id);
CREATE INDEX IF NOT EXISTS idx_team_owner_id ON public.team USING btree (owner_id);

-- 되돌리기 (필요할 때만)
-- DROP INDEX IF EXISTS public.idx_formation_player_player_id;
-- DROP INDEX IF EXISTS public.idx_formation_user_id_team_id;
-- DROP INDEX IF EXISTS public.idx_formation_team_id;
-- DROP INDEX IF EXISTS public.idx_team_owner_id;
