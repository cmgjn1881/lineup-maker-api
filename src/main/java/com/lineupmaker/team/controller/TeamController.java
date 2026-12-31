package com.lineupmaker.team.controller;

import com.lineupmaker.common.auth.CurrentUserId;
import com.lineupmaker.team.dto.TeamCreateRequest;
import com.lineupmaker.team.dto.TeamResponse;
import com.lineupmaker.team.dto.TeamUpdateRequest;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.service.TeamService;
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

@Tag(name = "팀")
@RestController
@RequestMapping("/api/teams")
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;

    @Operation(summary = "팀 생성", description = "새로운 팀을 생성합니다. 사용자당 최대 2개까지 만들 수 있습니다. "
            + "제한이 3개였을 때 이미 3개를 만든 사용자는 기존 팀을 그대로 쓰고, 새 팀 생성만 막힙니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "팀 생성 성공"),
            @ApiResponse(responseCode = "400", description = "팀 개수 제한 초과",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "팀 2개 보유",
                                    value = "{\"status\": 400, \"message\": \"팀은 최대 2개까지 생성할 수 있습니다.\"}"),
                            @ExampleObject(name = "제한 변경 전 3개를 만든 사용자",
                                    value = "{\"status\": 400, \"message\": \"팀은 최대 2개까지 생성할 수 있습니다. (현재 3개 보유 중)\"}")
                    }))
    })
    @PostMapping
    public ResponseEntity<TeamResponse> createTeam(
            @RequestBody TeamCreateRequest request,
            @CurrentUserId UUID ownerId) {
        Team newTeam = teamService.createTeam(request, ownerId);
        return ResponseEntity.status(HttpStatus.CREATED).body(new TeamResponse(newTeam));
    }

    @Operation(summary = "내 팀 목록 조회", description = "현재 로그인한 사용자가 소유한 모든 팀 목록을 최근 만든 순으로 조회합니다. "
            + "정렬 옵션은 없습니다(예전의 `sort` 값은 보내도 무시합니다).")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping
    public ResponseEntity<List<TeamResponse>> getMyTeams(
            @CurrentUserId UUID ownerId) {

        List<Team> teams = teamService.getTeamsByOwner(ownerId);
        List<TeamResponse> responses = teams.stream()
                .map(TeamResponse::new)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @Operation(summary = "팀 정보 수정", description = "특정 팀의 정보를 수정합니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "403", description = "내 팀이 아님",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 403, \"message\": \"팀을 수정할 권한이 없습니다. (소유자만 가능)\"}"))),
            @ApiResponse(responseCode = "404", description = "없는 팀",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 404, \"message\": \"존재하지 않는 팀 ID입니다: 999\"}")))
    })
    @PutMapping("/{teamId}")
    public ResponseEntity<TeamResponse> updateTeam(
            @Parameter(description = "수정할 팀의 ID") @PathVariable Long teamId,
            @RequestBody TeamUpdateRequest request,
            @CurrentUserId UUID ownerId) {
        Team updatedTeam = teamService.updateTeam(teamId, request, ownerId);
        return ResponseEntity.ok(new TeamResponse(updatedTeam));
    }

    @Operation(summary = "팀 삭제", description = "특정 팀을 삭제합니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "403", description = "내 팀이 아님",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 403, \"message\": \"팀을 수정할 권한이 없습니다. (소유자만 가능)\"}"))),
            @ApiResponse(responseCode = "404", description = "없는 팀",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 404, \"message\": \"존재하지 않는 팀 ID입니다: 999\"}")))
    })
    @DeleteMapping("/{teamId}")
    public ResponseEntity<Void> deleteTeam(
            @Parameter(description = "삭제할 팀의 ID") @PathVariable Long teamId,
            @CurrentUserId UUID ownerId) {
        teamService.deleteTeam(teamId, ownerId);
        return ResponseEntity.noContent().build();
    }
}
