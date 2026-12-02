package com.winitech.wJira.domain.project;

import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 프로젝트 역할 검사(설계문서 D-8 "역할 검사" - 게이트웨이는 메뉴·API만 보고, 프로젝트 역할은 서버가 요청마다 본다).
 * 역할이 없는 프로젝트는 있는지도 알리지 않는다.
 */
@Component
@RequiredArgsConstructor
public class ProjectAccess {

    public static final String NOT_FOUND_MESSAGE = "프로젝트가 없거나 볼 권한이 없습니다.";
    public static final String ADMIN_ONLY_MESSAGE = "프로젝트 관리자만 할 수 있습니다.";

    private final ProjectReader projectReader;
    private final ProjectMemberReader projectMemberReader;

    public Membership requireMember(String projectKey, UUID userId) {
        Project project = projectReader.findByProjectKey(projectKey)
                .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectMember member = projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)
                .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        return new Membership(project, member);
    }

    public Membership requireAdmin(String projectKey, UUID userId) {
        Membership membership = requireMember(projectKey, userId);
        if (!membership.member().isAdmin()) {
            throw new UnauthorizedException(ADMIN_ONLY_MESSAGE);
        }
        return membership;
    }

    /** 이슈처럼 프로젝트 ID로 찾는 경우. notFoundMessage로 대상(이슈 등)에 맞는 문구를 쓴다 */
    public Membership requireMemberOfProject(UUID projectId, UUID userId, String notFoundMessage) {
        Project project = projectReader.findById(projectId)
                .orElseThrow(() -> new EntityNotFoundException(notFoundMessage));
        ProjectMember member = projectMemberReader.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new EntityNotFoundException(notFoundMessage));
        return new Membership(project, member);
    }

    /** wini-work 관리자 화면(SCR-ADM-01)처럼 역할 없이 보는 경우. 권한은 게이트웨이 메뉴 권한이 막는다 */
    public Project requireProject(String projectKey) {
        return projectReader.findByProjectKey(projectKey)
                .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
    }

    public record Membership(Project project, ProjectMember member) {
    }
}
