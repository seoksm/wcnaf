package com.winitech.wJira.domain.project;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDate;
import java.util.UUID;

public class ProjectCommand {

    private ProjectCommand() {
    }

    @Getter
    @Builder
    @ToString
    public static class RegisterCommand {
        private final Project.Template template;
        private final String name;
        private final String projectKey;
        private final UUID leadUserId;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Project.DefaultAssigneeType defaultAssigneeType;
        private final String description;
    }

    /** null인 칸은 바꾸지 않는다. 기간은 시작·종료를 함께 넣거나 clearPeriod=true로 비운다 */
    @Getter
    @Builder
    @ToString
    public static class ModifyCommand {
        private final Long version;
        private final String name;
        private final String iconColor;
        private final UUID leadUserId;
        private final Project.DefaultAssigneeType defaultAssigneeType;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Boolean clearPeriod;
        private final Project.Status status;
        private final String description;
    }

    /** status가 null이면 진행·종료 모두 */
    @Getter
    @Builder
    @ToString
    public static class SearchCondition {
        private final String keyword;
        private final Project.Template template;
        private final UUID leadUserId;
        private final ProjectMember.Role myRole;
        private final boolean editableOnly;
        private final Project.Status status;
    }
}
