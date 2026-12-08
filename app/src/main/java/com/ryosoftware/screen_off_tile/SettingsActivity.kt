package com.ryosoftware.screen_off_tile

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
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

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SetupScreen(viewModel: SettingsViewModel) {
        val context = LocalContext.current

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding).padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(if (viewModel.hasPermission) R.string.open_accessibility_settings_setup_done_message else R.string.open_accessibility_settings_setup_message),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )

                Button(onClick = { openAccessibilitySettings() }, enabled = !viewModel.hasPermission) {
                    Text(stringResource(R.string.open_accessibility_settings))
                }

                Text(
                    text = stringResource(R.string.disable_battery_optimizations_setup_message),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(if (viewModel.isIgnoringBatteryOptimizations) 0.38f else 1.0f)
                )

                Button(onClick = { openBatteryOptimizationSettings() }, enabled = !viewModel.isIgnoringBatteryOptimizations) {
                    Text(stringResource(R.string.disable_battery_optimizations))
                }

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
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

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
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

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
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Switch(
                        checked = viewModel.tileActive,
                        onCheckedChange = {
                            viewModel.updateTileActive(it)
                        }
                    )
                }

                TurnOffAnimationDropdown(viewModel)

                Spacer(modifier = Modifier.weight(1f))

                val githubUrl = stringResource(R.string.github_repo)

                Text(
                    text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable {
                        startActivity(Intent(Intent.ACTION_VIEW, githubUrl.toUri()))
                    }
                )
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun TurnOffAnimationOption(
        @StringRes labelRes: Int,
        selectedAnimation: String,
        animations: List<Pair<String, Int>>,
        onAnimationSelected: (String) -> Unit,
    ) {
        var expanded by remember { mutableStateOf(false) }

        val selectedLabel = stringResource(animations.first { it.first == selectedAnimation }.second)

        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyLarge,
        )

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it }
        ) {
            OutlinedTextField(
                value = selectedLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(
                        expanded = expanded
                    )
                },
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                animations.forEach { (value, labelRes) ->
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(labelRes))
                        },
                        onClick = {
                            onAnimationSelected(value)
                            expanded = false
                        }
                    )
                }
            }
        }
    }

    @Composable
    private fun TurnOffAnimationDropdown(
        viewModel: SettingsViewModel
    ) {
        val animations = buildList {
            add(SettingsViewModel.ANIMATION_NONE to R.string.animation_none)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(SettingsViewModel.ANIMATION_CRT to R.string.animation_crt)
            }
        }

        if (animations.size > 1) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TurnOffAnimationOption(
                    labelRes = R.string.turn_off_animation_option,
                    selectedAnimation = viewModel.turnOffAnimation,
                    animations = animations,
                    onAnimationSelected = viewModel::updateTurnOffAnimation
                )

                TurnOffAnimationOption(
                    labelRes = R.string.turn_off_animation_option_from_tile,
                    selectedAnimation = viewModel.turnOffAnimationFromTile,
                    animations = animations,
                    onAnimationSelected = viewModel::updateTurnOffAnimationFromTile
                )
            }
        }
    }
}
