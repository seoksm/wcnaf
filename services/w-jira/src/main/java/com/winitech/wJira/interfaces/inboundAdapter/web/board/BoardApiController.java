package com.winitech.wJira.interfaces.inboundAdapter.web.board;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.board.BoardFacade;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardSettingModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardSettingResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.web.workflow.WorkflowDtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

/** 칸반 보드 조회(SCR-AGL-01)·보드 설정(SCR-PAD-04) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class BoardApiController implements BoardApi {

    private static final WorkflowDtoMapper MAPPER = WorkflowDtoMapper.INSTANCE;

    private final BoardFacade boardFacade;

    @Override
    public CommonResponse<BoardResponseDto> searchBoard(String projectKey) {
        return CommonResponse.success(BoardDtoMapper.INSTANCE.toBoardResponseDto(boardFacade.getBoard(projectKey)));
    }

    @Override
    public CommonResponse<BoardSettingResponseDto> searchBoardSetting(String projectKey) {
        return CommonResponse.success(MAPPER.toBoardSettingResponseDto(boardFacade.getSetting(projectKey)));
    }

    @Override
    public CommonResponse<String> modifyBoardSetting(String projectKey, BoardSettingModifyRequestDto boardSettingModifyRequestDto) {
        if (boardSettingModifyRequestDto == null) {
            throw new InvalidParamException("보드 설정을 입력하세요.");
        }
        boardFacade.reviseSetting(projectKey, MAPPER.toSettingModifyCommand(boardSettingModifyRequestDto));
        return CommonResponse.success("OK");
    }
}
