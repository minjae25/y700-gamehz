package com.y700.gamehz.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.y700.gamehz.R
import com.y700.gamehz.ui.SettingHelpId
import com.y700.gamehz.ui.SettingHelpMemo
import com.y700.gamehz.ui.theme.LocalGameHzColors

@Composable
fun StatePill(
    active: Boolean,
    activeText: String = "켜짐 ON",
    inactiveText: String = "꺼짐 OFF",
    modifier: Modifier = Modifier
) {
    val colors = LocalGameHzColors.current
    val bg = if (active) colors.activeDarkFill else colors.inactiveFill
    val border = if (active) colors.activeBorder else colors.inactiveBorder
    val fg = if (active) colors.activeOnFill else colors.inactiveOnFill
    val dotColor = if (active) Color(0xFFFFD180) else colors.inactiveOnFill.copy(alpha = 0.65f)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = if (active) activeText else inactiveText,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun InfoMemoButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalGameHzColors.current
    IconButton(
        onClick = onClick,
        modifier = modifier.size(28.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(colors.infoIconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_info_circle),
                contentDescription = contentDescription,
                tint = colors.infoIconTint,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun GameHzSwitch(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalGameHzColors.current
    Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.activeOnFill,
            checkedTrackColor = colors.activeFill,
            checkedBorderColor = colors.activeBorder,
            uncheckedThumbColor = colors.inactiveOnFill,
            uncheckedTrackColor = colors.inactiveFill,
            uncheckedBorderColor = colors.inactiveBorder,
            disabledCheckedThumbColor = colors.activeOnFill.copy(alpha = 0.7f),
            disabledCheckedTrackColor = colors.activeDarkFill.copy(alpha = 0.55f),
            disabledUncheckedThumbColor = colors.inactiveOnFill.copy(alpha = 0.45f),
            disabledUncheckedTrackColor = colors.inactiveFill.copy(alpha = 0.5f)
        )
    )
}

@Composable
fun OptionStateButton(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalGameHzColors.current
    val bg = if (selected) colors.activeDarkFill else colors.inactiveFill
    val border = if (selected) colors.activeFill else colors.inactiveBorder
    val fg = if (selected) colors.activeOnFill else colors.inactiveOnFill

    Surface(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = colors.activeOnFill,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GameHzActionButton(
    label: String,
    primary: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalGameHzColors.current
    if (primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.activeDarkFill,
                contentColor = colors.activeOnFill,
                disabledContainerColor = colors.inactiveFill,
                disabledContentColor = colors.inactiveOnFill
            )
        ) {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            border = BorderStroke(1.dp, colors.activeFill.copy(alpha = if (enabled) 0.75f else 0.3f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.inactiveFill,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Text(
                text = label,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SettingCard(
    title: String,
    subtitle: String? = null,
    activeState: Boolean? = null,
    helpId: SettingHelpId? = null,
    onOpenHelp: (SettingHelpId) -> Unit,
    headerAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalGameHzColors.current
    val cardBorderColor = if (activeState == true) {
        colors.activeFill.copy(alpha = 0.55f)
    } else {
        colors.cardBorder
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (helpId != null) {
                            InfoMemoButton(
                                contentDescription = "$title 설명 보기",
                                onClick = { onOpenHelp(helpId) }
                            )
                        }
                        if (activeState != null && headerAction == null) {
                            StatePill(active = activeState)
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (headerAction != null) {
                    Box(modifier = Modifier.padding(start = 8.dp)) {
                        headerAction()
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun MemoNoteDialog(
    memo: SettingHelpMemo,
    onDismiss: () -> Unit
) {
    val colors = LocalGameHzColors.current
    val textColor = MaterialTheme.colorScheme.onSurface
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val corner = 16.dp.toPx().coerceAtMost(h * 0.25f)
                    val fold = 28.dp.toPx().coerceAtMost(w * 0.2f).coerceAtMost(h * 0.25f)
                    val foldCorner = 5.dp.toPx()
                    val strokePx = 1.5.dp.toPx()

                    val sheetPath = Path().apply {
                        moveTo(corner, 0f)
                        lineTo(w - fold, 0f)
                        lineTo(w, fold)
                        lineTo(w, h - corner)
                        quadraticTo(w, h, w - corner, h)
                        lineTo(corner, h)
                        quadraticTo(0f, h, 0f, h - corner)
                        lineTo(0f, corner)
                        quadraticTo(0f, 0f, corner, 0f)
                        close()
                    }
                    val foldPath = Path().apply {
                        moveTo(w - fold, 0f)
                        lineTo(w - fold, fold - foldCorner)
                        quadraticTo(w - fold, fold, w - fold + foldCorner, fold)
                        lineTo(w, fold)
                        close()
                    }

                    drawPath(path = sheetPath, color = colors.memoBodyBg)
                    drawPath(
                        path = sheetPath,
                        color = colors.memoBorder,
                        style = Stroke(width = strokePx, join = StrokeJoin.Round)
                    )
                    drawPath(path = foldPath, color = colors.fileFoldBg)
                    drawPath(
                        path = foldPath,
                        color = colors.memoBorder,
                        style = Stroke(width = strokePx, join = StrokeJoin.Round)
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = memo.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    modifier = Modifier.padding(end = 24.dp)
                )
                HorizontalDivider(color = colors.cardBorder)
                Text(
                    text = memo.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    memo.bullets.forEach { line ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "•",
                                color = colors.infoIconTint,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (!memo.tip.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.memoTipBg,
                        border = BorderStroke(1.dp, colors.memoBorder.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "참고: ${memo.tip}",
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    GameHzActionButton(
                        label = "닫기",
                        primary = true,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
fun AdaptiveTwoPaneContent(
    isLandscape: Boolean,
    leftContent: @Composable ColumnScope.() -> Unit,
    rightContent: @Composable ColumnScope.() -> Unit
) {
    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = leftContent
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = rightContent
            )
        }
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                leftContent()
                rightContent()
            }
        }
    }
}
