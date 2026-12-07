package com.connecso.aether.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.connecso.aether.R
import com.connecso.aether.ui.theme.AetherTheme

private data class LicenseEntry(
    val title: Int,
    val detail: Int,
    val license: String,
    val textAsset: String,
    val upstream: String,
)

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val entries = listOf(
        LicenseEntry(R.string.license_aether_engine, R.string.license_aether_summary, "AGPL-3.0", "Aether-LICENSE.txt", "https://github.com/CluvexStudio/Aether"),
        LicenseEntry(R.string.license_gpl_group, R.string.license_corresponding_source, "GPL-3.0", "GPL-3.0.txt", "https://github.com/chen08209/FlClash"),
        LicenseEntry(R.string.license_notices, R.string.license_corresponding_source, "Third-party notices", "THIRD_PARTY_NOTICES.md", ""),
        LicenseEntry(R.string.license_vazirmatn, R.string.license_full_text, "OFL-1.1", "OFL-1.1-Vazirmatn.txt", "https://github.com/rastikerdar/vazirmatn"),
        LicenseEntry(R.string.license_permissive_group, R.string.license_full_text, "Apache-2.0", "Apache-2.0.txt", "https://www.apache.org/licenses/LICENSE-2.0"),
        LicenseEntry(R.string.license_permissive_group, R.string.license_full_text, "MIT", "MIT.txt", "https://opensource.org/license/mit"),
        LicenseEntry(R.string.license_permissive_group, R.string.license_full_text, "BSD-3-Clause", "BSD-3-Clause.txt", "https://opensource.org/license/bsd-3-clause"),
        LicenseEntry(R.string.license_permissive_group, R.string.license_full_text, "MPL-2.0", "MPL-2.0.txt", "https://www.mozilla.org/MPL/2.0/"),
        LicenseEntry(R.string.license_source_archive, R.string.license_engine_status, "Source and modifications", "SOURCE_CODE.md", ""),
        LicenseEntry(R.string.license_notices, R.string.license_engine_status, "Aether trademark policy", "Aether-TRADEMARK.md", "https://github.com/CluvexStudio/Aether/blob/main/TRADEMARK.md"),
    )
    val context = LocalContext.current
    var expanded by remember { mutableStateOf<String?>(null) }
    val colors = AetherTheme.colors
    ScreenColumn {
        CrumbBar(stringResource(R.string.open_source_licenses), onBack)
        PageTitle(stringResource(R.string.open_source_licenses), stringResource(R.string.license_agpl_blurb))
        entries.forEachIndexed { index, entry ->
            AetherCard {
                CardHead(stringResource(entry.title), "${entry.license} • ${stringResource(entry.detail)}")
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    if (entry.upstream.isNotBlank()) {
                        Text(entry.upstream, style = AetherTheme.type.Small, color = colors.brand)
                        Spacer(Modifier.height(5.dp))
                    }
                    OutlineButton(
                        text = stringResource(if (expanded == entry.textAsset) R.string.license_hide_text else R.string.license_show_text),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { expanded = if (expanded == entry.textAsset) null else entry.textAsset },
                    )
                    if (expanded == entry.textAsset) {
                        val text = remember(entry.textAsset) {
                            runCatching {
                                context.assets.open("legal/${entry.textAsset}").bufferedReader(Charsets.UTF_8).use { it.readText() }
                            }.getOrElse { context.getString(R.string.license_text_unavailable) }
                        }
                        Text(
                            text,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(280.dp).verticalScroll(rememberScrollState()),
                            style = AetherTheme.type.LogLine,
                            color = colors.text2,
                        )
                    }
                }
            }
            if (index != entries.lastIndex) Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(8.dp))
        Note(stringResource(R.string.license_corresponding_source))
    }
}

