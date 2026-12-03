package com.winitech.wJira.domain.release;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 버전(릴리스) 관리(SCR-PAD-06)와 릴리스 현황(SCR-AGL-05).
 * 조회는 프로젝트 역할 전원, 관리는 프로젝트 관리자이고 릴리스 기능을 켠 프로젝트에서만 한다(끈 뒤에도 데이터는 남는다).
 * 여러 이슈의 버전을 옮길 때(릴리스·병합·삭제)는 이슈마다 "수정 버전: A → B" 이력을 남긴다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ReleaseServiceImpl extends EgovAbstractServiceImpl implements ReleaseService {

    static final String NOT_FOUND_MESSAGE = "버전을 찾을 수 없습니다.";

    private final ProjectAccess projectAccess;
    private final ReleaseReader releaseReader;
    private final ReleaseStore releaseStore;
    private final ReleaseQueryReader releaseQueryReader;
    private final ReleaseFields releaseFields;
    private final IssueStore issueStore;
    private final IssueHierarchy issueHierarchy;
    private final LoginUserContext loginUserContext;

    // ───────────────────────── 조회 ─────────────────────────

    @Override
    public List<ReleaseInfo.Item> loadVersions(String projectKey) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        List<ReleaseVersion> versions = releaseReader.findByProjectId(project.getId());
        if (versions.isEmpty()) {
            return List.of();
        }
        Map<UUID, ReleaseInfo.Progress> progress = progressByVersion(project.getId());
        Map<UUID, Integer> fixCounts = releaseQueryReader.countFixIssues(project.getId());
        Map<UUID, Integer> affectsCounts = releaseQueryReader.countAffectsIssues(project.getId());
        return versions.stream()
                .map(version -> item(version, progress.get(version.getId()), fixCounts.getOrDefault(version.getId(), 0),
                        affectsCounts.getOrDefault(version.getId(), 0)))
                .collect(Collectors.toList());
    }

    @Override
    public ReleaseInfo.Detail loadVersion(String projectKey, UUID versionId) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        ReleaseVersion version = requireVersion(project, versionId);
        List<ReleaseInfo.VersionIssue> issues = releaseQueryReader.findFixIssues(version.getId(), standardTypes());
        return ReleaseInfo.Detail.builder()
                .version(item(version, progressOf(issues),
                        releaseQueryReader.countFixIssues(project.getId()).getOrDefault(version.getId(), 0),
                        releaseQueryReader.countAffectsIssues(project.getId()).getOrDefault(version.getId(), 0)))
                .issues(issues)
                .build();
    }

    // ───────────────────────── 관리 ─────────────────────────

    @Override
    @Transactional
    public UUID registerVersion(String projectKey, ReleaseCommand.FormCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        String name = ReleaseVersion.validateName(command.getName());
        requireUniqueName(project, name, null);
        ReleaseVersion version = releaseStore.store(ReleaseVersion.builder()
                .projectId(project.getId())
                .name(name)
                .description(command.getDescription())
                .startDate(command.getStartDate())
                .releaseDate(command.getReleaseDate())
                .sortOrder(releaseReader.maxSortOrder(project.getId()) + 1)
                .createdBy(me)
                .build());
        releaseStore.flush();
        return version.getId();
    }

    @Override
    @Transactional
    public Long modifyVersion(String projectKey, UUID versionId, ReleaseCommand.FormCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        ReleaseVersion version = requireVersion(project, versionId);
        requireLock(version, command.getVersion());
        String name = ReleaseVersion.validateName(command.getName());
        requireUniqueName(project, name, version.getId());
        version.edit(name, command.getDescription(), command.getStartDate(), command.getReleaseDate(), me);
        releaseStore.flush();
        return version.getVersion();
    }

    @Override
    @Transactional
    public void removeVersion(String projectKey, UUID versionId, UUID replaceWithId) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        ReleaseVersion version = requireVersion(project, versionId);
        ReleaseVersion replacement = null;
        if (replaceWithId != null) {
            if (replaceWithId.equals(versionId)) {
                throw new InvalidParamException("지울 버전과 다른 버전을 고르세요.");
            }
            replacement = requireVersion(project, replaceWithId);
        }
        Map<UUID, ReleaseVersion> byId = Map.of(version.getId(), version);
        moveFix(releaseQueryReader.findFixIssueRefs(List.of(version.getId()), false), byId, replacement, me);
        moveAffects(releaseQueryReader.findAffectsIssueRefs(List.of(version.getId())), byId, replacement, me);
        releaseStore.delete(version);
        releaseStore.flush();
    }

    /**
     * 릴리스(PAD-06 화면 B). 미완료 이슈(완료 범주가 아닌 수정 버전 이슈)는 moveToVersionId가 있으면 그 버전으로 옮긴다.
     * 옮길 버전은 미릴리스·미보관 버전이어야 한다.
     */
    @Override
    @Transactional
    public Long releaseVersion(String projectKey, UUID versionId, ReleaseCommand.ReleaseActionCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        ReleaseVersion version = requireVersion(project, versionId);
        requireLock(version, command.getVersion());
        if (command.getReleaseDate() == null) {
            throw new InvalidParamException("릴리스 일자를 입력하세요.");
        }
        if (command.getMoveToVersionId() != null) {
            if (command.getMoveToVersionId().equals(versionId)) {
                throw new InvalidParamException("릴리스할 버전과 다른 버전을 고르세요.");
            }
            ReleaseVersion target = requireVersion(project, command.getMoveToVersionId());
            if (!target.isAssignableAsFix()) {
                throw new InvalidParamException("미완료 이슈는 미릴리스 버전으로만 옮길 수 있습니다(" + target.getName() + ").");
            }
            moveFix(releaseQueryReader.findFixIssueRefs(List.of(version.getId()), true), Map.of(version.getId(), version), target, me);
        }
        version.release(command.getReleaseDate(), me);
        releaseStore.flush();
        return version.getVersion();
    }

    @Override
    @Transactional
    public Long unreleaseVersion(String projectKey, UUID versionId, Long lockVersion) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        ReleaseVersion version = requireVersion(project, versionId);
        requireLock(version, lockVersion);
        version.unrelease(me);
        releaseStore.flush();
        return version.getVersion();
    }

    @Override
    @Transactional
    public Long archiveVersion(String projectKey, UUID versionId, ReleaseCommand.ArchiveCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        ReleaseVersion version = requireVersion(project, versionId);
        requireLock(version, command.getVersion());
        version.archive(command.isArchived(), me);
        releaseStore.flush();
        return version.getVersion();
    }

    /** 병합 - 원본의 수정·영향 버전 이슈를 대상으로 옮기고 원본을 지운다(PAD-06 5번) */
    @Override
    @Transactional
    public void mergeVersions(String projectKey, ReleaseCommand.MergeCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireManager(projectKey, me);
        if (command.getTargetVersionId() == null) {
            throw new InvalidParamException("합칠 대상 버전을 고르세요.");
        }
        ReleaseVersion target = requireVersion(project, command.getTargetVersionId());
        Set<UUID> sourceIds = new LinkedHashSet<>(command.getSourceVersionIds() == null ? List.of() : command.getSourceVersionIds());
        sourceIds.remove(target.getId());
        if (sourceIds.isEmpty()) {
            throw new InvalidParamException("대상과 다른 버전을 하나 이상 고르세요.");
        }
        Map<UUID, ReleaseVersion> sources = sourceIds.stream()
                .map(id -> requireVersion(project, id))
                .collect(Collectors.toMap(ReleaseVersion::getId, Function.identity()));
        moveFix(releaseQueryReader.findFixIssueRefs(sources.keySet(), false), sources, target, me);
        moveAffects(releaseQueryReader.findAffectsIssueRefs(sources.keySet()), sources, target, me);
        sources.values().forEach(releaseStore::delete);
        releaseStore.flush();
    }

    @Override
    @Transactional
    public void reorderVersions(String projectKey, List<UUID> versionIds) {
        Project project = requireManager(projectKey, loginUserContext.getUserId());
        List<ReleaseVersion> versions = releaseReader.findByProjectId(project.getId());
        List<UUID> ordered = versionIds == null ? List.of() : versionIds;
        Set<UUID> current = versions.stream().map(ReleaseVersion::getId).collect(Collectors.toSet());
        if (ordered.size() != current.size() || !current.equals(new HashSet<>(ordered))) {
            throw new IllegalStatusException("버전 목록이 바뀌었습니다. 새로 고친 뒤 다시 시도하세요.");
        }
        Map<UUID, ReleaseVersion> byId = versions.stream().collect(Collectors.toMap(ReleaseVersion::getId, Function.identity()));
        for (int i = 0; i < ordered.size(); i++) {
            byId.get(ordered.get(i)).changeSortOrder(i + 1);
        }
        releaseStore.flush();
    }

    // ───────────────────────── 이슈 이동 ─────────────────────────

    private void moveFix(List<ReleaseQueryReader.IssueRef> refs, Map<UUID, ReleaseVersion> from, ReleaseVersion to, UUID actor) {
        if (refs.isEmpty()) {
            return;
        }
        releaseStore.assignFixVersion(refs.stream().map(ReleaseQueryReader.IssueRef::issueId).collect(Collectors.toList()),
                to == null ? null : to.getId(), actor);
        refs.stream().filter(ref -> !ref.deleted()).forEach(ref -> issueStore.storeHistory(
                ReleaseFields.history(ref.issueId(), actor, ReleaseFields.FIX_FIELD, from.get(ref.versionId()), to)));
    }

    private void moveAffects(List<ReleaseQueryReader.IssueRef> refs, Map<UUID, ReleaseVersion> from, ReleaseVersion to, UUID actor) {
        if (refs.isEmpty()) {
            return;
        }
        releaseStore.assignAffectsVersion(refs.stream().map(ReleaseQueryReader.IssueRef::issueId).collect(Collectors.toList()),
                to == null ? null : to.getId(), actor);
        refs.stream().filter(ref -> !ref.deleted()).forEach(ref -> issueStore.storeHistory(
                ReleaseFields.history(ref.issueId(), actor, ReleaseFields.AFFECTS_FIELD, from.get(ref.versionId()), to)));
    }

    // ───────────────────────── 공통 ─────────────────────────

    private Project requireManager(String projectKey, UUID me) {
        Project project = projectAccess.requireAdmin(projectKey, me).project();
        releaseFields.requireEnabled(project.getId());
        return project;
    }

    private ReleaseVersion requireVersion(Project project, UUID versionId) {
        if (versionId == null) {
            throw new InvalidParamException("버전을 고르세요.");
        }
        return releaseReader.findById(versionId)
                .filter(version -> version.getProjectId().equals(project.getId()))
                .orElseThrow(() -> new InvalidParamException(NOT_FOUND_MESSAGE));
    }

    private void requireUniqueName(Project project, String name, UUID excludeVersionId) {
        if (releaseReader.existsName(project.getId(), name, excludeVersionId)) {
            throw new InvalidParamException("같은 이름의 버전이 있습니다(" + name + ").");
        }
    }

    private static void requireLock(ReleaseVersion version, Long lockVersion) {
        if (lockVersion == null || !lockVersion.equals(version.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(ReleaseVersion.class, version.getId());
        }
    }

    private List<String> standardTypes() {
        return new ArrayList<>(issueHierarchy.typesOf(IssueHierarchy.Level.STANDARD));
    }

    private Map<UUID, ReleaseInfo.Progress> progressByVersion(UUID projectId) {
        Map<UUID, int[]> counts = new HashMap<>();
        List<String> types = standardTypes();
        if (!types.isEmpty()) {
            for (ReleaseQueryReader.CategoryCount count : releaseQueryReader.countFixIssuesByCategory(projectId, types)) {
                int[] slot = counts.computeIfAbsent(count.versionId(), id -> new int[3]);
                slot[index(count.category())] += count.count();
            }
        }
        Map<UUID, ReleaseInfo.Progress> result = new HashMap<>();
        counts.forEach((id, slot) -> result.put(id, progress(slot)));
        return result;
    }

    private static ReleaseInfo.Progress progressOf(List<ReleaseInfo.VersionIssue> issues) {
        int[] slot = new int[3];
        issues.forEach(issue -> slot[index(issue.getStatusCategory())]++);
        return progress(slot);
    }

    private static int index(WorkflowStatus.Category category) {
        if (category == WorkflowStatus.Category.DONE) {
            return 0;
        }
        return category == WorkflowStatus.Category.IN_PROGRESS ? 1 : 2;
    }

    private static ReleaseInfo.Progress progress(int[] slot) {
        return ReleaseInfo.Progress.builder()
                .done(slot[0])
                .inProgress(slot[1])
                .todo(slot[2])
                .total(slot[0] + slot[1] + slot[2])
                .build();
    }

    private static ReleaseInfo.Item item(ReleaseVersion version, ReleaseInfo.Progress progress, int fixCount, int affectsCount) {
        return ReleaseInfo.Item.builder()
                .versionId(version.getId())
                .name(version.getName())
                .description(version.getDescription())
                .startDate(version.getStartDate())
                .releaseDate(version.getReleaseDate())
                .status(version.getStatus())
                .released(version.isReleased())
                .archived(version.isArchived())
                .releasedAt(version.getReleasedAt())
                .sortOrder(version.getSortOrder())
                .progress(progress == null ? progress(new int[3]) : progress)
                .fixIssueCount(fixCount)
                .affectsIssueCount(affectsCount)
                .version(version.getVersion())
                .build();
    }
}
