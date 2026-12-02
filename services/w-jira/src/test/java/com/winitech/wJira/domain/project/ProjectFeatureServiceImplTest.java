package com.winitech.wJira.domain.project;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.sprint.SprintFeatureGuard;
import com.winitech.wJira.domain.sprint.SprintReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-PAD-07 기능 켜기·끄기 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProjectFeatureServiceImplTest {

    private static final UUID ME = UUID.randomUUID();

    @Mock private ProjectAccess projectAccess;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private ProjectFeatureStore projectFeatureStore;
    @Mock private SprintReader sprintReader;
    @Mock private LoginUserContext loginUserContext;

    private ProjectFeatureServiceImpl service;
    private Project project;

    @BeforeEach
    void setUp() {
        service = new ProjectFeatureServiceImpl(projectAccess, projectFeatureReader, projectFeatureStore,
                List.of(new SprintFeatureGuard(sprintReader)), loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        when(projectAccess.requireAdmin("WW", ME)).thenReturn(new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(ProjectMember.Role.ADMIN).createdBy(ME).build()));
        when(projectFeatureReader.findSettings(project.getId())).thenReturn(Map.of());
        when(projectFeatureReader.isEnabled(any(), any())).thenCallRealMethod();
    }

    @Test
    void 기본값은_백로그_스프린트_꺼짐이고_켜면_저장한다() {
        assertThat(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)).isFalse();

        service.changeFeature("WW", ProjectFeature.SPRINT, true);

        verify(projectFeatureStore).save(project.getId(), ProjectFeature.SPRINT, true, ME);
    }

    @Test
    void 이미_같은_값이면_저장하지_않는다() {
        service.changeFeature("WW", ProjectFeature.SPRINT, false);

        verify(projectFeatureStore, never()).save(any(), any(), anyBoolean(), any());
    }

    @Test
    void 진행_중인_스프린트가_있으면_끌_수_없다() {
        when(projectFeatureReader.findSettings(project.getId())).thenReturn(Map.of(ProjectFeature.SPRINT, true));
        Sprint active = Sprint.builder().projectId(project.getId()).sequenceNo(2).name("WW 스프린트 2").createdBy(ME).build();
        ReflectionTestUtils.setField(active, "startAt", OffsetDateTime.of(2026, 11, 30, 9, 0, 0, 0, ZoneOffset.ofHours(9)));
        ReflectionTestUtils.setField(active, "endAt", OffsetDateTime.of(2026, 12, 11, 18, 0, 0, 0, ZoneOffset.ofHours(9)));
        when(sprintReader.findActive(project.getId())).thenReturn(Optional.of(active));

        assertThatThrownBy(() -> service.changeFeature("WW", ProjectFeature.SPRINT, false))
                .isInstanceOf(IllegalStatusException.class)
                .hasMessage("진행 중인 스프린트(WW 스프린트 2, 2026-11-30 ~ 2026-12-11)가 있어 백로그·스프린트를 끌 수 없습니다. "
                        + "스프린트를 완료한 뒤 다시 시도하세요.");
        verify(projectFeatureStore, never()).save(any(), any(), anyBoolean(), any());

        when(sprintReader.findActive(project.getId())).thenReturn(Optional.empty());
        service.changeFeature("WW", ProjectFeature.SPRINT, false);
        verify(projectFeatureStore).save(project.getId(), ProjectFeature.SPRINT, false, ME);
    }

    @Test
    void 프로젝트_관리자만_바꾼다() {
        when(projectAccess.requireAdmin("WW", ME)).thenThrow(new UnauthorizedException(ProjectAccess.ADMIN_ONLY_MESSAGE));

        assertThatThrownBy(() -> service.changeFeature("WW", ProjectFeature.SPRINT, true)).isInstanceOf(UnauthorizedException.class);
    }
}
