package com.winitech.wJira.interfaces.inboundAdapter.web.migration;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.migration.MigrationFacade;
import com.winitech.wJira.domain.migration.MigrationInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationExecuteRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationPreconditionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationRunDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationRunErrorPageResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationRunPageResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.stream.Collectors;

/** 기준정보 이관 (SCR-ADM-02). 파일 업로드·내려받기는 MigrationFileApiController */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class MigrationApiController implements MigrationApi {

    private static final MigrationDtoMapper MAPPER = MigrationDtoMapper.INSTANCE;

    private final MigrationFacade migrationFacade;

    @Override
    public CommonResponse<MigrationPreconditionResponseDto> searchMigrationPrecondition() {
        return CommonResponse.success(MAPPER.toPreconditionResponseDto(migrationFacade.getPrecondition()));
    }

    @Override
    public CommonResponse<MigrationRunPageResponseDto> searchAllMigrationRun(Integer page, Integer size) {
        Page<MigrationInfo.Run> result = migrationFacade.getRuns(page, size);
        return CommonResponse.success(MigrationRunPageResponseDto.builder()
                .content(result.getContent().stream().map(MAPPER::toRunResponseDto).collect(Collectors.toList()))
                .currentPage(result.getNumber())
                .pageSize(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build());
    }

    @Override
    public CommonResponse<MigrationRunDetailResponseDto> searchMigrationRun(UUID runId) {
        return CommonResponse.success(MAPPER.toDetailResponseDto(migrationFacade.getRun(runId)));
    }

    @Override
    public CommonResponse<MigrationRunErrorPageResponseDto> searchAllMigrationRunError(UUID runId, Integer page, Integer size) {
        Page<MigrationInfo.Error> result = migrationFacade.getErrors(runId, page, size);
        return CommonResponse.success(MigrationRunErrorPageResponseDto.builder()
                .content(result.getContent().stream().map(MAPPER::toErrorResponseDto).collect(Collectors.toList()))
                .currentPage(result.getNumber())
                .pageSize(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build());
    }

    @Override
    public CommonResponse<MigrationRunDetailResponseDto> executeMigrationRun(UUID runId, MigrationExecuteRequestDto request) {
        boolean excludeErrorRows = request != null && Boolean.TRUE.equals(request.getExcludeErrorRows());
        return CommonResponse.success(MAPPER.toDetailResponseDto(migrationFacade.execute(runId, excludeErrorRows)));
    }
}
