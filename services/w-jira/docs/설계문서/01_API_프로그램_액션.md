# wini-work — 프로그램별 API 액션 목록 (MVP + 2차 백로그·스프린트·보고서)

> 작성 2026-12-01 · 기준: `src/main/resources/apiSpec.yaml`(MVP API 52개), 화면설계서 MVP 15개, 설계문서 D-7·D-8, 화면설계서 C-3·index 4.2
>
> 이 문서를 바탕으로 시스템서비스 V6 마이그레이션 SQL(메뉴·프로그램·프로그램 액션·메뉴 권한)을 작성한다.
> 2차 백로그·스프린트는 6장과 V8(`V8__wini_work_sprint.sql`, 2026-12-02), 보고서는 7장과 V9·V10(2026-12-03)이다.

## 1. 등록 규칙

- **URI 형식**: `/api/v1/` 뒤 경로를 서비스명부터 적는다(앞 `/` 없음). 게이트웨이와 시스템서비스는 요청 경로를 이 형식으로 줄여 Ant 패턴(`*` = 한 단계)으로 대조한다. smart-asset 액션 151건과 같은 형식이다.
- **권한 종류(authType)**: GET=SELECT, POST=INSERT, PATCH=UPDATE, DELETE=DELETE. PUT은 쓰지 않는다(D-8). 모든 행의 action_type은 `RESTAPI`.
- **파일 업로드·내려받기**: smart-asset 엑셀 기능(`TangibleAssetExcelApiController`, `InventoryReportExcelApiController`)처럼 apiSpec 밖 컨트롤러로 만들고, 내려받기는 SELECT, 업로드는 INSERT로 등록한다. smart-asset도 DOWN 권한을 쓰지 않는다(개발 DB 확인: `smart-asset/tangible-asset/excel/*` SELECT·INSERT, `smart-asset/inventory/*/report/excel` SELECT).
- **같은 URI를 여러 프로그램에 넣는 이유**: 다이얼로그·컨텍스트 바는 그 화면을 연 메뉴의 `X-Menu-Id`로 API를 부르므로, 여는 프로그램마다 액션이 있어야 한다(화면설계서 C-3). 서버가 시스템서비스 공통코드를 사용자 토큰과 메뉴 ID로 읽으므로(D-7) 모든 프로그램에 `system/code`를 넣는다.
- **Ant 패턴 겹침**: `w-jira/project/*` GET은 `w-jira/project/recent`·`availability`·`template`도 함께 허용하고, `w-jira/issue/*` GET은 `w-jira/issue/status-option`도 허용한다. 모두 조회 전용이라 그대로 둔다. 아래 표에는 용도를 분명히 하려고 개별 행을 따로 적었다(겹치는 행이 있어도 무해).
- **역할 검사**: 게이트웨이 액션은 "이 메뉴에서 이 API를 부를 수 있는가"만 본다. 프로젝트 역할(관리자·멤버·뷰어)과 프로젝트 만들기 권한(기타1)은 w-jira 서버가 요청마다 다시 검사한다.

## 2. 프로그램 목록 (MVP 7개)

| 프로그램 코드 | 메뉴명 | 프로그램 매핑 | 메뉴 그룹 | 정렬 순서 | 컨텍스트 바 |
|---|---|---|---|---|---|
| `WINIWORK_MY_ISSUE` | 내 이슈 | `my-issue/ui/MyIssuePage` | wini-work | 1 | 있음 |
| `WINIWORK_PROJECT_LIST` | 프로젝트 | `project-list/ui/ProjectListPage` | wini-work | 2 | 있음 |
| `WINIWORK_ISSUE_LIST` | 이슈 목록 | `issue-list/ui/IssueListPage` | wini-work | 3 | 있음 |
| `WINIWORK_ISSUE_BOARD` | 이슈 보드 | `issue-board/ui/IssueBoardPage` | wini-work | 4 | 있음 |
| `WINIWORK_SPRINT_MANAGEMENT` (2차, V8) | 백로그 | `sprint-management/ui/SprintManagementPage` | wini-work | 5 | 있음 |
| `WINIWORK_REPORT` (2차, V9) | 보고서 | `report/ui/ReportPage` | wini-work | 9 | 있음 |
| `WINIWORK_PROJECT_MANAGEMENT` | 프로젝트 관리 | `project-management/ui/ProjectManagementPage` | wini-work | 15 | 있음 |
| `WINIWORK_PROJECT_ROLE` | 프로젝트 역할·권한 | `project-role/ui/ProjectRolePage` | wini-work 관리 | 1 | 없음 |
| `WINIWORK_DATA_ADMIN` | 데이터 관리 | `data-admin/ui/DataAdminPage` | wini-work 관리 | 2 | 없음 |

