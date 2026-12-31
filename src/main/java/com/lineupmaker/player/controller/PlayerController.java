package com.lineupmaker.player.controller;

import com.lineupmaker.common.auth.CurrentUserId;
import com.lineupmaker.common.request.DeleteIds;
import com.lineupmaker.player.dto.PlayerCreateRequest;
import com.lineupmaker.player.dto.PlayerResponse;
import com.lineupmaker.player.dto.PlayerUpdateRequest;
import com.lineupmaker.player.entity.Player;
import com.lineupmaker.player.service.PlayerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "선수")
@RestController
@RequestMapping("/api/teams/{teamId}/players")
@RequiredArgsConstructor
public class PlayerController {

    private final PlayerService playerService;

    @Operation(summary = "팀에 선수 추가", description = "특정 팀에 새로운 선수를 추가합니다. "
            + "정규 선수는 등번호(1~99, 팀 안에서 중복 불가)가 필요하고 팀당 최대 30명입니다. "
            + "용병은 `guest: true`로 보내고 등번호는 보내지 않으며, 정규 선수와 따로 팀당 최대 10명입니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "선수 추가 성공"),
            @ApiResponse(responseCode = "400", description = "입력값 오류 또는 선수 수 제한 초과",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "등번호 범위 밖",
                                    value = "{\"status\": 400, \"message\": \"등번호는 1~99 사이여야 합니다.\"}"),
                            @ExampleObject(name = "등번호 없음",
                                    value = "{\"status\": 400, \"message\": \"등번호를 입력해 주세요.\"}"),
                            @ExampleObject(name = "등번호 중복",
                                    value = "{\"status\": 400, \"message\": \"이미 사용중인 등번호입니다.\"}"),
                            @ExampleObject(name = "선수 수 제한",
                                    value = "{\"status\": 400, \"message\": \"선수는 팀당 최대 30명까지 생성할 수 있습니다.\"}"),
                            @ExampleObject(name = "용병 수 제한",
                                    value = "{\"status\": 400, \"message\": \"용병은 팀당 최대 10명까지 추가할 수 있습니다.\"}"),
                            @ExampleObject(name = "용병에 등번호",
                                    value = "{\"status\": 400, \"message\": \"용병은 등번호를 입력할 수 없습니다.\"}")
                    })),
            @ApiResponse(responseCode = "403", description = "내 팀이 아님",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 403, \"message\": \"이 팀에 선수를 추가할 권한이 없습니다. (팀 소유자만 가능)\"}"))),
            @ApiResponse(responseCode = "404", description = "없는 팀",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 404, \"message\": \"존재하지 않는 팀 ID입니다: 999\"}")))
    })
    @PostMapping
    public ResponseEntity<PlayerResponse> createPlayer(
            @Parameter(description = "선수를 추가할 팀의 ID") @PathVariable Long teamId,
            @RequestBody PlayerCreateRequest request,
            @CurrentUserId UUID currentOwnerId) {
        Player newPlayer = playerService.createPlayer(teamId, request, currentOwnerId);
        return ResponseEntity.status(HttpStatus.CREATED).body(new PlayerResponse(newPlayer));
    }

    @Operation(summary = "팀의 선수 목록 조회", description = "특정 팀에 속한 모든 선수 목록을 조회합니다. 팀 주인만 조회할 수 있습니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "403", description = "내 팀이 아님", content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = "{\"status\": 403, \"message\": \"이 팀의 선수를 조회할 권한이 없습니다. (팀 소유자만 가능)\"}"))),
            @ApiResponse(responseCode = "404", description = "없는 팀", content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = "{\"status\": 404, \"message\": \"존재하지 않는 팀 ID입니다: 999\"}")))
    })
    @GetMapping
    public ResponseEntity<List<PlayerResponse>> getPlayers(
            @Parameter(description = "선수 목록을 조회할 팀의 ID") @PathVariable Long teamId,
            @CurrentUserId UUID ownerId) {
        List<Player> players = playerService.getPlayersByTeamId(teamId, ownerId);
        List<PlayerResponse> response = players.stream()
                .map(PlayerResponse::new)
                .toList();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "선수 정보 수정", description = "특정 선수의 정보를 수정합니다. 보내지 않은 값(null)은 기존 값을 유지합니다. "
            + "등번호를 바꿀 때는 1~99이며 팀 안에서 중복될 수 없습니다. 용병은 이름과 포지션만 수정할 수 있습니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "입력값 오류",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "등번호 범위 밖",
                                    value = "{\"status\": 400, \"message\": \"등번호는 1~99 사이여야 합니다.\"}"),
                            @ExampleObject(name = "등번호 중복",
                                    value = "{\"status\": 400, \"message\": \"이미 사용중인 등번호입니다.\"}")
                    })),
            @ApiResponse(responseCode = "403", description = "내 팀이 아님",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 403, \"message\": \"이 선수를 수정할 권한이 없습니다. (팀 소유자만 가능)\"}"))),
            @ApiResponse(responseCode = "404", description = "없는 선수",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 404, \"message\": \"존재하지 않는 선수 ID입니다: 999\"}")))
    })
    @PutMapping(value = "/{playerId}", produces = "application/json")
    public ResponseEntity<PlayerResponse> updatePlayer(
            @Parameter(description = "수정할 선수의 ID") @PathVariable Long playerId,
            @RequestBody PlayerUpdateRequest request,
            @CurrentUserId UUID ownerId) {
        Player updatedPlayer = playerService.updatePlayer(playerId, request, ownerId);
        return ResponseEntity.ok(new PlayerResponse(updatedPlayer));
    }

    @Operation(summary = "선수 삭제 (한 명 또는 여러 명)",
            description = "팀의 선수를 한 번에 최대 " + DeleteIds.MAX_SIZE + "명까지 삭제합니다. "
                    + "ID가 하나여도 이 API를 씁니다. 예: `?ids=12` 또는 `?ids=12,13` (`?ids=12&ids=13`도 가능). "
                    + "하나라도 없거나, 이 팀 소속이 아니거나, 내 팀이 아니면 아무것도 삭제하지 않고 400으로 응답합니다. "
                    + "포메이션에 배치된 기록도 함께 삭제됩니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "삭제 성공"),
            @ApiResponse(responseCode = "400", description = "삭제 실패. 아무것도 삭제되지 않았습니다.",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "없거나 권한 없는 ID 포함",
                                    value = "{\"status\": 400, \"message\": \"존재하지 않거나 삭제할 권한이 없는 선수가 있습니다: [13]\"}"),
                            @ExampleObject(name = "ID 없음",
                                    value = "{\"status\": 400, \"message\": \"삭제할 ID를 하나 이상 보내 주세요.\"}"),
                            @ExampleObject(name = "개수 초과",
                                    value = "{\"status\": 400, \"message\": \"한 번에 최대 100개까지 삭제할 수 있습니다.\"}")
                    }))
    })
    @DeleteMapping
    public ResponseEntity<Void> deletePlayers(
            @Parameter(description = "선수가 속한 팀의 ID") @PathVariable Long teamId,
            @Parameter(description = "삭제할 선수 ID 목록", example = "12,13") @RequestParam(required = false) List<Long> ids,
            @CurrentUserId UUID ownerId) {
        playerService.deletePlayers(teamId, ids, ownerId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 구버전 앱 호환용. 새 코드는 {@code DELETE /api/teams/{teamId}/players?ids=} 를 쓴다.
     * 구버전 앱이 더 이상 쓰이지 않으면(Remote Config 최소 버전을 올린 뒤) 삭제한다.
     */
    @Deprecated
    @Operation(summary = "선수 단건 삭제 (사용 중단 예정)",
            description = "구버전 앱 호환용입니다. 새 코드는 `DELETE /api/teams/{teamId}/players?ids=` 를 사용하세요.",
            deprecated = true)
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/{playerId}")
    public ResponseEntity<Void> deletePlayer(
            @Parameter(description = "선수가 속한 팀의 ID") @PathVariable Long teamId,
            @Parameter(description = "삭제할 선수의 ID") @PathVariable Long playerId,
            @CurrentUserId UUID ownerId) {
        playerService.deletePlayer(teamId, playerId, ownerId);
        return ResponseEntity.noContent().build();
    }
}
