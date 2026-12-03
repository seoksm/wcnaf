package com.winitech.wJira.interfaces.inboundAdapter.web.release;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.release.ReleaseFacade;
import com.winitech.wJira.domain.release.ReleaseCommand;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionArchiveRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionFormRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionLockRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionMergeRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionOrderRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionReleaseRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VersionResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 버전(릴리스) 관리·현황(SCR-PAD-06, AGL-05) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class ReleaseApiController implements ReleaseApi {

    private static final ReleaseDtoMapper MAPPER = ReleaseDtoMapper.INSTANCE;

    private final ReleaseFacade releaseFacade;

    @Override
    public CommonResponse<List<ReleaseVersionResponseDto>> searchAllReleaseVersion(String projectKey) {
        return CommonResponse.success(releaseFacade.getVersions(projectKey).stream()
                .map(MAPPER::toVersionResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<ReleaseVersionDetailResponseDto> searchReleaseVersion(String projectKey, UUID versionId) {
        return CommonResponse.success(MAPPER.toDetailResponseDto(releaseFacade.getVersion(projectKey, versionId)));
    }

    @Override
    public CommonResponse<ReleaseVersionIdResponseDto> registerReleaseVersion(String projectKey, ReleaseVersionFormRequestDto dto) {
        UUID versionId = releaseFacade.postVersion(projectKey, form(dto));
        return CommonResponse.success(ReleaseVersionIdResponseDto.builder().versionId(versionId).build());
    }

    @Override
    public CommonResponse<VersionResponseDto> modifyReleaseVersion(String projectKey, UUID versionId, ReleaseVersionFormRequestDto dto) {
        return CommonResponse.success(lock(releaseFacade.reviseVersion(projectKey, versionId, form(dto))));
    }

    @Override
    public CommonResponse<String> removeReleaseVersion(String projectKey, UUID versionId, UUID replaceWith) {
        releaseFacade.removeVersion(projectKey, versionId, replaceWith);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<VersionResponseDto> releaseReleaseVersion(String projectKey, UUID versionId, ReleaseVersionReleaseRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("릴리스 일자를 입력하세요.");
        }
        return CommonResponse.success(lock(releaseFacade.releaseVersion(projectKey, versionId, MAPPER.toReleaseCommand(dto))));
    }

    @Override
    public CommonResponse<VersionResponseDto> unreleaseReleaseVersion(String projectKey, UUID versionId, ReleaseVersionLockRequestDto dto) {
        return CommonResponse.success(lock(releaseFacade.unreleaseVersion(projectKey, versionId, dto == null ? null : dto.getVersion())));
    }

    @Override
    public CommonResponse<VersionResponseDto> archiveReleaseVersion(String projectKey, UUID versionId, ReleaseVersionArchiveRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("보관 여부를 보내세요.");
        }
        return CommonResponse.success(lock(releaseFacade.archiveVersion(projectKey, versionId, MAPPER.toArchiveCommand(dto))));
    }

    @Override
    public CommonResponse<String> mergeReleaseVersion(String projectKey, ReleaseVersionMergeRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("합칠 버전을 고르세요.");
        }
        releaseFacade.mergeVersions(projectKey, MAPPER.toMergeCommand(dto));
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> reorderReleaseVersion(String projectKey, ReleaseVersionOrderRequestDto dto) {
        releaseFacade.reorderVersions(projectKey, dto == null ? List.of() : dto.getVersionIds());
        return CommonResponse.success("OK");
    }

    private static ReleaseCommand.FormCommand form(ReleaseVersionFormRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("버전 정보를 입력하세요.");
        }
        return MAPPER.toFormCommand(dto);
    }

    private static VersionResponseDto lock(Long version) {
        return VersionResponseDto.builder().version(version).build();
    }
}
