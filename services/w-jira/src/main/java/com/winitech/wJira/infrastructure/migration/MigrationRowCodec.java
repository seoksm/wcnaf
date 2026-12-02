package com.winitech.wJira.infrastructure.migration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.domain.migration.MigrationField;
import com.winitech.wJira.domain.migration.MigrationRow;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** migration_run_row.row_data(JSON, 열 코드 → 셀 문자열) 변환 */
final class MigrationRowCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<LinkedHashMap<String, String>> MAP_TYPE = new TypeReference<>() {
    };

    private MigrationRowCodec() {
    }

    static String encode(MigrationRow row) {
        Map<String, String> data = new LinkedHashMap<>();
        row.getValues().forEach((field, value) -> data.put(field.name(), value));
        try {
            return MAPPER.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("이관 행을 저장할 수 없습니다.", e);
        }
    }

    static Map<MigrationField, String> decode(String json) {
        Map<MigrationField, String> values = new EnumMap<>(MigrationField.class);
        if (json == null || json.isBlank()) {
            return values;
        }
        try {
            MAPPER.readValue(json, MAP_TYPE).forEach((name, value) -> {
                try {
                    values.put(MigrationField.valueOf(name), value);
                } catch (IllegalArgumentException ignored) {
                    // 열 정의가 바뀌어 없어진 열은 버린다
                }
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("저장한 이관 행을 읽을 수 없습니다.", e);
        }
        return values;
    }
}
