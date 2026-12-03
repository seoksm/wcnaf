package com.winitech.wJira.domain.issueLink;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

public class IssueLinkCommand {

    private IssueLinkCommand() {
    }

    /** 링크 추가 - OUTWARD면 "이 이슈 차단함 상대", INWARD면 "이 이슈 차단됨 상대" */
    @Getter
    @Builder
    public static class AddCommand {
        private final UUID linkTypeId;
        private final IssueLinkInfo.Direction direction;
        private final String targetIssueKey;
    }

    @Getter
    @Builder
    public static class WebLinkCommand {
        private final String url;
        private final String title;
    }
}
