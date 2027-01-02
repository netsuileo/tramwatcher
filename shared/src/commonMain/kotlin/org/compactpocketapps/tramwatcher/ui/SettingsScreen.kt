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

private val AvailableLanguages = listOf("System default", "English", "Русский")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitleTopBar() {
    TopAppBar(title = { Text("Settings") })
}

@Composable
internal fun SettingsScreen() {
    ScreenScaffold(topBar = { TitleTopBar() }) { modifier ->
        Column(modifier) {
            SectionHeader("Language", Icons.Filled.Language)
            LanguageSelector()
            SectionHeader("About", Icons.Filled.Info)
            ListItem(
                headlineContent = { Text("Tramwatcher") },
                supportingContent = { Text("Public transport departures in Yekaterinburg") },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelector() {
    var selected by remember { mutableStateOf(AvailableLanguages.first()) }
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        ListItem(
            headlineContent = { Text(selected) },
            trailingContent = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().clickable { expanded = true },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AvailableLanguages.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language) },
                    onClick = {
                        selected = language
                        expanded = false
                    },
                )
            }
        }
    }
}
