package com.lineupmaker.team.service;

import com.lineupmaker.team.entity.Team;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 팀 권한 규칙. 팀·선수·포메이션 서비스는 팀 주인을 직접 비교하지 않고 여기에 묻는다.
 *
 * <p>지금은 세 권한 모두 "팀 주인"이다. 권한 규칙이 바뀌면(예: 팀 공유로 멤버·역할이 생기면) 이 클래스와,
 * 같은 조건을 JPQL로 쓰는 아래 쿼리를 함께 바꾼다.
 * <ul>
 *   <li>{@code TeamRepository.findByOwner_UserId}, {@code countByOwnerUserId}: 내 팀 목록·개수</li>
 *   <li>{@code PlayerRepository.findByTeamIdOwnedBy}: 선수 목록 (canView)</li>
 *   <li>{@code PlayerRepository.findIdsInTeamOwnedBy}: 선수 일괄 삭제 (canEdit)</li>
 *   <li>{@code FormationRepository.findIdsOwnedBy}: 포메이션 일괄 삭제 (canEdit)</li>
 *   <li>{@code FormationRepository.findUpcoming}: 다가오는 경기 (canView)</li>
 *   <li>{@code FormationRepository.findByUser_UserIdAndTeam_TeamId}, {@code findPageOrderByMatchAt}: 포메이션 목록. 팀이 아니라 "내가 만든" 포메이션으로
 *       조회한다. 지금은 팀 주인만 포메이션을 만들 수 있어 결과가 같지만, 여러 사람이 한 팀을 쓰면 팀 기준으로 바꿔야 한다.</li>
 * </ul>
 */
@Component
public class TeamAccess {

    /** 팀과 그 선수·포메이션을 볼 수 있는가. */
    public boolean canView(Team team, UUID userId) {
        return isOwner(team, userId);
    }

    /** 선수·포메이션을 만들고 고치고 지울 수 있는가. */
    public boolean canEdit(Team team, UUID userId) {
        return isOwner(team, userId);
    }

    /** 팀 자체(이름 변경·삭제)를 관리할 수 있는가. */
    public boolean canManage(Team team, UUID userId) {
        return isOwner(team, userId);
    }

    private static boolean isOwner(Team team, UUID userId) {
        return team.getOwner().getUserId().equals(userId);
    }
}
