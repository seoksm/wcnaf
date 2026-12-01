# wini-work — 설계 문서 모음

> 생성일 2026-11-26 · 서비스 뼈대 구축 시점 기준
>
> 2026-12-01 갱신 · D-4~D-8, 프로젝트 멤버 투입 정보, 이슈 유형 공통코드, CDC 초기 적재, 공통코드 조회·캐시, 시스템서비스 등록 추가

---

## 결정 사항

| # | 결정 | 내용 |
|---|---|---|
| D-1 | 표시명 / 코드명 분리 | 화면·문서 표시명은 **wini-work**, 내부 코드명(폴더·DB·API 경로·패키지)은 `w-jira`. 사용자에게 노출되는 곳에는 코드명을 쓰지 않는다. |
| D-2 | smart-asset과 독립 운영 | smart-asset의 서비스데스크 티켓(`ticket`)과 데이터·API를 공유하지 않는다. 별도 DB(`w-jira`), 별도 게이트웨이 라우트(`/api/v1/w-jira/**`). 사용자·권한 정보는 다른 서비스와 마찬가지로 system 서비스의 CDC(Kafka)로 받는다. |
| D-3 | 템플릿 기반 구축 | `extras/service_template.zip` 구조를 따르되, 템플릿 이후 smart-asset에 적용된 보안 보강(라이브러리 버전 고정 제거, DB/S3 자격증명 환경변수화, docker 환경 Swagger 비활성화)을 처음부터 반영했다. |
| D-4 | 이슈 유형 계층은 공통코드 그룹코드로 표현 (2026-12-01) | 공통코드에 계층 칸이 없으므로 유형이 속한 그룹코드(상위코드)로 계층을 정한다. 구조는 아래 "이슈 유형 공통코드" 참고. |
| D-5 | 사용자 사용 중지는 시스템서비스와 동일 (2026-12-01) | 시스템서비스는 사용자를 지우지 않고 `status=DISABLE`로 바꾸고 세션을 끊는다. CDC로는 삭제(`op=d`) 메시지가 오고, 공통 모듈이 사본(`common_user`)을 `DISABLE`로 바꾼다(행은 남음). wini-work는 사본 상태만 본다 — `DISABLE` 사용자는 담당자·멤버 선택 목록에서 빼고, 기존 이슈·댓글·이력·멤버 행에는 이름과 "(사용 중지)"를 표시한다. 멤버 행은 자동으로 지우지 않는다. 사본에는 `ENABLE`/`DISABLE`만 있어 퇴사·휴직은 구분할 수 없다(smart-asset과 같은 제약). |
| D-6 | CDC 초기 적재는 시스템서비스 전체 동기화 API (2026-12-01 확인) | 아래 "CDC 초기 적재" 참고. |
| D-7 | 공통코드는 시스템서비스 API 조회 + 서버 캐시, 인증은 사용자 토큰과 `X-Menu-Id` 전달 (2026-12-01) | 아래 "공통코드 조회·캐시" 참고. |
| D-8 | 시스템서비스 메뉴·프로그램·API 액션·권한그룹·공통코드는 마이그레이션 SQL로 등록 (2026-12-01) | 아래 "시스템서비스 등록" 참고. |

---

## 도메인 구성 계획 (초안)

