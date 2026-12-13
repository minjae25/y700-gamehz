package com.y700.gamehz.ui.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.y700.gamehz.AppThemeMode
import com.y700.gamehz.BuildConfig
import com.y700.gamehz.RefreshRatePolicy
import com.y700.gamehz.ui.GameHzActions
import com.y700.gamehz.ui.GameHzUiState
import com.y700.gamehz.ui.SettingHelpId
import com.y700.gamehz.ui.components.AdaptiveTwoPaneContent
import com.y700.gamehz.ui.components.OptionStateButton
import com.y700.gamehz.ui.components.SettingCard
import com.y700.gamehz.ui.components.StatePill
import com.y700.gamehz.ui.theme.LocalGameHzColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InfoTab(
    state: GameHzUiState,
    actions: GameHzActions,
    isLandscape: Boolean,
    onOpenHelp: (SettingHelpId) -> Unit
) {
    val config = state.config
    val colors = LocalGameHzColors.current

    AdaptiveTwoPaneContent(
        isLandscape = isLandscape,
        leftContent = {
            ShizukuPermissionNotice(
                shizukuAlive = state.shizukuAlive,
                shizukuGranted = state.shizukuGranted,
                onRequestPermission = actions.onRequestShizukuPermission
            )

            SettingCard(
                title = "실시간 기기 상태",
                subtitle = "현재 시스템 주사율·게임 모드·Shizuku 연결 요약",
                activeState = state.shizukuAlive && state.shizukuGranted,
                helpId = SettingHelpId.DEVICE_STATUS,
                onOpenHelp = onOpenHelp,
                headerAction = {
                    StatePill(
                        active = state.shizukuAlive && state.shizukuGranted,
                        activeText = "연결됨",
                        inactiveText = "확인 필요"
                    )
                }
            ) {
                val peakText = state.device.currentPeakHz?.let { "${it.toInt()} Hz" } ?: "알 수 없음"
                val allRatesText = state.device.currentAllRatesHz?.let { "${it.toInt()} Hz" } ?: "알 수 없음"
                val gameText = if (state.device.isGameMode) "켜짐 (is_game_mode=1)" else "꺼짐 (평상시)"
                val helperText = RefreshRatePolicy.formatGameHelperMode(state.device.gameHelperMode)
                val shizukuText = when {
                    !state.shizukuAlive -> "서버 미실행"
                    state.shizukuGranted -> "연결됨 (권한 허용)"
                    else -> "권한 대기 중"
                }

                InfoKeyValueRow("상한 주사율 (peak)", peakText)
                InfoKeyValueRow("시스템 설정 (all_rates)", allRatesText)
                InfoKeyValueRow("게임 어시스턴트", "$gameText · $helperText")
                InfoKeyValueRow("Shizuku 상태", shizukuText)
                HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.6f))
                InfoKeyValueRow("주사율 동작", state.lastStatus)
                InfoKeyValueRow("Ultra HD 엔진", state.ultraHdFrcState)
                InfoKeyValueRow("Ultra HD 동작", state.lastUltraHdStatus)
            }
        },
        rightContent = {
            SettingCard(
                title = "화면 테마",
                subtitle = "현재 적용됨: ${RefreshRatePolicy.formatThemeMode(config.themeMode)}",
                helpId = SettingHelpId.THEME_MODE,
                onOpenHelp = onOpenHelp
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        AppThemeMode.SYSTEM to "기기 설정",
                        AppThemeMode.DARK to "다크",
                        AppThemeMode.LIGHT to "라이트"
                    )
                    modes.forEach { (mode, label) ->
                        OptionStateButton(
                            label = label,
                            selected = config.themeMode == mode,
                            onClick = { actions.onUpdateConfig(config.copy(themeMode = mode)) }
                        )
                    }
                }
            }

            SettingCard(
                title = "앱 정보 및 동작 요약",
                subtitle = "GameHz · Lenovo Legion Tab Y700 5세대 전용 보조 컨트롤러",
                onOpenHelp = onOpenHelp
            ) {
                InfoKeyValueRow("패키지", "com.y700.gamehz")
                InfoKeyValueRow("버전", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoKeyValueRow("권한 방식", "비루팅 Shizuku UserService (UID 2000)")
                InfoKeyValueRow("주사율 동기화", "key_all_rates · peak_refresh_rate · ZuiPP 연동")
                InfoKeyValueRow("Ultra HD 연동", "lenovosr (ILsrService) + 글로벌 스위치 동기화")
            }
        }
    )
}

@Composable
private fun InfoKeyValueRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}
