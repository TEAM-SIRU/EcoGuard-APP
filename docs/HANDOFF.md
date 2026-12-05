# 작업 인계

## Issue #38 — 학생 서버 연동

- 기준 브랜치: `feature/#38-student-server-integration`, 최신 `dev` 기반. 구현 worktree: `/Users/bagjiseong/.codex/worktrees/student-server-integration/EcoGuard`.
- 범위: 기존 학생 화면에서 기존 Repository·UseCase 경로를 사용해 서버 데이터를 표시하고 요청합니다. PR #37의 알림 목록·읽음·설정 API를 재사용하고, 알림 토큰 등록·해제 API를 기존 RemoteDataSource·ApiExecutor·Repository·UseCase 흐름에 추가했습니다. 교사 전용 API, 인증 세션 계약, 사진 URL 인가 정책은 변경하지 않았습니다.
- 반영된 학생 흐름: 홈·청소구역·활동·모집·신청·공지·인증·이의신청은 기존 학생 화면/API 경로를 사용합니다. 마이페이지에는 서버 활동·배정·신청 상태 표시가 연결되어 있습니다. 신청 조회 `GET /api/v1/applications/me`의 404만 “신청 이력 없음”으로 처리하며 다른 오류와 구분합니다.
- 알림: PR #37의 목록·읽음·전체 읽음·설정 기능을 재사용합니다. 모집·공지·인증·이의신청 알림은 대응하는 기존 학생 목적지로 이동합니다. 알 수 없는 유형이나 잘못된 `refId`는 화면 이동을 거절하고 안내합니다. `APPLICATION_RESULT` 알림은 `refId`를 결과 값으로 추측하지 않고 기존 `GetMyApplicationStatusUseCase`로 현재 신청 상태를 조회합니다. 유효한 order·appliedAt이 있을 때만 결과 화면을 열며, 404(신청 없음)·기타 오류·필수 값 누락은 각각 별도 안내로 처리합니다.
- FCM: Firebase Messaging BOM·SDK와 messaging service, 세션별 토큰 등록·로그아웃 해제 조정자를 추가했습니다. Firebase 설정 파일과 Google Services Gradle Plugin은 추가하지 않았고, 기본 Firebase 앱이 없으면 토큰 공급자는 `null`을 반환합니다. 실제 토큰 발급·서버 등록은 미확인입니다. `/notifications/tokens`의 `token` 계약이 FCM 등록 토큰인지 FID인지 Swagger 접근 실패로 확인되지 않았으며 기존 구현은 `FirebaseMessaging.getToken()` 경로를 유지합니다.
- 세션 종료: 로그아웃·탈퇴 전에 토큰 해제를 best-effort로 요청합니다. 해제 실패에도 기존 정책대로 로그아웃·탈퇴는 계속되므로 서버가 세션 종료·탈퇴 때 연결을 정리하는지, 실패 요청을 보완하는 경로가 있는지 미확인입니다. 이전 계정 알림이 기기로 전달되지 않는다는 보장은 서버 계약 확인 전까지 하지 않습니다.
- 푸시 표시: 이 작업은 서버 토큰 연결까지입니다. Android OS 권한 요청, notification channel, `onMessageReceived` 기반 수신·표시 UI는 포함하지 않았고 현재 알림함은 REST API로 조회합니다.
- 신청 시각: `appliedAt`에 offset이 있으면 결과 화면에 offset을 함께 표시해 시각 정보를 보존합니다. 서버 지역 시각·기기 현지 시각 중 제품 기준은 미확정입니다.
- 서버 계약 확인 범위: Swagger UI는 HTTP 401로 내용을 읽을 수 없었습니다. OAuth handoff의 서버 측 결속·1회 교환, 사진 URL의 인증 및 사용자별 접근 범위, 알림 유형과 `refId` 계약은 확인되지 않았습니다. 이 문서는 코드의 API 서비스 선언과 사용자 확인을 근거로 하며 Swagger 대조 완료를 뜻하지 않습니다.
- 검증: `spotlessApply`, `spotlessCheck :app:compileDebugKotlin`, 임시 Android user home에서의 `:app:assembleDebug`, `git diff --check` 통과. 테스트는 추가·실행하지 않았습니다. 실계정 로그인, 실서버 학생 데이터, 실기기 카메라·사진 접근은 확인하지 않았습니다. 테스트 계정이 없어 학생 API 전체 흐름 실행 판정은 INCONCLUSIVE입니다. 격리 AVD `emulator-5556`에서 로그인 CTA 실행 시 일반 로그인 실패 안내로 바뀌고 OAuth 화면은 열리지 않았습니다. 앱 로그에 authorize 응답·네트워크 오류·Custom Tabs 예외가 없어 실패 원인은 UNKNOWN이며, `emulator-5554`는 건드리지 않았습니다.
- 검토: reviewer는 재시도·중복 요청 방지와 404 분기 체크리스트를 확인했고, 코드 차단 항목은 없다고 보고했습니다. security_reviewer는 Critical 없이 토큰 해제가 best-effort인 점과 서버 정리 동작의 불확실성을 잔여 위험으로 남겼습니다. user_reviewer 실행 판정은 위 로그인 실패 때문에 INCONCLUSIVE입니다.
- GitHub 상태: Issue #38은 OPEN이며, 커밋 `b9ae5b824397de3d43fffd376fdda204ea688c3d`가 `feature/#38-student-server-integration`에 push됐습니다. Draft PR #39는 `dev` 대상이고 OPEN·Draft 상태입니다. 확인 시점에 `Build, test, and lint`와 `Spotless check`는 pending이었습니다. Merge와 Issue 수동 종료는 하지 않았습니다.
- 다음 작업: PR #39의 CI 결과를 확인합니다. FCM token 의미와 Firebase 설정, OAuth·사진 인가 계약, 로그인 실패 원인은 서버 담당 또는 인증이 정상인 테스트 환경에서 확인이 필요합니다.
