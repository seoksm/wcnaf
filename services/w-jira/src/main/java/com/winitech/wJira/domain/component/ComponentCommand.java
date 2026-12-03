package com.winitech.wJira.domain.component;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

public class ComponentCommand {

    private ComponentCommand() {
    }

    /** 만들기·편집 다이얼로그 폼 전체(PAD-05 화면 B). version은 편집에서 필수 */
    @Getter
    @Builder
    public static class FormCommand {
        private final Long version;
        private final String name;
        private final String description;
        private final UUID leadUserId;
        private final ProjectComponent.DefaultAssignee defaultAssignee;
    }
}
