package com.winitech.wJira.domain.release;

import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 이슈의 수정·영향 버전 칸 규칙(SCR-ISS-01·03 2차 필드). 이슈 서비스가 만들기·수정·상세에서 쓴다.
 * - 릴리스 기능을 켠 프로젝트에서만 바꿀 수 있다(끈 뒤에도 값은 남는다, PAD-07).
 * - 수정 버전은 미릴리스·미보관 버전만 새로 고를 수 있다(릴리스하면 선택 목록에서 빠진다, PAD-06 화면 B).
 * - 영향 버전은 보관하지 않은 버전이면 릴리스된 버전도 고를 수 있다(문제가 발견된 버전).
 */
@Component
@RequiredArgsConstructor
public class ReleaseFields {

    public static final String FIX_FIELD = "fixVersion";
    public static final String AFFECTS_FIELD = "affectsVersion";

    private final ReleaseReader releaseReader;
    private final ProjectFeatureReader projectFeatureReader;

    public boolean isEnabled(UUID projectId) {
        return projectFeatureReader.isEnabled(projectId, ProjectFeature.RELEASE);
    }

    public void requireEnabled(UUID projectId) {
        if (!isEnabled(projectId)) {
            throw new IllegalStatusException("이 프로젝트에서 사용하지 않는 기능입니다(릴리스).");
        }
    }

    public ReleaseVersion requireFixCandidate(UUID projectId, UUID versionId) {
        ReleaseVersion version = requireInProject(projectId, versionId);
        if (!version.isAssignableAsFix()) {
            throw new InvalidParamException("릴리스했거나 보관한 버전은 수정 버전으로 고를 수 없습니다(" + version.getName() + ").");
        }
        return version;
    }

    public ReleaseVersion requireAffectsCandidate(UUID projectId, UUID versionId) {
        ReleaseVersion version = requireInProject(projectId, versionId);
        if (version.isArchived()) {
            throw new InvalidParamException("보관한 버전은 고를 수 없습니다(" + version.getName() + ").");
        }
        return version;
    }

    public ReleaseInfo.IssueVersion describe(UUID versionId) {
        if (versionId == null) {
            return null;
        }
        return releaseReader.findById(versionId)
                .map(version -> ReleaseInfo.IssueVersion.builder()
                        .versionId(version.getId())
                        .name(version.getName())
                        .status(version.getStatus())
                        .build())
                .orElse(null);
    }

    public ReleaseVersion findOrNull(UUID versionId) {
        return versionId == null ? null : releaseReader.findById(versionId).orElse(null);
    }

    public String nameOf(UUID versionId) {
        return versionId == null ? null : releaseReader.findById(versionId).map(ReleaseVersion::getName).orElse(null);
    }

    /** "수정 버전: v0.1 → v0.2" 이력 */
    public static IssueHistory history(UUID issueId, UUID actor, String field, ReleaseVersion before, ReleaseVersion after) {
        return IssueHistory.builder()
                .issueId(issueId)
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(field)
                .beforeValue(before == null ? null : before.getId().toString())
                .afterValue(after == null ? null : after.getId().toString())
                .beforeDisplay(before == null ? null : before.getName())
                .afterDisplay(after == null ? null : after.getName())
                .build();
    }

    private ReleaseVersion requireInProject(UUID projectId, UUID versionId) {
        return releaseReader.findById(versionId)
                .filter(version -> version.getProjectId().equals(projectId))
                .orElseThrow(() -> new InvalidParamException("버전을 찾을 수 없습니다."));
    }
}
