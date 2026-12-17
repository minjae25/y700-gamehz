package com.y700.gamehz.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import com.y700.gamehz.AppThemeMode
import com.y700.gamehz.DeviceGameState
import com.y700.gamehz.GameProfile
import com.y700.gamehz.PolicyConfig
import com.y700.gamehz.PowerReading
import com.y700.gamehz.R

enum class GameHzTab(
    val label: String,
    @DrawableRes val iconRes: Int
) {
    FRAME("프레임", R.drawable.ic_tab_frame),
    ULTRA_HD("Ultra HD", R.drawable.ic_tab_ultrahd),
    INFO("정보", R.drawable.ic_tab_info)
}

enum class SettingHelpId {
    AUTO_SWITCH,
    NORMAL_HZ,
    GAME_HZ,
    POWER_SAVING,
    RESTORE_HZ,
    MANUAL_ACTIONS,
    ULTRA_HD_AUTO,
    ULTRA_HD_INTERP,
    ULTRA_HD_UPSCALE,
    ULTRA_HD_GAMES,
    GAME_PROFILES,
    DEVICE_STATUS,
    POWER_MONITOR,
    THEME_MODE
}

@Immutable
data class SettingHelpMemo(
    val id: SettingHelpId,
    val title: String,
    val summary: String,
    val bullets: List<String>,
    val tip: String? = null
)

