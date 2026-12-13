[한국어](README.md) | [English](README.en.md)

# y700-gamehz

레노버 리전 탭 Y700 5세대(`TB323FU`, ZUX OS)에서 **루팅 없이(Shizuku 기반)** 게임 어시스턴트 상태에 맞춰 주사율과 Ultra HD Vision을 자동 제어하는 **GameHz** 안드로이드 앱입니다.

## 주요 기능

- **자동 주사율 전환:** `is_game_mode` 및 `game_helper_game_mode`를 감지해 평상시(`60/90Hz`)와 게임 실행 시(`120/144/165Hz`) 주사율을 자동 전환하며, 게임 절전 모드 동작(`30Hz 유지` / `저클럭 + 60Hz` / `저클럭 + 120Hz`)을 선택할 수 있습니다.
- **ZuiPP 120Hz↔60Hz 진동 억제:** `key_all_rates`와 `peak_refresh_rate` 선택적 동기화, 글로벌 보간·초해상도 플래그(`key_game_assistant_switch_interpf`, `key_game_assistant_switch_upscalef`) 연동, 게임 중 `peak_refresh_rate` 단독 재트리거 방지 로직을 적용했습니다.
- **Ultra HD Vision 자동 적용/원복:** `lenovosr`(`zui.lsr.ILsrService.switchOnOffGameSR`)를 호출해 `/system/etc/gpp_app_list`(70개 패키지) 지원 게임 진입 시 프레임 생성(보간)·초해상도를 자동 활성화하고, 홈 복귀 또는 절전 전환 시 OFF로 원복합니다.
- **태블릿 친화 UI & 퀵타일:** 하단 3개 탭(`프레임` / `Ultra HD` / `정보`), 주황·어두운 주황 테마와 속도 계기판 어댑티브 아이콘, 설정 제목 옆 `i` 버튼을 통한 파일 형태 도움말 팝오버, `정보` 탭 내 `기기 설정 / 다크 / 라이트` 테마 전환, 가로(2열)·세로 반응형 레이아웃 및 상단 빠른 설정 퀵타일을 제공합니다.

## 요구 사항

- **기기:** Lenovo Legion Tab Y700 Gen 5 (`TB323FU`, ZUX OS — `ZUI_18.5.10.053` 기준 검증)
- **권한:** **Shizuku** (무선 디버깅 또는 USB 디버깅 기반 UID 2000 권한) — 루팅 불필요
- **빌드 환경:** JDK 17 이상 (로컬 검증: JDK 25 / CI: JDK 21 / Gradle 9.1.0 / AGP 9.0.1 / Compile SDK 35)

## 설치 및 빠른 시작 (사용자)

1. [GitHub Releases](https://github.com/minjae25/y700-gamehz/releases)에서 최신 `GameHz-v*.apk`를 다운로드해 설치합니다. (필요 시 `SHA256SUMS.txt`로 무결성을 확인하세요.)
2. 기기에서 **Shizuku** 앱을 열고 무선 디버깅 또는 USB 디버깅으로 Shizuku 서비스를 시작합니다.
3. **GameHz**를 실행해 **Shizuku 권한 허용** 및 알림 권한을 승인한 뒤, `프레임` 탭에서 **자동 주사율 전환**을 켜고 필요하면 `Ultra HD` 탭에서 자동 적용을 활성화합니다.

## 빌드, 단위 테스트 및 릴리즈 서명

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease -q
```

- 디버그 APK: `app/build/outputs/apk/debug/app-debug.apk`
- 릴리즈 APK(R8 난독화·리소스 축소 적용): `app/build/outputs/apk/release/`

로컬에서 서명된 릴리즈 APK를 빌드하려면 저장소 루트에 `keystore.properties` 파일을 생성하세요(Git 추적 제외):

```properties
storeFile=path/to/gamehz-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=gamehz
keyPassword=YOUR_KEY_PASSWORD
```

GitHub Actions 자동 릴리즈(`.github/workflows/release.yml`)를 사용하려면 저장소 Secrets에 `SIGNING_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`를 등록한 뒤 `v*.*.*` 태그를 푸시합니다.

## 저장소 구조

```text
y700-gamehz/
├── .github/workflows/        # CI 테스트/린트 및 태그 기반 GitHub Release 워크플로우
├── app/                      # GameHz 앱 모듈 (Kotlin + Jetpack Compose + Shizuku AIDL)
├── gradle/                   # Gradle Wrapper
├── build.gradle.kts          # 루트 Gradle 설정
├── settings.gradle.kts       # 프로젝트 모듈 설정
├── LICENSE                   # MIT License
├── README.md                 # 한국어 안내 문서
├── README.en.md              # English README
└── .gitignore
```

## 참고 (비루팅 Ultra HD Vision 한계 및 면책)

- 네이티브 데몬(`/system/bin/gppservice`)이 읽기 전용 `/system/etc/gpp_app_list`에 포함된 70개 패키지만 허용하므로, 리스트에 없는 게임은 `lenovosr`를 호출해도 시스템 레벨에서 보간 세션이 바이패스됩니다.
- 본 앱은 ZUX OS 비공식 보조 유틸리티이며, 펌웨어 OTA 업데이트 시 시스템 설정 키나 숨김 서비스 인터페이스가 변경될 수 있습니다.

## 라이선스

[MIT License](LICENSE)

---

*본 프로젝트는 AI 어시스턴트(Google Antigravity / Gemini)의 도움을 받아 개발되었습니다.*
