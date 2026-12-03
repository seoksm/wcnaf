package com.winitech.wJira.domain.issue;

import com.winitech.common.exception.InvalidParamException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 레이블(SCR-ISS-01·03 2차 필드) - 자유 입력, 공백 없이 50자, 이슈당 20개.
 * 같은 이슈 안에서는 대소문자를 무시하고 한 번만 둔다(처음 입력한 표기를 남긴다). 순서는 입력한 순서다.
 */
public final class IssueLabels {

    public static final String FIELD = "labels";
    public static final int MAX_PER_ISSUE = 20;
    public static final int LENGTH_MAX = 50;

    private IssueLabels() {
    }

    public static List<String> normalize(List<String> labels) {
        if (labels == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String raw : labels) {
            String label = raw == null ? "" : raw.trim();
            if (label.isEmpty()) {
                continue;
            }
            if (label.chars().anyMatch(Character::isWhitespace)) {
                throw new InvalidParamException("레이블에는 공백을 넣을 수 없습니다(" + label + ").");
            }
            if (label.length() > LENGTH_MAX) {
                throw new InvalidParamException("레이블은 " + LENGTH_MAX + "자까지 입력할 수 있습니다(" + label + ").");
            }
            if (seen.add(label.toLowerCase(Locale.ROOT))) {
                result.add(label);
            }
        }
        if (result.size() > MAX_PER_ISSUE) {
            throw new InvalidParamException("레이블은 이슈당 " + MAX_PER_ISSUE + "개까지 넣을 수 있습니다.");
        }
        return result;
    }

    /** "레이블: frontend, mvp → frontend" 이력 */
    public static IssueHistory history(UUID issueId, UUID actor, List<String> before, List<String> after) {
        String beforeText = String.join(", ", before);
        String afterText = String.join(", ", after);
        return IssueHistory.builder()
                .issueId(issueId)
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(FIELD)
                .beforeValue(beforeText.isEmpty() ? null : beforeText)
                .afterValue(afterText.isEmpty() ? null : afterText)
                .beforeDisplay(beforeText.isEmpty() ? null : beforeText)
                .afterDisplay(afterText.isEmpty() ? null : afterText)
                .build();
    }
}
