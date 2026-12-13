package com.y700.gamehz.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.y700.gamehz.ui.components.MemoNoteDialog
import com.y700.gamehz.ui.components.StatePill
import com.y700.gamehz.ui.tabs.FrameSettingsTab
import com.y700.gamehz.ui.tabs.InfoTab
import com.y700.gamehz.ui.tabs.UltraHdTab
import com.y700.gamehz.ui.theme.LocalGameHzColors

@Composable
fun GameHzApp(
    state: GameHzUiState,
    actions: GameHzActions
) {
    var selectedTabName by rememberSaveable { mutableStateOf(GameHzTab.FRAME.name) }
    var openHelpIdName by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedTab = runCatching { GameHzTab.valueOf(selectedTabName) }
        .getOrDefault(GameHzTab.FRAME)
    val openHelpId = openHelpIdName?.let { name ->
        runCatching { SettingHelpId.valueOf(name) }.getOrNull()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                GameHzTopBar(
                    state = state,
                    isLandscape = isLandscape
                )
            },
            bottomBar = {
                GameHzBottomNavBar(
                    selectedTab = selectedTab,
                    isLandscape = isLandscape,
                    onSelectTab = { tab -> selectedTabName = tab.name }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    GameHzTab.FRAME -> FrameSettingsTab(
                        state = state,
                        actions = actions,
                        isLandscape = isLandscape,
                        onOpenHelp = { id -> openHelpIdName = id.name }
                    )
                    GameHzTab.ULTRA_HD -> UltraHdTab(
                        state = state,
                        actions = actions,
                        isLandscape = isLandscape,
                        onOpenHelp = { id -> openHelpIdName = id.name }
                    )
                    GameHzTab.INFO -> InfoTab(
                        state = state,
                        actions = actions,
                        isLandscape = isLandscape,
                        onOpenHelp = { id -> openHelpIdName = id.name }
                    )
                }
            }
        }

        if (openHelpId != null) {
            MemoNoteDialog(
                memo = SettingHelpCatalog.get(openHelpId),
                onDismiss = { openHelpIdName = null }
            )
        }
    }
}

@Composable
private fun GameHzTopBar(
    state: GameHzUiState,
    isLandscape: Boolean
) {
    val colors = LocalGameHzColors.current
    val peakText = state.device.currentPeakHz?.let { "${it.toInt()}Hz" } ?: "--Hz"

    Surface(
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isLandscape) 20.dp else 16.dp,
                        vertical = if (isLandscape) 10.dp else 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "GameHz",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.activeFill
                    )
                    Text(
                        text = "주사율 · Ultra HD Vision 컨트롤러",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.inactiveFill,
                        border = BorderStroke(1.dp, colors.cardBorder)
                    ) {
                        Text(
                            text = "현재 $peakText",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    StatePill(
                        active = state.config.enabled,
                        activeText = "자동 ON",
                        inactiveText = "자동 OFF"
                    )
                }
            }
            HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun GameHzBottomNavBar(
    selectedTab: GameHzTab,
    isLandscape: Boolean,
    onSelectTab: (GameHzTab) -> Unit
) {
    val colors = LocalGameHzColors.current
    Surface(
        color = colors.navBarBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalDivider(color = colors.cardBorder)
            Row(
                modifier = Modifier
                    .then(
                        if (isLandscape) Modifier.widthIn(max = 560.dp) else Modifier.fillMaxWidth()
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GameHzTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        alwaysShowLabel = true,
                        icon = {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = tab.label,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.navSelectedFg,
                            selectedTextColor = colors.activeFill,
                            indicatorColor = colors.navSelectedBg,
                            unselectedIconColor = colors.navUnselectedFg,
                            unselectedTextColor = colors.navUnselectedFg,
                            disabledIconColor = Color.Gray,
                            disabledTextColor = Color.Gray
                        )
                    )
                }
            }
        }
    }
}