| 단계 | 도메인 패키지 | 역할 |
|---|---|---|
| **MVP** | `project` | 프로젝트와 키(예: `WW`), 기본 설정, 이슈 번호 카운터, 즐겨찾기·최근 방문 |
| | `projectMember` | 멤버와 역할(관리자·멤버·뷰어), 투입 시작·종료일, 투입률(%), 투입률 초과 사유, 멤버 변경 이력 |
| | `issue` | 유형·상태·우선순위·해결 상태·담당자·보고자·상위이슈(에픽), 프로젝트별 번호(`WW-123`), 소프트 삭제, 최근 본 이슈 |
| | `issueComment` | 댓글 |
| | `issueHistory` | 필드 변경 이력, 활동 로그 |
| | `workflow` | 상태(범주·초기 상태)와 전환(프로젝트별) |
| | `board` | 칸반 열, 열-상태 매핑, WIP |
| | `migration` | 기준정보 이관 실행·오류 행(SCR-ADM-02) |
| **2차** | `sprint`, `version` | 스프린트, 릴리스·마일스톤 |
| | `issueLink` | 관계(blocks, relates, duplicates) |
| | `label`, `component` | 분류 |
| | `issueAttachment`, `worklog` | 첨부(common 파일·MinIO 연동), 작업시간 |
| **3차** | `issueFilter`, `dashboard`, `watcher` | 저장 검색, 대시보드, 알림(Kafka 이벤트) |

- 이슈 번호 채번은 smart-asset의 자산코드 시퀀스 방식(`V6__asset_code_sequence.sql`)을 참고해 프로젝트별 시퀀스로 구현한다
  (코드 참고만 하며 smart-asset DB를 쓰지는 않는다).
- 클래스 관계는 [`w-jira-class-diagram.mmd`](../../w-jira-class-diagram.mmd) 참고(2026-12-01 MVP 화면 기준으로 보완).

### MVP 데이터 모델 (2026-12-01)

MVP 화면설계서 15개 화면과 확정 사항(C-1~C-14, D-1~D-8)을 기준으로 엔티티와 필드를 채웠다. 필드 목록은 클래스 다이어그램에 있고, 여기에는 다이어그램만으로는 알 수 없는 규칙을 적는다.

스키마는 [`V1__mvp_schema.sql`](../../src/main/resources/db/migration/V1__mvp_schema.sql)이다(18개 테이블).
- 형식·범위 규칙은 DB 제약으로도 막는다: 키 형식, 이름 유일, 기간 짝, 투입 정보 짝·범위, 초기 상태 1개, 해결 상태·일시 짝, 삭제 짝.
- enum 칸은 smart-asset처럼 애플리케이션이 막는다.
- 사용자 ID에는 FK를 걸지 않는다. CDC 사본이 늦게 들어올 수 있기 때문이다.

