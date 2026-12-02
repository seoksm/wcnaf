package com.winitech.wJira.interfaces.inboundAdapter.web.migration;

import com.winitech.wJira.domain.migration.MigrationInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationPreconditionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationRunDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationRunErrorResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationRunResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MigrationSheetSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/** 기준정보 이관(ADM-02) DTO 변환 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface MigrationDtoMapper {

    MigrationDtoMapper INSTANCE = Mappers.getMapper(MigrationDtoMapper.class);

    MigrationPreconditionResponseDto toPreconditionResponseDto(MigrationInfo.Precondition precondition);

    MigrationRunResponseDto toRunResponseDto(MigrationInfo.Run run);

    MigrationSheetSummaryResponseDto toSheetResponseDto(MigrationInfo.SheetSummary sheet);

    MigrationRunErrorResponseDto toErrorResponseDto(MigrationInfo.Error error);

    default MigrationRunDetailResponseDto toDetailResponseDto(MigrationInfo.Run run) {
        MigrationRunResponseDto dto = toRunResponseDto(run);
        return MigrationRunDetailResponseDto.builder()
                .run(dto)
                .sheets(dto.getSheets())
                .build();
    }
}
