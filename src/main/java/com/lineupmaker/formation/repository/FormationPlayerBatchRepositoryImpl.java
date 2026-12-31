package com.lineupmaker.formation.repository;

import com.lineupmaker.formation.entity.FormationPlayer;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

/** Spring Data가 이름(FormationPlayerBatchRepository + Impl)으로 찾아 FormationPlayerRepository에 붙인다. */
@RequiredArgsConstructor
class FormationPlayerBatchRepositoryImpl implements FormationPlayerBatchRepository {

    private static final String INSERT_SQL =
            "INSERT INTO formation_player (formation_id, player_id, quarter, coord_x, coord_y) VALUES (?, ?, ?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void insertAll(List<FormationPlayer> placements) {
        if (placements.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(INSERT_SQL, placements, placements.size(), (ps, placement) -> {
            ps.setLong(1, placement.getFormation().getFormationId());
            ps.setLong(2, placement.getPlayer().getPlayerId());
            ps.setInt(3, placement.getQuarter());
            ps.setInt(4, placement.getCoordX());
            ps.setInt(5, placement.getCoordY());
        });
    }
}
