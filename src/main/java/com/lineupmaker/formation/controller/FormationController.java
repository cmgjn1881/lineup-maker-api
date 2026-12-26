package com.lineupmaker.formation.controller;

import com.lineupmaker.common.request.DeleteIds;
import com.lineupmaker.formation.dto.FormationCreateRequest;
import com.lineupmaker.formation.dto.FormationListResponse;
import com.lineupmaker.formation.dto.FormationPageResponse;
import com.lineupmaker.formation.dto.FormationResponse;
import com.lineupmaker.formation.dto.FormationThumbnailPoint;
import com.lineupmaker.formation.dto.FormationUpcomingResponse;
import com.lineupmaker.formation.entity.Formation;
import com.lineupmaker.formation.service.FormationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Tag(name = "포메이션")
@RestController
@RequestMapping("/api/formation")
@RequiredArgsConstructor
public class FormationController {

    private final FormationService formationService;

    @Operation(summary = "포메이션 생성", description = "새로운 포메이션을 생성합니다. 팀당 최대 100개까지 만들 수 있고, 쿼터별 심판 이름은 50자 이하입니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "생성 성공. 본문은 새 포메이션 ID입니다.",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = "12"))),
            @ApiResponse(responseCode = "400", description = "생성 실패. 이유를 message로 알려 줍니다. "
                    + "이름 없음·길이 초과, 심판 이름 50자 초과, 팀 소속이 아닌 선수, 같은 쿼터 중복 배치, 권한 없음, 개수 제한 초과",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "포메이션 100개 초과",
                                    value = "{\"status\": 400, \"message\": \"포메이션은 팀당 최대 100개까지 생성할 수 있습니다.\"}"),
                            @ExampleObject(name = "이름 없음",
                                    value = "{\"status\": 400, \"message\": \"포메이션 이름을 입력해 주세요.\"}"),
                            @ExampleObject(name = "같은 쿼터 중복 배치",
                                    value = "{\"status\": 400, \"message\": \"같은 쿼터에 같은 선수를 두 번 배치할 수 없습니다: 1쿼터, 선수 ID 12\"}"),
                            @ExampleObject(name = "팀 소속이 아닌 선수",
                                    value = "{\"status\": 400, \"message\": \"선수가 해당 팀 소속이 아닙니다.\"}")
                    })),
            @ApiResponse(responseCode = "404", description = "없는 팀",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(value = "{\"status\": 404, \"message\": \"존재하지 않는 팀 ID입니다.\"}")))
    })
    @PostMapping
    public ResponseEntity<Long> createFormation(
            @RequestBody FormationCreateRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {

        UUID currentUserId = UUID.fromString(userDetails.getUsername());
        Formation formation = formationService.createFormation(request, currentUserId);
        return ResponseEntity.status(HttpStatus.CREATED).body(formation.getFormationId());
    }

    @Operation(summary = "팀의 포메이션 목록 조회 (페이지 단위, 무한 스크롤)",
            description = "팀의 포메이션을 페이지 단위로 조회합니다. `page`는 0부터 시작하고, `size`는 기본 10·최대 50입니다. "
                    + "`hasNext`가 false가 될 때까지 page를 1씩 늘려 요청합니다. `totalCount`는 팀의 전체 포메이션 수입니다. "
                    + "정렬은 `sort=updatedAt`(기본, 최근 수정순), `createdAt`(최근 생성순), `name`(이름순)입니다. "
                    + "포메이션을 수정·삭제하면 순서가 바뀌므로 첫 페이지부터 다시 불러오세요. "
                    + "각 항목은 기존 목록 API와 같은 형태입니다(thumbnail, filledQuarters, 경기 일정 포함).")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 page·size·sort",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "size 범위 밖",
                                    value = "{\"status\": 400, \"message\": \"size는 1~50 사이여야 합니다.\"}"),
                            @ExampleObject(name = "지원하지 않는 정렬",
                                    value = "{\"status\": 400, \"message\": \"sort는 updatedAt, createdAt, name 중 하나여야 합니다.\"}")
                    }))
    })
    @GetMapping("/page")
    public ResponseEntity<FormationPageResponse> getFormationPage(
            @Parameter(description = "포메이션을 조회할 팀의 ID") @RequestParam Long teamId,
            @Parameter(description = "페이지 번호 (0부터)", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기 (1~50)", example = "10") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "정렬 기준: updatedAt(기본) / createdAt / name") @RequestParam(required = false) String sort,
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {

        UUID ownerId = UUID.fromString(userDetails.getUsername());
        Page<Formation> result = formationService.getFormationPage(ownerId, teamId, sort, page, size);
        return ResponseEntity.ok(new FormationPageResponse(
                toListResponses(result.getContent()), page, size, result.hasNext(), result.getTotalElements()));
    }

    @Operation(summary = "다가오는 경기 조회 (홈 화면)",
            description = "로그인한 사용자의 모든 팀에서 가장 가까운 경기 하나를 조회합니다. "
                    + "경기 일시(`matchAt`)가 **현재 시각 1시간 후 이후**인 포메이션 중 가장 빠른 것입니다. "
                    + "그래서 1시간 안에 시작하는 경기와 진행 중인 경기는 나오지 않고 그다음 경기가 나옵니다. "
                    + "응답은 목록 항목과 같은 형태(thumbnail, filledQuarters 포함)에 `teamId`, `teamName`을 더한 것입니다. "
                    + "해당하는 경기가 없으면 본문 없이 204로 응답합니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "다가오는 경기가 있음"),
            @ApiResponse(responseCode = "204", description = "다가오는 경기가 없음 (본문 없음)", content = @Content)
    })
    @GetMapping("/upcoming")
    public ResponseEntity<FormationUpcomingResponse> getUpcomingFormation(
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {

        UUID ownerId = UUID.fromString(userDetails.getUsername());
        return formationService.getUpcomingFormation(ownerId)
                .map(formation -> {
                    List<Formation> one = List.of(formation);
                    return ResponseEntity.ok(new FormationUpcomingResponse(
                            formation,
                            formationService.getFirstQuarterThumbnails(one).getOrDefault(formation.getFormationId(), List.of()),
                            formationService.getFilledQuarterCounts(one).getOrDefault(formation.getFormationId(), 0)));
                })
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /**
     * 구버전 앱 호환용. 새 코드는 {@code GET /api/formation/page} 를 쓴다.
     * 구버전 앱이 더 이상 쓰이지 않으면(Remote Config 최소 버전을 올린 뒤) 삭제한다.
     */
    @Deprecated
    @Operation(summary = "팀의 포메이션 전체 목록 조회 (사용 중단 예정)",
            description = "구버전 앱 호환용입니다. 새 코드는 `GET /api/formation/page` 를 사용하세요. "
                    + "팀의 모든 포메이션을 한 번에 조회합니다.",
            deprecated = true)
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping
    public ResponseEntity<List<FormationListResponse>> getFormations(
            @Parameter(description = "포메이션을 조회할 팀의 ID") @RequestParam Long teamId,
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails,
            @Parameter(description = "정렬 기준 (예: 'createdAt' - 최신순, 'name' - 이름순)")
            @RequestParam(required = false) String sort) {

        UUID ownerId = UUID.fromString(userDetails.getUsername());
        List<Formation> formations = formationService.getFormationsByOwner(ownerId, teamId, sort);
        return ResponseEntity.ok(toListResponses(formations));
    }

    /** 목록 항목에 썸네일과 작성 쿼터 수를 붙인다. 개수와 상관없이 쿼리 2번으로 끝난다. */
    private List<FormationListResponse> toListResponses(List<Formation> formations) {
        Map<Long, List<FormationThumbnailPoint>> thumbnails = formationService.getFirstQuarterThumbnails(formations);
        Map<Long, Integer> filledQuarters = formationService.getFilledQuarterCounts(formations);
        return formations.stream()
                .map(formation -> new FormationListResponse(
                        formation,
                        thumbnails.getOrDefault(formation.getFormationId(), List.of()),
                        filledQuarters.getOrDefault(formation.getFormationId(), 0)))
                .collect(Collectors.toList());
    }

    @Operation(summary = "단일 포메이션 상세 조회", description = "특정 포메이션의 상세 정보를 조회합니다.")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/{formationId}")
    public ResponseEntity<FormationResponse> getFormation(
            @Parameter(description = "조회할 포메이션의 ID") @PathVariable Long formationId,
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {

        UUID currentUserId = UUID.fromString(userDetails.getUsername());
        return ResponseEntity.ok(formationService.getFormationDetails(formationId, currentUserId));
    }

    @Operation(summary = "포메이션 수정", description = "기존 포메이션의 정보를 수정합니다. 쿼터별 심판 이름은 50자 이하입니다. "
            + "검증에 실패하면 기존 배치와 심판 정보는 그대로 유지됩니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공. 본문은 포메이션 ID입니다.",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = "12"))),
            @ApiResponse(responseCode = "400", description = "수정 실패. 이유를 message로 알려 줍니다. "
                    + "이름 길이 초과, 심판 이름 50자 초과, 팀 소속이 아닌 선수, 같은 쿼터 중복 배치, 권한 없음, 존재하지 않는 포메이션",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "존재하지 않는 포메이션",
                                    value = "{\"status\": 400, \"message\": \"존재하지 않는 포메이션 ID입니다.\"}"),
                            @ExampleObject(name = "같은 쿼터 중복 배치",
                                    value = "{\"status\": 400, \"message\": \"같은 쿼터에 같은 선수를 두 번 배치할 수 없습니다: 1쿼터, 선수 ID 12\"}")
                    }))
    })
    @PutMapping("/{formationId}")
    public ResponseEntity<Long> updateFormation(
            @Parameter(description = "수정할 포메이션의 ID") @PathVariable Long formationId,
            @RequestBody FormationCreateRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {

        UUID currentUserId = UUID.fromString(userDetails.getUsername());
        Formation formation = formationService.updateFormation(formationId, request, currentUserId);
        return ResponseEntity.ok(formation.getFormationId());
    }

    @Operation(summary = "포메이션 삭제 (하나 또는 여러 개)",
            description = "포메이션을 한 번에 최대 " + DeleteIds.MAX_SIZE + "개까지 삭제합니다. "
                    + "ID가 하나여도 이 API를 씁니다. 예: `?ids=5` 또는 `?ids=5,7,9` (`?ids=5&ids=7`도 가능). "
                    + "하나라도 없거나 내 팀의 포메이션이 아니면 아무것도 삭제하지 않고 400으로 응답합니다. "
                    + "배치와 심판 정보도 함께 삭제됩니다.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "삭제 성공"),
            @ApiResponse(responseCode = "400", description = "삭제 실패. 아무것도 삭제되지 않았습니다.",
                    content = @Content(mediaType = "application/json", examples = {
                            @ExampleObject(name = "없거나 권한 없는 ID 포함",
                                    value = "{\"status\": 400, \"message\": \"존재하지 않거나 삭제할 권한이 없는 포메이션이 있습니다: [7]\"}"),
                            @ExampleObject(name = "ID 없음",
                                    value = "{\"status\": 400, \"message\": \"삭제할 ID를 하나 이상 보내 주세요.\"}"),
                            @ExampleObject(name = "개수 초과",
                                    value = "{\"status\": 400, \"message\": \"한 번에 최대 100개까지 삭제할 수 있습니다.\"}")
                    }))
    })
    @DeleteMapping
    public ResponseEntity<Void> deleteFormations(
            @Parameter(description = "삭제할 포메이션 ID 목록", example = "5,7,9") @RequestParam(required = false) List<Long> ids,
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {

        UUID currentUserId = UUID.fromString(userDetails.getUsername());
        formationService.deleteFormations(ids, currentUserId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 구버전 앱 호환용. 새 코드는 {@code DELETE /api/formation?ids=} 를 쓴다.
     * 구버전 앱이 더 이상 쓰이지 않으면(Remote Config 최소 버전을 올린 뒤) 삭제한다.
     */
    @Deprecated
    @Operation(summary = "포메이션 단건 삭제 (사용 중단 예정)",
            description = "구버전 앱 호환용입니다. 새 코드는 `DELETE /api/formation?ids=` 를 사용하세요.",
            deprecated = true)
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/{formationId}")
    public ResponseEntity<Void> deleteFormation(
            @Parameter(description = "삭제할 포메이션의 ID") @PathVariable Long formationId,
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails userDetails) {

        UUID currentUserId = UUID.fromString(userDetails.getUsername());
        formationService.deleteFormation(formationId, currentUserId);
        return ResponseEntity.noContent().build();
    }
}
