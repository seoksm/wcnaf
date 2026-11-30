/*
 * wini-work 화면설계서 — 공통 프레임 목업 생성기
 *
 * 기존 프로젝트 공통 프레임(services/frontend AuthenticatedLayout)을 그대로 그린다.
 *   NavigationDrawer(로고·사용자·로그아웃/접기·메뉴) + PageHeader(제목·HOME 브레드크럼) + Main(WiniFormNormal)
 * 각 화면 파일은 본문(wini-work 영역)만 작성하고 아래 속성으로 프레임을 지정한다.
 *
 *   <div class="screen" data-menu="issue-list" data-title="이슈 목록" data-path="wini-work > 이슈 목록"
 *        data-ctx="project|global" data-ctx-mk="1" data-ctx-project="WW · wini-work 구축">본문</div>
 *
 *   data-menu      드로어에서 선택 표시할 메뉴 id(MENU 참고). 숨김 프로그램이면 부모 메뉴 id
 *   data-title     페이지 헤더 제목(생략 시 메뉴명)
 *   data-path      브레드크럼(생략 시 "메뉴그룹 > 메뉴명")
 *   data-ctx       wini-work 컨텍스트 바(SCR-COM-01). project=프로젝트 선택 포함, global=선택 없음
 *   data-ctx-mk    컨텍스트 바 마커. "4"=바 전체에 하나, "4,5,6,7,8"=프로젝트 선택·별표·빠른 검색·알림·이슈 만들기 각각
 *   data-ctx-project  프로젝트 선택값(기본 "WW · wini-work 구축")
 *   data-frame-mk  드로어·헤더·본문에 붙일 마커 번호(쉼표 구분, 예: "1,2,3")
 *
 * <body data-scr="SCR-ISS-02"> 이면 문서 상단 이전/다음 탐색을 만든다.
 */