| 엔티티 | 핵심 규칙 | 근거 |
|---|---|---|
| Project | 키는 영대문자로 시작하는 2~10자이고, 휴지통을 포함해 유일하며 바꿀 수 없다. 이름은 2~80자이고 휴지통을 빼고 유일하다(공백·대소문자 무시). 진행 상태는 ACTIVE·CLOSED 두 값이다. 보관·휴지통(2차)은 별도 필드로 나중에 추가한다. 아이콘은 키 글자와 배경색만 둔다 | PRJ-02, PAD-01, C-7·C-8·C-12 |
| IssueNumberSequence | 프로젝트별 마지막 번호. `INSERT … ON CONFLICT (project_id) DO UPDATE SET last_seq = last_seq + 1 RETURNING`으로 동시 요청에도 안전하게 발급한다. 삭제된 이슈 번호도 다시 쓰지 않는다 | README 위 문단, C-14 |
| ProjectMember / History | (projectId, userId) 유일. 역할·투입 변경과 제거는 History에 남긴다. 리드는 뷰어 변경·제거 불가, 마지막 관리자는 강등 불가 | PAD-02, C-4·C-6·C-10 |
| ProjectFavorite / RecentVisit | 별표, 최근 방문. 최근 방문은 컨텍스트 바에서 프로젝트를 고를 때 갱신하고 사용자별 최근 5개를 보인다 | PRJ-01, COM-01, MY-01 |
| Workflow / Status / Transition | 프로젝트당 워크플로 1개. 상태마다 범주(TODO·IN_PROGRESS·DONE)를 반드시 정하고, 초기 상태는 정확히 1개다. 전환은 (출발, 도착) 쌍이 유일하다. 템플릿 3종의 초기값은 화면설계서 5.4를 따른다 | PAD-03, C-9 |
| Board / Column / ColumnStatus | MVP는 프로젝트당 칸반 보드 1개. 한 상태는 보드 안에서 한 열에만 매핑된다. WIP는 비우면 제한이 없다 | PAD-04, AGL-01 |
| Issue | 상태는 이름이 아니라 `statusId`로 참조한다(상태 이름은 바뀔 수 있음). 유형·우선순위·해결 상태는 공통코드 코드값이다. 해결 상태·해결 일시는 완료 범주에 들어갈 때 넣고 나올 때 비운다. 삭제는 관리자 소프트 삭제다. 동시 편집은 `version` 낙관적 잠금으로 막는다. 수정 일시는 필드 변경·댓글 중 마지막 시각이다 | ISS-01·03·04, C-11·C-13·C-14 |
| IssueComment | 공개 범위는 ALL·ADMIN_MEMBER·ADMIN 세 가지다. 삭제하면 `deletedAt`으로 숨기고 이력에 COMMENT_DELETE로 남긴다. @멘션은 MVP에서 본문 링크로만 둔다(알림은 3차) | ISS-03 |
| IssueHistory | 만들기·필드·전환·워크플로 변경·댓글 삭제·이슈 삭제를 남긴다. 표시용 값(`beforeDisplay`/`afterDisplay`)을 함께 저장해, 상태 이름이나 코드명이 바뀌어도 당시 값이 보이게 한다. 추가만 하고 수정하지 않는다 | ISS-03, PAD-03 |
| IssueView | 사용자·이슈별 최신 열람 1건. 내 이슈 "최근 본 이슈"는 30일 이내 20건을 보인다 | ISS-03, MY-01 |
| MigrationRun / Error | 기준정보 이관 실행 이력과 오류 행. 동시 실행은 1건만 허용한다. 결과 리포트와 "오류 행 내려받기"는 저장한 오류 행으로 그때 만들어서, MVP에 파일 저장소가 필요 없다 | ADM-02 |

- **우선순위 정렬**: 이슈에는 코드값만 저장하고, 서버가 캐시한 공통코드 정렬순서로 `CASE` 정렬한다(D-7, C-13).
- **화면별 사용자 설정**: 마지막 검색 조건, 보이는 열, 마지막 탭은 MVP에서 브라우저 저장소에 사용자 ID별로 둔다. 서버에는 저장하지 않는다.
- **CDC 마지막 수신 시각**(SCR-ADM-02): 공통 모듈 핸들러는 수신 시각을 따로 기록하지 않는다. 그래서 사용자 사본의 `update_at` 최댓값으로 표시한다.
- **2차 이후에 붙일 것**: 스프린트·버전·구성요소·레이블·링크·첨부·작업 로그, Issue의 보관·Rank, Project의 카테고리·보관·휴지통.

### 이벤트 (2026-12-01)

기능분석서 10.2에 따라 이벤트 발행 지점을 MVP부터 둔다. MVP에는 이 이벤트를 받는 쪽이 없다. 받는 쪽은 2차의 자동화·감사 로그와 3차의 알림·대시보드다. 정의는 [`eventSpec.yml`](../../src/main/resources/eventSpec.yml)에 있고, 빌드할 때 Producer·DTO가 생성된다(`eventSpec.md`도 자동 생성).

| 이벤트 | 토픽 | 발행 시점 |
|---|---|---|
| ProjectChanged | `wini.fct.w-jira.v1.project-changed` | 프로젝트 생성(PRJ-02)·정보 변경(PAD-01) |
| ProjectMemberChanged | `wini.fct.w-jira.v1.project-member-changed` | 멤버 등록·역할 변경·투입 변경·제거(PAD-02, 이관 포함) |
| IssueChanged | `wini.fct.w-jira.v1.issue-changed` | 이슈 생성·필드 수정·상태 전환·삭제(ISS-01·03·04, 보드 이동) |
| IssueCommentChanged | `wini.fct.w-jira.v1.issue-comment-changed` | 댓글 작성·수정·삭제(멘션 대상 포함 — 3차 알림용) |
| WorkflowChanged | `wini.fct.w-jira.v1.workflow-changed` | 상태·전환·범주 변경. 이슈가 일괄로 바뀌어도 이 1건만 낸다(C-11) |

