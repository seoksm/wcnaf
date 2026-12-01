package com.winitech.wJira.domain.board;

public interface BoardService {

    BoardInfo.Setting loadSetting(String projectKey);

    void modifySetting(String projectKey, BoardCommand.SettingModifyCommand command);
}
