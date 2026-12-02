package com.winitech.wJira.domain.project;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class ProjectInfo {

    private ProjectInfo() {
    }

    @Getter
    @RequiredArgsConstructor
    public static class Key {
        private final UUID projectId;
        private final String projectKey;
    }

    @Getter
    @RequiredArgsConstructor
    public static class Version {
        private final Long version;
        private final OffsetDateTime updatedAt;
    }

    @Getter
    @Builder
    public static class Availability {
        private final Boolean projectKeyAvailable;
        private final String projectKeyMessage;
        private final Boolean nameAvailable;
        private final String nameMessage;
    }

    /** 사용자 사본(common_user) 요약. 사본에 없으면 이름이 비어 있다 */
    @Getter
    @Builder
    public static class User {
        private final UUID userId;
        private final String name;
        private final String departmentName;
        private final boolean deactivated;
    }

    @Getter
    @Builder
    public static class Detail {
        private final UUID projectId;
        private final String projectKey;
        private final String name;
        private final String description;
        private final String iconColor;
        private final Project.Template template;
        private final User lead;
        private final boolean leadDeactivated;
        private final Project.DefaultAssigneeType defaultAssigneeType;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Project.Status status;
        private final ProjectMember.Role myRole;
        private final boolean favorite;
        /** 켜진 2차 기능(PAD-07). 화면이 메뉴 본문·입력 칸을 보일지 정한다 */
        private final List<ProjectFeature> enabledFeatures;
        private final Long version;
        private final OffsetDateTime createdAt;
        private final OffsetDateTime updatedAt;
    }

    /** 프로젝트 목록·최근 프로젝트 한 행 */
    @Getter
    @Builder
    public static class ListItem {
        private final UUID projectId;
        private final String projectKey;
        private final String name;
        private final String iconColor;
        private final Project.Template template;
        private final User lead;
        private final Project.Status status;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final ProjectMember.Role myRole;
        private final boolean favorite;
        private final int unresolvedIssueCount;
        private final int totalIssueCount;
        private final int assignedToMeCount;
        private final OffsetDateTime lastVisitedAt;
    }
}
