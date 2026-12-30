package com.lineupmaker.formation.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FormationThumbnailPointTest {

    @Test
    void sendsGuestUnderTheNameTheAppReads() {
        JsonNode json = new ObjectMapper().valueToTree(new FormationThumbnailPoint(250, 500, null, "MF", true));

        assertThat(json.path("guest").asBoolean()).isTrue();
    }
}
