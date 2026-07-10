# CLAUDE.md — IF Engine 작업 컨텍스트

이 파일은 Claude Code가 이 프로젝트를 이어받아 작업할 때 참고하는 문서다.
먼저 이 파일을 읽고, 그다음 `README.md`와 `docs-daou-approval.md`를 읽으면 전체 맥락이 잡힌다.

---

## 이 프로젝트가 뭔가

SI 프로젝트용 **경량 EAI 엔진 + 관제 대시보드**.
더존 ERP, 다우오피스 그룹웨어, 회계빌링, 모뎀/열량 검침 등 여러 시스템 사이의
인터페이스를 **코드가 아니라 메타데이터(DB 테이블)로** 운영한다.

핵심 원칙: **신규 인터페이스 = 코드 작성이 아니라 `IF_MASTER`/`IF_MAPPING` 행 등록.**
이 원칙을 깨지 않는 방향으로만 기능을 확장할 것.

독립 실행형 Spring Boot 앱이다. 다른 프로젝트에 라이브러리로 붙이는 게 아니라,
별도 "연계 서버"로 떠서 각 시스템의 DB/API를 바깥에서 두드린다.

## 기술 스택

- Java 17, Spring Boot 3.2.5 (web, data-jpa, quartz)
- 빌드: Maven (`mvn spring-boot:run`)
- DB: **미정**. 현재는 내장 H2 + 데모데이터로 즉시 실행됨.
  실 DB 확정 시 Oracle 또는 MSSQL로 전환 (아래 "실 DB 전환" 참고)
- 프론트: 정적 `index.html` 1장 (프레임워크 없음, fetch로 REST 호출)

## 아키텍처 한눈에

```
소스시스템 ──collect──▶ [IF Engine: 수집→변환→전송→처리표시→로그] ──sendOne──▶ 타겟시스템
                              │
                    IF_LOG(원본 payload 보관) → 대시보드 조회 / 실패건 재처리
```

- **엔진 코어**: `engine/InterfaceExecutor.java` — 실행 흐름의 심장. 여기부터 읽어라.
- **어댑터**: `SourceAdapter`/`TargetAdapter` 인터페이스. `type()` 반환값이
  `IF_MASTER.SRC_TYPE`/`TGT_TYPE`과 매칭되어 `AdapterFactory`가 자동 선택.
  - `adapter/db/`  — DB 어댑터 (더존 I/F 테이블 방식) ✅
  - `adapter/rest/` — REST 어댑터 (다우 전자결재 form / Works JSON, dryRun 지원) ✅
  - `adapter/file/`   — 미구현 (다음 후보)
  - `adapter/socket/` — 미구현 (모뎀/열량 전문, 다음 후보)
- **변환**: `engine/transform/MappingTransformer.java` — CONST/DEFAULT/DATEFMT/CODEMAP 룰
- **스케줄**: `engine/scheduler/` — Quartz. 기동 시 IF_MASTER 읽어 잡 자동 등록
- **관제 API**: `monitor/MonitorController.java`
- **알림**: `notify/NotifyService.java` — 현재 로그만 (실연동 TODO)

## 데이터 모델 (메타 테이블)

- `IF_MASTER` — 인터페이스 정의 (소스/타겟 시스템, 채널유형, cron, 중복방지키, SRC_CONFIG/TGT_CONFIG JSON)
- `IF_MAPPING` — 필드 매핑 + 변환룰
- `IF_LOG` — 건별 송수신 이력 + 원본 payload (재처리의 근거. 절대 payload 보관을 빼지 말 것)

DDL: `src/main/resources/sql/` 에 h2/oracle/mssql 3종. 데모데이터는 `sample-data.sql`.

## 실행 방법

```bash
mvn spring-boot:run
# http://localhost:8080            대시보드
# http://localhost:8080/h2-console (jdbc:h2:mem:ifengine / sa / 공백)
```

데모 인터페이스 2개가 들어있다:
- `DEMO_BILL_001` (빌링→더존ERP, DB→DB, 매분 자동실행)
- `DAOU_APPR_001` (결재요청→다우 전자결재, DB→REST, dryRun=true, 수동실행)

대시보드에서 [실행] 즉시실행, 실패건 [재처리] 확인 가능.

## 빌드/검증 주의사항

- 이 프로젝트의 핵심 로직은 순수 Java 단위검증을 이미 통과했다:
  변환룰, 중복방지키, form-urlencoded 인코딩, 시크릿 마스킹, 통합흐름.
- **정식 테스트 코드(`src/test`)는 아직 없다.** Claude Code에서 가장 먼저 할 만한 일 중 하나가
  이 검증들을 JUnit 5 테스트로 정식 편입하는 것 (아래 백로그 T1).
- 통합/전송 로직 수정 시, 반드시 `mvn test` 통과 후 커밋.

## 실 DB 전환 (DB 확정되면)

