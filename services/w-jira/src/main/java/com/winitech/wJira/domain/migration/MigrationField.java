package com.winitech.wJira.domain.migration;

import lombok.Getter;

import java.util.List;

/**
 * 이관 파일의 열(SCR-ADM-02 "파일 항목"). 양식의 열 이름·설명·예시와 업로드 파일의 머리글 대조에 같이 쓴다.
 * 머리글은 공백·'*'를 빼고 대소문자 없이 비교하며, 다른 이름(aliases)도 받는다.
 */
@Getter
public enum MigrationField {
    PROJECT_KEY(MigrationSheet.PROJECT, "프로젝트 키", true,
            "영문 대문자로 시작하는 대문자·숫자 2~10자. 이관의 기준 키이며 만든 뒤에는 바꿀 수 없다", "ERP", "키"),
    PROJECT_NAME(MigrationSheet.PROJECT, "이름", true,
            "2~80자. 다른 프로젝트와 겹치면 안 된다(공백·대소문자 무시)", "전사 ERP 고도화", "프로젝트 이름", "프로젝트명"),
    LEAD(MigrationSheet.PROJECT, "리드(사용자 ID)", true,
            "시스템서비스 로그인 ID. 사용자 사본에 있는 사용 중인 계정이어야 하고, 관리자로 등록된다", "hong.gd", "리드", "리드 사용자 ID"),
    TEMPLATE(MigrationSheet.PROJECT, "템플릿", false,
            "칸반·버그 추적·업무용. 비우면 칸반. 이미 있는 프로젝트를 갱신할 때는 무시한다", "칸반"),
    START_DATE(MigrationSheet.PROJECT, "시작일", false,
            "YYYY-MM-DD. 종료일과 함께 넣거나 둘 다 비운다", "2026-01-02", "기간 시작", "기간(시작)"),
    END_DATE(MigrationSheet.PROJECT, "종료일", false,
            "YYYY-MM-DD. 시작일보다 빠르면 안 된다", "2026-12-31", "기간 종료", "기간(종료)"),
    DESCRIPTION(MigrationSheet.PROJECT, "설명", false,
            "2,000자 이내", "ERP 2단계 고도화 프로젝트"),

    MEMBER_PROJECT_KEY(MigrationSheet.MEMBER, "프로젝트 키", true,
            "시스템이나 같은 이관의 프로젝트 파일에 있는 키", "ERP", "키"),
    USER_ID(MigrationSheet.MEMBER, "사용자 ID", true,
            "시스템서비스 로그인 ID. 사용자 사본에 있는 사용 중인 계정", "kim.cs"),
    ROLE(MigrationSheet.MEMBER, "역할", true,
            "관리자·멤버·뷰어. 프로젝트 리드는 뷰어가 될 수 없다", "멤버"),
    ALLOCATION_START(MigrationSheet.MEMBER, "투입 시작일", false,
            "YYYY-MM-DD. 투입 종료일·투입률과 함께 넣거나 모두 비운다", "2026-01-02", "투입시작일"),
    ALLOCATION_END(MigrationSheet.MEMBER, "투입 종료일", false,
            "YYYY-MM-DD. 투입 시작일보다 빠르면 안 된다", "2026-06-30", "투입종료일"),
    ALLOCATION_RATE(MigrationSheet.MEMBER, "투입률(%)", false,
            "1~100 정수. 겹치는 기간 합계가 100%를 넘으면 결과 리포트에 경고로 남긴다", "50", "투입률");

    private final MigrationSheet sheet;
    private final String label;
    private final boolean required;
    private final String guide;
    private final String example;
    private final List<String> aliases;

    MigrationField(MigrationSheet sheet, String label, boolean required, String guide, String example, String... aliases) {
        this.sheet = sheet;
        this.label = label;
        this.required = required;
        this.guide = guide;
        this.example = example;
        this.aliases = List.of(aliases);
    }

    /** 양식 머리글. 필수 열은 '*'를 붙인다 */
    public String headerText() {
        return required ? label + "*" : label;
    }

    public boolean matchesHeader(String header) {
        String normalized = normalize(header);
        if (normalized.isEmpty()) {
            return false;
        }
        return normalize(label).equals(normalized) || aliases.stream().anyMatch(alias -> normalize(alias).equals(normalized));
    }

    static String normalize(String header) {
        return header == null ? "" : header.replaceAll("[\\s*]", "").toLowerCase();
    }
}
