package com.lineupmaker.formation.dto;

import com.lineupmaker.formation.entity.FormationPlayer;
import lombok.Getter;

@Getter
public class FormationPlayerResponse {
    // Player Information
    private final Long playerId;
    private final String playerName;
    private final String playerPosition;
    /** 등번호. 용병은 null */
    private final Integer playerBackNumber;
    /** 용병 여부 */
    private final boolean playerGuest;

    // Placement Information
    private final Integer quarter;
    private final Integer coordX;
    private final Integer coordY;

    public FormationPlayerResponse(FormationPlayer placement) {
        this.playerId = placement.getPlayer().getPlayerId();
        this.playerName = placement.getPlayer().getName();
        this.playerPosition = placement.getPlayer().getPosition();
        this.playerBackNumber = placement.getPlayer().getBackNumber();
        this.playerGuest = placement.getPlayer().isGuest();
        this.quarter = placement.getQuarter();
        this.coordX = placement.getCoordX();
        this.coordY = placement.getCoordY();
    }
}

