package com.winitech.wJira.domain.sprint;

import com.winitech.common.exception.IllegalStatusException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

/** 진행 중인 스프린트가 있으면 백로그·스프린트를 끌 수 없다(SCR-PAD-07 화면 B) */
@Component
@RequiredArgsConstructor
public class SprintFeatureGuard implements ProjectFeatureGuard {

    private final SprintReader sprintReader;

    @Override
    public void checkDisable(Project project, ProjectFeature feature) {
        if (feature != ProjectFeature.SPRINT) {
            return;
        }
        sprintReader.findActive(project.getId()).ifPresent(active -> {
            throw new IllegalStatusException("진행 중인 스프린트(" + active.getName() + period(active)
                    + ")가 있어 백로그·스프린트를 끌 수 없습니다. 스프린트를 완료한 뒤 다시 시도하세요.");
        });
    }

    private static String period(Sprint sprint) {
        OffsetDateTime start = sprint.getStartAt();
        OffsetDateTime end = sprint.getEndAt();
        return start == null || end == null ? "" : ", " + start.toLocalDate() + " ~ " + end.toLocalDate();
    }
}