- **페이로드**: 식별자와 변경 종류만 담는다(바뀐 필드 이름 목록 포함). 자세한 값은 받는 쪽이 API로 다시 읽는다. 권한이 있는 사람만 값을 보게 하려는 것이다.
- **발행 시점**: DB 커밋이 끝난 뒤(`@TransactionalEventListener(phase = AFTER_COMMIT)`). 커밋 전에 내면 롤백된 변경이 이벤트로 나갈 수 있다.
- **유실**: MVP는 받는 쪽이 없으므로 발행 실패는 로그만 남긴다. 2차 자동화를 만들 때 유실이 허용되는지 보고, 아웃박스 테이블 도입을 다시 검토한다.
- **토픽**: 운영 Kafka는 토픽 자동 생성이 꺼져 있다(`docker-compose.yml`의 `KAFKA_AUTO_CREATE_TOPICS_ENABLE`). 그래서 운영에 올리기 전에 위 5개 토픽을 미리 만든다.

### 프로젝트 멤버의 투입 정보 (2026-12-01 추가)

| 필드 | 형식 | 규칙 |
|---|---|---|
| `startDate`, `endDate` | 날짜, 선택 | 시작 ≤ 종료. 투입률과 함께 넣거나 둘 다 비운다 |
| `allocationRate` | 정수 1~100(%), 선택 | 같은 사용자의 다른 프로젝트 투입과 기간이 겹치는 구간의 합계가 100%를 넘으면 경고 |
| `overAllocationReason` | 문자열, 선택 | 합계 100% 초과일 때 화면에서 필수로 받고 저장을 허용한다(화면설계서 C-6). 이관으로 들어온 행은 비어 있을 수 있다 |

- 투입 상태(예정·투입 중·종료)는 저장하지 않고 조회 시 오늘 날짜로 계산한다.
- 투입 기간이 끝나도 역할은 자동으로 바꾸지 않는다(화면설계서 C-4).

### 이슈 유형 공통코드 (D-4)

시스템서비스 공통코드(3단계 트리)에 등록한다.

| 단계 | 코드 | 코드명 | 비고 |
|---|---|---|---|
| 1 그룹코드 | `WORK_ISSUE_TYPE` | wini-work 이슈 유형 | |
| 2 계층 | `LEVEL_EPIC` | 에픽 계층 | 코드값 고정. wini-work가 계층 판단에 쓴다 |
| | `LEVEL_STANDARD` | 표준 계층 | 〃 |
| | `LEVEL_SUB` | 하위 계층 | 〃 |
| 3 유형 | `EPIC` | 에픽 | `LEVEL_EPIC` 아래 |
| | `STORY`, `TASK`, `BUG` | 스토리, 작업, 버그 | `LEVEL_STANDARD` 아래 |
| | `SUBTASK` | 하위 작업 | `LEVEL_SUB` 아래 |

- 이슈(`issue.issueType`)에는 3단계 유형 코드값을 저장하고, 계층은 그 유형의 상위코드로 판단한다.
- 계층 규칙
  - 에픽 계층은 상위 이슈가 없다.
  - 표준 계층의 상위 이슈는 같은 프로젝트의 에픽만 올 수 있고, 생략할 수 있다.
  - 하위 계층은 같은 프로젝트의 표준 계층 이슈가 상위로 꼭 있어야 한다.
  - 화면설계서 SCR-ISS-01의 6번과 같은 규칙이다.
