package com.y700.gamehz.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.y700.gamehz.AppThemeMode
import com.y700.gamehz.BuildConfig
import com.y700.gamehz.PowerPolicy
import com.y700.gamehz.PowerReading
import com.y700.gamehz.PowerVisualState
import com.y700.gamehz.RefreshRatePolicy
import com.y700.gamehz.ui.GameHzActions
import com.y700.gamehz.ui.GameHzUiState
import com.y700.gamehz.ui.SettingHelpId
import com.y700.gamehz.ui.components.AdaptiveTwoPaneContent
import com.y700.gamehz.ui.components.GameHzSwitch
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
                val clampNotice = RefreshRatePolicy.detectSystemRateClamp(state.device)
                val gameText = if (state.device.isGameMode) "켜짐 (is_game_mode=1)" else "꺼짐 (평상시)"
                val helperText = RefreshRatePolicy.formatGameHelperMode(state.device.gameHelperMode)
                val shizukuText = when {
                    !state.shizukuAlive -> "서버 미실행"
                    state.shizukuGranted -> "연결됨 (권한 허용)"
                    else -> "권한 대기 중"
                }

                InfoKeyValueRow("상한 주사율 (peak)", peakText)
                InfoKeyValueRow("시스템 설정 (all_rates)", allRatesText)
                if (clampNotice != null) {
                    InfoKeyValueRow("시스템 제한", clampNotice)
                }
                InfoKeyValueRow("게임 어시스턴트", "$gameText · $helperText")
                InfoKeyValueRow("Shizuku 상태", shizukuText)
                HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.6f))
                InfoKeyValueRow("주사율 동작", state.lastStatus)
                InfoKeyValueRow("Ultra HD 엔진", state.ultraHdFrcState)
                InfoKeyValueRow("Ultra HD 동작", state.lastUltraHdStatus)
                InfoKeyValueRow("소비 전력", state.powerSummary)
            }
        },
        rightContent = {
            PowerMonitorZuiCard(
                enabled = config.powerStatusBarEnabled,
                intervalSec = config.powerRefreshIntervalSec,
                reading = state.powerReading,
                summary = state.powerSummary,
                onToggle = { enabled ->
                    actions.onUpdateConfig(config.copy(powerStatusBarEnabled = enabled))
                },
                onSelectInterval = { sec ->
                    actions.onUpdateConfig(config.copy(powerRefreshIntervalSec = sec))
                },
                onOpenHelp = onOpenHelp
            )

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
private fun PowerMonitorZuiCard(
    enabled: Boolean,
    intervalSec: Int,
    reading: PowerReading,
    summary: String,
    onToggle: (Boolean) -> Unit,
    onSelectInterval: (Int) -> Unit,
    onOpenHelp: (SettingHelpId) -> Unit
) {
    val colors = LocalGameHzColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    val visualState = PowerPolicy.visualState(reading)
    val stateAccentColor = Color(PowerPolicy.accentColorArgb(visualState))

    SettingCard(
        title = "상단바 소비 전력 (W)",
        subtitle = if (enabled) {
            "상단바 표시 켜짐 · ${intervalSec}초 주기 · 전체화면 자동 숨김"
        } else {
            "네이티브 상단바에 대형 숫자(W) 또는 바이패스 플러그 아이콘 표시"
        },
        activeState = enabled,
        helpId = SettingHelpId.POWER_MONITOR,
        onOpenHelp = onOpenHelp,
        headerAction = {
            GameHzSwitch(
                checked = enabled,
                enabled = true,
                onCheckedChange = onToggle
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (enabled) stateAccentColor.copy(alpha = 0.14f) else colors.inactiveFill,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (enabled) stateAccentColor.copy(alpha = 0.7f) else colors.cardBorder
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (visualState == PowerVisualState.BYPASS) {
                        val bgTint = if (enabled) {
                            stateAccentColor.copy(alpha = 0.14f)
                        } else {
                            colors.inactiveFill
                        }
                        BypassPlugPreviewIcon(
                            tint = stateAccentColor,
                            cutoutColor = bgTint,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        Text(
                            text = PowerPolicy.formatStatusBarText(reading),
                            fontSize = 17.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = stateAccentColor,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = stateAccentColor
                )
                Text(
                    text = "네이티브 상단바 자동 정렬 · 전체화면 숨김 · 화면 OFF 정지",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.6f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "새로고침 주기",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "2초~10초 선택 · 길수록 배터리 소모 최소화",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.inactiveFill,
                    border = BorderStroke(1.dp, if (menuExpanded) colors.activeBorder else colors.inactiveBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { menuExpanded = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${intervalSec}초",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (menuExpanded) "▲" else "▼",
                            fontSize = 10.sp,
                            color = colors.activeFill
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    PowerPolicy.INTERVAL_OPTIONS.forEach { sec ->
                        val selected = sec == intervalSec
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${sec}초",
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) colors.activeFill else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (selected) {
                                        Text(
                                            text = "✓",
                                            fontWeight = FontWeight.Bold,
                                            color = colors.activeFill
                                        )
                                    }
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onSelectInterval(sec)
                            },
                            modifier = Modifier.background(
                                if (selected) colors.activeFill.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BypassPlugPreviewIcon(
    tint: Color,
    cutoutColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 96f
        val sy = size.height / 96f
        drawRoundRect(
            color = tint,
            topLeft = Offset(27f * sx, 6f * sy),
            size = Size(13f * sx, 30f * sy),
            cornerRadius = CornerRadius(5f * sx, 5f * sy)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(56f * sx, 6f * sy),
            size = Size(13f * sx, 30f * sy),
            cornerRadius = CornerRadius(5f * sx, 5f * sy)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(16f * sx, 32f * sy),
            size = Size(64f * sx, 34f * sy),
            cornerRadius = CornerRadius(14f * sx, 14f * sy)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(36f * sx, 62f * sy),
            size = Size(24f * sx, 16f * sy),
            cornerRadius = CornerRadius(8f * sx, 8f * sy)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(43f * sx, 74f * sy),
            size = Size(10f * sx, 18f * sy),
            cornerRadius = CornerRadius(5f * sx, 5f * sy)
        )
        drawRoundRect(
            color = cutoutColor,
            topLeft = Offset(26f * sx, 46f * sy),
            size = Size(44f * sx, 8f * sy),
            cornerRadius = CornerRadius(4f * sx, 4f * sy)
        )
    }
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
