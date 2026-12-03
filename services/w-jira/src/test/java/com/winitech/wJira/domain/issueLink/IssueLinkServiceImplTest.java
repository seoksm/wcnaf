package com.winitech.wJira.domain.issueLink;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-ISS-03 연결된 이슈 - 링크 추가·해제·웹 링크와 묶음 표시 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IssueLinkServiceImplTest {

    private static final UUID ME = UUID.randomUUID();

    @Mock private IssueReader issueReader;
    @Mock private IssueStore issueStore;
    @Mock private IssueLinkReader issueLinkReader;
    @Mock private IssueLinkStore issueLinkStore;
    @Mock private IssueLinkQueryReader issueLinkQueryReader;
    @Mock private ProjectAccess projectAccess;
    @Mock private LoginUserContext loginUserContext;

    private IssueLinkServiceImpl service;
    private Project project;
    private Project otherProject;
    private IssueLinkType block;
    private final List<IssueHistory> histories = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new IssueLinkServiceImpl(issueReader, issueStore, issueLinkReader, issueLinkStore, issueLinkQueryReader,
                projectAccess, loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = project("WW");
        otherProject = project("OT");
        member(project, ProjectMember.Role.MEMBER);
        when(projectAccess.requireMemberOfProject(eq(otherProject.getId()), eq(ME), anyString()))
                .thenThrow(new EntityNotFoundException("연결할 이슈를 찾을 수 없습니다."));
        block = linkType("차단", "차단함", "차단됨", 1);
        when(issueLinkReader.findTypes()).thenReturn(List.of(block));
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(issueLinkStore.storeLink(any())).thenAnswer(inv -> {
            IssueLink link = inv.getArgument(0);
            ReflectionTestUtils.setField(link, "id", UUID.randomUUID());
            return link;
        });
    }

    private Project project(String key) {
        Project created = Project.builder().projectKey(key).name(key).template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(created, "id", UUID.randomUUID());
        return created;
    }

    private void member(Project target, ProjectMember.Role role) {
        when(projectAccess.requireMemberOfProject(eq(target.getId()), eq(ME), anyString())).thenReturn(new ProjectAccess.Membership(target,
                ProjectMember.builder().projectId(target.getId()).userId(ME).role(role).createdBy(ME).build()));
    }

    private IssueLinkType linkType(String name, String outward, String inward, int seq) {
        IssueLinkType type = org.springframework.beans.BeanUtils.instantiateClass(IssueLinkType.class);
        ReflectionTestUtils.setField(type, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(type, "name", name);
        ReflectionTestUtils.setField(type, "outward", outward);
        ReflectionTestUtils.setField(type, "inward", inward);
        ReflectionTestUtils.setField(type, "sortSeq", seq);
        when(issueLinkReader.findType(type.getId())).thenReturn(Optional.of(type));
        return type;
    }

    private Issue issue(Project target, int number) {
        Issue issue = Issue.builder().projectId(target.getId()).issueNumber(number).projectKey(target.getProjectKey()).issueType("TASK")
                .summary("이슈 " + number).statusId(UUID.randomUUID()).priority("MEDIUM").reporterId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(issue, "id", UUID.randomUUID());
        when(issueReader.findByKey(issue.getIssueKey())).thenReturn(Optional.of(issue));
        when(issueReader.findById(issue.getId())).thenReturn(Optional.of(issue));
        return issue;
    }

    @Test
    void 링크를_걸면_방향대로_저장하고_양쪽_이슈에_이력을_남긴다() {
        Issue a = issue(project, 121);
        Issue b = issue(project, 122);

        service.addLink("WW-122", IssueLinkCommand.AddCommand.builder()
                .linkTypeId(block.getId()).direction(IssueLinkInfo.Direction.INWARD).targetIssueKey("ww-121").build());

        ArgumentCaptor<IssueLink> saved = ArgumentCaptor.forClass(IssueLink.class);
        verify(issueLinkStore).storeLink(saved.capture());
        // WW-122 차단됨 WW-121 = WW-121 차단함 WW-122
        assertThat(saved.getValue().getSourceIssueId()).isEqualTo(a.getId());
        assertThat(saved.getValue().getTargetIssueId()).isEqualTo(b.getId());
        assertThat(histories).extracting(IssueHistory::getAfterDisplay).containsExactly("차단함 WW-122", "차단됨 WW-121");
        verify(issueStore).touch(a.getId());
        verify(issueStore).touch(b.getId());
    }

    @Test
    void 자신_중복_역할_없는_프로젝트_뷰어는_거부한다() {
        Issue a = issue(project, 1);
        Issue b = issue(project, 2);
        issue(otherProject, 3);
        IssueLinkCommand.AddCommand.AddCommandBuilder add = IssueLinkCommand.AddCommand.builder().linkTypeId(block.getId());

        assertThatThrownBy(() -> service.addLink("WW-1", add.targetIssueKey("WW-1").build())).isInstanceOf(InvalidParamException.class);
        when(issueLinkReader.existsLink(a.getId(), b.getId(), block.getId())).thenReturn(true);
        assertThatThrownBy(() -> service.addLink("WW-1", add.targetIssueKey("WW-2").build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("이미");
        assertThatThrownBy(() -> service.addLink("WW-1", add.targetIssueKey("OT-3").build())).isInstanceOf(EntityNotFoundException.class);

        member(project, ProjectMember.Role.VIEWER);
        assertThatThrownBy(() -> service.addLink("WW-1", add.targetIssueKey("WW-2").build())).isInstanceOf(UnauthorizedException.class);
        verify(issueLinkStore, never()).storeLink(any());
    }

    @Test
    void 링크_해제는_이_이슈가_낀_링크만이고_양쪽_이력을_남긴다() {
        Issue a = issue(project, 1);
        Issue b = issue(project, 2);
        Issue c = issue(project, 3);
        IssueLink link = IssueLink.builder().sourceIssueId(a.getId()).targetIssueId(b.getId()).linkTypeId(block.getId()).createdBy(ME).build();
        ReflectionTestUtils.setField(link, "id", UUID.randomUUID());
        when(issueLinkReader.findLink(link.getId())).thenReturn(Optional.of(link));

        assertThatThrownBy(() -> service.removeLink(c.getIssueKey(), link.getId())).isInstanceOf(InvalidParamException.class);

        service.removeLink(b.getIssueKey(), link.getId());
        verify(issueLinkStore).deleteLink(link);
        assertThat(histories).extracting(IssueHistory::getBeforeDisplay).containsExactly("차단함 WW-2", "차단됨 WW-1");
    }

    @Test
    void 연결된_이슈는_유형_방향별로_묶고_역할_없는_프로젝트_이슈는_키만_준다() {
        Issue a = issue(project, 1);
        when(issueLinkQueryReader.findLinks(a.getId(), ME)).thenReturn(List.of(
                new IssueLinkInfo.LinkRow(UUID.randomUUID(), block.getId(), false, "WW-9", true, "앞선 작업", "TASK", "진행 중",
                        WorkflowStatus.Category.IN_PROGRESS, null),
                new IssueLinkInfo.LinkRow(UUID.randomUUID(), block.getId(), true, "OT-3", false, "비공개 요약", "TASK", "할 일",
                        WorkflowStatus.Category.TODO, null)));

        IssueLinkInfo.Links links = service.loadLinks("WW-1");

        assertThat(links.getGroups()).extracting(IssueLinkInfo.LinkGroup::getLabel).containsExactly("차단함", "차단됨");
        IssueLinkInfo.LinkedIssue hidden = links.getGroups().get(0).getIssues().get(0);
        assertThat(hidden.getIssueKey()).isEqualTo("OT-3");
        assertThat(hidden.isVisible()).isFalse();
        assertThat(hidden.getSummary()).isNull();
        assertThat(links.isCanEdit()).isTrue();
    }

    @Test
    void 웹_링크는_http_https만_받고_이력을_남긴다() {
        Issue a = issue(project, 1);
        when(issueLinkStore.storeWebLink(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.addWebLink("WW-1", IssueLinkCommand.WebLinkCommand.builder().url("javascript:alert(1)").build()))
                .isInstanceOf(InvalidParamException.class);
        service.addWebLink("WW-1", IssueLinkCommand.WebLinkCommand.builder().url(" https://wiki.example.com/page ").title("설계 위키").build());

        ArgumentCaptor<IssueWebLink> saved = ArgumentCaptor.forClass(IssueWebLink.class);
        verify(issueLinkStore).storeWebLink(saved.capture());
        assertThat(saved.getValue().getUrl()).isEqualTo("https://wiki.example.com/page");
        assertThat(saved.getValue().getIssueId()).isEqualTo(a.getId());
        assertThat(histories).singleElement().satisfies(history -> assertThat(history.getAfterDisplay()).isEqualTo("웹 링크 설계 위키"));
    }
}
