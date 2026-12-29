package com.lineupmaker.team.service;

import com.lineupmaker.common.request.TextInput;
import com.lineupmaker.team.dto.TeamCreateRequest;
import com.lineupmaker.team.dto.TeamUpdateRequest;
import com.lineupmaker.team.entity.Team;
import com.lineupmaker.team.repository.TeamRepository;
import com.lineupmaker.user.entity.Users;
import com.lineupmaker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeamService {

    // 2026-12: 3 → 2로 줄임. 이미 3개를 가진 사용자는 기존 팀을 그대로 쓰고, 새 팀 생성만 막힌다.
    public static final int MAX_TEAMS_PER_USER = 2;
    // DB 컬럼 team.name VARCHAR(100)과 같은 길이
    static final int MAX_NAME_LENGTH = 100;

    /**
     * 새 팀을 만들 수 있는지 확인한다. 제한은 생성할 때만 검사하므로 기존 팀의 조회·수정에는 영향이 없다.
     * 제한이 줄기 전에 이미 더 많은 팀을 만든 사용자에게는 현재 개수를 함께 알려 준다.
     */
    static void checkTeamLimit(long currentTeamCount) {
        if (currentTeamCount < MAX_TEAMS_PER_USER) {
            return;
        }
        String message = "팀은 최대 " + MAX_TEAMS_PER_USER + "개까지 생성할 수 있습니다.";
        if (currentTeamCount > MAX_TEAMS_PER_USER) {
            message += " (현재 " + currentTeamCount + "개 보유 중)";
        }
        throw new IllegalStateException(message);
    }

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final TeamAccess teamAccess;

    @Transactional
    public Team createTeam(TeamCreateRequest request, UUID ownerId) {

        TextInput.require(request.getName(), "팀 이름", MAX_NAME_LENGTH);
        checkTeamLimit(teamRepository.countByOwnerUserId(ownerId));

        Users owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UsernameNotFoundException("팀 소유자를 찾을 수 없습니다."));

        Team newTeam = Team.builder()
                .owner(owner)
                .name(request.getName())
                .build();

        return teamRepository.save(newTeam);
    }

    public List<Team> getTeamsByOwner(UUID ownerId, String sort) {
        Sort sorting = Sort.unsorted();
        if (StringUtils.hasText(sort)) {
            if ("createdAt".equalsIgnoreCase(sort)) {
                sorting = Sort.by(Sort.Direction.DESC, "createdAt");
            } else if ("name".equalsIgnoreCase(sort)) {
                sorting = Sort.by(Sort.Direction.ASC, "name");
            }
        }
        return teamRepository.findByOwner_UserId(ownerId, sorting);
    }

    @Transactional
    public Team updateTeam(Long teamId, TeamUpdateRequest request, UUID ownerId) {

        Team teamToUpdate = teamRepository.findByIdWithUser(teamId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 팀 ID입니다: " + teamId));

        if (!teamAccess.canManage(teamToUpdate, ownerId)) {
            throw new AccessDeniedException("팀을 수정할 권한이 없습니다. (소유자만 가능)");
        }

        TextInput.require(request.newName(), "팀 이름", MAX_NAME_LENGTH);
        teamToUpdate.updateName(request.newName());

        return teamRepository.save(teamToUpdate);
    }

    @Transactional
    public void deleteTeam(Long teamId, UUID ownerId) {

        Team teamToDelete = teamRepository.findByIdWithUser(teamId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 팀 ID입니다: " + teamId));

        if (!teamAccess.canManage(teamToDelete, ownerId)) {
            throw new AccessDeniedException("팀을 수정할 권한이 없습니다. (소유자만 가능)");
        }

        teamRepository.deleteById(teamId);
    }
}
