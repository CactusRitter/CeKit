package com.ce.kit.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ce.kit.R
import com.ce.kit.ui.WindowTokens

/**
 * "Which side does this go on?": Left / Right chips in a settings card, the same in every Ce app. It only shows on a
 * wide screen (tablets, open foldables, [WindowTokens.expandedWidth]), where there are two panes; on a phone it
 * draws nothing. The app gives the [title] and [body]; [onRight] is the current choice.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SideChoiceCard(title: String, body: String, onRight: Boolean, onChange: (Boolean) -> Unit) {
    if (LocalConfiguration.current.screenWidthDp < WindowTokens.expandedWidth.value) return
    SettingsCard {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(stringResource(R.string.kit_side_left), !onRight) { onChange(false) }
            ChoiceChip(stringResource(R.string.kit_side_right), onRight) { onChange(true) }
        }
    }
}
