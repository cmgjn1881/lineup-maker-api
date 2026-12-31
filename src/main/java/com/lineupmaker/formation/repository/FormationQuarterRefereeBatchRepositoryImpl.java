package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.FormationQuarterReferee;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@RequiredArgsConstructor
class FormationQuarterRefereeBatchRepositoryImpl implements FormationQuarterRefereeBatchRepository {

    private static final String INSERT_SQL =
            "INSERT INTO formation_quarter_referee (formation_id, quarter, referee_name, created_at) VALUES (?, ?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void insertAll(List<FormationQuarterReferee> referees) {
        if (referees.isEmpty()) {
            return;
        }
        // created_at은 다른 테이블처럼 UTC 기준으로 넣는다 (@CreationTimestamp는 JDBC INSERT에는 적용되지 않는다)
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC));
        jdbcTemplate.batchUpdate(INSERT_SQL, referees, referees.size(), (ps, referee) -> {
            ps.setLong(1, referee.getFormation().getFormationId());
            ps.setInt(2, referee.getQuarter());
            ps.setString(3, referee.getRefereeName());
            ps.setTimestamp(4, now);
        });
    }
}
