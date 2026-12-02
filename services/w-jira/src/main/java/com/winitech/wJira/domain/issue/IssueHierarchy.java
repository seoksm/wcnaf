package com.winitech.wJira.domain.issue;

import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 이슈 유형 계층(D-4). 유형이 속한 공통코드 상위코드로 계층을 판단한다.
 * - 에픽(LEVEL_EPIC): 상위 없음
 * - 표준(LEVEL_STANDARD): 상위는 같은 프로젝트의 에픽(선택)
 * - 하위(LEVEL_SUB): 상위는 같은 프로젝트의 표준 계층 이슈(필수)
 * 공통코드에서 지워진 유형은 표준 계층으로 본다.
 */
@Component
@RequiredArgsConstructor
public class IssueHierarchy {

    public enum Level {
        EPIC, STANDARD, SUB
    }

    private final WorkCodeCatalog workCodeCatalog;

    public Level levelOf(String issueType) {
        return workCodeCatalog.find(WorkCodeGroup.WORK_ISSUE_TYPE, issueType)
                .map(code -> toLevel(code.levelCode()))
                .orElse(Level.STANDARD);
    }

    /** 이 계층 이슈의 상위가 될 수 있는 계층. 에픽은 상위가 없다(null) */
    public static Level parentLevelOf(Level level) {
        return switch (level) {
            case EPIC -> null;
            case STANDARD -> Level.EPIC;
            case SUB -> Level.STANDARD;
        };
    }

    /** 그 계층에 속한 유형 코드값 */
    public List<String> typesOf(Level level) {
        return workCodeCatalog.codes(WorkCodeGroup.WORK_ISSUE_TYPE).stream()
                .filter(code -> toLevel(code.levelCode()) == level)
                .map(WorkCode::code)
                .collect(Collectors.toList());
    }

    private static Level toLevel(String levelCode) {
        if (WorkCode.LEVEL_EPIC.equals(levelCode)) {
            return Level.EPIC;
        }
        if (WorkCode.LEVEL_SUB.equals(levelCode)) {
            return Level.SUB;
        }
        return Level.STANDARD;
    }
}
