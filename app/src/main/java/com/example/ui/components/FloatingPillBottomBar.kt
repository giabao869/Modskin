package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MainTab
import com.example.ui.theme.ProModTheme

@Composable
fun FloatingPillBottomBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            if (colors.isDark) Color.White.copy(alpha = 0.16f) else colors.navPillBorder,
            colors.navPillBorder.copy(alpha = 0.7f)
        )
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (colors.isDark) 18.dp else 10.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = colors.bloomCore.copy(alpha = 0.25f),
                    spotColor = Color.Black.copy(alpha = 0.4f)
                )
                .clip(RoundedCornerShape(30.dp))
                .background(colors.navPillBackground.copy(alpha = 0.96f))
                .border(1.dp, rimBrush, RoundedCornerShape(30.dp))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavPillItem(
                label = stringResource(R.string.tab_mod_skin),
                selectedIcon = Icons.Rounded.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                selected = selectedTab == MainTab.MOD_SKIN,
                onClick = { onSelectTab(MainTab.MOD_SKIN) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_tab_mod_skin")
            )
            NavPillItem(
                label = stringResource(R.string.tab_fix_lq),
                selectedIcon = Icons.Rounded.Build,
                unselectedIcon = Icons.Outlined.Build,
                selected = selectedTab == MainTab.FIX_LQ,
                onClick = { onSelectTab(MainTab.FIX_LQ) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_tab_fix_lq")
            )
            NavPillItem(
                label = stringResource(R.string.tab_ai),
                selectedIcon = Icons.Rounded.Psychology,
                unselectedIcon = Icons.Outlined.Psychology,
                selected = selectedTab == MainTab.AI_ASSISTANT,
                onClick = { onSelectTab(MainTab.AI_ASSISTANT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_tab_ai")
            )
            NavPillItem(
                label = stringResource(R.string.tab_update),
                selectedIcon = Icons.Rounded.Newspaper,
                unselectedIcon = Icons.Outlined.Newspaper,
                selected = selectedTab == MainTab.UPDATE,
                onClick = { onSelectTab(MainTab.UPDATE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_tab_update")
            )
            NavPillItem(
                label = stringResource(R.string.tab_settings),
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                selected = selectedTab == MainTab.SETTINGS,
                onClick = { onSelectTab(MainTab.SETTINGS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_tab_settings")
            )
        }
    }
}

@Composable
private fun NavPillItem(
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.accentFill else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.textMuted,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_pill_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.bloomGlow.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_pill_border"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.14f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.52f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_icon_scale"
    )

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(54.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .bouncyClickable(pressedScale = 0.93f, onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier
                .size(19.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                    translationY = if (selected) -1.5f else 0f
                }
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
