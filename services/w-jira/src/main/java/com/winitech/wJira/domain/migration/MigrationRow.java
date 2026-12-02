package com.winitech.wJira.domain.migration;

import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 이관 파일의 데이터 행 1개. 값은 셀을 문자열로 읽어 앞뒤 공백을 지운 것이다(빈 셀은 "").
 * 검증하면 계획(planned)과 오류가 붙고, 실행하면 결과가 붙는다. rowNo는 사용자가 파일에서 보는 행 번호다.
 */
@Getter
public class MigrationRow {

    private final UUID rowId;
    private final MigrationSheet sheet;
    private final int rowNo;
    private final Map<MigrationField, String> values;
    private Action planned;
    private final List<MigrationInfo.Error> errors = new ArrayList<>();
    private final Result result;
    private final String resultMessage;

    /** 검증 결과(실행 전 계획) */
    @Getter
    @RequiredArgsConstructor
    public enum Action {
        CREATE("등록 예정"),
        UPDATE("갱신 예정"),
        SKIP("건너뜀 예정"),
        ERROR("오류");
        private final String description;
    }

    /** 실행 결과 */
    @Getter
    @RequiredArgsConstructor
    public enum Result {
        CREATED("등록"),
        UPDATED("갱신"),
        SKIPPED("건너뜀"),
        FAILED("실패");
        private final String description;
    }

    public MigrationRow(@NonNull MigrationSheet sheet, int rowNo, Map<MigrationField, String> values) {
        this(null, sheet, rowNo, values, null, null, null);
    }

    /** 저장한 행을 다시 읽을 때 */
    public MigrationRow(UUID rowId, @NonNull MigrationSheet sheet, int rowNo, Map<MigrationField, String> values,
                        Action planned, Result result, String resultMessage) {
        this.rowId = rowId;
        this.sheet = sheet;
        this.rowNo = rowNo;
        EnumMap<MigrationField, String> copy = new EnumMap<>(MigrationField.class);
        if (values != null) {
            values.forEach((field, value) -> copy.put(field, value == null ? "" : value.trim()));
        }
        this.values = Collections.unmodifiableMap(copy);
        this.planned = planned;
        this.result = result;
        this.resultMessage = resultMessage;
    }

    public String value(MigrationField field) {
        return Objects.toString(values.get(field), "");
    }

    public boolean isBlank(MigrationField field) {
        return value(field).isEmpty();
    }

    public void addError(MigrationField field, String value, String reason) {
        errors.add(MigrationInfo.Error.builder()
                .sheet(sheet)
                .rowNo(rowNo)
                .field(field == null ? null : field.getLabel())
                .value(value)
                .reason(reason)
                .build());
    }

    /** 오류 항목명이 열 하나로 정해지지 않을 때(예: "투입 기간") */
    public void addError(String fieldLabel, String value, String reason) {
        errors.add(MigrationInfo.Error.builder()
                .sheet(sheet)
                .rowNo(rowNo)
                .field(fieldLabel)
                .value(value)
                .reason(reason)
                .build());
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /** 오류가 있으면 계획과 상관없이 ERROR다 */
    public void plan(Action action) {
        this.planned = hasErrors() ? Action.ERROR : action;
    }
}
