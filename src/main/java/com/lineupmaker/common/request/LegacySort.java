package com.lineupmaker.common.request;

import org.springframework.data.domain.Sort;
import org.springframework.util.StringUtils;

/**
 * 구버전 앱용 포메이션 전체 목록(GET /api/formation, 사용 중단 예정)이 쓰는 sort 값. 그 API를 지울 때 함께 지운다.
 * createdAt이면 최근 생성순, name이면 이름순이고, 없거나 그 밖의 값이면 정렬하지 않는다 (오류로 보지 않는다).
 */
public final class LegacySort {

    private LegacySort() {
    }

    public static Sort of(String sort) {
        if (StringUtils.hasText(sort)) {
            if ("createdAt".equalsIgnoreCase(sort)) {
                return Sort.by(Sort.Direction.DESC, "createdAt");
            }
            if ("name".equalsIgnoreCase(sort)) {
                return Sort.by(Sort.Direction.ASC, "name");
            }
        }
        return Sort.unsorted();
    }
}
