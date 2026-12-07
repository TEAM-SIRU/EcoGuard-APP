# 작업 인계

## Issue #35 — OAuth 서버 계약 정정 (2026-12-07)

- 기준 브랜치: `dev` SHA `4c6f0d0ba9484dbb338a5101dbb52d15061bcc3c`. 작업 브랜치 `fix/#35-auth-contract`.
- OAuth: DataGSM authorize URL을 직접 열고 사용자 확인 `client_id`와 `https://ecoguard.https.gsmsv.site/api/v1/auth/callback`을 사용합니다. 요청별 임의 `state`는 앱 메모리에서 10분 동안 유효하며 일회 교환합니다. callback은 `ecoguard://auth/callback`, 로그인 API payload는 `{authCode}`입니다. 서버 no-PKCE 계약을 따릅니다.
- 보안 주의: custom scheme callback에서 다른 앱이 인증 코드를 가로챌 가능성이 남습니다. `state`는 이 위험을 막지 못합니다. 서버가 PKCE 또는 검증된 HTTPS App Link를 지원하기 전까지 잔여 위험으로 유지합니다.
- 문서: `README.md` 및 `docs/PRODUCT_BRIEF.md`를 갱신했습니다. 제품 브리프의 설정값 출처는 사용자 답변(2026-12-07)이며, 서버 계약 설명은 EcoGuard-Server 공개 `OpenApiConfig.kt`·`AuthController.kt` 기준입니다. Swagger UI는 401이라 직접 명세를 확인하지 않았습니다.
- 검증: `:app:compileDebugKotlin`, 전체 `:app:testDebugUnitTest --rerun-tasks`, `:app:assembleDebug`, `:app:lintDebug`, `spotlessKotlinCheck`, `git diff --check` 통과. AndroidTest 전체 컴파일은 기준 `dev`에도 있는 `NavigationInteractionTest.kt:84`의 `AreaUiState.NotAssigned` 참조 오류로 실패합니다.
- 실행 판정: 기존 `emulator-5554`는 설치 서명 불일치, 별도 AVD는 `SIGILL`로 실행되지 않았습니다. 앱 UI와 실 OAuth는 확인되지 않았고 기존 앱/데이터는 제거하지 않았습니다. 사용자는 DataGSM 신규 가입부터 시작하겠다고 답했으나 가입 제출은 하지 않았습니다.
- GitHub: 커밋 `db91bd50d1ad8c6416b8b8b4306904c4def9ac97` (`fix: [#35] OAuth 로그인 계약을 서버 사양에 맞게 수정`) 및 `532be3c584dba0563de0a3c1f2e91df6e3a3e720` (`style: [#35] OAuth Kotlin 포맷 정리`). Draft PR [#41](https://github.com/TEAM-SIRU/EcoGuard-APP/pull/41)은 `dev` 대상, head `532be3c`, OPEN·mergeable이며 `Build, test, and lint`와 `Spotless check`가 통과했습니다. Issue #35도 OPEN입니다. 병합과 Draft 해제는 하지 않았습니다.
- 기존 미커밋 변경 127개 경로는 `preserve preexisting changes before #35 OAuth contract work` stash에 보존되어 있습니다. `.idea/`는 제외했고 계속 미추적 상태입니다. stash를 적용/삭제하거나 `.idea/`를 수정하지 마세요.
- 다음 작업: Draft PR #41을 확인하고, 별도 실행 가능한 AVD가 준비되면 신규 가입 제출 없이 OAuth 진입·취소 복귀를 검증합니다. Merge는 사용자 요청과 별도 승인 전까지 하지 않습니다.

## Issue #38 — 학생 서버 연동

- 기준 브랜치: 원 구현은 `feature/#38-student-server-integration`, 누락 수정은 최신 `dev` SHA `5cf58e7b8f12e0fe082d2be172b59c6453d92ae2`에서 분기한 `fix/#38-student-api-gaps`. 구현 worktree: `/Users/bagjiseong/.codex/worktrees/student-server-integration/EcoGuard`.
- 범위: 기존 학생 화면에서 기존 Repository·UseCase 경로를 사용해 서버 데이터를 표시하고 요청합니다. PR #37의 알림 목록·읽음·설정 API를 재사용하고, 알림 토큰 등록·해제 API를 기존 RemoteDataSource·ApiExecutor·Repository·UseCase 흐름에 추가했습니다. 교사 전용 API, 인증 세션 계약, 사진 URL 인가 정책은 변경하지 않았습니다.
- 반영된 학생 흐름: 홈·청소구역·활동·모집·신청·공지·인증·이의신청은 기존 학생 화면/API 경로를 사용합니다. 마이페이지에는 서버 활동·배정·신청 상태 표시가 연결되어 있습니다. 신청 조회 `GET /api/v1/applications/me`의 404만 “신청 이력 없음”으로 처리하며 다른 오류와 구분합니다.
- 알림: PR #37의 목록·읽음·전체 읽음·설정 기능을 재사용합니다. 누락 수정에서는 서버의 알림 유형과 `refId` 의미를 고정 서버 SHA `2924317b3f164fcf211c3b4353c20f64fc08743d` 기준으로 맞췄습니다. `AREA_ASSIGNED`는 내 구역, `AREA_UNASSIGNED`는 홈 최상위, `CLEANING_REMINDER`는 홈 최상위 청소 카드로 연결합니다. 모집·공지·인증·이의신청 알림도 기존 학생 목적지로 이동하며, 알 수 없는 유형이나 잘못된 `refId`는 안전 안내 경로에 남습니다. `APPLICATION_RESULT`는 서버에 없는 앱 전용 타입이므로 새 매핑에 포함하지 않았습니다.
- FCM: Firebase Messaging BOM·SDK와 messaging service, 세션별 토큰 등록·로그아웃 해제 조정자를 추가했습니다. Firebase 설정 파일과 Google Services Gradle Plugin은 추가하지 않았고, 기본 Firebase 앱이 없으면 토큰 공급자는 `null`을 반환합니다. 고정 서버 소스는 `/notifications/tokens`의 `token`을 FCM 등록 토큰으로 정의하며 FID 변환을 하지 않습니다. 실제 Firebase 토큰 발급·서버 등록은 설정 부재로 미확인이고, 앱은 `FirebaseMessaging.getToken()`을 사용합니다.
- 세션 종료: 로그아웃·탈퇴 전에 토큰 해제를 best-effort로 요청합니다. 해제 실패에도 기존 정책대로 로그아웃·탈퇴는 계속되므로 서버가 세션 종료·탈퇴 때 연결을 정리하는지, 실패 요청을 보완하는 경로가 있는지 미확인입니다. 이전 계정 알림이 기기로 전달되지 않는다는 보장은 서버 계약 확인 전까지 하지 않습니다.
- 푸시 표시: 이 작업은 서버 토큰 연결까지입니다. Android OS 권한 요청, notification channel, `onMessageReceived` 기반 수신·표시 UI는 포함하지 않았고 현재 알림함은 REST API로 조회합니다.
- 신청 시각: `appliedAt`에 offset이 있으면 결과 화면에 offset을 함께 표시해 시각 정보를 보존합니다. 서버 지역 시각·기기 현지 시각 중 제품 기준은 미확정입니다.
- 서버 계약 확인 범위: Swagger UI는 HTTP 401로 내용을 읽을 수 없었습니다. 고정 서버 소스에서 구역 seed, 학생 검수 응답, notification enum/refId 및 FCM 등록 토큰 계약을 확인했습니다. OAuth handoff의 서버 측 결속·1회 교환과 사진 URL 접근 정책은 여전히 미확인입니다.
- 검증: 기존 구현 검증에 더해 누락 수정 후 `spotlessCheck`, `:app:compileDebugKotlin`, `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lintDebug`, `git diff --check` 통과. 전체 단위 테스트 33 suites / 113 tests, 실패·오류·skip 0. 실제 계정으로 서버 화면을 실행하지 못했습니다. 사용자 테스트 계정이 없어 핵심 학생 흐름은 확인 불가입니다.
- 구역 화면 보완: `GET /api/v1/cleaning-areas`를 개인 배정 조회와 독립적으로 연결했습니다. 기존 도면에는 zoneCode별 좌표가 없어 위치를 추정하지 않고, 이름과 `zoneCode`를 지도 미배치 구역 목록으로 표시합니다. 사용자가 이 표시 방식을 2026-12-06에 확인했습니다.
- 검수 상세 보완: `GET /api/v1/verifications/{verificationId}/review`로 상태와 반려 사유를 표시합니다. `PROCESSING`은 4초 간격 최대 30회(2분) 자동 조회하고 수동 새로고침을 제공합니다. 화면을 나가면 polling을 취소하고 다시 진입하면 재개합니다. 이 제한 방식은 사용자가 2026-12-06에 확인했습니다.
- 실행 판정: `emulator-5556`에서 기존 앱과 검토 APK의 서명이 달라 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`가 발생해 실행하지 않았습니다. 앱 제거·데이터 삭제 없이 중단했습니다. 테스트 계정도 제공되지 않아 학생 API 과업은 미확인입니다.
- GitHub 상태: PR #39은 `dev`에 병합됐고 merge commit은 `5cf58e7b8f12e0fe082d2be172b59c6453d92ae2`입니다. Issue #38은 OPEN입니다. `fix/#38-student-api-gaps`는 해당 최신 dev에서 생성됐으며, 현재 구현·검증 후 reviewer 사후 검토를 진행 중입니다. 커밋·push·Draft PR은 미완료입니다.
- 다음 작업: 사후 코드 검토 최종 판정을 확인한 뒤, 승인된 범위로 커밋·push·Issue #38 연결 Draft PR을 `dev` 대상으로 생성합니다. 보안 검토에서 Critical·Warning은 없었습니다. OAuth 서버 계약, Firebase 운영 설정, 테스트 계정 기반 학생 화면 실행은 별도 확인이 필요합니다.
