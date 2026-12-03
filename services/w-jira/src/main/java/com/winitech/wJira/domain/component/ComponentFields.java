package com.winitech.wJira.domain.component;

import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 이슈의 구성요소 칸 규칙(SCR-ISS-01·03 2차 필드). 이슈 서비스가 만들기·수정·상세에서 쓴다.
 * - 구성요소 기능을 켠 프로젝트에서만 바꿀 수 있다(끈 뒤에도 값은 남는다, PAD-07).
 * - 이슈당 여러 개(최대 10), 지정한 순서를 지킨다. 첫 구성요소의 규칙이 기본 담당자를 정한다(PAD-05).
 */
@Component
@RequiredArgsConstructor
public class ComponentFields {

    public static final String FIELD = "components";
    public static final int MAX_PER_ISSUE = 10;

    private final ComponentReader componentReader;
    private final ProjectFeatureReader projectFeatureReader;

    public boolean isEnabled(UUID projectId) {
        return projectFeatureReader.isEnabled(projectId, ProjectFeature.COMPONENT);
    }

    public void requireEnabled(UUID projectId) {
        if (!isEnabled(projectId)) {
            throw new IllegalStatusException("이 프로젝트에서 사용하지 않는 기능입니다(구성요소).");
        }
    }

    /** 보낸 순서대로(중복 제거) 이 프로젝트의 구성요소를 돌려준다 */
    public List<ProjectComponent> resolve(UUID projectId, List<UUID> componentIds) {
        if (componentIds == null || componentIds.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = new ArrayList<>(new LinkedHashSet<>(componentIds));
        if (ids.size() > MAX_PER_ISSUE) {
            throw new InvalidParamException("구성요소는 이슈당 " + MAX_PER_ISSUE + "개까지 지정할 수 있습니다.");
        }
        Map<UUID, ProjectComponent> byId = componentReader.findByIds(ids).stream()
                .filter(component -> component.getProjectId().equals(projectId))
                .collect(Collectors.toMap(ProjectComponent::getId, Function.identity()));
        if (byId.size() != ids.size()) {
            throw new InvalidParamException("구성요소를 찾을 수 없습니다. 새로 고친 뒤 다시 고르세요.");
        }
        return ids.stream().map(byId::get).collect(Collectors.toList());
    }

    /** 지정한 순서대로의 칸 값 */
    public List<ComponentInfo.IssueComponent> describe(List<UUID> componentIds) {
        if (componentIds == null || componentIds.isEmpty()) {
            return List.of();
        }
        Map<UUID, ProjectComponent> byId = componentReader.findByIds(componentIds).stream()
                .collect(Collectors.toMap(ProjectComponent::getId, Function.identity()));
        return componentIds.stream()
                .filter(byId::containsKey)
                .map(id -> ComponentInfo.IssueComponent.builder().componentId(id).name(byId.get(id).getName()).build())
                .collect(Collectors.toList());
    }

    /** 첫 구성요소가 "구성요소 리드" 규칙이면 그 리드(담당 가능 여부는 이슈 서비스가 본다) */
    public static Optional<UUID> leadRuleOf(List<ProjectComponent> components) {
        if (components.isEmpty()) {
            return Optional.empty();
        }
        ProjectComponent first = components.get(0);
        return first.getDefaultAssignee() == ProjectComponent.DefaultAssignee.COMPONENT_LEAD
                ? Optional.ofNullable(first.getLeadUserId()) : Optional.empty();
    }

    /** "구성요소: 이슈, 보드 → 보드" 이력 */
    public static IssueHistory history(UUID issueId, UUID actor, List<String> beforeNames, List<String> afterNames) {
        String before = String.join(", ", beforeNames);
        String after = String.join(", ", afterNames);
        return IssueHistory.builder()
                .issueId(issueId)
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(FIELD)
                .beforeValue(before.isEmpty() ? null : before)
                .afterValue(after.isEmpty() ? null : after)
                .beforeDisplay(before.isEmpty() ? null : before)
                .afterDisplay(after.isEmpty() ? null : after)
                .build();
    }
}