- 관리자는 2단계 계층 코드값을 바꾸거나 지우지 않는다(이름·순서만 변경).
- 3단계 유형은 추가할 수 있다. 예: 표준 계층에 "개선"을 넣는다.
- 3단계 유형 코드값은 이 그룹 안에서 겹치지 않아야 한다.
- 유형의 사용여부가 "미사용"이면 새 이슈에서 고를 수 없다. 이미 그 유형인 이슈는 그대로 보인다.
- 우선순위·해결 상태도 같은 방식으로 그룹코드를 둔다(계층 없이 2단계). 코드값은 화면설계서 C-13에서 확정했다.

| 그룹코드 | 코드 (코드명) | 비고 |
|---|---|---|
| `WORK_PRIORITY` (wini-work 우선순위) | `HIGHEST`(최상) · `HIGH`(높음) · `MEDIUM`(보통) · `LOW`(낮음) | 정렬 순서 = 공통코드 정렬순서 |
| `WORK_RESOLUTION` (wini-work 해결 상태) | `DONE`(완료) · `DUPLICATE`(중복) · `WONT_DO`(수정 안 함) · `CANNOT_REPRODUCE`(재현 불가) | 완료 범주로 들어갈 때 입력 |

- **기본값**
  - 공통코드에 기본값 칸이 없으므로 wini-work가 코드값으로 정한다: 유형 `TASK`, 우선순위 `MEDIUM`, 해결 상태 `DONE`.
  - 그 코드가 "미사용"이면 기본값 없이 선택을 필수로 한다.
- **정렬**
  - 우선순위 정렬은 서버가 캐시한 정렬순서(D-7)로 한다.
  - 이슈에는 코드값만 저장하고 순서값을 따로 두지 않는다. 그래서 정렬순서를 바꾸면 바로 반영된다.
- **아이콘·색**
  - 유형·우선순위의 아이콘과 색은 코드값별로 화면에 내장한다.
  - 관리자가 추가한 코드는 기본 아이콘과 회색으로 보인다.

### CDC 초기 적재 (D-6)

- **현재 방식**
  - 시스템서비스 CDC는 Debezium이 아니다. 사용자·권한이 바뀔 때 시스템서비스가 Kafka에 직접 메시지를 보낸다.
  - 토픽은 `wini.cdc.common.v1.` 뒤에 `common-user`, `common-authorization-group-user`, `common-authorization-group-permission`, `common-menu-action`이 붙는다.
  - wini-work는 공통 모듈 컨슈머로 받는다. 컨슈머 그룹은 서비스마다 따로 있고, `auto-offset-reset=earliest`로 설정되어 있다.
  - 첫 기동 때는 토픽에 남아 있는 메시지만 받는다. Kafka 기본 보존 기간은 7일이다.
  - 따라서 최근 7일 동안 바뀌지 않은 사용자는 사본에 들어오지 않는다.
- **적재 방법**
  - wini-work를 처음 기동해 컨슈머 그룹이 생긴 뒤, 시스템서비스의 전체 동기화 API 4개를 호출한다.
  - 모두 `GET` 요청이고, 경로 앞부분은 `/api/v1/system`이다.

  | 대상 | 경로 | 동작 |
  |---|---|---|
  | 사용자 | `/user/syncAllCommonUser` | 사용 중(`ENABLE`) 사용자 전체를 변경(`op=u`) 메시지로 다시 보냄 |
  | 권한그룹 사용자 | `/authorization-group/user/syncAll` | 권한그룹 구성원 전체 재발행 |
  | 메뉴 권한 | `/authorization-group/menu-permission/syncAll` | 권한그룹별 메뉴 권한 전체 재발행 |
  | 프로그램 액션 | `/program/action/syncAll` | 메뉴 액션 전체 재발행 |

- **주의**
  - 토픽을 모든 서비스가 같이 쓰므로 smart-asset 등 다른 서비스도 같은 메시지를 받는다. 받은 쪽은 덮어쓰기로 처리하므로 영향은 없다.
  - 사용 중지 사용자는 다시 보내지 않으므로 사본에 없을 수 있다. 기준정보 이관 파일에 그런 사용자가 있으면 사전 검증에서 오류로 걸러진다.
  - 적재 결과는 기준정보 이관 화면(SCR-ADM-02)의 사용자 사본 건수와 마지막 수신 시각으로 확인한다.

