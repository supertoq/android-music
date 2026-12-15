@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.supertoq.music.android.ui.settings

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.supertoq.music.android.R
import io.github.supertoq.music.android.ui.components.DialogConfirmButton
import io.github.supertoq.music.android.ui.components.SettingsGroup
import io.github.supertoq.music.android.ui.components.SettingsPage
import io.github.supertoq.music.android.ui.components.settingsRowColors

/** A component that ships in the app: its [name], the [label] of its license and that license's [text] (res/raw). */
private class Component(val name: String, @StringRes val label: Int, @RawRes val text: Int)

/**
 * What ships in the app, under the Apache License 2.0 (checked against the release runtime classpath; update when a
 * dependency with another license is added), and the Caveat font the Playlist widget writes with, under the OFL.
 */
private val COMPONENTS = listOf(
    "AndroidX (Jetpack Compose, Material 3, Media3, Room, Navigation 3, DataStore, Lifecycle, Activity, Core)",
    "Kotlin",
    "kotlinx.coroutines",
    "kotlinx.serialization",
    "Guava",
    "Okio",
    "JSpecify",
    "JetBrains Java Annotations",
    "Material Symbols",
    // Music's ALAC decoder (playback/Alac.kt) follows Apple's reference decoder
    "Apple Lossless Audio Codec (ALAC)",
).map { Component(it, R.string.label_apache_license, R.raw.apache_license_2_0) } +
    // The Playlist widget's handwriting (res/font/caveat.ttf: one weight, Latin letters only)
    Component("Caveat font", R.string.label_ofl_license, R.raw.ofl_1_1)

/**
 * Settings › About › Licenses (SPEC §11.6): each component and its license, the text on tap.
 */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val resources = LocalResources.current
    // The component whose license is shown, by its place in the list
    var showing by rememberSaveable { mutableStateOf<Int?>(null) }
    SettingsPage(title = stringResource(R.string.label_licenses), onBack = onBack) {
        SettingsGroup {
            COMPONENTS.forEachIndexed { index, component ->
                row { shapes ->
                    SegmentedListItem(
                        onClick = { showing = index },
                        shapes = shapes,
                        colors = settingsRowColors(),
                        supportingContent = { Text(stringResource(component.label)) },
                    ) {
                        Text(component.name)
                    }
                }
            }
        }
    }
    showing?.let { COMPONENTS.getOrNull(it) }?.let { component ->
        val licenseText = remember(resources, component) { resources.openRawResource(component.text).bufferedReader().use { it.readText() } }
        AlertDialog(
            onDismissRequest = { showing = null },
            title = { Text(stringResource(component.label)) },
            text = {
                SelectionContainer(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    Text(licenseText, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { DialogConfirmButton(onClick = { showing = null }) { Text(stringResource(R.string.button_close)) } },
        )
    }
}
