package com.winitech.wJira.interfaces.inboundAdapter.web.worklog;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.worklog.WorklogFacade;
import com.winitech.wJira.domain.worklog.WorklogCommand;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorklogApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorklogIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorklogSaveRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorklogsResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 작업 로그(SCR-ISS-05) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class WorklogApiController implements WorklogApi {

    private static final WorklogDtoMapper MAPPER = WorklogDtoMapper.INSTANCE;

    private final WorklogFacade worklogFacade;

    @Override
    public CommonResponse<WorklogsResponseDto> searchAllWorklog(String issueKey) {
        return CommonResponse.success(MAPPER.toWorklogsResponseDto(worklogFacade.getWorklogs(issueKey)));
    }

    @Override
    public CommonResponse<WorklogIdResponseDto> registerWorklog(String issueKey, WorklogSaveRequestDto dto) {
        UUID worklogId = worklogFacade.postWorklog(issueKey, command(dto));
        return CommonResponse.success(WorklogIdResponseDto.builder().worklogId(worklogId).build());
    }

    @Override
    public CommonResponse<String> modifyWorklog(String issueKey, UUID worklogId, WorklogSaveRequestDto dto) {
        worklogFacade.reviseWorklog(issueKey, worklogId, command(dto));
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> removeWorklog(String issueKey, UUID worklogId, Boolean restoreRemaining) {
        worklogFacade.removeWorklog(issueKey, worklogId, Boolean.TRUE.equals(restoreRemaining));
        return CommonResponse.success("OK");
    }

    private static WorklogCommand.SaveCommand command(WorklogSaveRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("소요 시간과 작업 시작 일시를 입력하세요.");
        }
        return MAPPER.toSaveCommand(dto);
    }
}
