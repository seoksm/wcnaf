package com.winitech.wJira.domain.issueLink;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.UUID;

public class IssueLinkInfo {

    private IssueLinkInfo() {
    }

    public enum Direction {
        /** 이 이슈가 링크를 건 쪽(바깥쪽 문구) */
        OUTWARD,
        /** 상대가 링크를 건 쪽(안쪽 문구) */
        INWARD
    }

    @Getter
    @Builder
    public static class LinkType {
        private final UUID linkTypeId;
        private final String name;
        private final String outward;
        private final String inward;
    }

    /** 상대 이슈. 내가 역할이 없는 프로젝트의 이슈면 키만 보인다(visible = false) */
    @Getter
    @Builder
    public static class LinkedIssue {
        private final UUID linkId;
        private final Direction direction;
        private final String issueKey;
        private final boolean visible;
        private final String summary;
        private final String issueType;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final ProjectInfo.User assignee;
    }

    /** 링크 유형·방향별 묶음(예: "차단함") - 유형 순서, 바깥쪽 먼저 */
    @Getter
    @Builder
    public static class LinkGroup {
        private final UUID linkTypeId;
        private final Direction direction;
        private final String label;
        private final List<LinkedIssue> issues;
    }

    @Getter
    @Builder
    public static class WebLink {
        private final UUID webLinkId;
        private final String url;
        private final String title;
    }

    @Getter
    @Builder
    public static class Links {
        private final List<LinkGroup> groups;
        private final List<WebLink> webLinks;
        /** 링크 추가·해제 - 관리자·멤버 */
        private final boolean canEdit;
    }

    /** 링크 대상 후보 */
    @Getter
    @Builder
    public static class Candidate {
        private final String issueKey;
        private final String summary;
        private final String issueType;
    }

    /** 조회 행 - 이 이슈와 링크로 이어진 이슈 */
    public record LinkRow(UUID linkId, UUID linkTypeId, boolean outward, String issueKey, boolean visible, String summary,
                          String issueType, String statusName, WorkflowStatus.Category statusCategory, ProjectInfo.User assignee) {
    }
}
