package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.compactpocketapps.tramwatcher.AppLanguage
import org.jetbrains.compose.resources.stringResource
import tramwatcher.shared.generated.resources.Res
import tramwatcher.shared.generated.resources.app_description
import tramwatcher.shared.generated.resources.app_name
import tramwatcher.shared.generated.resources.language_system_default
import tramwatcher.shared.generated.resources.settings_about
import tramwatcher.shared.generated.resources.settings_language
import tramwatcher.shared.generated.resources.settings_title

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitleTopBar() {
    TopAppBar(title = { Text(stringResource(Res.string.settings_title)) })
}

@Composable
internal fun SettingsScreen(
    language: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
) {
    ScreenScaffold(topBar = { TitleTopBar() }) { modifier ->
        Column(modifier) {
            SectionHeader(stringResource(Res.string.settings_language), Icons.Filled.Language)
            LanguageSelector(
                language = language,
                onLanguageSelected = onLanguageSelected,
            )
            SectionHeader(stringResource(Res.string.settings_about), Icons.Filled.Info)
            ListItem(
                headlineContent = { Text(stringResource(Res.string.app_name)) },
                supportingContent = { Text(stringResource(Res.string.app_description)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelector(
    language: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        ListItem(
            headlineContent = { Text(languageLabel(language)) },
            trailingContent = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().clickable { expanded = true },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AppLanguage.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(languageLabel(option)) },
                    onClick = {
                        expanded = false
                        if (option != language) onLanguageSelected(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun languageLabel(language: AppLanguage): String =
    when (language) {
        AppLanguage.SYSTEM -> stringResource(Res.string.language_system_default)
        AppLanguage.EN -> "English"
        AppLanguage.RU -> "Русский"
    }
