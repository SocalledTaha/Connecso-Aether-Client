package com.connecso.aether.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.connecso.aether.R
import com.connecso.aether.data.MASQUE_SNI_PRESETS
import com.connecso.aether.ui.theme.AetherTheme

@Composable
internal fun MasqueSniControl(
    value: String,
    tag: String,
    onValueChange: (String) -> Unit,
) {
    val colors = AetherTheme.colors
    val isCustom = value !in MASQUE_SNI_PRESETS
    var expanded by rememberSaveable(tag) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(stringResource(R.string.masque_sni), style = AetherTheme.type.RowTitle, color = colors.text)
        Text(stringResource(R.string.masque_sni_description), style = AetherTheme.type.Small, color = colors.text2)
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.ink1)
                    .border(1.dp, colors.lineSoft, RoundedCornerShape(14.dp))
                    .clickable { expanded = true }
                    .testTag("$tag-choice")
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    if (isCustom) stringResource(R.string.masque_sni_custom) else value,
                    modifier = Modifier.weight(1f),
                    style = AetherTheme.type.Data.copy(textDirection = TextDirection.Ltr),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("⌄", color = colors.text2, style = AetherTheme.type.RowTitle)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 520.dp),
                shape = RoundedCornerShape(16.dp),
                containerColor = colors.ink2,
                tonalElevation = 0.dp,
            ) {
                MASQUE_SNI_PRESETS.forEach { host ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                host,
                                style = AetherTheme.type.Data.copy(textDirection = TextDirection.Ltr),
                                color = colors.text,
                            )
                        },
                        trailingIcon = if (value == host) ({ Text("✓", color = colors.brand) }) else null,
                        onClick = {
                            onValueChange(host)
                            expanded = false
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.masque_sni_custom), color = colors.text) },
                    trailingIcon = if (isCustom) ({ Text("✓", color = colors.brand) }) else null,
                    onClick = {
                        if (!isCustom) onValueChange("")
                        expanded = false
                    },
                )
            }
        }
        if (isCustom) {
            SettingsPlainField(
                value = value,
                tag = "$tag-custom",
                onValueChange = onValueChange,
            )
        }
    }
}
