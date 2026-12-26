package com.lineupmaker.common.request;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 일괄 삭제 API(?ids=1,2,3)로 받은 ID 목록을 검사하고 중복을 없앤다.
 * ID가 하나여도, 여러 개여도 같은 규칙으로 처리한다.
 */
public final class DeleteIds {

    /** 한 번에 삭제할 수 있는 최대 개수. 팀당 포메이션 한도(100개)와 같다. */
    public static final int MAX_SIZE = 100;

    private DeleteIds() {
    }

    /**
     * 빈 항목(예: {@code ?ids=1,2,} 의 끝 쉼표)은 Spring이 null로 넘기므로 무시하고, 중복은 하나로 합친다.
     */
    public static Set<Long> normalize(List<Long> ids) {
        Set<Long> unique = new LinkedHashSet<>();
        if (ids != null) {
            ids.stream().filter(Objects::nonNull).forEach(unique::add);
        }
        if (unique.isEmpty()) {
            throw new IllegalArgumentException("삭제할 ID를 하나 이상 보내 주세요.");
        }
        if (unique.size() > MAX_SIZE) {
            throw new IllegalArgumentException("한 번에 최대 " + MAX_SIZE + "개까지 삭제할 수 있습니다.");
        }
        return unique;
    }

    /** 요청한 ID 중 삭제할 수 없는 것(없거나 권한이 없는 것)을 오류 메시지용으로 골라낸다. */
    public static List<Long> missing(Set<Long> requested, Collection<Long> allowed) {
        Set<Long> allowedSet = Set.copyOf(allowed);
        return requested.stream().filter(id -> !allowedSet.contains(id)).toList();
    }
}
