package com.winitech.wJira.domain.project;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 프로젝트마다 켜고 끄는 2차 기능(SCR-PAD-07). MVP 기능(이슈·보드·목록·워크플로)은 끌 수 없어 여기 없다.
 * 끈 기능은 화면이 메뉴 본문 대신 안내를 보이고, 서버는 그 기능의 쓰기 요청을 거부한다. 데이터는 지우지 않는다.
 * 설정 행이 없으면 기본값을 쓴다. MVP 템플릿(칸반·버그 추적·업무)은 모두 백로그·스프린트를 끈 상태로 시작한다.
 * 타임라인·캘린더 등은 해당 기능을 만들 때 추가한다(릴리스 = 릴리스 메뉴·버전 탭·이슈 수정·영향 버전 칸,
 * 구성요소 = 구성요소 탭·이슈 구성요소 칸, 2026-12-03). 레이블은 끄지 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum ProjectFeature {
    SPRINT("백로그·스프린트", false),
    RELEASE("릴리스", false),
    COMPONENT("구성요소", false),
    TIME_TRACKING("시간 추적", false);

    private final String label;
    private final boolean defaultEnabled;
}
