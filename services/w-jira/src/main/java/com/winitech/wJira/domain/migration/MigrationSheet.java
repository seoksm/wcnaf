package com.winitech.wJira.domain.migration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** 이관 파일 종류. 프로젝트를 먼저 반영해야 같은 이관의 멤버 행이 새 프로젝트를 찾을 수 있다(선언 순서 = 반영 순서) */
@Getter
@RequiredArgsConstructor
public enum MigrationSheet {
    PROJECT("프로젝트"),
    MEMBER("프로젝트 멤버");

    private final String label;

    public List<MigrationField> fields() {
        return Arrays.stream(MigrationField.values())
                .filter(field -> field.getSheet() == this)
                .collect(Collectors.toList());
    }
}
