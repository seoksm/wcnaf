package com.winitech.wJira.application.board;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.board.BoardCommand;
import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.board.BoardService;
import com.winitech.wJira.domain.board.BoardViewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** 두 사람이 동시에 보드 설정을 저장하면 매핑 유일 제약이 막는다 - 화면 메시지로 바꾼다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BoardFacade {

    private final BoardService boardService;
    private final BoardViewService boardViewService;

    public BoardInfo.View getBoard(String projectKey) {
        return boardViewService.loadBoard(projectKey);
    }

    public BoardInfo.Setting getSetting(String projectKey) {
        return boardService.loadSetting(projectKey);
    }

    public void reviseSetting(String projectKey, BoardCommand.SettingModifyCommand command) {
        try {
            boardService.modifySetting(projectKey, command);
        } catch (DataIntegrityViolationException e) {
            log.warn("보드 설정 저장 중 제약 위반: project={}", projectKey, e);
            throw new InvalidParamException("다른 곳에서 보드 설정이 바뀌었습니다. 새로 고친 뒤 다시 저장하세요.");
        }
    }
}
