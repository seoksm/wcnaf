package com.winitech.wJira.domain.report;

/** 보고서 추정 기준(RPT-01 4번). 보드 설정의 추정 통계 필드(PAD-04 2차)가 생기기 전까지 기본은 스토리 포인트 */
public enum ReportEstimate {
    STORY_POINTS, ISSUE_COUNT
}