(function () {
  'use strict';

  // 시스템서비스 메뉴에 등록할 wini-work 메뉴(표시명 기준). [id(program), 메뉴명, 단계]
  var MENU = [
    { g: 'wini-work', items: [
      ['my-issue', '내 이슈'],
      ['project-list', '프로젝트'],
      ['issue-list', '이슈 목록'],
      ['issue-board', '이슈 보드'],
      ['sprint-management', '백로그', '2차'],
      ['timeline', '타임라인', '2차'],
      ['calendar', '캘린더', '2차'],
      ['release', '릴리스', '2차'],
      ['report', '보고서', '2차'],
      ['filter', '필터', '3차'],
      ['dashboard', '대시보드', '3차'],
      ['portfolio', '전사 프로젝트 현황', '3차'],
      ['plan', '계획', '3차'],
      ['goal', '목표', '3차'],
      ['project-management', '프로젝트 관리'],
      ['notification-setting', '알림 설정', '3차']
    ] },
    { g: 'wini-work 관리', items: [
      ['project-role', '프로젝트 역할·권한'],
      ['data-admin', '데이터 관리'],
      ['workflow-admin', '워크플로 관리', '2차'],
      ['issue-setting', '이슈 설정', '2차'],
      ['system-setting', '시스템 설정', '2차'],
      ['project-admin', '프로젝트 운영', '2차'],
      ['automation', '자동화', '2차'],
      ['audit-log', '감사 로그', '2차'],
      ['permission-admin', '권한 관리', '3차'],
      ['field-admin', '필드·화면 관리', '3차'],
      ['notification-admin', '알림·메일 관리', '3차'],
      ['integration', '연동 관리', '3차']
    ] },
    { g: '자산관리' },
    { g: '시스템관리' }
  ];

  // 문서 탐색 순서. [화면ID, 화면명]
  var SCREENS = [
    ['SCR-COM-01', '공통 프레임·컨텍스트 바'],
    ['SCR-MY-01', '내 이슈'],
    ['SCR-PRJ-01', '프로젝트 목록'],
    ['SCR-PRJ-02', '프로젝트 만들기'],
    ['SCR-PRJ-03', '프로젝트 요약'],
    ['SCR-ISS-01', '이슈 만들기'],
    ['SCR-ISS-02', '이슈 목록'],
    ['SCR-ISS-03', '이슈 상세'],
    ['SCR-ISS-04', '상태 전환 화면'],
    ['SCR-ISS-05', '작업 로그'],
    ['SCR-ISS-06', '이슈 복제·이동'],
    ['SCR-ISS-07', '일괄 변경'],
    ['SCR-ISS-08', '요청 폼 제출'],
    ['SCR-AGL-01', '이슈 보드(칸반)'],
    ['SCR-AGL-02', '스크럼 보드'],
    ['SCR-AGL-03', '백로그'],
    ['SCR-AGL-04', '스프린트 만들기·시작·완료'],
    ['SCR-AGL-05', '릴리스'],
    ['SCR-VEW-01', '타임라인'],
    ['SCR-VEW-02', '캘린더'],
    ['SCR-VEW-03', '계획'],
    ['SCR-VEW-04', '목표'],
    ['SCR-SRH-01', '필터'],
    ['SCR-DSH-01', '대시보드'],
    ['SCR-DSH-02', '전사 프로젝트 현황'],
    ['SCR-RPT-01', '보고서'],
    ['SCR-COL-01', '알림 센터'],
    ['SCR-PRF-01', '알림 설정'],
    ['SCR-PAD-01', '프로젝트 정보'],
    ['SCR-PAD-02', '멤버·투입인력'],
    ['SCR-PAD-03', '워크플로'],
    ['SCR-PAD-04', '보드 설정'],
    ['SCR-PAD-05', '구성요소'],
    ['SCR-PAD-06', '버전'],
    ['SCR-PAD-07', '기능 설정'],
    ['SCR-PAD-08', '프로젝트 자동화'],
    ['SCR-PAD-09', '요청 접수(폼·이메일)'],
    ['SCR-PAD-10', '스킴 연결'],
    ['SCR-ADM-01', '프로젝트 역할·권한'],
    ['SCR-ADM-02', '기준정보 이관'],
    ['SCR-ADM-03', '데이터 가져오기'],
    ['SCR-ADM-04', '백업·복원'],
    ['SCR-ADM-05', '워크플로 템플릿'],
    ['SCR-ADM-06', '워크플로 편집기·스킴'],
    ['SCR-ADM-07', '이슈 설정'],
    ['SCR-ADM-08', '시스템 설정'],
    ['SCR-ADM-09', '프로젝트 카테고리'],
    ['SCR-ADM-10', '프로젝트 보관·휴지통'],
    ['SCR-ADM-11', '공유 항목 관리'],
    ['SCR-ADM-12', '자동화 규칙'],
    ['SCR-ADM-13', '자동화 규칙 편집'],
    ['SCR-ADM-14', '감사 로그'],
    ['SCR-ADM-15', '권한 스킴'],
    ['SCR-ADM-16', '이슈 보안 스킴'],
    ['SCR-ADM-17', '권한 도우미'],
    ['SCR-ADM-18', '이슈 유형 스킴'],
    ['SCR-ADM-19', '커스텀 필드'],
    ['SCR-ADM-20', '화면·화면 스킴'],
    ['SCR-ADM-21', '필드 구성·필드 스킴'],
    ['SCR-ADM-22', '알림 스킴'],
    ['SCR-ADM-23', '메일 설정'],
    ['SCR-ADM-24', '웹훅'],
    ['SCR-ADM-25', '연동 관리']
  ];

  function esc(s) {
    return String(s).replace(/[&<>"]/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c];
    });
  }

  function findMenu(id) {
    for (var i = 0; i < MENU.length; i++) {
      var items = MENU[i].items || [];
      for (var j = 0; j < items.length; j++) {
        if (items[j][0] === id) return { group: MENU[i].g, name: items[j][1] };
      }
    }
    return null;
  }

  function drawer(menuId) {
    var cur = findMenu(menuId);
    var html = '<div class="fr-logo">WINITECH</div>' +
      '<div class="fr-user">홍길동님 환영합니다.</div>' +
      '<div class="fr-btns"><span>⇥ 로그아웃</span><span>‹ 접기</span></div><div class="fr-menu">';
    MENU.forEach(function (grp) {
      var open = cur && cur.group === grp.g;
      html += '<div class="fr-g"><span>' + esc(grp.g) + '</span><span>' + (open ? '︿' : '﹀') + '</span></div>';
      if (!open) return;
      grp.items.forEach(function (it) {
        html += '<div class="fr-i' + (it[0] === menuId ? ' on' : '') + '"><span>' + esc(it[1]) + '</span>' +
          (it[2] ? '<small>' + it[2] + '</small>' : '') + '</div>';
      });
    });
    return html + '</div>';
  }

  // mk: "4" → 바 전체에 마커 하나, "4,5,6,7,8" → 프로젝트 선택·별표·빠른 검색·알림·이슈 만들기 각각
  function ctxBar(type, mk, project) {
    var ms = (mk || '').split(',');
    var one = ms.length === 1;
    var m = function (i) { return ms[i] && ms[i].trim() ? '<i class="mk">' + esc(ms[i].trim()) + '</i>' : ''; };
    var left = type === 'project'
      ? (one ? '' : m(0)) + '<span class="sel" style="min-width:230px"><b>' + esc(project || 'WW · wini-work 구축') + '</b></span>' +
        (one ? '' : m(1)) + '<span class="ico" title="별표">★</span>'
      : '<span class="muted">전체 프로젝트</span>';
    return '<div class="ctx">' +
      '<div class="row">' + (one ? m(0) : '') + left + '</div>' +
      '<div class="row">' +
        (one ? '' : m(2)) + '<span class="st2"><span class="ip ph" style="width:220px">🔍 이슈 키·요약 빠른 검색</span></span>' +
        (one ? '' : m(3)) + '<span class="st3"><span class="ico">🔔<sup>3</sup></span></span>' +
        (one ? '' : m(4)) + '<span class="btn">+ 이슈 만들기</span>' +
      '</div></div>';
  }

  function buildScreen(el) {
    var menuId = el.getAttribute('data-menu');
    var cur = findMenu(menuId) || { group: 'wini-work', name: menuId };
    var title = el.getAttribute('data-title') || cur.name;
    var path = el.getAttribute('data-path') || (cur.group + ' > ' + cur.name);
    var ctx = el.getAttribute('data-ctx');

    var main = document.createElement('div');
    main.className = 'fr-main';
    if (ctx) main.insertAdjacentHTML('beforeend', ctxBar(ctx, el.getAttribute('data-ctx-mk'), el.getAttribute('data-ctx-project')));
    while (el.firstChild) main.appendChild(el.firstChild);

    // data-frame-mk="1,2,3" → 드로어·헤더·본문에 설명 마커
    var fm = (el.getAttribute('data-frame-mk') || '').split(',');
    var m = function (i) { return fm[i] ? '<i class="mk">' + esc(fm[i].trim()) + '</i>' : ''; };
    if (fm[2]) main.insertAdjacentHTML('afterbegin', '<div style="margin-bottom:6px">' + m(2) + '<span class="muted">본문(WiniFormNormal)</span></div>');

    var bc = '⌂ HOME' + path.split('>').map(function (p) { return ' › ' + esc(p.trim()); }).join('');
    el.insertAdjacentHTML('beforeend',
      '<div class="fr-drawer">' + (fm[0] ? '<div style="padding:4px 6px 0">' + m(0) + '</div>' : '') + drawer(menuId) + '</div>' +
      '<div class="fr-header"><div class="fr-title">' + m(1) + esc(title) + '</div><div class="fr-bc">' + bc + '</div></div>');
    el.appendChild(main);
  }

  function buildNav() {
    var nav = document.querySelector('[data-nav]');
    var scr = document.body.getAttribute('data-scr');
    if (!nav || !scr) return;
    var idx = -1;
    SCREENS.forEach(function (s, i) { if (s[0] === scr) idx = i; });
    var prev = SCREENS[idx - 1];
    var next = SCREENS[idx + 1];
    nav.innerHTML =
      '<a href="index.html">← 목차·화면 목록</a>' +
      '<span>' + (prev ? '<a href="' + prev[0] + '.html">‹ ' + prev[0] + ' ' + esc(prev[1]) + '</a>' : '') +
      (prev && next ? ' &nbsp;|&nbsp; ' : '') +
      (next ? '<a href="' + next[0] + '.html">' + next[0] + ' ' + esc(next[1]) + ' ›</a>' : '') + '</span>';
  }

  document.querySelectorAll('.screen[data-menu]').forEach(buildScreen);
  buildNav();
})();