object SettingHelpCatalog {
    private val memos: Map<SettingHelpId, SettingHelpMemo> = mapOf(
        SettingHelpId.AUTO_SWITCH to SettingHelpMemo(
            id = SettingHelpId.AUTO_SWITCH,
            title = "자동 주사율 전환",
            summary = "ZUX OS 게임 어시스턴트의 게임 실행 상태에 맞춰 화면 주사율 상한을 자동으로 전환합니다.",
            bullets = listOf(
                "켜짐: 게임 진입 시 게임 주사율, 종료 시 평상시 주사율로 자동 변경합니다.",
                "꺼짐: 백그라운드 감시를 중지하고 복원 주사율로 즉시 되돌립니다.",
                "Shizuku 권한이 허용되어 있어야 시스템 설정 키를 안전하게 제어할 수 있습니다."
            ),
            tip = "평상시 60Hz + 게임 120Hz 조합을 사용하면 홈·웹서핑 대기 전력을 크게 줄일 수 있습니다."
        ),
        SettingHelpId.NORMAL_HZ to SettingHelpMemo(
            id = SettingHelpId.NORMAL_HZ,
            title = "평상시 주사율",
            summary = "게임이 실행 중이 아닐 때(is_game_mode=0) 유지할 화면 주사율 상한입니다.",
            bullets = listOf(
                "60 Hz: 유휴·영상·문서 작업에서 소비 전력을 가장 크게 절감합니다.",
                "90 Hz: 배터리 효율과 스크롤 부드러움 사이의 균형을 맞춥니다."
            ),
            tip = "Y700 5세대 실측 기준 홈 유휴 시 60Hz가 120Hz보다 약 39% 낮은 전력을 사용합니다."
        ),
        SettingHelpId.GAME_HZ to SettingHelpMemo(
            id = SettingHelpId.GAME_HZ,
            title = "게임 실행 주사율",
            summary = "게임 어시스턴트가 균형 또는 야수 모드일 때 적용할 목표 주사율입니다.",
            bullets = listOf(
                "120 Hz: 대부분의 60fps 게임 및 Ultra HD 프레임 보간(60→120fps)과 가장 안정적으로 동작합니다.",
                "144 Hz / 165 Hz: 고주사율을 네이티브로 지원하는 리듬·FPS 게임에 적합합니다.",
                "일부 ZuiPP 60fps 프로파일 게임(예: 명조)에서는 144/165Hz 설정 시 ZUX OS가 peak 주사율을 60/120Hz로 재제한할 수 있습니다."
            ),
            tip = "Ultra HD 프레임 보간과 함께 쓰거나 ZuiPP 재제한이 발생하는 게임에서는 120Hz를 권장합니다."
        ),
        SettingHelpId.POWER_SAVING to SettingHelpMemo(
            id = SettingHelpId.POWER_SAVING,
            title = "게임 절전 모드 동작",
            summary = "게임 어시스턴트 성능 모드를 '절전'으로 뒀을 때의 주사율 처리 방식을 고릅니다.",
            bullets = listOf(
                "30Hz 유지: ZUX OS 기본 절전 주사율(30Hz)을 그대로 존중합니다.",
                "저클럭 + 60Hz: CPU/GPU 절전 클럭은 유지하되 주사율만 60Hz로 확보합니다.",
                "저클럭 + 120Hz: CPU/GPU 절전 상태를 유지하면서 화면 주사율만 120Hz로 올립니다."
            )
        ),
        SettingHelpId.RESTORE_HZ to SettingHelpMemo(
            id = SettingHelpId.RESTORE_HZ,
            title = "복원 주사율 (자동 OFF 시)",
            summary = "'자동 주사율 전환' 스위치나 상단 퀵타일을 끌 때 시스템 주사율을 되돌릴 목표 값입니다.",
            bullets = listOf(
                "자동 제어를 중지하면 key_all_rates와 peak_refresh_rate를 선택한 복원 주사율로 즉시 원복합니다.",
                "수동 테스트 카드의 원복 버튼도 여기에서 선택한 주사율에 맞춰 동작합니다."
            ),
            tip = "기본값 120Hz를 유지하거나 평상시 선호하는 90/144/165Hz로 자유롭게 지정할 수 있습니다."
        ),
        SettingHelpId.MANUAL_ACTIONS to SettingHelpMemo(
            id = SettingHelpId.MANUAL_ACTIONS,
            title = "수동 테스트 및 즉시 적용",
            summary = "자동 감시 상태와 무관하게 주사율을 1회 테스트하거나 현재 정책을 즉시 반영합니다.",
            bullets = listOf(
                "60Hz 테스트 / 120Hz 원복: key_all_rates와 peak_refresh_rate를 즉시 전환해 확인합니다.",
                "즉시 적용: 현재 기기 상태에 맞는 목표 주사율을 지금 바로 1회 적용합니다."
            )
        ),
        SettingHelpId.ULTRA_HD_AUTO to SettingHelpMemo(
            id = SettingHelpId.ULTRA_HD_AUTO,
            title = "Ultra HD Vision 자동 적용",
            summary = "UI 화이트리스트에 없는 GPP 지원 게임에서도 게임 진입 시 Lenovo SR/프레임 보간 서비스(lenovosr)를 자동 활성화합니다.",
            bullets = listOf(
                "상단 '자동 주사율 전환'이 켜져 있을 때 포그라운드 게임 전환을 감지해 동작합니다.",
                "ZuiPP 충돌 방지를 위해 글로벌 보간/초해상도 플래그를 함께 동기화합니다.",
                "홈 복귀 또는 절전 모드 전환 시 자동으로 OFF 원복합니다."
            ),
            tip = "비루팅 환경에서는 네이티브 데몬(/system/bin/gppservice)의 /system/etc/gpp_app_list 허용 앱에서만 실제 보간이 유지됩니다."
        ),
        SettingHelpId.ULTRA_HD_INTERP to SettingHelpMemo(
            id = SettingHelpId.ULTRA_HD_INTERP,
            title = "프레임 생성 (보간)",
            summary = "Qualcomm GPP DSP 파이프라인(gfrc_plus)을 통해 게임 프레임 사이에 중간 프레임을 생성합니다.",
            bullets = listOf(
                "켜짐(interpF=1): 60fps 게임 출력을 120fps 체감 부드러움으로 보간합니다.",
                "꺼짐(interpF=0): 프레임 보간 없이 초해상도 옵션만 단독으로 사용할 수 있습니다."
            )
        ),
        SettingHelpId.ULTRA_HD_UPSCALE to SettingHelpMemo(
            id = SettingHelpId.ULTRA_HD_UPSCALE,
            title = "초해상도 (업스케일)",
            summary = "렌더링 해상도를 선명하게 업스케일하는 GPP 후처리 옵션을 함께 요청합니다.",
            bullets = listOf(
                "켜짐(upscaleF=1): 게임 진입 시 초해상도 처리를 활성화합니다.",
                "발열이나 배터리 소모가 신경 쓰이면 꺼두고 프레임 보간만 사용하는 편이 유리합니다."
            )
        ),
        SettingHelpId.ULTRA_HD_GAMES to SettingHelpMemo(
            id = SettingHelpId.ULTRA_HD_GAMES,
            title = "실제 작동 게임 목록 안내",
            summary = "루팅 없이 실제 프레임 생성이 작동하는 범위는 펌웨어 내장 /system/etc/gpp_app_list(70개 패키지)에 포함된 게임으로 결정됩니다.",
            bullets = listOf(
                "게임 어시스턴트 UI에는 일부만 노출되지만, GameHz는 전체 70개 허용 게임에 대해 lenovosr을 직접 호출합니다.",
                "명조 글로벌·젠레스 존 제로 글로벌 등 리스트 포함 게임에서 gfrc_plus 보간이 실제 동작합니다.",
                "엔드필드·트릭컬 등 목록에 없는 게임은 시스템 데몬이 세션을 바이패스하므로 작동하지 않습니다."
            )
        ),
        SettingHelpId.GAME_PROFILES to SettingHelpMemo(
            id = SettingHelpId.GAME_PROFILES,
            title = "게임별 개별 프로파일",
            summary = "전역 기본 설정과 별개로 특정 게임 패키지에만 주사율과 Ultra HD Vision(보간/초해상도)을 개별 지정합니다.",
            bullets = listOf(
                "예: 명조는 120Hz + 보간 ON, 고주사율 리듬/FPS 게임은 144/165Hz + Ultra HD 강제 OFF로 자동 적용할 수 있습니다.",
                "개별 프로파일이 없는 게임은 프레임·Ultra HD 탭의 전역 기본 설정을 그대로 따릅니다.",
                "저장된 프로파일이 0개일 때는 추가 포커스 조회를 수행하지 않아 오버헤드가 없습니다."
            ),
            tip = "모든 항목을 '기본값'으로 저장하거나 삭제하면 해당 게임은 전역 설정으로 되돌아갑니다."
        ),
        SettingHelpId.DEVICE_STATUS to SettingHelpMemo(
            id = SettingHelpId.DEVICE_STATUS,
            title = "실시간 기기 상태",
            summary = "현재 시스템에 기록된 주사율 값, 게임 모드, Shizuku 및 Ultra HD 엔진 상태를 표시합니다.",
            bullets = listOf(
                "상한/설정 주사율: peak_refresh_rate 및 key_all_rates 실시간 값입니다.",
                "Ultra HD 엔진: vendor.gpp.frc.enable(0x22=활성, 0x21=비활성) 하드웨어 속성 상태입니다.",
                "Shizuku 권한이 없으면 먼저 Shizuku 앱을 무선 디버깅으로 실행한 뒤 권한을 허용하세요."
            )
        ),
        SettingHelpId.POWER_MONITOR to SettingHelpMemo(
            id = SettingHelpId.POWER_MONITOR,
            title = "상단바 소비 전력 (W)",
            summary = "Android 시스템 BatteryService(ACTION_BATTERY_CHANGED)와 PMIC 연료게이지(BatteryManager)에서 직접 값을 읽어 네이티브 상단바 알림 아이콘으로 표시합니다.",
            bullets = listOf(
                "네이티브 상단바 슬롯을 사용하므로 전체화면(게임/영상)에서 자동 숨김되고, 상단바 아이콘 증감에 맞춰 위치가 동적으로 정렬됩니다.",
                "단위(W)를 생략해 숫자를 최대 크기로 표시하며 방전(-3.0)·충전(+8.4/+18)·바이패스(흑백 플러그 아이콘)로 구분됩니다.",
                "앱 UI와 알림 강조색은 소모(빨강)·충전/바이패스(초록)로 구분되며, 화면이 꺼지면(SCREEN_OFF) 타이머를 즉시 중지합니다."
            ),
            tip = "배터리 절약을 우선한다면 5초~10초 주기를, 실시간 전력 비교 시에는 2초~3초 주기를 권장합니다."
        ),
        SettingHelpId.THEME_MODE to SettingHelpMemo(
            id = SettingHelpId.THEME_MODE,
            title = "화면 테마 설정",
            summary = "앱 전체의 색상 테마를 기기 시스템 설정에 맞추거나 다크 / 라이트 모드로 고정할 수 있습니다.",
            bullets = listOf(
                "기기 설정: 안드로이드 다크 테마 설정을 자동으로 따릅니다.",
                "다크: 눈부심이 적은 다크 웜 톤 + 주황/어두운 주황 강조 테마를 유지합니다.",
                "라이트: 밝은 아이보리 배경 + 진한 주황/다크 오렌지 테마를 사용합니다."
            )
        )
    )

