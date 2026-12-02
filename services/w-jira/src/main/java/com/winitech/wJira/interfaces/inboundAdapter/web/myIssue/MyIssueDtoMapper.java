package com.winitech.wJira.interfaces.inboundAdapter.web.myIssue;

import com.winitech.wJira.domain.myIssue.MyIssueInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MyIssueCountResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MyIssueResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** 내 이슈(MY-01) DTO 변환. 기한은 "YYYY-MM-DDT12:00:00Z"로 준다 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface MyIssueDtoMapper {

    MyIssueDtoMapper INSTANCE = Mappers.getMapper(MyIssueDtoMapper.class);

    MyIssueResponseDto toResponseDto(MyIssueInfo.Item item);

    MyIssueCountResponseDto toCountResponseDto(MyIssueInfo.Count count);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }
}