### 공통코드 조회·캐시 (D-7)

공통코드는 CDC로 들어오지 않는다. 그래서 wini-work 서버가 시스템서비스 공통코드 API를 직접 조회하고, 결과를 서버 메모리에 캐시한다.
- **조회 방법**
  - 시스템서비스 코드 API는 상위코드 UUID로만 하위 목록을 준다(`GET /api/v1/system/code`, `?upperCodeId=`). 코드값으로 바로 찾는 API는 없다.
  - 그래서 1단계 목록에서 그룹코드 값으로 그룹을 찾은 뒤, 하위 단계를 차례로 읽는다.
- **캐시 방식**
  - 그룹코드별로 서버 메모리에 담고, 유효 시간은 10분이다.
  - 사용자 토큰이 있어야 읽을 수 있으므로 기동할 때 미리 읽지 않는다. 사용자 요청이 처음 들어오거나 유효 시간이 지난 뒤 요청이 들어올 때 그 요청의 토큰으로 읽는다.
  - 저장 요청에 캐시에 없는 코드가 오면 즉시 한 번 다시 읽는다. 관리자가 방금 추가한 코드를 반영하기 위해서다. 그래도 없으면 저장을 거부한다.
  - 시스템서비스가 응답하지 않으면 마지막 캐시로 검증을 계속한다. 캐시가 비어 있으면(첫 조회 때 시스템서비스가 응답하지 않은 경우) 이슈 저장을 거부하고 일시 오류로 안내한다.
- **저장·표시**
  - 이슈에는 UUID가 아니라 코드값(예: `STORY`)을 저장한다. 그래야 이력과 내보내기에서 바로 읽힌다.
  - 삭제된 코드는 API 목록에 나오지 않는다. 그런 코드를 가진 기존 이슈는 코드값을 그대로 표시한다.
- **화면 목록**
  - 화면의 선택 목록(유형·우선순위·해결 상태)은 wini-work API가 같은 캐시에서 계층과 함께 내려준다.
  - 그러면 화면 목록과 서버 검증이 항상 같은 기준을 쓴다.
- **인증: 요청한 사용자의 토큰을 그대로 넘긴다**
  - 호출 경로는 API 게이트웨이를 거친 `/api/v1/system/code`다. 화면이 부를 때와 같은 경로라 같은 권한 검사를 받는다.
  - 게이트웨이와 시스템서비스는 모든 API 호출을 메뉴(`X-Menu-Id`)에 등록된 액션 URI와 대조한다. 헤더가 없으면 DEFAULT 프로그램의 액션과 대조한다.
  - `system/code` 조회 액션은 지금 공통코드(SYS_COMM)와 권한별사용자관리(SYS_USER_AUT) 프로그램에만 등록돼 있다. 그래서 wini-work 화면을 쓰는 사용자의 토큰으로는 거부된다.
  - **확정(2026-12-01)**: wini-work 서버는 받은 요청의 토큰과 `X-Menu-Id`를 그대로 넘긴다. `system/code` 조회 액션(RESTAPI·SELECT)은 wini-work의 모든 프로그램에 등록한다(D-8 마이그레이션에 포함).
    - 사용자는 자기가 쓰는 wini-work 메뉴의 권한으로 코드를 읽는다.
    - 새 권한그룹이 필요 없고, 시스템 전체 권한에도 영향이 없다.
  - **검토한 대안 (채택 안 함)**: `X-Menu-Id` 없이 DEFAULT 프로그램 + MEMBER 그룹으로 처리하는 방식.
    - DEFAULT 프로그램에는 메뉴 "기본 (x-menu-id)가 없는 메뉴"가 연결돼 있지만, 권한은 ADMIN에만 있다.
    - MEMBER 그룹은 시드에도 개발 DB에도 없다.
    - 새로 만들면 로그인한 모든 사용자가 DEFAULT의 조회 액션(공통 파일 다운로드 등)을 갖게 되어 채택하지 않았다.
