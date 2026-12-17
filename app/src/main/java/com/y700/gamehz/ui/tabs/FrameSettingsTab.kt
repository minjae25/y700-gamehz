package com.y700.gamehz.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.y700.gamehz.PowerSavingBehavior
import com.y700.gamehz.ui.GameHzActions
import com.y700.gamehz.ui.GameHzUiState
import com.y700.gamehz.ui.SettingHelpId
import com.y700.gamehz.ui.components.AdaptiveTwoPaneContent
import com.y700.gamehz.ui.components.GameHzActionButton
import com.y700.gamehz.ui.components.GameHzSwitch
import com.y700.gamehz.ui.components.OptionStateButton
import com.y700.gamehz.ui.components.SettingCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrameSettingsTab(
    state: GameHzUiState,
    actions: GameHzActions,
    isLandscape: Boolean,
    onOpenHelp: (SettingHelpId) -> Unit
) {
    val config = state.config

    AdaptiveTwoPaneContent(
        isLandscape = isLandscape,
        leftContent = {
            ShizukuPermissionNotice(
                shizukuAlive = state.shizukuAlive,
                shizukuGranted = state.shizukuGranted,
                onRequestPermission = actions.onRequestShizukuPermission
            )

            SettingCard(
                title = "자동 주사율 전환",
                subtitle = if (config.enabled) {
                    "활성 상태 — 게임 진입/종료 자동 감지 중 (${state.lastStatus})"
                } else {
                    "비활성 상태 — 켜면 백그라운드 감시 시작, 끄면 ${config.restoreHz.toInt()}Hz로 원복"
                },
                activeState = config.enabled,
                helpId = SettingHelpId.AUTO_SWITCH,
                onOpenHelp = onOpenHelp,
                headerAction = {
                    GameHzSwitch(
                        checked = config.enabled,
                        enabled = state.shizukuGranted || config.enabled,
                        onCheckedChange = actions.onToggleEnabled
                    )
                }
            ) {
                val peakText = state.device.currentPeakHz?.let { "${it.toInt()} Hz" } ?: "알 수 없음"
                Text(
                    text = "현재 시스템 상한: $peakText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SettingCard(
                title = "수동 테스트 및 즉시 적용",
                subtitle = "자동 전환과 별개로 주사율을 바로 테스트하거나 정책을 즉시 1회 반영합니다.",
                helpId = SettingHelpId.MANUAL_ACTIONS,
                onOpenHelp = onOpenHelp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameHzActionButton(
                        label = "60Hz 테스트",
                        primary = false,
                        enabled = state.shizukuAlive,
                        onClick = { actions.onApplyHz(60f) },
                        modifier = Modifier.weight(1f)
                    )
                    GameHzActionButton(
                        label = "${config.restoreHz.toInt()}Hz 원복",
                        primary = false,
                        enabled = state.shizukuAlive,
                        onClick = { actions.onApplyHz(config.restoreHz) },
                        modifier = Modifier.weight(1f)
                    )
                    GameHzActionButton(
                        label = "즉시 적용",
                        primary = true,
                        enabled = state.shizukuAlive,
                        onClick = actions.onApplyNow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SettingCard(
                title = "복원 주사율 (자동 OFF 시)",
                subtitle = "자동 전환을 끌 때 되돌릴 기본 시스템 주사율",
                helpId = SettingHelpId.RESTORE_HZ,
                onOpenHelp = onOpenHelp
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(60f, 90f, 120f, 144f, 165f).forEach { hz ->
                        OptionStateButton(
                            label = "${hz.toInt()} Hz",
                            selected = config.restoreHz == hz,
                            onClick = { actions.onUpdateConfig(config.copy(restoreHz = hz)) }
                        )
                    }
                }
            }
        },
        rightContent = {
            SettingCard(
                title = "평상시 주사율",
                subtitle = "게임 어시스턴트 OFF 상태일 때 유지할 기본 주사율",
                helpId = SettingHelpId.NORMAL_HZ,
                onOpenHelp = onOpenHelp
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(60f, 90f).forEach { hz ->
                        OptionStateButton(
                            label = "${hz.toInt()} Hz",
                            selected = config.normalHz == hz,
                            onClick = { actions.onUpdateConfig(config.copy(normalHz = hz)) }
                        )
                    }
                }
            }

            SettingCard(
                title = "게임 실행 주사율",
                subtitle = "균형 / 야수 모드 게임 진입 시 적용할 목표 주사율",
                helpId = SettingHelpId.GAME_HZ,
                onOpenHelp = onOpenHelp
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(120f, 144f, 165f).forEach { hz ->
                        OptionStateButton(
                            label = "${hz.toInt()} Hz",
                            selected = config.gameHz == hz,
                            onClick = { actions.onUpdateConfig(config.copy(gameHz = hz)) }
                        )
                    }
                }
                if (config.gameHz >= 144f) {
                    Text(
                        text = "참고: 일부 ZuiPP 60fps 프로파일 게임은 144/165Hz 선택 시 OS가 60/120Hz로 재제한할 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SettingCard(
                title = "게임 절전 모드 동작",
                subtitle = "CPU/GPU 저클럭을 유지한 채 주사율 정책을 선택합니다.",
                helpId = SettingHelpId.POWER_SAVING,
                onOpenHelp = onOpenHelp
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options = listOf(
                        PowerSavingBehavior.RESPECT_30HZ to "30Hz 유지",
                        PowerSavingBehavior.OVERRIDE_60HZ to "저클럭 + 60Hz",
                        PowerSavingBehavior.OVERRIDE_120HZ to "저클럭 + 120Hz"
                    )
                    options.forEach { (behavior, label) ->
                        OptionStateButton(
                            label = label,
                            selected = config.powerSavingBehavior == behavior,
                            onClick = {
                                actions.onUpdateConfig(config.copy(powerSavingBehavior = behavior))
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun ShizukuPermissionNotice(
    shizukuAlive: Boolean,
    shizukuGranted: Boolean,
    onRequestPermission: () -> Unit
) {
    if (shizukuAlive && shizukuGranted) return

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (!shizukuAlive) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!shizukuAlive) {
                Text(
                    text = "Shizuku 서버가 실행 중이 아닙니다.",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "Shizuku 앱에서 무선 디버깅으로 서비스를 먼저 시작해 주세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            } else {
                Text(
                    text = "Shizuku 권한 허용이 필요합니다.",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                GameHzActionButton(
                    label = "Shizuku 권한 요청",
                    primary = true,
                    onClick = onRequestPermission
                )
            }
        }
    }
}
