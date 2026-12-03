package com.winitech.wJira.application.release;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.release.ReleaseCommand;
import com.winitech.wJira.domain.release.ReleaseInfo;
import com.winitech.wJira.domain.release.ReleaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 커밋 시점에야 나는 예외를 화면 메시지로 바꾼다(SprintFacade와 같은 이유).
 * - 낙관적 잠금: 다른 사람이 먼저 버전을 고쳤다.
 * - 유일 제약: 같은 이름의 버전이 동시에 만들어졌다(release_version_name_uk), 지우는 사이 이슈가 버전을 다시 골랐다(FK).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReleaseFacade {

    static final String CONFLICT_MESSAGE = "다른 사용자가 먼저 버전을 바꿨습니다. 새로 고친 뒤 다시 시도하세요.";
    static final String INTEGRITY_MESSAGE = "다른 곳에서 버전이 함께 바뀌었습니다(같은 이름·이슈의 버전 지정). 새로 고친 뒤 다시 시도하세요.";

    private final ReleaseService releaseService;

    public List<ReleaseInfo.Item> getVersions(String projectKey) {
        return releaseService.loadVersions(projectKey);
    }

    public ReleaseInfo.Detail getVersion(String projectKey, UUID versionId) {
        return releaseService.loadVersion(projectKey, versionId);
    }

    public UUID postVersion(String projectKey, ReleaseCommand.FormCommand command) {
        return translate(() -> releaseService.registerVersion(projectKey, command));
    }

    public Long reviseVersion(String projectKey, UUID versionId, ReleaseCommand.FormCommand command) {
        return translate(() -> releaseService.modifyVersion(projectKey, versionId, command));
    }

    public void removeVersion(String projectKey, UUID versionId, UUID replaceWithId) {
        translate(() -> {
            releaseService.removeVersion(projectKey, versionId, replaceWithId);
            return null;
        });
    }

    public Long releaseVersion(String projectKey, UUID versionId, ReleaseCommand.ReleaseActionCommand command) {
        return translate(() -> releaseService.releaseVersion(projectKey, versionId, command));
    }

    public Long unreleaseVersion(String projectKey, UUID versionId, Long version) {
        return translate(() -> releaseService.unreleaseVersion(projectKey, versionId, version));
    }

    public Long archiveVersion(String projectKey, UUID versionId, ReleaseCommand.ArchiveCommand command) {
        return translate(() -> releaseService.archiveVersion(projectKey, versionId, command));
    }

    public void mergeVersions(String projectKey, ReleaseCommand.MergeCommand command) {
        translate(() -> {
            releaseService.mergeVersions(projectKey, command);
            return null;
        });
    }

    public void reorderVersions(String projectKey, List<UUID> versionIds) {
        translate(() -> {
            releaseService.reorderVersions(projectKey, versionIds);
            return null;
        });
    }

    private static <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new InvalidParamException(CONFLICT_MESSAGE);
        } catch (DataIntegrityViolationException e) {
            log.warn("버전 저장 중 제약 위반", e);
            throw new InvalidParamException(INTEGRITY_MESSAGE);
        }
    }
}
