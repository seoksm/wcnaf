package com.winitech.wJira.interfaces.inboundAdapter.web.release;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.release.ReleaseCommand;
import com.winitech.wJira.domain.release.ReleaseInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseProgressResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionArchiveRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionFormRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionIssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionMergeRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionReleaseRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReleaseVersionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * 버전(PAD-06·AGL-05) DTO 변환. 날짜는 "YYYY-MM-DDT12:00:00Z"로 주고받는다(다른 화면과 같은 규칙).
 * 받을 때는 UTC 날짜를 쓴다 - 정오라 어느 시간대에서 보내도 같은 날이다.
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ReleaseDtoMapper {

    ReleaseDtoMapper INSTANCE = Mappers.getMapper(ReleaseDtoMapper.class);

    ReleaseVersionResponseDto toVersionResponseDto(ReleaseInfo.Item item);

    ReleaseProgressResponseDto toProgressResponseDto(ReleaseInfo.Progress progress);

    ReleaseVersionDetailResponseDto toDetailResponseDto(ReleaseInfo.Detail detail);

    ReleaseVersionIssueResponseDto toIssueResponseDto(ReleaseInfo.VersionIssue issue);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    ReleaseCommand.FormCommand toFormCommand(ReleaseVersionFormRequestDto dto);

    ReleaseCommand.ReleaseActionCommand toReleaseCommand(ReleaseVersionReleaseRequestDto dto);

    default ReleaseCommand.ArchiveCommand toArchiveCommand(ReleaseVersionArchiveRequestDto dto) {
        return ReleaseCommand.ArchiveCommand.builder()
                .version(dto.getVersion())
                .archived(Boolean.TRUE.equals(dto.getArchived()))
                .build();
    }

    ReleaseCommand.MergeCommand toMergeCommand(ReleaseVersionMergeRequestDto dto);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }

    default LocalDate map(OffsetDateTime value) {
        return value == null ? null : value.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate();
    }
}
