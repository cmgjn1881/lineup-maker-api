-- 포메이션 경기 일정 컬럼 추가
-- 운영 설정은 spring.jpa.hibernate.ddl-auto=none 이라 배포만으로는 컬럼이 생기지 않는다.
-- 이 변경을 포함한 서버를 배포하기 전에 운영 DB에서 먼저 실행해야 한다.
-- match_at은 엔티티에서 Instant라 TIMESTAMPTZ로 만든다(Hibernate 6 기본 매핑). 값은 시점으로 저장되어 세션 시간대와 무관하다.
-- 모두 NULL 허용이라 기존 데이터와 구버전 앱에는 영향이 없다. 여러 번 실행해도 안전하다.

ALTER TABLE formation ADD COLUMN IF NOT EXISTS match_at TIMESTAMP WITH TIME ZONE NULL;
ALTER TABLE formation ADD COLUMN IF NOT EXISTS match_place VARCHAR(100) NULL;
ALTER TABLE formation ADD COLUMN IF NOT EXISTS opponent VARCHAR(100) NULL;

-- 되돌리기 (필요할 때만)
-- ALTER TABLE formation DROP COLUMN IF EXISTS match_at;
-- ALTER TABLE formation DROP COLUMN IF EXISTS match_place;
-- ALTER TABLE formation DROP COLUMN IF EXISTS opponent;
