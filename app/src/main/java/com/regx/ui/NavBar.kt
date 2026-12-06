package com.regx.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.sharp.Home
import androidx.compose.material.icons.sharp.LibraryMusic
import androidx.compose.material.icons.sharp.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.regx.customization.IconStyle
import com.regx.customization.NavIndicator
import com.regx.customization.NavLabels
import com.regx.customization.NavTab
import com.regx.customization.NavigationConfig
import com.regx.ui.components.tappable
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType

fun NavTab.toTab(): Tab = when (this) { NavTab.HOME -> Tab.HOME; NavTab.SEARCH -> Tab.SEARCH; NavTab.LIBRARY -> Tab.LIBRARY }

fun navIcon(tab: NavTab, style: IconStyle, active: Boolean): ImageVector = when (style) {
    IconStyle.ROUNDED -> when (tab) {
        NavTab.HOME -> if (active) Icons.Rounded.Home else Icons.Outlined.Home
        NavTab.SEARCH -> if (active) Icons.Rounded.Search else Icons.Outlined.Search
        NavTab.LIBRARY -> if (active) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
    }
    IconStyle.OUTLINED -> when (tab) { NavTab.HOME -> Icons.Outlined.Home; NavTab.SEARCH -> Icons.Outlined.Search; NavTab.LIBRARY -> Icons.Outlined.LibraryMusic }
    IconStyle.SHARP -> when (tab) { NavTab.HOME -> Icons.Sharp.Home; NavTab.SEARCH -> Icons.Sharp.Search; NavTab.LIBRARY -> Icons.Sharp.LibraryMusic }
}

/**
 * Bottom navigation from Navigation settings: tab order and visibility, icon style, labels and
 * active indicator. The background (gradient fade / glass / solid) is drawn by the root.
 */
@Composable
fun NavBar(cfg: NavigationConfig, selected: Tab, onSelect: (Tab) -> Unit) {
    val c = ReGx.colors
    val motion = ReGx.motion
    Row(Modifier.fillMaxWidth().height(cfg.height.dp), verticalAlignment = Alignment.CenterVertically) {
        cfg.visibleTabs.forEach { navTab ->
            val tab = navTab.toTab()
            val active = selected == tab
            val tint by animateColorAsState(if (active) c.accent else c.textDim, motion.tween(220), label = "navTint")
            val showLabel = cfg.labels == NavLabels.ALWAYS || (cfg.labels == NavLabels.ACTIVE && active)
            Box(Modifier.weight(1f).height(cfg.height.dp).tappable({ onSelect(tab) }), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        when (cfg.indicator) {
                            NavIndicator.PILL -> {
                                val w by animateDpAsState(if (active) 64.dp else 32.dp, motion.spring(), label = "pill")
                                Box(Modifier.width(w).height(32.dp).clip(ReGxShapes.lg).background(if (active) c.accentSubtle else Color.Transparent))
                            }
                            NavIndicator.GLOW -> {
                                val a by animateFloatAsState(if (active) 1f else 0f, motion.tween(300), label = "glow")
                                Box(Modifier.size(56.dp).background(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.38f * a), Color.Transparent))))
                            }
                            else -> Box(Modifier.size(32.dp))
                        }
                        Icon(navIcon(navTab, cfg.icons, active), navTab.label, tint = tint, modifier = Modifier.size(24.dp))
                    }
                    if (showLabel) Text(navTab.label, style = ReGxType.caption, color = tint)
                    when (cfg.indicator) {
                        NavIndicator.DOT -> Box(Modifier.size(5.dp).clip(CircleShape).background(if (active) c.accent else Color.Transparent))
                        NavIndicator.UNDERLINE -> Box(Modifier.width(22.dp).height(2.dp).clip(ReGxShapes.full).background(if (active) c.accent else Color.Transparent))
                        else -> if (!showLabel) Spacer(Modifier.height(0.dp))
                    }
                }
            }
        }
    }
}
