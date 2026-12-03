package com.winitech.wJira.domain.component;

import com.winitech.wJira.domain.project.ProjectInfo;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.UUID;

public class ComponentInfo {

    private ComponentInfo() {
    }

    @Getter
    @Builder
    public static class Item {
        private final UUID componentId;
        private final String name;
        private final String description;
        private final ProjectInfo.User lead;
        private final ProjectComponent.DefaultAssignee defaultAssignee;
        /** 이 구성요소가 지정된 이슈 수(삭제 제외) */
        private final int issueCount;
        private final Long version;
    }

    /** 구성요소 탭(PAD-05 화면 A) - 이름순 목록과 구성요소 없는 이슈 수(에픽 수 포함) */
    @Getter
    @Builder
    public static class Overview {
        private final List<Item> components;
        private final int noComponentIssueCount;
        private final int noComponentEpicCount;
    }

    /** 이슈 상세의 구성요소 칸 값(지정한 순서) */
    @Getter
    @Builder
    public static class IssueComponent {
        private final UUID componentId;
        private final String name;
    }
}
