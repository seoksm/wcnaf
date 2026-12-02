package com.winitech.wJira.domain.migration;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectTemplateDefinition;
import com.winitech.wJira.domain.projectMember.ProjectMember;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Arrays;
import java.util.Locale;

/**
 * 셀 문자열을 값으로 바꾼다. 검증(MigrationValidator)과 반영(MigrationApplier)이 같은 규칙을 쓰도록 모았다.
 * 바꿀 수 없으면 사유를 담은 IllegalArgumentException을 던진다.
 */
final class MigrationValues {

    static final String DATE_MESSAGE = "날짜 형식이 올바르지 않습니다(예: 2026-12-01).";
    static final String TEMPLATE_MESSAGE = "칸반·버그 추적·업무용 중 하나여야 합니다.";
    static final String ROLE_MESSAGE = "관리자·멤버·뷰어 중 하나여야 합니다.";
    static final String RATE_MESSAGE = "1~100 사이 정수여야 합니다.";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-M-d").withResolverStyle(ResolverStyle.STRICT);

    private MigrationValues() {
    }

    /** 2026-12-01, 2026.12.01, 2026/12/01, 20261201을 받는다. 빈 값은 null */
    static LocalDate date(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim().replace('.', '-').replace('/', '-');
        if (text.endsWith("-")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.matches("\\d{8}")) {
            text = text.substring(0, 4) + "-" + text.substring(4, 6) + "-" + text.substring(6);
        }
        try {
            return LocalDate.parse(text, DATE);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(DATE_MESSAGE);
        }
    }

    /** 표시명(칸반·버그 추적·업무용, 공백 무시) 또는 코드(KANBAN 등). 빈 값은 칸반 */
    static Project.Template template(String raw) {
        if (raw == null || raw.isBlank()) {
            return Project.Template.KANBAN;
        }
        String text = compact(raw);
        return Arrays.stream(ProjectTemplateDefinition.values())
                .filter(definition -> compact(definition.getDisplayName()).equals(text)
                        || definition.getTemplate().name().equalsIgnoreCase(text))
                .map(ProjectTemplateDefinition::getTemplate)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(TEMPLATE_MESSAGE));
    }

    /** 관리자·멤버·뷰어 또는 ADMIN·MEMBER·VIEWER */
    static ProjectMember.Role role(String raw) {
        String text = raw == null ? "" : compact(raw);
        return Arrays.stream(ProjectMember.Role.values())
                .filter(role -> role.getDescription().equals(text) || role.name().equalsIgnoreCase(text))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(ROLE_MESSAGE));
    }

    /** "50", "50%" 모두 받는다. 빈 값은 null */
    static Integer rate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim();
        if (text.endsWith("%")) {
            text = text.substring(0, text.length() - 1).trim();
        }
        if (!text.matches("\\d{1,3}")) {
            throw new IllegalArgumentException(RATE_MESSAGE);
        }
        int rate = Integer.parseInt(text);
        if (rate < 1 || rate > 100) {
            throw new IllegalArgumentException(RATE_MESSAGE);
        }
        return rate;
    }

    /** 프로젝트 이름 중복 비교 기준. DB 유일 인덱스 lower(btrim(name))와 같다 */
    static String normalizeName(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    private static String compact(String text) {
        return text.replaceAll("\\s", "");
    }
}
