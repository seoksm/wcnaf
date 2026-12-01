package com.winitech.wJira.domain.project;

import com.winitech.common.exception.InvalidParamException;

import java.util.List;
import java.util.Locale;

/**
 * 프로젝트 아이콘 배경색 - 기본 색 8개 중 하나(C-12). 아이콘 글자는 프로젝트 키다.
 * 프론트엔드 entities/project 의 PROJECT_ICON_COLORS 와 같은 값이어야 한다.
 */
public final class ProjectIconColor {

    public static final List<String> COLORS = List.of(
            "#00407F", // 남색(기본 브랜드색)
            "#2563EB", // 파랑
            "#0891B2", // 청록
            "#059669", // 초록
            "#CA8A04", // 황토
            "#EA580C", // 주황
            "#DC2626", // 빨강
            "#7C3AED"  // 보라
    );

    private ProjectIconColor() {
    }

    /** 새 프로젝트의 기본색. 목록에서 프로젝트끼리 구분되도록 키로 고른다(같은 키는 항상 같은 색) */
    public static String defaultFor(String projectKey) {
        return COLORS.get(Math.floorMod(projectKey.hashCode(), COLORS.size()));
    }

    public static void validate(String color) {
        if (color == null || !COLORS.contains(color.toUpperCase(Locale.ROOT))) {
            throw new InvalidParamException("아이콘 색은 기본 색 " + COLORS.size() + "개 중에서 고르세요.");
        }
    }
}