- 정렬 순서는 화면설계서 3장(frame.js MENU) 위치 번호다. 2·3차 메뉴(백로그 5 … 알림 설정 16, 관리 그룹 3~12)가 사이에 들어갈 자리를 비워 둔다.
- 메뉴 그룹 2개(wini-work, wini-work 관리)는 메뉴 유형 MENU로, 위 7개는 PROGRAM으로 등록한다.
- 숨김 프로그램은 없다(C-3). 이슈 상세·이슈 만들기·전환은 다이얼로그이고, 단독 라우트 `/issue/:issueKey`는 `useStandaloneMenuContext`로 이슈 목록 메뉴의 ID·권한을 빌려 쓴다.

## 3. 공통 묶음

여러 프로그램에 같이 넣는 액션 묶음이다. 4장의 프로그램별 표가 이 묶음을 참조한다.

### 3.1 [CODE] 공통코드 — 7개 프로그램 모두

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `system/code` | w-jira 서버가 사용자 토큰·메뉴 ID로 시스템서비스 공통코드를 읽는다(캐시 갱신) | D-7 |

### 3.2 [CTX] 컨텍스트 바 + 이슈 만들기 — 컨텍스트 바가 있는 5개 프로그램

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/project` | 프로젝트 선택 펼침 검색, 이슈 만들기 프로젝트 선택(`editableOnly`) | COM-01, ISS-01 |
| SELECT | `w-jira/project/recent` | 최근 프로젝트 | COM-01 |
| SELECT | `w-jira/project/*` | 현재 프로젝트 정보·내 역할 | COM-01 |
| INSERT | `w-jira/project/*/favorite` | 별표 켜기 | COM-01 |
| DELETE | `w-jira/project/*/favorite` | 별표 끄기 | COM-01 |
| INSERT | `w-jira/project/*/visit` | 프로젝트 방문 기록 | COM-01 |
| SELECT | `w-jira/code/*` | 유형·우선순위 선택 목록 | ISS-01 |
| SELECT | `w-jira/project/*/assignee-candidate` | 담당자 후보(관리자·멤버). `includeViewer=true`면 @멘션·보고자 후보(뷰어 포함) | ISS-01, ISS-03 |
| SELECT | `w-jira/project/*/parent-candidate` | 상위 이슈 후보 | ISS-01 |
| INSERT | `w-jira/issue` | 이슈 만들기(빠른 생성 포함) | ISS-01, ISS-02 9번, AGL-01 9번, ISS-03 5번 |

### 3.3 [DETAIL] 이슈 상세 다이얼로그·전환 — 이슈를 여는 3개 프로그램(내 이슈·이슈 목록·이슈 보드)

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/issue/*` | 이슈 상세(열람 기록 포함) | ISS-03 |
| UPDATE | `w-jira/issue/*` | 필드 인라인 수정 | ISS-03, ISS-02 7번 |
| DELETE | `w-jira/issue/*` | 관리자 소프트 삭제(C-14) | ISS-03 3번 |
| SELECT | `w-jira/issue/*/transition` | 가능한 전환 목록 | ISS-03 12번, ISS-02 8번 |
| UPDATE | `w-jira/issue/*/status` | 상태 전환 실행(전환 화면 포함) | ISS-04, AGL-01 화면 B |
| SELECT | `w-jira/issue/*/activity` | 활동(댓글·이력) | ISS-03 8번 |
| INSERT | `w-jira/issue/*/comment` | 댓글 작성 | ISS-03 9번 |
| UPDATE | `w-jira/issue/*/comment/*` | 댓글 수정 | ISS-03 10번 |
| DELETE | `w-jira/issue/*/comment/*` | 댓글 삭제 | ISS-03 10번 |

이슈 공유 링크(단독 라우트 `/issue/:issueKey`)는 이슈 목록 메뉴 권한을 빌려 쓰므로 이슈 목록의 [DETAIL]로 검사된다.

## 4. 프로그램별 액션

### WINIWORK_MY_ISSUE — 내 이슈 (SCR-MY-01) · 22건

[CODE] 1 + [CTX] 10 + [DETAIL] 9 + 아래 2 (`w-jira/project/recent`는 [CTX]에 포함)

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/my-issue` | 탭별 내 이슈 | MY-01 1·3번 |
| SELECT | `w-jira/my-issue/count` | 탭 건수 | MY-01 1번 |

### WINIWORK_PROJECT_LIST — 프로젝트 (SCR-PRJ-01·02) · 15건

[CODE] 1 + [CTX] 10 + 아래 4

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/project/availability` | 키·이름 중복 검사 | PRJ-02 B1·B2 |
| SELECT | `w-jira/project/template` | 템플릿 목록·미리보기 | PRJ-02 A |
| INSERT | `w-jira/project` | 프로젝트 만들기. 서버가 기타1(custom1Status) 권한을 다시 검사 | PRJ-02, index 4.2 |
| SELECT | `w-jira/commonUser` | 리드 선택·리드 검색 조건(사용자 사본, common 모듈 API) | PRJ-01 검색, PRJ-02 B3 |

### WINIWORK_ISSUE_LIST — 이슈 목록 (SCR-ISS-02) · 23건

[CODE] 1 + [CTX] 10 + [DETAIL] 9 + 아래 3

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/issue` | 이슈 검색 | ISS-02 3·6번 |
| SELECT | `w-jira/issue/status-option` | 검색용 상태 목록 | ISS-02 3번 |
| SELECT | `w-jira/commonUser` | 담당자 조건 "사용자" 선택 | ISS-02 3번 |

### WINIWORK_ISSUE_BOARD — 이슈 보드 (SCR-AGL-01) · 21건

[CODE] 1 + [CTX] 10 + [DETAIL] 9 + 아래 1

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/project/*/board` | 보드(열·카드·전환) | AGL-01 |

### WINIWORK_PROJECT_MANAGEMENT — 프로젝트 관리 (SCR-PAD-01~04) · 30건

[CODE] 1 + [CTX] 10 + 아래 19

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| UPDATE | `w-jira/project/*` | 프로젝트 정보 수정 | PAD-01 |
| SELECT | `w-jira/project/*/member` | 멤버 목록 | PAD-02 A |
| INSERT | `w-jira/project/*/member` | 멤버 등록 | PAD-02 B |
| DELETE | `w-jira/project/*/member` | 멤버 제거(여러 명, 담당 이슈 처리) | PAD-02 D |
| UPDATE | `w-jira/project/*/member/*` | 멤버 수정(역할·투입) | PAD-02 C |
| SELECT | `w-jira/project/*/member/allocation-check` | 투입률 합계 검사 | PAD-02 B·C 5번 |
| SELECT | `w-jira/project/*/member/*/history` | 멤버 변경 이력 | PAD-02 C 3번 | V7(2026-12-02) |
| SELECT | `w-jira/project/*/member/*/assigned-issue` | 미해결 담당 이슈 목록(최대 20건) | PAD-02 C·D 2번 | V7(2026-12-02) |
| SELECT | `w-jira/project-role` | 역할별 권한 보기 | PAD-02 2번 |
| SELECT | `w-jira/commonUser` | 멤버 등록 사용자 검색 | PAD-02 B1 |
| SELECT | `w-jira/project/*/workflow` | 워크플로 조회 | PAD-03 A |
| INSERT | `w-jira/project/*/workflow/status` | 상태 추가 | PAD-03 B |
| UPDATE | `w-jira/project/*/workflow/status-order` | 상태 순서 | PAD-03 1번 |
| UPDATE | `w-jira/project/*/workflow/status/*` | 상태 수정(범주 변경 C-11) | PAD-03 2·3번 |
| DELETE | `w-jira/project/*/workflow/status/*` | 상태 삭제 | PAD-03 C |
| SELECT | `w-jira/project/*/workflow/status/*/deletion-check` | 상태 삭제 사전 검사 | PAD-03 C |
| INSERT | `w-jira/project/*/workflow/transition` | 전환 추가 | PAD-03 9번 |
| UPDATE | `w-jira/project/*/workflow/transition/*` | 전환 이름 수정 | PAD-03 7번 |
| DELETE | `w-jira/project/*/workflow/transition/*` | 전환 삭제 | PAD-03 7번 |
| SELECT | `w-jira/project/*/board/setting` | 보드 설정 조회 | PAD-04 |
| UPDATE | `w-jira/project/*/board/setting` | 보드 설정 저장 | PAD-04 9번 |

담당 이슈 넘길 대상(`assignee-candidate`)은 [CTX]에 이미 있다.

### WINIWORK_PROJECT_ROLE — 프로젝트 역할·권한 (SCR-ADM-01) · 4건

[CODE] 1 + 아래 3 (컨텍스트 바 없음)

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/project-role` | 역할 정의·권한표 | ADM-01 2·3번 |
| SELECT | `w-jira/admin/project` | 프로젝트별 역할 인원 | ADM-01 4·5번 |
| SELECT | `w-jira/admin/project/*/member` | 프로젝트·역할별 구성원 팝업 | ADM-01 6번 |

### WINIWORK_DATA_ADMIN — 데이터 관리 (SCR-ADM-02) · 9건

[CODE] 1 + 아래 8 (컨텍스트 바 없음)

| authType | URI 패턴 | 용도 | 근거 화면 | 비고 |
|---|---|---|---|---|
| SELECT | `w-jira/migration/precondition` | 사용자 사본 건수·마지막 수신 시각 | ADM-02 2번 | |
| SELECT | `w-jira/migration/run` | 실행 이력 | ADM-02 화면 B | |
| SELECT | `w-jira/migration/run/*` | 실행 상세·건수 | ADM-02 6번, 화면 B | |
| SELECT | `w-jira/migration/run/*/error` | 오류 행 | ADM-02 7번 | |
| INSERT | `w-jira/migration/run/*/execute` | 이관 실행 | ADM-02 8번 | |
| SELECT | `w-jira/migration/template` | 양식 내려받기 | ADM-02 3번 | 명세 밖 컨트롤러 |
| INSERT | `w-jira/migration/validate` | 파일 업로드 + 사전 검증(multipart, 실행 이력 VALIDATED 생성) | ADM-02 5번 | 명세 밖 컨트롤러 |
| SELECT | `w-jira/migration/run/*/report` | 결과 리포트·오류 행 내려받기(저장된 행으로 그때 생성) | ADM-02 7번, 화면 B | 명세 밖 컨트롤러 |

### 합계

| 프로그램 | 건수 |
|---|---|
| WINIWORK_MY_ISSUE | 46 (V8 +1, V11 +1, V12 +2, V13 +7, V14 +4, V15 +4, V16 +2, V17 +1, V18 +2) |
| WINIWORK_PROJECT_LIST | 19 (V11 +1, V12 +2, V15 +1) |
| WINIWORK_ISSUE_LIST | 50 (V8 +1, V11 +1, V12 +2, V13 +7, V14 +4, V15 +4, V16 +2, V17 +1, V18 +2, V19 +2, V20 +1) |
| WINIWORK_ISSUE_BOARD | 48 (V8 +4, V11 +1, V12 +2, V13 +7, V14 +4, V15 +4, V16 +2, V17 +1, V18 +2) |
| WINIWORK_PROJECT_MANAGEMENT | 46 (V7 +2, V8 +1, V11 +7, V12 +5, V15 +1) |
| WINIWORK_PROJECT_ROLE | 4 |
| WINIWORK_DATA_ADMIN | 9 |
| WINIWORK_SPRINT_MANAGEMENT | 52 (V8 29, V11 +1, V12 +2, V13 +7, V14 +4, V15 +4, V16 +2, V17 +1, V18 +2) |
| WINIWORK_REPORT | 53 (V9 24, V10 +5, V11 +2, V12 +2, V13 +7, V14 +4, V15 +4, V16 +2, V17 +1, V18 +2) |
| WINIWORK_RELEASE | 45 (V11 23, V12 +2, V13 +7, V14 +4, V15 +4, V16 +2, V17 +1, V18 +2) |
| 합계 | 372 (V6 124 + V7 2 + V8 36 + V9 24 + V10 5 + V11 37 + V12 19 + V13 42 + V14 24 + V15 26 + V16 12 + V17 6 + V18 12 + V19 2 + V20 1) |

## 5. 메뉴 권한 (V6 마이그레이션에 반영)

등록 SQL은 `services/system/src/main/resources/db/migration/V6__wini_work_menu.sql`이다. 게이트웨이는 그룹의 메뉴 권한(조회·등록·수정·삭제)과 위 액션을 함께 본다. 프로젝트 안의 동작은 서버가 프로젝트 역할로 다시 막으므로, 메뉴 권한은 넓게 주고 역할로 좁힌다.

| 권한그룹 | 메뉴 | 조회·등록·수정·삭제 | 출력·내려받기·관리·기타2·3 | 기타1(프로젝트 만들기) |
|---|---|---|---|---|
| `WINIWORK_USER` (wini-work 사용자, 상위 그룹 `WINIWORK_ADMIN`) | 메뉴 그룹 wini-work + 내 이슈·프로젝트·이슈 목록·이슈 보드·프로젝트 관리 | ALLOW | NONE | NONE |
| `WINIWORK_ADMIN` (wini-work 관리자) | 메뉴 그룹 2개 + 7개 메뉴 전체 | ALLOW | ALLOW | ALLOW |
| `ADMIN` (최상위관리자) | 메뉴 그룹 2개 + 7개 메뉴 전체 | ALLOW | ALLOW | ALLOW |

- **프로젝트 만들기(기타1)**: 기본으로 `WINIWORK_ADMIN`·`ADMIN`만 갖는다. 일반 사용자에게도 열려면 권한관리 화면에서 `WINIWORK_USER`의 "프로젝트" 메뉴 기타1을 켠다.
- **`WINIWORK_ADMIN`**: 일반 화면 권한까지 모두 포함하므로 `WINIWORK_USER`에 따로 넣지 않아도 된다.
- **사용자 소속**: 사용자를 권한그룹에 넣는 일은 SQL에 넣지 않았다. 권한별사용자관리 화면에서 지정한다.
- **적용 후 동기화**: SQL을 적용한 뒤에는 메뉴 권한·프로그램 액션 전체 동기화를 실행해야 게이트웨이와 각 서비스에 반영된다(설계문서 D-8).

## 6. 2차 백로그·스프린트 (V8, 2026-12-02)

등록 SQL은 `services/system/src/main/resources/db/migration/V8__wini_work_sprint.sql`이다. 적용한 뒤 메뉴 권한·프로그램 액션 전체 동기화를 실행해야 게이트웨이에 반영된다.

**메뉴·메뉴 권한**: 백로그 메뉴를 wini-work 그룹 5번 자리(V6가 비워 둔 자리)에 추가했다. 메뉴 권한은 V6와 같다.
- `ADMIN`·`WINIWORK_ADMIN`: 전체
- `WINIWORK_USER`: 조회·등록·수정·삭제

스프린트 쓰기는 서버가 프로젝트 역할(관리자·멤버)과 기능 설정으로 다시 막는다.

### WINIWORK_SPRINT_MANAGEMENT — 백로그 (SCR-AGL-03·04) · 29건

[CODE] 1 + [CTX] 10 + [DETAIL] 9 + 아래 9

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/project/*/backlog` | 백로그(스프린트·이슈·에픽 진행·새 스프린트 기본값) | AGL-03 |
| UPDATE | `w-jira/project/*/backlog/rank` | 이슈 이동·순위(끌어 놓기·이동 메뉴) | AGL-03 8·12번 |
| SELECT | `w-jira/project/*/sprint` | 계획·진행 중 스프린트(이슈 상세 스프린트 칸) | ISS-03 2차 |
| INSERT | `w-jira/project/*/sprint` | 스프린트 만들기 | AGL-04 화면 A |
| UPDATE | `w-jira/project/*/sprint/*` | 스프린트 편집 | AGL-04 화면 A |
| DELETE | `w-jira/project/*/sprint/*` | 계획 스프린트 삭제 | AGL-03 7번 |
| UPDATE | `w-jira/project/*/sprint/*/start` | 스프린트 시작 | AGL-04 화면 B |
| SELECT | `w-jira/project/*/sprint/*/completion` | 완료 요약 | AGL-04 화면 C |
| UPDATE | `w-jira/project/*/sprint/*/complete` | 스프린트 완료 | AGL-04 화면 C |

