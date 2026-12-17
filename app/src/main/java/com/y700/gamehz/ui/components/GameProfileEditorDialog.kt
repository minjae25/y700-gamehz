package com.y700.gamehz.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.y700.gamehz.GameProfile
import com.y700.gamehz.GameUltraHdMode
import com.y700.gamehz.ui.theme.LocalGameHzColors

private const val SELF_PACKAGE = "com.y700.gamehz"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameProfileEditorDialog(
    initialPackage: String?,
    existingProfile: GameProfile?,
    installedGppGames: List<String>,
    installedPackages: List<String>,
    onDismiss: () -> Unit,
    onSave: (GameProfile) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = LocalGameHzColors.current

    val gppCandidates = remember(installedGppGames) {
        installedGppGames
            .asSequence()
            .filter { it.isNotBlank() && it != SELF_PACKAGE }
            .distinct()
            .sorted()
            .toList()
    }
    val gppSet = remember(gppCandidates) { gppCandidates.toHashSet() }
    val otherCandidates = remember(installedPackages, gppSet) {
        installedPackages
            .asSequence()
            .filter { it.isNotBlank() && it != SELF_PACKAGE && !gppSet.contains(it) }
            .distinct()
            .sorted()
            .toList()
    }

    var selectedPkg by remember(initialPackage, existingProfile) {
        mutableStateOf(initialPackage ?: existingProfile?.packageName.orEmpty())
    }
    var selectedHz by remember(existingProfile) { mutableStateOf(existingProfile?.gameHz) }
    var selectedMode by remember(existingProfile) {
        mutableStateOf(existingProfile?.ultraHdMode ?: GameUltraHdMode.INHERIT)
    }
    var selectedInterp by remember(existingProfile) { mutableStateOf(existingProfile?.ultraHdInterp) }
    var selectedUpscale by remember(existingProfile) { mutableStateOf(existingProfile?.ultraHdUpscale) }
    var menuExpanded by remember { mutableStateOf(false) }

    val candidateProfile = GameProfile(
        packageName = selectedPkg.trim(),
        gameHz = selectedHz,
        ultraHdMode = selectedMode,
        ultraHdInterp = if (selectedMode == GameUltraHdMode.FORCE_OFF) null else selectedInterp,
        ultraHdUpscale = if (selectedMode == GameUltraHdMode.FORCE_OFF) null else selectedUpscale
    )
    val saveEnabled = candidateProfile.packageName.isNotBlank() &&
        (existingProfile != null || !candidateProfile.isDefault())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.92f),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, colors.cardBorder),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (existingProfile == null) "게임 프로파일 추가" else "게임 프로파일 편집",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!initialPackage.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorSectionTitle("대상 패키지")
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.inactiveFill,
                            border = BorderStroke(1.dp, colors.cardBorder)
                        ) {
                            Text(
                                text = initialPackage,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                } else {
                    val hasCandidates = gppCandidates.isNotEmpty() || otherCandidates.isNotEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorSectionTitle("대상 패키지")
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = hasCandidates) { menuExpanded = true },
                                shape = RoundedCornerShape(12.dp),
                                color = colors.inactiveFill,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedPkg.isNotBlank()) colors.activeFill else colors.cardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when {
                                            selectedPkg.isNotBlank() -> selectedPkg
                                            hasCandidates -> "설치된 게임 / 앱 선택"
                                            else -> "Shizuku 연결 후 패키지 목록을 불러오세요"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selectedPkg.isBlank()) {
                                            FontWeight.Medium
                                        } else {
                                            FontWeight.SemiBold
                                        },
                                        color = if (selectedPkg.isBlank()) {
                                            colors.inactiveOnFill
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "▾",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (hasCandidates) colors.activeFill else colors.inactiveOnFill
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                modifier = Modifier.heightIn(max = 320.dp)
                            ) {
                                if (gppCandidates.isNotEmpty()) {
                                    DropdownMenuItem(
                                        enabled = false,
                                        text = {
                                            Text(
                                                text = "GPP 지원 설치 게임",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.activeFill
                                            )
                                        },
                                        onClick = {}
                                    )
                                    gppCandidates.forEach { pkg ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = pkg,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (pkg == selectedPkg) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Medium
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            onClick = {
                                                selectedPkg = pkg
                                                menuExpanded = false
                                            }
                                        )
                                    }
                                }
                                if (otherCandidates.isNotEmpty()) {
                                    if (gppCandidates.isNotEmpty()) {
                                        HorizontalDivider()
                                    }
                                    DropdownMenuItem(
                                        enabled = false,
                                        text = {
                                            Text(
                                                text = "기타 설치 앱",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.inactiveOnFill
                                            )
                                        },
                                        onClick = {}
                                    )
                                    otherCandidates.forEach { pkg ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = pkg,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (pkg == selectedPkg) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Medium
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            onClick = {
                                                selectedPkg = pkg
                                                menuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                EditorSectionTitle("게임 주사율")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OptionStateButton(
                        label = "기본값",
                        selected = selectedHz == null,
                        onClick = { selectedHz = null }
                    )
                    OptionStateButton(
                        label = "120 Hz",
                        selected = selectedHz == 120f,
                        onClick = { selectedHz = 120f }
                    )
                    OptionStateButton(
                        label = "144 Hz",
                        selected = selectedHz == 144f,
                        onClick = { selectedHz = 144f }
                    )
                    OptionStateButton(
                        label = "165 Hz",
                        selected = selectedHz == 165f,
                        onClick = { selectedHz = 165f }
                    )
                }

                EditorSectionTitle("Ultra HD Vision")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OptionStateButton(
                        label = "기본값",
                        selected = selectedMode == GameUltraHdMode.INHERIT,
                        onClick = { selectedMode = GameUltraHdMode.INHERIT }
                    )
                    OptionStateButton(
                        label = "강제 ON",
                        selected = selectedMode == GameUltraHdMode.FORCE_ON,
                        onClick = { selectedMode = GameUltraHdMode.FORCE_ON }
                    )
                    OptionStateButton(
                        label = "강제 OFF",
                        selected = selectedMode == GameUltraHdMode.FORCE_OFF,
                        onClick = { selectedMode = GameUltraHdMode.FORCE_OFF }
                    )
                }

                if (selectedMode != GameUltraHdMode.FORCE_OFF) {
                    EditorSectionTitle("프레임 보간")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OptionStateButton(
                            label = "기본값",
                            selected = selectedInterp == null,
                            onClick = { selectedInterp = null }
                        )
                        OptionStateButton(
                            label = "ON",
                            selected = selectedInterp == true,
                            onClick = { selectedInterp = true }
                        )
                        OptionStateButton(
                            label = "OFF",
                            selected = selectedInterp == false,
                            onClick = { selectedInterp = false }
                        )
                    }

                    EditorSectionTitle("초해상도")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OptionStateButton(
                            label = "기본값",
                            selected = selectedUpscale == null,
                            onClick = { selectedUpscale = null }
                        )
                        OptionStateButton(
                            label = "ON",
                            selected = selectedUpscale == true,
                            onClick = { selectedUpscale = true }
                        )
                        OptionStateButton(
                            label = "OFF",
                            selected = selectedUpscale == false,
                            onClick = { selectedUpscale = false }
                        )
                    }
                }

                if (existingProfile == null && selectedPkg.isNotBlank() && candidateProfile.isDefault()) {
                    Text(
                        text = "기본값과 다른 항목을 1개 이상 선택하면 프로파일을 저장할 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = colors.cardBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (existingProfile != null) {
                        TextButton(
                            onClick = {
                                onDelete(existingProfile.packageName)
                                onDismiss()
                            }
                        ) {
                            Text(
                                text = "삭제",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    GameHzActionButton(
                        label = "취소",
                        primary = false,
                        onClick = onDismiss
                    )
                    GameHzActionButton(
                        label = "저장",
                        primary = true,
                        enabled = saveEnabled,
                        onClick = {
                            onSave(candidateProfile)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorSectionTitle(title: String) {
    val colors = LocalGameHzColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = colors.inactiveOnFill
    )
}
