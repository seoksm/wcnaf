package com.winitech.wJira.application.projectMember;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.projectMember.ProjectMemberCommand;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.domain.projectMember.ProjectMemberService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** 커밋 시점에야 나는 유일 제약 위반(같은 사용자를 동시에 등록 등)을 화면 메시지로 바꾼다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectMemberFacade {

    private final ProjectMemberService projectMemberService;

    public List<ProjectMemberInfo.Member> getMembers(String projectKey, ProjectMemberCommand.SearchCondition condition) {
        return projectMemberService.loadMembers(projectKey, condition);
    }

    public UUID postMember(String projectKey, ProjectMemberCommand.RegisterCommand command) {
        try {
            return projectMemberService.registerMember(projectKey, command);
        } catch (DataIntegrityViolationException e) {
            log.warn("멤버 등록 중 유일 제약 위반: project={}, user={}", projectKey, command.getUserId(), e);
            throw new InvalidParamException("이미 이 프로젝트의 멤버입니다.");
        }
    }

    public void reviseMember(String projectKey, UUID memberId, ProjectMemberCommand.ModifyCommand command) {
        projectMemberService.modifyMember(projectKey, memberId, command);
    }

    public void removeMembers(String projectKey, ProjectMemberCommand.RemoveCommand command) {
        projectMemberService.removeMembers(projectKey, command);
    }

    public List<ProjectMemberInfo.History> getHistory(String projectKey, UUID memberId) {
        return projectMemberService.loadHistory(projectKey, memberId);
    }

    public ProjectMemberInfo.AssignedIssues getAssignedIssues(String projectKey, UUID memberId) {
        return projectMemberService.loadAssignedIssues(projectKey, memberId);
    }

    public ProjectMemberInfo.AllocationCheck checkAllocation(String projectKey, ProjectMemberCommand.AllocationCheckCommand command) {
        return projectMemberService.checkAllocation(projectKey, command);
    }
}