    fun get(id: SettingHelpId): SettingHelpMemo = memos.getValue(id)
}

@Immutable
data class GameHzUiState(
    val config: PolicyConfig = PolicyConfig(),
    val device: DeviceGameState = DeviceGameState(false, 2, null),
    val shizukuAlive: Boolean = false,
    val shizukuGranted: Boolean = false,
    val lastStatus: String = "대기 중",
    val lastUltraHdStatus: String = "꺼짐",
    val ultraHdFrcState: String = "알 수 없음",
    val powerReading: PowerReading = PowerReading(0f, 0, 0, false, false, false),
    val powerSummary: String = "측정 대기 중",
    val allGppGames: List<String> = emptyList(),
    val installedGppGames: List<String> = emptyList(),
    val installedPackages: List<String> = emptyList(),
    val gameProfiles: Map<String, GameProfile> = emptyMap()
)

@Immutable
data class GameHzActions(
    val onRequestShizukuPermission: () -> Unit,
    val onToggleEnabled: (Boolean) -> Unit,
    val onUpdateConfig: (PolicyConfig) -> Unit,
    val onSaveGameProfile: (GameProfile) -> Unit,
    val onDeleteGameProfile: (String) -> Unit,
    val onApplyHz: (Float) -> Unit,
    val onApplyNow: () -> Unit,
    val onRefreshGames: () -> Unit
)
