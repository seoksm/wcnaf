package com.winitech.wJira.infrastructure.projectMember;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * project_member_history.before_value·after_value(JSON, ProjectMember.snapshot())를 읽는다.
 * 이력은 고치지 않는 기록이라 형식이 어긋난 값이 있어도 화면을 막지 않고 읽을 수 있는 칸만 채운다.
 */
@Slf4j
final class MemberSnapshotParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private MemberSnapshotParser() {
    }

    static ProjectMemberInfo.Snapshot parse(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(json);
            return ProjectMemberInfo.Snapshot.builder()
                    .role(role(node.path("role").asText(null)))
                    .startDate(date(node.path("startDate").asText(null)))
                    .endDate(date(node.path("endDate").asText(null)))
                    .allocationRate(node.hasNonNull("allocationRate") ? node.get("allocationRate").asInt() : null)
                    .build();
        } catch (JsonProcessingException e) {
            log.warn("멤버 이력 스냅샷을 읽지 못했습니다: {}", json);
            return null;
        }
    }

    private static ProjectMember.Role role(String value) {
        if (value == null) {
            return null;
        }
        try {
            return ProjectMember.Role.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static LocalDate date(String value) {
        if (value == null || value.isBlank() || "null".equals(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
