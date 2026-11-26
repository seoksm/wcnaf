# wini-work — 설계 문서 모음

> 생성일 2026-11-26 · 서비스 뼈대 구축 시점 기준

---

## 결정 사항

| # | 결정 | 내용 |
|---|---|---|
| D-1 | 표시명 / 코드명 분리 | 화면·문서 표시명은 **wini-work**, 내부 코드명(폴더·DB·API 경로·패키지)은 `w-jira`. 사용자에게 노출되는 곳에는 코드명을 쓰지 않는다. |
| D-2 | smart-asset과 독립 운영 | smart-asset의 서비스데스크 티켓(`ticket`)과 데이터·API를 공유하지 않는다. 별도 DB(`w-jira`), 별도 게이트웨이 라우트(`/api/v1/w-jira/**`). 사용자·권한 정보는 다른 서비스와 마찬가지로 system 서비스의 CDC(Kafka)로 받는다. |
| D-3 | 템플릿 기반 구축 | `extras/service_template.zip` 구조를 따르되, 템플릿 이후 smart-asset에 적용된 보안 보강(라이브러리 버전 고정 제거, DB/S3 자격증명 환경변수화, docker 환경 Swagger 비활성화)을 처음부터 반영했다. |

---

## 도메인 구성 계획 (초안)

| 단계 | 도메인 패키지 | 역할 |
|---|---|---|
| **MVP** | `project` | 프로젝트와 키(예: `WW`), 기본 설정 |
| | `projectMember` | 멤버와 역할(관리자·멤버·뷰어) |
| | `issue` | 유형·상태·우선순위·담당자·보고자·상위이슈(에픽), 프로젝트별 번호(`WW-123`) |
| | `issueComment` | 댓글 |
| | `issueHistory` | 필드 변경 이력, 활동 로그 |
| | `workflow` | 상태 정의와 전이 규칙(프로젝트별) |
| | `board` | 칸반 컬럼과 상태의 매핑 |
| **2차** | `sprint`, `version` | 스프린트, 릴리스·마일스톤 |
| | `issueLink` | 관계(blocks, relates, duplicates) |
| | `label`, `component` | 분류 |
| | `issueAttachment`, `worklog` | 첨부(common 파일·MinIO 연동), 작업시간 |
| **3차** | `issueFilter`, `dashboard`, `watcher` | 저장 검색, 대시보드, 알림(Kafka 이벤트) |

- 이슈 번호 채번은 smart-asset의 자산코드 시퀀스 방식(`V6__asset_code_sequence.sql`)을 참고해 프로젝트별 시퀀스로 구현한다
  (코드 참고만 하며 smart-asset DB를 쓰지는 않는다).
- 클래스 관계 초안은 [`w-jira-class-diagram.mmd`](../../w-jira-class-diagram.mmd) 참고.

---

## 프론트엔드 배치 계획

기존 FSD 구조(`services/frontend/src`)에 추가한다. API 호출 경로는 `/api/v1/w-jira/...`.

```
entities/  project/  issue/  sprint/
features/  project/{list,manage}/  issue/{list,detail,manage,board}/  sprint/{list,manage}/
pages/     project-management/  issue-board/  issue-list/  my-issue/  sprint-management/
```

화면 노출을 위해 system 서비스의 메뉴·프로그램·권한그룹 등록이 필요하다(메뉴명은 표시명 기준).
