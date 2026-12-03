package com.winitech.wJira.domain.board;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * 다른 도메인(백로그·보고서)이 쓰는 보드 설정 값 - 근무일 달력과 추정 통계 필드(PAD-04 화면 B 4·5번).
 * 보드가 없으면 기본값(월~금, 휴일 없음, 스토리 포인트).
 */
@Component
@RequiredArgsConstructor
public class BoardSettings {

    private final BoardReader boardReader;

    public BoardInfo.Calendar calendar(UUID projectId) {
        return boardReader.findByProjectId(projectId)
                .map(board -> calendarOf(board, boardReader.findHolidays(board.getId())))
                .orElse(BoardInfo.Calendar.DEFAULT);
    }

    public Board.EstimateField estimateField(UUID projectId) {
        return boardReader.findByProjectId(projectId)
                .map(Board::getEstimateField)
                .orElse(Board.EstimateField.STORY_POINTS);
    }

    static BoardInfo.Calendar calendarOf(Board board, List<BoardInfo.Holiday> holidays) {
        return BoardInfo.Calendar.builder()
                .workingDays(board.getWorkingDayNumbers())
                .holidays(holidays)
                .build();
    }

    /** 새 보드의 기본 빠른 필터(V4가 기존 보드에 넣은 값과 같다) */
    public static List<BoardQuickFilter> defaultQuickFilters(UUID boardId, UUID actor) {
        return List.of(
                BoardQuickFilter.builder().boardId(boardId).name("내 이슈").sortSeq(1).assignee(BoardQuickFilter.Assignee.ME)
                        .createdBy(actor).build(),
                BoardQuickFilter.builder().boardId(boardId).name("최근 업데이트").sortSeq(2).assignee(BoardQuickFilter.Assignee.ANY)
                        .updatedWithinDays(1).createdBy(actor).build());
    }
}
