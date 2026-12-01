package com.winitech.wJira.domain.project;

import com.winitech.common.exception.InvalidParamException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProjectTest {

    private static final UUID ME = UUID.randomUUID();

    private Project.ProjectBuilder base() {
        return Project.builder()
                .projectKey("WW")
                .name("wini-work 구축")
                .template(Project.Template.KANBAN)
                .leadUserId(ME)
                .createdBy(ME);
    }

    @Test
    void 새_프로젝트는_진행_상태이고_기본_담당자는_미배정이다() {
        Project project = base().build();

        assertThat(project.getStatus()).isEqualTo(Project.Status.ACTIVE);
        assertThat(project.getDefaultAssigneeType()).isEqualTo(Project.DefaultAssigneeType.UNASSIGNED);
        assertThat(ProjectIconColor.COLORS).contains(project.getIconColor());
        assertThat(project.getCreatedBy()).isEqualTo(ME);
        assertThat(project.getUpdatedBy()).isEqualTo(ME);
    }

    @Test
    void 키는_영대문자로_시작하는_대문자_숫자_2에서_10자() {
        for (String valid : new String[]{"WW", "A1", "EDU", "ABCDEFGHIJ"}) {
            Project.validateKey(valid);
        }
        for (String invalid : new String[]{"W", "ww", "1A", "W-W", "ABCDEFGHIJK", "", null}) {
            assertThatThrownBy(() -> Project.validateKey(invalid))
                    .as("key=%s", invalid)
                    .isInstanceOf(InvalidParamException.class);
        }
    }

    @Test
    void 이름은_앞뒤_공백을_지우고_2에서_80자() {
        assertThat(Project.validateName("  교육 운영  ")).isEqualTo("교육 운영");
        assertThatThrownBy(() -> Project.validateName(" 가 ")).isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> Project.validateName("가".repeat(81))).isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> Project.validateName(null)).isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 기간은_시작_종료를_함께_넣거나_둘_다_비운다() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        assertThatThrownBy(() -> base().startDate(start).build()).isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> base().startDate(start).endDate(start.minusDays(1)).build())
                .isInstanceOf(InvalidParamException.class);

        Project project = base().startDate(start).endDate(start).build();
        assertThat(project.changePeriod(null, null)).isTrue();
        assertThat(project.getStartDate()).isNull();
        assertThat(project.changePeriod(null, null)).isFalse();
    }

    @Test
    void 아이콘_색은_기본_색_8개_중에서만() {
        Project project = base().build();
        String other = ProjectIconColor.COLORS.stream()
                .filter(color -> !color.equals(project.getIconColor()))
                .findFirst().orElseThrow();

        assertThat(project.changeIconColor(other.toLowerCase())).isTrue();
        assertThat(project.getIconColor()).isEqualTo(other);
        assertThatThrownBy(() -> project.changeIconColor("#123456")).isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 같은_값으로_바꾸면_변경으로_보지_않는다() {
        Project project = base().description("설명").build();

        assertThat(project.rename(" wini-work 구축 ")).isFalse();
        assertThat(project.changeDescription("설명")).isFalse();
        assertThat(project.changeDescription("  ")).isTrue();
        assertThat(project.getDescription()).isNull();
        assertThat(project.changeStatus(Project.Status.ACTIVE)).isFalse();
        assertThat(project.changeStatus(Project.Status.CLOSED)).isTrue();
    }

    @Test
    void 기본색은_같은_키에_항상_같다() {
        assertThat(ProjectIconColor.defaultFor("WW")).isEqualTo(ProjectIconColor.defaultFor("WW"));
    }
}