1. `pom.xml`에서 해당 JDBC 드라이버 주석 해제 (ojdbc11 또는 mssql-jdbc)
2. `application.yml`의 datasource를 실 DB로 교체, `spring.sql.init.mode: never`로
3. `sql/schema-oracle.sql` 또는 `schema-mssql.sql`로 메타테이블 생성
4. 연동 시스템별 접속정보를 `if-engine.datasources.*`에 추가
   (SRC_CONFIG/TGT_CONFIG의 `"datasource"` 이름으로 참조됨)
5. 시크릿(다우 clientSecret 등)은 환경변수로. `${DAOU_CLIENT_SECRET}` 문법 사용. **DB에 넣지 말 것.**

## 코딩 규약 / 지켜야 할 것

- "설정 주도" 원칙 유지: 새 연동을 코드가 아니라 IF_MASTER 등록으로 처리되게.
- 어댑터를 추가할 땐 기존 `SourceAdapter`/`TargetAdapter` 규격만 구현. 엔진 코어를 고치지 말 것.
- IF_LOG에 원본 payload 저장 유지 (재처리 불가해짐).
- 시크릿은 절대 DB/코드/로그에 평문으로 남기지 말 것 (로그 마스킹 이미 구현됨 — RestTargetAdapter.mask).
- 한글 주석/메시지 유지 (현장 인수 대상이 국내 SI 팀).
- 응답/커밋 메시지는 한국어로.

---

## 작업 백로그 (우선순위 순)

다음 세션에서 이어서 할 일. 위에서부터 권장.

### T1. JUnit 테스트 정식 편입 (마무리 성격, 먼저 권장)
- `src/test/java`에 JUnit 5로 편입: MappingTransformer(변환룰), RestBodyBuilder(form 인코딩),
  InterfaceExecutor의 중복스킵·재처리 로직.
- 이미 검증된 로직이므로 케이스는 아래 "검증 완료된 테스트 시나리오" 참고.

### T2. 인터페이스 정의 관리 UI ("스튜디오" 완성)
- 현재는 IF_MASTER/IF_MAPPING을 SQL로 직접 등록. 이걸 대시보드 화면에서 등록/편집하게.
- 필요한 것: IF_MASTER CRUD API + IF_MAPPING CRUD API + 편집 화면(현 index.html 확장 또는 SPA 분리).
- SRC_CONFIG/TGT_CONFIG JSON 편집기, 채널유형별 폼(DB면 query/markQuery, REST면 url/bodyType/auth).
- 저장 후 `POST /api/admin/reload-jobs`로 스케줄 반영.

### T3. SOCKET 어댑터 (모뎀/열량 검침 전문)
- `adapter/socket/SocketSourceAdapter.java` 신규. TCP 소켓 수신, 고정길이/구분자 전문 파싱.
- 짝으로 "모뎀 시뮬레이터"(가상 장비) — 실장비 없이 테스트용 전문 송신 서버.
- **전문 포맷 스펙(고정길이 여부, 헤더구조, 검침 필드 레이아웃)을 사용자에게 먼저 받을 것.** 지어내지 말 것.

### T4. CODEMAP 코드매핑
- `MappingTransformer`의 `CODEMAP:그룹ID` 룰이 현재 passthrough(TODO). 코드매핑 테이블 연동 필요.
- `CODE_MAP(GROUP_ID, SRC_CODE, TGT_CODE)` 테이블 + 관리화면 + 룰 실제 구현.
- 더존 계정코드 ↔ 빌링 코드 매핑에 쓰인다.

### T5. NotifyService 실연동
- 현재 실패 시 로그만 남김. 메일(spring-boot-starter-mail, pom에 주석) 또는 다우 알림 API로.
- 다우 알림은 기존 RestTargetAdapter 패턴 재사용 가능.

### T6. 운영 배포
- `mvn package`로 실행가능 jar, `application-prod.yml` 분리, systemd 서비스 등록 가이드.
- Quartz job-store를 memory→jdbc로 (서버 이중화/이력 영속화).

---

## 검증 완료된 테스트 시나리오 (T1에서 JUnit화할 케이스)

MappingTransformer.applyRule:
- passthrough(rule=null) → 값 그대로
- CONST:BILL → "BILL"
- DEFAULT:00 (null입력) → "00" / (값입력) → 값유지
- DATEFMT:yyyyMMdd>yyyy-MM-dd, "20260701" → "2026-07-01" / null → null

buildKey (InterfaceExecutor):
- 단일키 "BILL_NO" → "B001"
- 복합키 "BILL_NO,AMT" → "B001|100"
- null/blank dupcols → null
- 대소문자 무시 컬럼 접근 (bill_no, Bill_No 모두 접근 가능)
- 동일키 성공이력 존재 시 2회차 SKIP

RestBodyBuilder.toFormUrlEncoded:
- null 값 필드 제외
- 한글 공백 인코딩 (+)
- &,=,특수문자 이스케이프
- 왕복 디코딩으로 원문 복원

RestTargetAdapter.mask:
- form: clientSecret=xxx → clientSecret=**** (원문 제거)
- json: "token":"xxx" → "token":"****" (원문 제거)
- clientId/title 등 비밀 아닌 필드는 유지
