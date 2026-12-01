# 위니텍 개발자 포털

## wini-work 서비스 (내부 코드명: w-jira)

이슈·프로젝트 관리 서비스. smart-asset(서비스데스크 티켓 포함)과는 **독립적으로 운영**하며,
서로의 DB·API를 직접 참조하지 않는다.

### 이름 규칙

| 구분 | 값 | 쓰는 곳 |
|---|---|---|
| 표시명 | **wini-work** | 화면(메뉴·타이틀), 사용자 문서, 설계 문서 |
| 서비스 코드명 | `w-jira` | 폴더명, `winitech.service-name`, docker 서비스/컨테이너명, DB명 |
| API 경로 | `/api/v1/w-jira/**` | OpenAPI 생성 컨트롤러(`@RequestMapping("/api/v1/{serviceName}")`), api-gateway 라우트 |
| Java 패키지 | `com.winitech.wJira` | build.gradle이 서비스명(kebab-case)을 camelCase로 자동 변환 |

> 코드명은 OpenAPI 생성 패키지·API 경로·DB명과 묶여 있어 바꾸려면 전체를 함께 바꿔야 한다.
> 사용자에게 노출되는 곳에는 코드명 대신 표시명(wini-work)을 쓴다.

### 포트

| 환경 | 포트 |
|---|---|
| 로컬 실행 (local 프로필) | `8096` |
| docker 컨테이너 내부 | `8096` (게이트웨이 라우트 `http://w-jira:8096`) |
| docker 호스트 노출 | `127.0.0.1:28101` (로컬 디버깅 전용 - 게이트웨이 우회 방지를 위해 127.0.0.1 바인딩) |

### 구조

`smart-asset`과 동일한 4계층 구조를 따른다. 도메인별 파일 구성은 smart-asset의 `ticket` 패키지를 참고.

```
src/main/java/com/winitech/wJira/
├── application/<도메인>/      XxxFacade
├── domain/<도메인>/           Xxx(엔티티), XxxCommand, XxxInfo, XxxReader, XxxStore, XxxService, XxxServiceImpl
├── infrastructure/<도메인>/   XxxReaderImpl, XxxStoreImpl, XxxRepository
└── interfaces/inboundAdapter/
    ├── spec/                  apiSpec.yaml에서 자동 생성 (직접 수정 금지, gradle generateAllOpenApiSpecs)
    └── web/<도메인>/          XxxApiController, XxxDtoMapper
```

DB 변경은 `src/main/resources/db/migration/V{n}__설명.sql`로만 한다 (`V0__init_schema.sql`은 템플릿 공통 스키마).

### 실행

**docker** (권장): `docker/` 디렉터리에서

```sh
docker compose up -d --build w-jira
```

**로컬**: `application-local.properties`의 "필수 시크릿" 주석에 있는 환경변수를 export한 뒤 `./gradlew bootRun`.

**테스트**: `@SpringBootTest`가 로컬 DB(`localhost:25432/w-jira`)에 접속하므로 `POSTGRES_USER`/`POSTGRES_PASSWORD`를
export한 뒤 `./gradlew test`. 나머지 필수 시크릿은 `src/test/resources/application-test.properties`의 테스트 전용 더미 값을 쓴다.

### 운영 메모 — 사용자·권한 데이터(CDC)

`common_user`, `common_authorization_group_*`, `common_menu_action` 테이블은 system 서비스가 Kafka
(`wini.cdc.common.v1.*`)로 발행하는 CDC 이벤트를 받아 채워진다. 주의할 점:

- CDC 토픽 보존기간이 7일(`retention.ms=604800000`, `cleanup.policy=delete`)이라, **w-jira를 처음 띄우는 시점에
  7일보다 오래된 사용자·권한은 받을 수 없다.** 구축 시점(2026-11-26) 개발 환경에서도 토픽이 비어 있어 위 테이블은 0건으로 시작했다.
  이후 system에서 사용자·권한·메뉴가 변경되면 그때부터 반영된다.
- `spring.kafka.consumer.auto-offset-reset=earliest`로 두어, 커밋된 오프셋이 없는 경우(신규 환경)에는 보존 중인 이벤트를 처음부터 받는다.
- 초기 적재는 system 서비스의 전체 동기화 API 4종(`syncAllCommonUser`, 권한그룹 사용자·메뉴 권한·프로그램 액션 `syncAll`)으로
  재발행해 채운다(설계문서 D-6). 절차는 [docs/운영/시스템서비스_등록_동기화.md](docs/운영/시스템서비스_등록_동기화.md).
  2026-12-01 개발 환경에 적재 완료(메뉴 액션 406건, 권한 108건, 사용자 4건).
- `spring.kafka.listener.ack-mode=manual`이 필수다. common 모듈의 권한 CDC 컨슈머 3종은 `Acknowledgment` 인자로 직접
  커밋하는데, 이 설정이 없으면 매 메시지가 `No Acknowledgment available`로 실패하고 **건너뛰어진다**(오프셋은 커밋됨).
  2026-12-01까지 이 설정이 빠져 있어 동기화 메시지를 한 번 잃었고, 오프셋을 되돌려 재처리했다.
- 사용자 컨슈머(`CommonUserEventHandlerImpl`)는 `Acknowledgment`를 받지 않아 MANUAL 모드에서 오프셋을 커밋하지 않는다.
  재기동할 때마다 마지막 커밋 이후 사용자 메시지를 순서대로 다시 처리하므로 결과는 같지만, common 모듈에서 고쳐야 할 부분이다.

### 설계 문서

[docs/설계문서/00_README.md](docs/설계문서/00_README.md)
