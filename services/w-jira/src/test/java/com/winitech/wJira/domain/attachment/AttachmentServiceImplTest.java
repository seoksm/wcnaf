package com.winitech.wJira.domain.attachment;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-ISS-03 첨부 - 붙이기 규칙(내 파일·한도)·삭제 권한·이력 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AttachmentServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @Mock private IssueReader issueReader;
    @Mock private IssueStore issueStore;
    @Mock private AttachmentRepositoryPort attachmentRepository;
    @Mock private AttachmentFilePort filePort;
    @Mock private ProjectAccess projectAccess;
    @Mock private LoginUserContext loginUserContext;

    private AttachmentServiceImpl service;
    private AttachmentFields fields;
    private Project project;
    private Issue issue;
    private final List<IssueAttachment> stored = new ArrayList<>();
    private final List<AttachmentFilePort.StoredFile> files = new ArrayList<>();
    private final List<IssueHistory> histories = new ArrayList<>();

    @BeforeEach
    void setUp() {
        fields = new AttachmentFields(attachmentRepository, filePort, issueStore);
        service = new AttachmentServiceImpl(issueReader, issueStore, attachmentRepository, filePort, fields, projectAccess, loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("WW").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        role(ProjectMember.Role.MEMBER);
        issue = Issue.builder().projectId(project.getId()).issueNumber(110).projectKey("WW").issueType("TASK").summary("이슈")
                .statusId(UUID.randomUUID()).priority("MEDIUM").reporterId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(issue, "id", UUID.randomUUID());
        when(issueReader.findByKey("WW-110")).thenReturn(Optional.of(issue));
        when(attachmentRepository.count(issue.getId())).thenAnswer(inv -> stored.size());
        when(attachmentRepository.store(any())).thenAnswer(inv -> {
            IssueAttachment attachment = inv.getArgument(0);
            ReflectionTestUtils.setField(attachment, "id", UUID.randomUUID());
            stored.add(attachment);
            return attachment;
        });
        when(filePort.findFiles(anyList())).thenAnswer(inv -> {
            List<UUID> ids = inv.getArgument(0);
            return files.stream().filter(file -> ids.contains(file.fileId())).toList();
        });
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
    }

    private void role(ProjectMember.Role role) {
        when(projectAccess.requireMemberOfProject(eq(project.getId()), eq(ME), anyString())).thenReturn(new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(role).createdBy(ME).build()));
    }

    private UUID uploaded(String name, UUID uploader) {
        UUID fileId = UUID.randomUUID();
        files.add(new AttachmentFilePort.StoredFile(fileId, name, 1024L, name.endsWith(".png") ? "image/png" : "application/pdf",
                uploader, null, null));
        return fileId;
    }

    private IssueAttachment attached(UUID uploader, String name) {
        IssueAttachment attachment = IssueAttachment.builder().issueId(issue.getId()).fileId(UUID.randomUUID()).uploaderId(uploader)
                .fileName(name).fileSize(10L).mimeType("image/png").build();
        ReflectionTestUtils.setField(attachment, "id", UUID.randomUUID());
        when(attachmentRepository.findById(attachment.getId())).thenReturn(Optional.of(attachment));
        return attachment;
    }

    @Test
    void 내가_올린_파일을_올린_순서대로_붙이고_파일마다_첨부_이력을_남긴다() {
        UUID first = uploaded("화면초안.png", ME);
        UUID second = uploaded("요구사항.pdf", ME);

        service.addAttachments("WW-110", List.of(second, first, second));

        assertThat(stored).extracting(IssueAttachment::getFileName).containsExactly("요구사항.pdf", "화면초안.png");
        assertThat(stored).allMatch(a -> a.getUploaderId().equals(ME) && a.getIssueId().equals(issue.getId()));
        assertThat(stored.get(1).isImage()).isTrue();
        verify(filePort).link(first, issue.getId());
        verify(filePort).link(second, issue.getId());
        assertThat(histories).extracting(IssueHistory::getField).containsOnly(AttachmentFields.FIELD);
        assertThat(histories).extracting(IssueHistory::getAfterDisplay).containsExactly("요구사항.pdf", "화면초안.png");
        verify(issueStore).touch(issue.getId());
    }

    @Test
    void 남이_올렸거나_이미_붙었거나_없는_파일은_거부한다() {
        UUID others = uploaded("남의파일.pdf", OTHER);
        assertThatThrownBy(() -> service.addAttachments("WW-110", List.of(others)))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("직접 올린");

        UUID linked = UUID.randomUUID();
        files.add(new AttachmentFilePort.StoredFile(linked, "붙은파일.pdf", 1L, "application/pdf", ME, "notice", UUID.randomUUID()));
        assertThatThrownBy(() -> service.addAttachments("WW-110", List.of(linked)))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("이미 다른 곳");

        assertThatThrownBy(() -> service.addAttachments("WW-110", List.of(UUID.randomUUID())))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("다시 올려");
        assertThatThrownBy(() -> service.addAttachments("WW-110", List.of()))
                .isInstanceOf(InvalidParamException.class);
        assertThat(stored).isEmpty();
        verify(filePort, never()).link(any(), any());
    }

    @Test
    void 이슈당_100개와_한_번에_20개를_넘으면_거부한다() {
        List<UUID> many = IntStream.range(0, AttachmentFields.MAX_PER_REQUEST + 1).mapToObj(i -> uploaded("f" + i + ".pdf", ME)).toList();
        assertThatThrownBy(() -> service.addAttachments("WW-110", many))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("20개");

        when(attachmentRepository.count(issue.getId())).thenReturn(AttachmentFields.MAX_PER_ISSUE - 1);
        assertThatThrownBy(() -> service.addAttachments("WW-110", many.subList(0, 2)))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("1개 더");
        when(attachmentRepository.count(issue.getId())).thenReturn(AttachmentFields.MAX_PER_ISSUE);
        assertThatThrownBy(() -> service.addAttachments("WW-110", many.subList(0, 1)))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("최대 100개에 도달");
        assertThat(stored).isEmpty();
    }

    @Test
    void 올린_사람과_관리자만_지우고_뷰어는_붙이거나_지울_수_없다() {
        IssueAttachment mine = attached(ME, "내파일.png");
        IssueAttachment others = attached(OTHER, "남의파일.png");

        assertThatThrownBy(() -> service.removeAttachment("WW-110", others.getId())).isInstanceOf(UnauthorizedException.class);
        service.removeAttachment("WW-110", mine.getId());
        verify(attachmentRepository).delete(mine);
        verify(filePort).disable(mine.getFileId());
        assertThat(histories).singleElement().satisfies(h -> {
            assertThat(h.getBeforeDisplay()).isEqualTo("내파일.png");
            assertThat(h.getAfterDisplay()).isNull();
        });

        role(ProjectMember.Role.ADMIN);
        service.removeAttachment("WW-110", others.getId());
        verify(attachmentRepository).delete(others);

        role(ProjectMember.Role.VIEWER);
        UUID file = uploaded("뷰어.pdf", ME);
        assertThatThrownBy(() -> service.addAttachments("WW-110", List.of(file))).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.removeAttachment("WW-110", mine.getId())).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void 목록은_서명_ID와_지울_수_있는지를_준다() {
        UUID mineFile = UUID.randomUUID();
        UUID othersFile = UUID.randomUUID();
        ProjectInfo.User user = ProjectInfo.User.builder().userId(ME).name("홍길동").build();
        when(attachmentRepository.findRows(issue.getId())).thenReturn(List.of(
                new AttachmentInfo.Row(UUID.randomUUID(), mineFile, ME, user, "화면.png", 2048L, "image/png", OffsetDateTime.now()),
                new AttachmentInfo.Row(UUID.randomUUID(), othersFile, OTHER, user, "문서.pdf", 10L, "application/pdf", OffsetDateTime.now())));
        when(filePort.signedId(any())).thenAnswer(inv -> "signed-" + inv.getArgument(0));

        AttachmentInfo.Attachments result = service.loadAttachments("WW-110");

        assertThat(result.isCanAttach()).isTrue();
        assertThat(result.getMaxCount()).isEqualTo(AttachmentFields.MAX_PER_ISSUE);
        assertThat(result.getItems()).extracting(AttachmentInfo.Item::isCanDelete).containsExactly(true, false);
        assertThat(result.getItems()).extracting(AttachmentInfo.Item::isImage).containsExactly(true, false);
        assertThat(result.getItems().get(0).getSignedFileId()).isEqualTo("signed-" + mineFile);

        role(ProjectMember.Role.VIEWER);
        AttachmentInfo.Attachments viewer = service.loadAttachments("WW-110");
        assertThat(viewer.isCanAttach()).isFalse();
        assertThat(viewer.getItems()).noneMatch(AttachmentInfo.Item::isCanDelete);
    }

    @Test
    void 이슈를_만들_때는_이력_없이_붙이고_빈_목록이면_아무것도_하지_않는다() {
        UUID file = uploaded("초안.png", ME);

        assertThat(fields.attach(issue.getId(), null, ME, false)).isEmpty();
        fields.attach(issue.getId(), List.of(file), ME, false);

        assertThat(stored).hasSize(1);
        assertThat(histories).isEmpty();
        verify(filePort).link(file, issue.getId());
    }
}