이슈 만들기(빠른 생성의 `sprintId`)와 추정 입력(`storyPoints`)은 [CTX]·[DETAIL]의 `w-jira/issue`·`w-jira/issue/*`를 쓴다.

### 다른 프로그램에 더한 액션

| 프로그램 | authType | URI 패턴 | 용도 |
|---|---|---|---|
| `WINIWORK_ISSUE_BOARD` | SELECT | `w-jira/project/*/sprint` | 이슈 상세 스프린트 칸 |
| `WINIWORK_ISSUE_BOARD` | UPDATE | `w-jira/project/*/sprint/*` | 스크럼 보드 스프린트 편집(AGL-02 3번) |
| `WINIWORK_ISSUE_BOARD` | SELECT | `w-jira/project/*/sprint/*/completion` | 스크럼 보드 스프린트 완료 요약 |
| `WINIWORK_ISSUE_BOARD` | UPDATE | `w-jira/project/*/sprint/*/complete` | 스크럼 보드 스프린트 완료 |
| `WINIWORK_MY_ISSUE` | SELECT | `w-jira/project/*/sprint` | 이슈 상세 스프린트 칸 |
| `WINIWORK_ISSUE_LIST` | SELECT | `w-jira/project/*/sprint` | 이슈 상세 스프린트 칸(공유 링크 단독 라우트 포함) |
| `WINIWORK_PROJECT_MANAGEMENT` | UPDATE | `w-jira/project/*/feature/*` | 기능 켜기·끄기(PAD-07) |

