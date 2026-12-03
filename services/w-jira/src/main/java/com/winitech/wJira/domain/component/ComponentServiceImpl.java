package com.winitech.wJira.domain.component;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 구성요소 관리(SCR-PAD-05). 조회는 프로젝트 역할 전원, 관리는 프로젝트 관리자이고 구성요소 기능을 켠 프로젝트에서만 한다.
 * 리드는 이 프로젝트의 관리자·멤버 중 사용 중인 계정이다(담당자 후보와 같다).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ComponentServiceImpl extends EgovAbstractServiceImpl implements ComponentService {

    static final String NOT_FOUND_MESSAGE = "구성요소를 찾을 수 없습니다.";

    private final ProjectAccess projectAccess;
    private final ComponentReader componentReader;
    private final ComponentStore componentStore;
    private final ComponentQueryReader componentQueryReader;
    private final ComponentFields componentFields;
    private final ProjectMemberReader projectMemberReader;
    private final ProjectQueryReader projectQueryReader;
    private final IssueStore issueStore;
    private final IssueHierarchy issueHierarchy;
    private final LoginUserContext loginUserContext;

    @Override
    public ComponentInfo.Overview loadComponents(String projectKey) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        Map<UUID, Integer> counts = componentQueryReader.countIssues(project.getId());
        List<ComponentInfo.Item> items = componentReader.findByProjectId(project.getId()).stream()
                .map(component -> ComponentInfo.Item.builder()
                        .componentId(component.getId())
                        .name(component.getName())
                        .description(component.getDescription())
                        .lead(component.getLeadUserId() == null ? null
                                : projectQueryReader.findUser(component.getLeadUserId()).orElse(null))
                        .defaultAssignee(component.getDefaultAssignee())
                        .issueCount(counts.getOrDefault(component.getId(), 0))
                        .version(component.getVersion())
                        .build())
                .collect(Collectors.toList());
        int[] without = componentQueryReader.countWithoutComponent(project.getId(), issueHierarchy.typesOf(IssueHierarchy.Level.EPIC));
        return ComponentInfo.Overview.builder()
                .components(items)
                .noComponentIssueCount(without[0])
                .noComponentEpicCount(without[1])
                .build();
    }

    @Override
    @Transactional
    public UUID registerComponent(String projectKey, ComponentCommand.FormCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        String name = ProjectComponent.validateName(command.getName());
        requireUniqueName(project, name, null);
        requireLead(project, command.getLeadUserId());
        ProjectComponent component = componentStore.store(ProjectComponent.builder()
                .projectId(project.getId())
                .name(name)
                .description(command.getDescription())
                .leadUserId(command.getLeadUserId())
                .defaultAssignee(command.getDefaultAssignee())
                .createdBy(me)
                .build());
        componentStore.flush();
        return component.getId();
    }

    @Override
    @Transactional
    public Long modifyComponent(String projectKey, UUID componentId, ComponentCommand.FormCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        ProjectComponent component = requireComponent(project, componentId);
        if (command.getVersion() == null || !command.getVersion().equals(component.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(ProjectComponent.class, component.getId());
        }
        String name = ProjectComponent.validateName(command.getName());
        requireUniqueName(project, name, component.getId());
        if (!Objects.equals(command.getLeadUserId(), component.getLeadUserId())) {
            requireLead(project, command.getLeadUserId());
        }
        component.edit(name, command.getDescription(), command.getLeadUserId(), command.getDefaultAssignee(), me);
        componentStore.flush();
        return component.getVersion();
    }

    @Override
    @Transactional
    public void removeComponent(String projectKey, UUID componentId, UUID replaceWithId) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        ProjectComponent component = requireComponent(project, componentId);
        ProjectComponent replacement = null;
        if (replaceWithId != null) {
            if (replaceWithId.equals(componentId)) {
                throw new InvalidParamException("지울 구성요소와 다른 구성요소를 고르세요.");
            }
            replacement = requireComponent(project, replaceWithId);
        }
        List<ComponentQueryReader.IssueRef> refs = componentQueryReader.findIssueRefs(component.getId());
        componentStore.reassignIssues(component.getId(), replacement == null ? null : replacement.getId());
        List<String> after = replacement == null ? List.of() : List.of(replacement.getName());
        refs.stream().filter(ref -> !ref.deleted()).forEach(ref -> issueStore.storeHistory(
                ComponentFields.history(ref.issueId(), me, List.of(component.getName()), after)));
        refs.forEach(ref -> issueStore.touch(ref.issueId()));
        componentStore.delete(component);
        componentStore.flush();
    }

    private Project requireManager(String projectKey, UUID me) {
        Project project = projectAccess.requireAdmin(projectKey, me).project();
        componentFields.requireEnabled(project.getId());
        return project;
    }

    private ProjectComponent requireComponent(Project project, UUID componentId) {
        if (componentId == null) {
            throw new InvalidParamException("구성요소를 고르세요.");
        }
        return componentReader.findById(componentId)
                .filter(component -> component.getProjectId().equals(project.getId()))
                .orElseThrow(() -> new InvalidParamException(NOT_FOUND_MESSAGE));
    }

    private void requireUniqueName(Project project, String name, UUID excludeId) {
        if (componentReader.existsName(project.getId(), name, excludeId)) {
            throw new InvalidParamException("같은 이름의 구성요소가 있습니다(" + name + ").");
        }
    }

    /** 리드는 비워 둘 수 있다. 정하면 이 프로젝트의 관리자·멤버 중 사용 중인 계정 */
    private void requireLead(Project project, UUID leadUserId) {
        if (leadUserId == null) {
            return;
        }
        boolean editable = projectMemberReader.findByProjectIdAndUserId(project.getId(), leadUserId)
                .map(member -> member.getRole().canEditIssues()).orElse(false);
        boolean active = projectQueryReader.findUser(leadUserId).map(user -> !user.isDeactivated()).orElse(false);
        if (!editable || !active) {
            throw new InvalidParamException("구성요소 리드는 이 프로젝트의 관리자·멤버 중 사용 중인 계정이어야 합니다.");
        }
    }

}
