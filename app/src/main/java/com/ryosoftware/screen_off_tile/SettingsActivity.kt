package com.ryosoftware.screen_off_tile

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

class SettingsActivity : ComponentActivity() {
    private val viewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colorScheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SetupScreen(viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings() {
        startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = "package:$packageName".toUri()
        })
    }

    @Composable
    private fun SetupScreen(viewModel: SettingsViewModel) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(if (viewModel.hasPermission) R.string.open_accessibility_settings_setup_done_message else R.string.open_accessibility_settings_setup_message),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { openAccessibilitySettings() }, enabled = !viewModel.hasPermission) {
                Text(stringResource(R.string.open_accessibility_settings))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.disable_battery_optimizations_setup_message),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(if (viewModel.isIgnoringBatteryOptimizations) 0.38f else 1.0f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { openBatteryOptimizationSettings() }, enabled = !viewModel.isIgnoringBatteryOptimizations) {
                Text(stringResource(R.string.disable_battery_optimizations))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.options_section),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.vibrate_when_turning_off),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = viewModel.vibrationEnabled,
                    onCheckedChange = { viewModel.updateVibrationEnabled(it) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.vibrate_only_from_tile_option),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = viewModel.vibrationOnlyFromTile,
                    enabled = viewModel.vibrationEnabled,
                    onCheckedChange = { viewModel.updateVibrationOnlyFromTile(it) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.tile_active_option),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = viewModel.tileActive,
                    onCheckedChange = { viewModel.updateTileActive(it) }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            val githubUrl = stringResource(R.string.github_repo)
            Text(
                text = stringResource(R.string.app_version, BuildConfig.versionName),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable {
                    startActivity(Intent(Intent.ACTION_VIEW, githubUrl.toUri()))
                }
            )
        }
    }
}
