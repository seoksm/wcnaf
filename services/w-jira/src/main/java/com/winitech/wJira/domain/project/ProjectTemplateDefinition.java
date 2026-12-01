package com.winitech.wJira.domain.project;

import com.winitech.wJira.domain.workflow.WorkflowStatus;

import java.util.Arrays;
import java.util.List;

/**
 * 프로젝트 템플릿별 초기 워크플로(화면설계서 index 5.4 템플릿 표, C-9 확정).
 * 프로젝트를 만들 때 이 정의를 프로젝트의 워크플로·보드로 복사한다. 이후 템플릿을 바꿔도 기존 프로젝트에는 영향이 없다.
 * 보드 열은 상태와 1:1이고 WIP 제한은 없다.
 */
public enum ProjectTemplateDefinition {

    KANBAN(Project.Template.KANBAN, "칸반", "할 일·진행 중·검토·완료 4단계. 검토를 거쳐 완료한다.",
            List.of(
                    status("할 일", WorkflowStatus.Category.TODO, true),
                    status("진행 중", WorkflowStatus.Category.IN_PROGRESS, false),
                    status("검토", WorkflowStatus.Category.IN_PROGRESS, false),
                    status("완료", WorkflowStatus.Category.DONE, false)),
            List.of(
                    transition("작업 시작", "할 일", "진행 중"),
                    transition("작업 중단", "진행 중", "할 일"),
                    transition("검토 요청", "진행 중", "검토"),
                    transition("반려", "검토", "진행 중"),
                    transition("완료 처리", "검토", "완료"),
                    transition("다시 열기", "완료", "할 일"))),

    BUG_TRACKING(Project.Template.BUG_TRACKING, "버그 추적", "열림·진행 중·해결됨·종료. 해결한 뒤 확인을 거쳐 종료한다.",
            List.of(
                    status("열림", WorkflowStatus.Category.TODO, true),
                    status("진행 중", WorkflowStatus.Category.IN_PROGRESS, false),
                    status("해결됨", WorkflowStatus.Category.DONE, false),
                    status("종료", WorkflowStatus.Category.DONE, false)),
            List.of(
                    transition("작업 시작", "열림", "진행 중"),
                    transition("작업 중단", "진행 중", "열림"),
                    transition("해결", "진행 중", "해결됨"),
                    transition("종료", "해결됨", "종료"),
                    transition("다시 열기", "해결됨", "열림"),
                    transition("다시 열기", "종료", "열림"))),

    BUSINESS(Project.Template.BUSINESS, "업무용", "할 일·진행 중·완료 3단계. 간단한 업무 관리용.",
            List.of(
                    status("할 일", WorkflowStatus.Category.TODO, true),
                    status("진행 중", WorkflowStatus.Category.IN_PROGRESS, false),
                    status("완료", WorkflowStatus.Category.DONE, false)),
            List.of(
                    transition("작업 시작", "할 일", "진행 중"),
                    transition("작업 중단", "진행 중", "할 일"),
                    transition("완료 처리", "진행 중", "완료"),
                    transition("바로 완료", "할 일", "완료"),
                    transition("다시 열기", "완료", "할 일")));

    private final Project.Template template;
    private final String displayName;
    private final String description;
    private final List<StatusDef> statuses;
    private final List<TransitionDef> transitions;

    ProjectTemplateDefinition(Project.Template template, String displayName, String description,
                              List<StatusDef> statuses, List<TransitionDef> transitions) {
        this.template = template;
        this.displayName = displayName;
        this.description = description;
        this.statuses = statuses;
        this.transitions = transitions;
    }

    public static ProjectTemplateDefinition of(Project.Template template) {
        return Arrays.stream(values())
                .filter(definition -> definition.template == template)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("정의되지 않은 템플릿: " + template));
    }

    public Project.Template getTemplate() {
        return template;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public List<StatusDef> getStatuses() {
        return statuses;
    }

    public List<TransitionDef> getTransitions() {
        return transitions;
    }

    /** sortSeq는 목록 순서(1부터) */
    public record StatusDef(String name, WorkflowStatus.Category category, boolean initial) {
    }

    public record TransitionDef(String name, String fromStatusName, String toStatusName) {
    }

    private static StatusDef status(String name, WorkflowStatus.Category category, boolean initial) {
        return new StatusDef(name, category, initial);
    }

    private static TransitionDef transition(String name, String from, String to) {
        return new TransitionDef(name, from, to);
    }
}