- **사용자 요청이 없는 처리**
  - Kafka 수신이나 2차 자동화 같은 처리에는 사용자 토큰이 없어 코드를 다시 읽지 못한다.
  - 이런 처리는 마지막 캐시만 쓴다. 캐시가 비어 있으면 실패로 기록하고 재시도한다.
- **검토한 대안 (채택 안 함)**: 시스템서비스에 공통코드 CDC 토픽을 추가하는 방식. 서버 간 호출이 필요 없지만, 시스템서비스와 모든 서비스가 같이 쓰는 공통 모듈을 고쳐야 해서 채택하지 않았다.

### 시스템서비스 등록 (D-8)

smart-asset은 메뉴·프로그램·API 액션을 메뉴 관리 화면에서 손으로 등록했다. 그래서 다른 환경에서 같은 상태를 만들 수 없다. wini-work는 등록할 항목을 SQL로 남겨 어느 환경에서나 같은 결과가 나오게 한다.

- **방식**
  - 시스템서비스 Flyway 버전 마이그레이션으로 등록한다(예: `services/system/.../db/migration/V6__wini_work_menu.sql`).
  - 게이트웨이 라우트를 등록한 `api-gateway` V4 마이그레이션처럼, 이미 있으면 건너뛰게 쓴다(`WHERE NOT EXISTS`).
    - 권한그룹·메뉴·프로그램은 고정 UUID로 넣는다.
    - 메뉴 권한·프로그램 액션·공통코드는 자연 키로 중복을 확인한다. 자연 키는 각각 (그룹, 메뉴), (프로그램, 권한 종류, URI), (상위코드, 코드)다.
  - 화면이나 API가 늘어나면 다음 버전 파일로 추가한다.
- **산출물 (2026-12-01)**
  - 등록 목록: [`01_API_프로그램_액션.md`](01_API_프로그램_액션.md). MVP 프로그램 7개, 액션 124개, 메뉴 권한
  - 등록 SQL: `services/system/src/main/resources/db/migration/V6__wini_work_menu.sql`
  - API 명세: [`apiSpec.yaml`](../../src/main/resources/apiSpec.yaml). MVP API 52개
- **대상**
  - 메뉴 그룹: wini-work, wini-work 관리
  - 메뉴와 프로그램: 화면설계서 3장 목록. 숨김 프로그램은 없다(C-3)
  - 프로그램 액션: 각 프로그램이 부르는 API. 다이얼로그·편집 보기의 API는 그 화면을 여는 프로그램마다 등록한다. 모든 프로그램에 `system/code` 조회를 넣는다(D-7)
  - 권한그룹과 메뉴 권한: wini-work 사용자·wini-work 관리자 그룹, ADMIN 전체 권한
  - 공통코드: `WORK_ISSUE_TYPE`, `WORK_PRIORITY`, `WORK_RESOLUTION` (D-4)
- **표기 규칙**
  - 프로그램 코드는 `WINIWORK_*`로 쓴다. smart-asset의 `SMARTASSET_*`와 같은 방식이다.
  - 권한그룹 코드는 `WINIWORK_USER`, `WINIWORK_ADMIN`으로 쓴다.
  - 프로젝트 만들기 권한은 "프로젝트" 메뉴의 기타1(`custom1Status`)로 준다.
    - 이 메뉴의 등록(insert) 권한은 즐겨찾기·이슈 만들기 같은 다른 등록 API에도 필요하다. 그래서 프로젝트 만들기만 따로 구분하는 데 쓸 수 없다.
    - w-jira 서버는 권한 사본(`common_authorization_group_permission.custom1status`)으로 이 권한을 검사한다.
    - smart-asset이 유형자산 메뉴의 기타1을 "가치조회"로 쓰는 것과 같은 방식이다.
  - 액션 URI는 `/api/v1/` 뒤 경로를 서비스명부터 적는다(예: `w-jira/issue/*`). 게이트웨이와 시스템서비스가 이 형식으로 줄여 대조하고(앞뒤 `/`는 무시), smart-asset 액션 151건도 같은 형식이다.
