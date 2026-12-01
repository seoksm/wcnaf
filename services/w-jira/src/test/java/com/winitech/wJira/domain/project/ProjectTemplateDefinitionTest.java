package com.winitech.wJira.domain.project;

import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** 화면설계서 index 5.4 템플릿 표(C-9)를 DB 제약과 맞게 정의했는지 본다 */
class ProjectTemplateDefinitionTest {

    @ParameterizedTest
    @EnumSource(ProjectTemplateDefinition.class)
    void 초기_상태는_정확히_1개이고_첫_상태다(ProjectTemplateDefinition definition) {
        assertThat(definition.getStatuses()).filteredOn(ProjectTemplateDefinition.StatusDef::initial).hasSize(1);
        assertThat(definition.getStatuses().get(0).initial()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(ProjectTemplateDefinition.class)
    void 상태_이름은_20자_이내이고_겹치지_않는다(ProjectTemplateDefinition definition) {
        Set<String> names = definition.getStatuses().stream()
                .map(ProjectTemplateDefinition.StatusDef::name)
                .collect(Collectors.toSet());
        assertThat(names).hasSameSizeAs(definition.getStatuses());
        assertThat(names).allSatisfy(name -> assertThat(name.length()).isBetween(1, 20));
    }

    @ParameterizedTest
    @EnumSource(ProjectTemplateDefinition.class)
    void 전환은_있는_상태끼리이고_출발_도착_쌍이_겹치지_않는다(ProjectTemplateDefinition definition) {
        Set<String> names = definition.getStatuses().stream()
                .map(ProjectTemplateDefinition.StatusDef::name)
                .collect(Collectors.toSet());
        Set<String> pairs = new HashSet<>();
        for (ProjectTemplateDefinition.TransitionDef transition : definition.getTransitions()) {
            assertThat(names).contains(transition.fromStatusName(), transition.toStatusName());
            assertThat(transition.fromStatusName()).isNotEqualTo(transition.toStatusName());
            assertThat(pairs.add(transition.fromStatusName() + "→" + transition.toStatusName())).isTrue();
            assertThat(transition.name().length()).isBetween(1, 30);
        }
    }

    @ParameterizedTest
    @EnumSource(ProjectTemplateDefinition.class)
    void 완료_범주_상태가_있고_다시_열기로_나올_수_있다(ProjectTemplateDefinition definition) {
        Set<String> doneNames = definition.getStatuses().stream()
                .filter(status -> status.category() == WorkflowStatus.Category.DONE)
                .map(ProjectTemplateDefinition.StatusDef::name)
                .collect(Collectors.toSet());
        assertThat(doneNames).isNotEmpty();
        assertThat(definition.getTransitions())
                .anyMatch(transition -> doneNames.contains(transition.fromStatusName()));
    }

    @org.junit.jupiter.api.Test
    void 템플릿별_상태와_전환_수는_화면설계서와_같다() {
        assertThat(ProjectTemplateDefinition.KANBAN.getStatuses()).hasSize(4);
        assertThat(ProjectTemplateDefinition.KANBAN.getTransitions()).hasSize(6);
        assertThat(ProjectTemplateDefinition.BUG_TRACKING.getStatuses()).hasSize(4);
        assertThat(ProjectTemplateDefinition.BUG_TRACKING.getTransitions()).hasSize(6);
        assertThat(ProjectTemplateDefinition.BUSINESS.getStatuses()).hasSize(3);
        assertThat(ProjectTemplateDefinition.BUSINESS.getTransitions()).hasSize(5);
    }
}
