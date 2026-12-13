package com.y700.gamehz.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.y700.gamehz.UltraHdPolicy
import com.y700.gamehz.ui.GameHzActions
import com.y700.gamehz.ui.GameHzUiState
import com.y700.gamehz.ui.SettingHelpId
import com.y700.gamehz.ui.components.AdaptiveTwoPaneContent
import com.y700.gamehz.ui.components.GameHzActionButton
import com.y700.gamehz.ui.components.GameHzSwitch
import com.y700.gamehz.ui.components.InfoMemoButton
import com.y700.gamehz.ui.components.SettingCard
import com.y700.gamehz.ui.components.StatePill
import com.y700.gamehz.ui.theme.LocalGameHzColors

@Composable
fun UltraHdTab(
    state: GameHzUiState,
    actions: GameHzActions,
    isLandscape: Boolean,
    onOpenHelp: (SettingHelpId) -> Unit
) {
    val config = state.config
    val colors = LocalGameHzColors.current
    var showFullList by rememberSaveable { mutableStateOf(false) }

    val gameGroups = remember(state.allGppGames, state.installedGppGames) {
        UltraHdPolicy.partitionGppGames(state.allGppGames, state.installedGppGames)
    }

    AdaptiveTwoPaneContent(
        isLandscape = isLandscape,
        leftContent = {
            SettingCard(
                title = "Ultra HD Vision 자동 적용",
                subtitle = if (config.enabled) {
                    "GPP 지원 게임 진입 시 자동 활성화, 홈/절전 복귀 시 자동 OFF"
                } else {
                    "주사율 '자동 주사율 전환'이 켜져 있어야 게임 진입을 감지해 동작합니다."
                },
                activeState = config.ultraHdEnabled,
                helpId = SettingHelpId.ULTRA_HD_AUTO,
                onOpenHelp = onOpenHelp,
                headerAction = {
                    GameHzSwitch(
                        checked = config.ultraHdEnabled,
                        enabled = state.shizukuGranted || config.ultraHdEnabled,
                        onCheckedChange = { checked ->
                            actions.onUpdateConfig(config.copy(ultraHdEnabled = checked))
                        }
                    )
                }
            ) {
                val dependencyText = if (config.enabled && config.ultraHdEnabled) {
                    "자동 주사율 감시와 연동되어 백그라운드에서 동작 중입니다."
                } else if (!config.enabled) {
                    "안내: 프레임 탭의 '자동 주사율 전환'이 꺼져 있어 대기 상태입니다."
                } else {
                    "꺼짐: 게임 진입 시 Ultra HD 엔진을 자동 호출하지 않습니다."
                }
                Text(
                    text = dependencyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            UltraHdOptionRowCard(
                title = "프레임 생성 (보간)",
                subtitle = "Qualcomm GPP DSP(gfrc_plus)로 중간 프레임을 보간합니다.",
                checked = config.ultraHdInterp,
                masterEnabled = config.ultraHdEnabled,
                helpId = SettingHelpId.ULTRA_HD_INTERP,
                onOpenHelp = onOpenHelp,
                onCheckedChange = { checked ->
                    actions.onUpdateConfig(config.copy(ultraHdInterp = checked))
                }
            )

            UltraHdOptionRowCard(
                title = "초해상도 (업스케일)",
                subtitle = "게임 화면 해상도 업스케일 후처리를 함께 적용합니다.",
                checked = config.ultraHdUpscale,
                masterEnabled = config.ultraHdEnabled,
                helpId = SettingHelpId.ULTRA_HD_UPSCALE,
                onOpenHelp = onOpenHelp,
                onCheckedChange = { checked ->
                    actions.onUpdateConfig(config.copy(ultraHdUpscale = checked))
                }
            )
        },
        rightContent = {
            val engineActive = state.ultraHdFrcState.startsWith("켜짐")
            SettingCard(
                title = "Ultra HD 엔진 상태",
                subtitle = "실시간 하드웨어 속성(vendor.gpp.*) 및 자동 적용 결과",
                activeState = engineActive,
                onOpenHelp = onOpenHelp,
                headerAction = {
                    StatePill(
                        active = engineActive,
                        activeText = "동작 중",
                        inactiveText = "대기/꺼짐"
                    )
                }
            ) {
                Text(
                    text = "하드웨어 상태: ${state.ultraHdFrcState}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "최근 동작: ${state.lastUltraHdStatus}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    GameHzActionButton(
                        label = "지원 게임 재조회",
                        primary = false,
                        enabled = state.shizukuAlive && state.shizukuGranted,
                        onClick = actions.onRefreshGames
                    )
                }
            }

            // Deliberately understated, small light-gray working games list
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "실제 Ultra HD Vision 작동 게임 목록 (/system/etc/gpp_app_list)",
                            color = colors.subtleGrayText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        InfoMemoButton(
                            contentDescription = "작동 게임 목록 안내",
                            onClick = { onOpenHelp(SettingHelpId.ULTRA_HD_GAMES) }
                        )
                    }

                    val installedLine = if (gameGroups.installed.isNotEmpty()) {
                        "기기 설치 확인 (${gameGroups.installed.size}): ${gameGroups.installed.joinToString(", ")}"
                    } else if (state.installedGppGames.isNotEmpty()) {
                        "기기 설치 확인 (${state.installedGppGames.size}): ${state.installedGppGames.joinToString(", ")}"
                    } else if (!state.shizukuAlive || !state.shizukuGranted) {
                        "기기 설치 확인: Shizuku 연결 시 조회 가능"
                    } else {
                        "기기 설치 확인: 현재 설치된 GPP 지원 게임 없음"
                    }
                    Text(
                        text = installedLine,
                        color = colors.subtleGrayText,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )

                    val totalCount = state.allGppGames.size
                    if (totalCount > 0) {
                        Text(
                            text = if (showFullList) {
                                "전체 화이트리스트 ($totalCount) 접기 ▲"
                            } else {
                                "전체 화이트리스트 ($totalCount) 펼치기 ▼"
                            },
                            color = colors.subtleGrayText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { showFullList = !showFullList }
                                .padding(vertical = 2.dp)
                        )
                        if (showFullList) {
                            HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.5f))
                            Text(
                                text = state.allGppGames.joinToString(", "),
                                color = colors.subtleGrayText,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun UltraHdOptionRowCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    masterEnabled: Boolean,
    helpId: SettingHelpId,
    onOpenHelp: (SettingHelpId) -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingCard(
        title = title,
        subtitle = subtitle,
        activeState = checked && masterEnabled,
        helpId = helpId,
        onOpenHelp = onOpenHelp,
        modifier = Modifier.alpha(if (masterEnabled) 1f else 0.7f),
        headerAction = {
            GameHzSwitch(
                checked = checked,
                enabled = masterEnabled,
                onCheckedChange = onCheckedChange
            )
        }
    ) {
        Text(
            text = when {
                !masterEnabled -> "상단 Ultra HD Vision 자동 적용이 꺼져 있어 대기 중입니다."
                checked -> "현재 활성화됨 — 지원 게임 진입 시 자동 ON"
                else -> "현재 비활성화됨 — 이 기능은 적용하지 않음"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