- **API 설계 제약**
  - HTTP 메서드는 GET·POST·PATCH·DELETE만 쓴다. 각각 조회·등록·수정·삭제 권한으로 검사된다.
  - PUT은 권한 종류가 정해지지 않아 `AUTHTYPE` 파라미터가 없으면 게이트웨이가 거부한다.
- **적용 후 동기화 (필수)**
  - SQL로 넣은 행은 CDC 메시지를 보내지 않는다.
  - 게이트웨이와 각 서비스의 권한 사본에 반영하려면 마이그레이션을 적용한 뒤 메뉴 권한·프로그램 액션 전체 동기화(D-6의 `syncAll`)를 실행한다.
  - `syncAll` 4종의 액션은 DEFAULT 프로그램에 등록한다. DEFAULT 메뉴 권한은 ADMIN에만 있으므로 ADMIN만 `X-Menu-Id` 없이 실행할 수 있다.
  - 첫 동기화는 게이트웨이가 아니라 시스템서비스 포트로 직접 호출한다.
    - 게이트웨이의 권한 사본은 CDC로만 갱신되어, SQL로 막 넣은 동기화 액션을 아직 모른다.
    - 실행 절차는 [`운영/시스템서비스_등록_동기화.md`](../운영/시스템서비스_등록_동기화.md)에 있다.

---

## 프론트엔드 배치 계획

기존 FSD 구조(`services/frontend/src`)에 추가한다. API 호출 경로는 `/api/v1/w-jira/...`.
슬라이스 이름에는 `work-` 접두어를 붙인다. project·issue처럼 흔한 이름이 다른 모듈(smart-asset 등)과 겹치지 않게 하기 위해서다.

```
entities/  work-project/  work-issue/
features/  work-project/{list,create,info,member,workflow,board-setting}/  work-issue/{list,detail,create,board}/
widgets/   work-context-bar/   ← 컨텍스트 바(현재 프로젝트, SCR-COM-01). 여러 페이지가 쓰는 조합 UI
pages/     project-list/  project-management/  issue-board/  issue-list/  my-issue/  project-role/  data-admin/
           issue-view/   ← 단독 라우트 /issue/:issueKey (메뉴 아님, app/router에 등록)
```

- 페이지 폴더 이름은 시스템서비스 프로그램 매핑(`project-list/ui/ProjectListPage` 등, D-8)과 같아야 한다.
  메뉴 URL은 매핑의 첫 단어(`/project-list`)로 만들어진다.
- 현재 프로젝트는 전역 store(`entities/work-project` `currentWorkProjectStore`, 브라우저 저장소)와 URL `?project=`로 화면 사이에 유지한다.
- 프로젝트 만들기 버튼은 메뉴 권한 기타1로 보인다. 이를 위해 공통 `winiCom.checkMenuAut`가 `custom1~3`을 받도록 넓혔다(2026-12-01).

숨김 프로그램은 두지 않는다(화면설계서 C-3, smart-asset과 같은 방식).
- 이슈 상세는 `features/issue/detail`의 다이얼로그로 만들고, 이슈 목록·보드·내 이슈가 각각 연다.
- 이슈 공유 링크는 단독 라우트 `issue-view`로 연다. 이 페이지는 `useStandaloneMenuContext`로 이슈 목록 메뉴의 권한을 빌려 쓴다.

화면 노출을 위해 system 서비스의 메뉴·프로그램·권한그룹 등록이 필요하다(메뉴명은 표시명 기준). 등록은 마이그레이션 SQL로 한다(D-8).
