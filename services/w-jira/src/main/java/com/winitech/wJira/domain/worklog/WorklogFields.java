package com.winitech.wJira.domain.worklog;

import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;

/**
 * 시간 추적 칸 규칙(SCR-ISS-03 2차 필드, ISS-05). 이슈 서비스(최초·남은 예상 수정·상세)와 작업 로그 서비스가 쓴다.
 * 시간 추적 기능을 켠 프로젝트에서만 바꿀 수 있다(끈 뒤에도 값·로그는 남는다, PAD-07).
 */
@Component
@RequiredArgsConstructor
public class WorklogFields {

    public static final String ORIGINAL_FIELD = "originalEstimate";
    public static final String REMAINING_FIELD = "remainingEstimate";
    public static final String SPENT_FIELD = "timeSpent";

    private final ProjectFeatureReader projectFeatureReader;
    private final WorklogRepositoryPort worklogRepository;

    public boolean isEnabled(UUID projectId) {
        return projectFeatureReader.isEnabled(projectId, ProjectFeature.TIME_TRACKING);
    }

    public void requireEnabled(UUID projectId) {
        if (!isEnabled(projectId)) {
            throw new IllegalStatusException("이 프로젝트에서 사용하지 않는 기능입니다(시간 추적).");
        }
    }

    public int spentMinutes(UUID issueId) {
        return worklogRepository.sumMinutes(issueId);
    }

    /** 0 이상 52w 이하. null은 비우기 */
    public static Integer validateEstimate(Integer minutes) {
        if (minutes != null && (minutes < 0 || minutes > WorkDuration.MAX_MINUTES)) {
            throw new InvalidParamException("예상 시간은 0~52w 사이로 입력하세요(예: 3d, 1d 4h).");
        }
        return minutes;
    }

    /** "최초 예상: 2d → 3d" 같은 시간 필드 이력. 값이 같으면 null */
    public static IssueHistory history(UUID issueId, UUID actor, String field, Integer before, Integer after) {
        if (Objects.equals(before, after)) {
            return null;
        }
        return IssueHistory.builder()
                .issueId(issueId)
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(field)
                .beforeValue(before == null ? null : before.toString())
                .afterValue(after == null ? null : after.toString())
                .beforeDisplay(WorkDuration.format(before))
                .afterDisplay(WorkDuration.format(after))
                .build();
    }
}