- 켜진 기능 목록은 프로젝트 정보 조회(`w-jira/project/*`, 기존 [CTX])의 `enabledFeatures`로 받으므로 따로 등록하지 않는다.
- 스크럼 보드는 기존 `w-jira/project/*/board`가 그대로 준다(`boardType`·`sprint`).

## 7. 2차 보고서 (V9, 2026-12-03)

등록 SQL은 `services/system/src/main/resources/db/migration/V9__wini_work_report.sql`이다. 보고서 메뉴를 wini-work 그룹 9번 자리에 추가했고, 메뉴 권한은 V6와 같다.
스프린트 완료 다이얼로그·스크럼 보드는 이 메뉴 주소로 옮겨 가므로 그 프로그램에는 액션을 더하지 않았다.

### WINIWORK_REPORT — 보고서 (SCR-RPT-01) · 29건

[CODE] 1 + [CTX] 10 + [DETAIL] 9 + 아래 9(V9 4 + V10 5)

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/project/*/sprint` | 이슈 상세 스프린트 칸(표의 이슈 키로 상세를 연다) | ISS-03 2차 |
| SELECT | `w-jira/project/*/report/sprint` | 보고서 스프린트 목록(진행 중·완료) | RPT-01 4번 |
| SELECT | `w-jira/project/*/report/sprint/*` | 스프린트 보고서·번다운 | RPT-01 화면 A |
| SELECT | `w-jira/project/*/report/velocity` | 속도 차트 | RPT-01 화면 B 1번 |
| SELECT | `w-jira/project/*/report/cumulative-flow` | 누적 흐름도(V10) | RPT-01 USR-RPT-004 |
| SELECT | `w-jira/project/*/report/created-resolved` | 생성 대비 해결(V10) | RPT-01 USR-RPT-007 |
| SELECT | `w-jira/project/*/report/distribution` | 필드별 분포(V10) | RPT-01 USR-RPT-009 |
| SELECT | `w-jira/project/*/report/epic` | 에픽 보고서 에픽 목록(V10) | RPT-01 USR-RPT-006 |
| SELECT | `w-jira/project/*/report/epic/*` | 에픽 보고서(V10) | RPT-01 USR-RPT-006 |

보드 추가 설정(PAD-04 화면 B)은 기존 `w-jira/project/*/board/setting`·`w-jira/project/*/board` 응답·요청을 넓혀 새 액션이 없다.

## 8. 2차 버전·릴리스 (V11, 2026-12-03)

등록 SQL은 `services/system/src/main/resources/db/migration/V11__wini_work_release.sql`이다. 릴리스 메뉴(program: release)를 wini-work 그룹 8번 자리(보고서 앞)에 둔다.
메뉴 권한은 V9와 같다(ADMIN·WINIWORK_ADMIN 전체, WINIWORK_USER 조회·등록·수정·삭제). 프로젝트 안에서는 서버가 다시 막는다(관리는 프로젝트 관리자, 조회는 역할 전원).

### WINIWORK_RELEASE — 릴리스 (SCR-AGL-05) · 23건

[CODE] 1 + [CTX] 10 + [DETAIL] 9 + 아래 3

| authType | URI 패턴 | 용도 | 근거 화면 |
|---|---|---|---|
| SELECT | `w-jira/project/*/sprint` | 이슈 상세 스프린트 칸 | ISS-03 2차 |
| SELECT | `w-jira/project/*/version` | 버전 목록(이슈 상세 버전 칸 선택지 겸) | AGL-05 화면 A |
| SELECT | `w-jira/project/*/version/*` | 버전 상세(이슈·릴리스 노트) | AGL-05 화면 B·C |

### 다른 프로그램에 더한 액션 (V11)

| 프로그램 | authType | URI 패턴 | 용도 |
|---|---|---|---|
| 내 이슈·프로젝트·이슈 목록·이슈 보드·백로그·보고서 (6) | SELECT | `w-jira/project/*/version` | 이슈 만들기 수정 버전 칸, 이슈 상세 수정·영향 버전 칸 |
| 프로젝트 관리 | SELECT | `w-jira/project/*/version` | 버전 탭 목록 |
| 프로젝트 관리 | INSERT | `w-jira/project/*/version` | 버전 만들기 |
| 프로젝트 관리 | UPDATE | `w-jira/project/*/version/*` | 편집, 순서(`version/order`), 병합(`version/merge`) |
| 프로젝트 관리 | DELETE | `w-jira/project/*/version/*` | 삭제(`?replaceWith=`) |
| 프로젝트 관리 | UPDATE | `w-jira/project/*/version/*/release` | 릴리스(미완료 이슈 이동) |
| 프로젝트 관리 | UPDATE | `w-jira/project/*/version/*/unrelease` | 릴리스 취소 |
| 프로젝트 관리 | UPDATE | `w-jira/project/*/version/*/archive` | 보관·보관 해제 |
| 보고서 | SELECT | `w-jira/project/*/report/version/*` | 버전 보고서(RPT-01) |

## 9. 2차 구성요소·레이블 (V12, 2026-12-03)

등록 SQL은 `services/system/src/main/resources/db/migration/V12__wini_work_component_label.sql`이다. 새 메뉴는 없다(구성요소는 프로젝트 관리 탭).

| 프로그램 | authType | URI 패턴 | 용도 |
|---|---|---|---|
| 내 이슈·프로젝트·이슈 목록·이슈 보드·백로그·보고서·릴리스·프로젝트 관리 (8) | SELECT | `w-jira/project/*/component` | 이슈 만들기·상세 구성요소 칸 선택지(프로젝트 관리는 구성요소 탭 목록 겸) |
| 같은 8곳 | SELECT | `w-jira/project/*/label` | 레이블 자동 완성(프로젝트 관리는 보드 설정 빠른 필터 레이블 조건 겸) |
| 프로젝트 관리 | INSERT | `w-jira/project/*/component` | 구성요소 만들기 |
| 프로젝트 관리 | UPDATE | `w-jira/project/*/component/*` | 구성요소 편집 |
| 프로젝트 관리 | DELETE | `w-jira/project/*/component/*` | 구성요소 삭제(`?replaceWith=`) |

보드 카드 레이블·빠른 필터 레이블 조건·필드별 분포 레이블·구성요소는 기존 보드·보드 설정·보고서 API 응답·요청을 넓혀 새 액션이 없다.

## 10. 2차 이슈 링크 (V13, 2026-12-03)

등록 SQL은 `services/system/src/main/resources/db/migration/V13__wini_work_issue_link.sql`이다. 새 메뉴는 없다.
이슈 상세를 여는 프로그램 6곳(내 이슈·이슈 목록·이슈 보드·백로그·보고서·릴리스)에 아래 7건씩(42건)을 넣는다. 단독 라우트는 이슈 목록 권한을 쓴다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| SELECT | `w-jira/issue-link-type` | 링크 유형 선택지 |
| SELECT | `w-jira/issue/*/link` | 연결된 이슈·웹 링크 |
| INSERT | `w-jira/issue/*/link` | 이슈 링크 추가 |
| DELETE | `w-jira/issue/*/link/*` | 이슈 링크 해제 |
| SELECT | `w-jira/issue/*/link-candidate` | 링크 대상 검색 |
| INSERT | `w-jira/issue/*/web-link` | 웹 링크 추가 |
| DELETE | `w-jira/issue/*/web-link/*` | 웹 링크 삭제 |

## 11. 2차 작업 로그 (V14, 2026-12-03)

등록 SQL은 `services/system/src/main/resources/db/migration/V14__wini_work_worklog.sql`이다. 새 메뉴는 없다.
이슈 상세를 여는 프로그램 6곳(내 이슈·이슈 목록·이슈 보드·백로그·보고서·릴리스)에 아래 4건씩(24건)을 넣는다. 최초·남은 예상 수정은 이슈 수정(`PATCH w-jira/issue/*`)을 그대로 쓴다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| SELECT | `w-jira/issue/*/worklog` | 작업 로그 목록·합계 |
| INSERT | `w-jira/issue/*/worklog` | 작업 로그 기록 |
| UPDATE | `w-jira/issue/*/worklog/*` | 작업 로그 편집 |
| DELETE | `w-jira/issue/*/worklog/*` | 작업 로그 삭제(`restoreRemaining`) |

## 12. 2차 첨부 (V15, 2026-12-03)

등록 SQL은 `services/system/src/main/resources/db/migration/V15__wini_work_attachment.sql`이다. 새 메뉴는 없다.

이슈 상세를 여는 프로그램 6곳(내 이슈·이슈 목록·이슈 보드·백로그·보고서·릴리스)에 아래 3건씩(18건)을 넣는다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| SELECT | `w-jira/issue/*/attachment` | 첨부 목록(서명 ID 포함) |
| INSERT | `w-jira/issue/*/attachment` | 첨부 추가(공통 파일 fileId) |
| DELETE | `w-jira/issue/*/attachment/*` | 첨부 삭제 |

이슈를 만들거나 여는 프로그램 8곳(위 6곳 + 프로젝트·프로젝트 관리)에 아래 1건씩(8건)을 넣는다. 화면 연결(X-Menu-Id)로 부르므로 DEFAULT 프로그램의 `*/commonFile/prepareUpload`로는 검사되지 않는다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| INSERT | `w-jira/commonFile/prepareUpload` | 파일 올리기 준비(presigned URL) - 이슈 만들기 9번·상세 첨부 |

내려받기·미리 보기(`commonFile/download/*`·`preview/*`)는 게이트웨이가 서명 ID로 로그인 없이 통과시키므로 등록하지 않는다. 이슈 만들기의 첨부는 기존 `INSERT w-jira/issue`에 `attachmentFileIds`로 담는다.

## 13. 2차 이슈 보관·복원 (V16, 2026-12-04)

등록 SQL은 `services/system/src/main/resources/db/migration/V16__wini_work_issue_archive.sql`이다. 새 메뉴는 없다.
이슈 상세를 여는 프로그램 6곳(내 이슈·이슈 목록·이슈 보드·백로그·보고서·릴리스)에 아래 2건씩(12건)을 넣는다. 목록의 "보관 이슈 포함"은 기존 `SELECT w-jira/issue`에 `includeArchived` 조건만 더한다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| INSERT | `w-jira/issue/*/archive` | 보관(관리자, 하위 작업 포함) |
| DELETE | `w-jira/issue/*/archive` | 복원(관리자) |

## 14. 2차 이슈 복제 (V17, 2026-12-04)

등록 SQL은 `services/system/src/main/resources/db/migration/V17__wini_work_issue_clone.sql`이다. 새 메뉴는 없다.
이슈 상세를 여는 프로그램 6곳(내 이슈·이슈 목록·이슈 보드·백로그·보고서·릴리스)에 아래 1건씩(6건)을 넣는다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| INSERT | `w-jira/issue/*/clone` | 이슈 복제(하위 작업·링크·첨부 선택) |

## 15. 2차 이슈 이동 (V18, 2026-12-04)

등록 SQL은 `services/system/src/main/resources/db/migration/V18__wini_work_issue_move.sql`이다. 새 메뉴는 없다.
이슈 상세를 여는 프로그램 6곳(내 이슈·이슈 목록·이슈 보드·백로그·보고서·릴리스)에 아래 2건씩(12건)을 넣는다. 대상 프로젝트 목록과 담당자 후보는 기존 [CTX] 액션(`w-jira/project`·`w-jira/project/*/assignee-candidate`)을 쓴다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| SELECT | `w-jira/issue/*/move` | 이동 미리 보기(예상 새 키·상태 매핑 행·필드 영향) |
| INSERT | `w-jira/issue/*/move` | 이동 실행 |

## 16. 2차 일괄 변경 (V19, 2026-12-04)

등록 SQL은 `services/system/src/main/resources/db/migration/V19__wini_work_issue_bulk.sql`이다. 새 메뉴는 없다.
일괄 변경은 이슈 목록에서만 열므로 이슈 목록 프로그램에만 아래 2건을 넣는다. 버튼은 이슈 목록 메뉴 기타1(일괄 변경) 권한으로 보인다. 담당자 후보는 기존 [CTX] `w-jira/project/*/assignee-candidate`를 쓴다.

| authType | URI 패턴 | 용도 |
|---|---|---|
| SELECT | `w-jira/issue/bulk/transition` | 선택 이슈의 공통 전환 |
| INSERT | `w-jira/issue/bulk` | 일괄 편집·상태 전환·삭제 실행(200건) |

## 17. 2차 이슈 목록 CSV 내보내기 (V20, 2026-12-04)

등록 SQL은 `services/system/src/main/resources/db/migration/V20__wini_work_issue_export.sql`이다. 새 메뉴는 없다.
내보내기는 조회 권한을 그대로 쓰므로 이슈 목록 프로그램에 SELECT 1건을 넣는다. 파일 응답이라 명세 밖 컨트롤러다(`IssueExportFileApiController`).

| authType | URI 패턴 | 용도 | 비고 |
|---|---|---|---|
| SELECT | `w-jira/issue/export` | 목록 조건 그대로 CSV(5,000건, 화면 열·전체 필드) | 명세 밖 컨트롤러 |
