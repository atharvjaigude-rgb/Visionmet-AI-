package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AlertLanguage
import com.example.model.ArduinoConnectionMode
import com.example.model.ArduinoConnectionState
import com.example.model.DetectionSensitivity
import com.example.model.HardwareDeviceItem
import com.example.model.ObstacleCategory
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.CyanTint
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SafeTeal
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TableViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.VisionUiState
import com.example.viewmodel.VisionViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: VisionUiState,
    viewModel: VisionViewModel,
    onNavigateBack: () -> Unit
) {
    val settings = uiState.settings
    var showArduinoSketch by remember { mutableStateOf(false) }

    val btPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            viewModel.refreshBluetoothDevices()
            viewModel.startBluetoothScan()
        }
    }

    Scaffold(
        containerColor = SlateBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    val backCd = stringResource(R.string.cd_back_button)
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("settings_back_button")
                            .semantics { contentDescription = backCd }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = backCd,
                            tint = ElectricCyan,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SlateBackground,
                    titleContentColor = TextPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Language Selector
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_language),
                    icon = Icons.Filled.Translate
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AlertLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            LanguageOptionCard(
                                language = lang,
                                selected = selected,
                                onClick = { viewModel.selectLanguage(lang) }
                            )
                        }
                        Text(
                            text = "Voice status: ${uiState.ttsLocaleStatus}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                // 2. Detection Sensitivity & Distance Threshold
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_detection),
                    icon = Icons.Filled.Tune
                ) {
                    var sliderThreshold by remember(settings.thresholdPercent) {
                        mutableIntStateOf(settings.thresholdPercent)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Ordered High (early/sensitive) -> Medium -> Low (close only)
                        val presets = listOf(
                            DetectionSensitivity.LOW,
                            DetectionSensitivity.MEDIUM,
                            DetectionSensitivity.HIGH
                        )
                        presets.forEach { preset ->
                            val isSelected = settings.sensitivity == preset
                            Surface(
                                color = if (isSelected) CyanTint else SlateSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) ElectricCyan else SlateOutline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { viewModel.selectSensitivityPreset(preset) }
                                    .testTag("sensitivity_${preset.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isSelected) ElectricCyan else TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Danger Zone Coverage",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "≥ $sliderThreshold% frame",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = ElectricCyan
                        )
                    }
                    Text(
                        text = settings.sensitivity.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    Slider(
                        value = sliderThreshold.toFloat(),
                        onValueChange = { sliderThreshold = it.roundToInt() },
                        onValueChangeFinished = {
                            viewModel.updateThresholdPercent(sliderThreshold, announce = true)
                        },
                        valueRange = 4f..35f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = SlateOutline
                        ),
                        modifier = Modifier.testTag("threshold_slider")
                    )
                }

                // 3. Voice Alert Cooldown, Speech Rate & Volume
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_voice),
                    icon = Icons.Filled.NotificationsActive
                ) {
                    var cooldownVal by remember(settings.cooldownSeconds) {
                        mutableFloatStateOf(settings.cooldownSeconds)
                    }
                    var rateVal by remember(settings.speechRate) {
                        mutableFloatStateOf(settings.speechRate)
                    }
                    var volumeVal by remember(settings.speechVolume) {
                        mutableFloatStateOf(settings.speechVolume)
                    }

                    // Cooldown Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Alert Cooldown", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = String.format(Locale.US, "%.1fs", cooldownVal),
                            color = ElectricCyan,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Slider(
                        value = cooldownVal,
                        onValueChange = { cooldownVal = ((it * 2f).roundToInt() / 2f) },
                        onValueChangeFinished = {
                            viewModel.updateCooldownSeconds(cooldownVal, announce = true)
                        },
                        valueRange = 1.0f..5.0f,
                        steps = 7,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = SlateOutline
                        ),
                        modifier = Modifier.testTag("cooldown_slider")
                    )

                    HorizontalDivider(color = SlateOutline, modifier = Modifier.padding(vertical = 8.dp))

                    // Speech Rate Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Speech Speed", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = String.format(Locale.US, "%.1fx", rateVal),
                            color = ElectricCyan,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Slider(
                        value = rateVal,
                        onValueChange = { rateVal = ((it * 10f).roundToInt() / 10f) },
                        onValueChangeFinished = {
                            viewModel.updateSpeechRate(rateVal, announce = true)
                        },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = SlateOutline
                        ),
                        modifier = Modifier.testTag("speech_rate_slider")
                    )

                    HorizontalDivider(color = SlateOutline, modifier = Modifier.padding(vertical = 8.dp))

                    // Speech Volume Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Volume", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${(volumeVal * 100).roundToInt()}%",
                            color = ElectricCyan,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Slider(
                        value = volumeVal,
                        onValueChange = { volumeVal = it },
                        onValueChangeFinished = {
                            viewModel.updateSpeechVolume(volumeVal, announce = true)
                        },
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = SlateOutline
                        ),
                        modifier = Modifier.testTag("speech_volume_slider")
                    )
                }

                // 4. Arduino Uno Connection Manager
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_arduino),
                    icon = if (settings.arduinoMode == ArduinoConnectionMode.USB_OTG) {
                        Icons.Filled.Usb
                    } else {
                        Icons.Filled.Bluetooth
                    }
                ) {
                    // Connection Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArduinoConnectionMode.entries.forEach { mode ->
                            val selected = settings.arduinoMode == mode
                            Surface(
                                color = if (selected) CyanTint else SlateSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) ElectricCyan else SlateOutline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { viewModel.selectArduinoMode(mode) }
                                    .testTag("arduino_mode_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (mode == ArduinoConnectionMode.BLUETOOTH_SPP) {
                                            Icons.Filled.Bluetooth
                                        } else {
                                            Icons.Filled.Usb
                                        },
                                        contentDescription = null,
                                        tint = if (selected) ElectricCyan else TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (mode == ArduinoConnectionMode.BLUETOOTH_SPP) {
                                            "Bluetooth"
                                        } else {
                                            "USB OTG"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ElectricCyan else TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Live Arduino Status Card
                    ArduinoStatusBanner(
                        state = uiState.arduinoState,
                        lastSignalSent = uiState.lastSignalSent
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Action Buttons Row (Scan / Refresh + Test Buzzer)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (settings.arduinoMode == ArduinoConnectionMode.BLUETOOTH_SPP) {
                            OutlinedButton(
                                onClick = {
                                    if (viewModel.hardwareManager.hasBluetoothPermissions()) {
                                        viewModel.startBluetoothScan()
                                    } else {
                                        btPermissionLauncher.launch(btPermissions)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ElectricCyan),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("scan_bluetooth_button")
                            ) {
                                if (uiState.isScanningBluetooth) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = ElectricCyan
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Scanning…", color = ElectricCyan)
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.BluetoothSearching,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.arduino_scan_devices),
                                        color = ElectricCyan,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.refreshUsbDevices() },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ElectricCyan),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("refresh_usb_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.arduino_refresh_usb),
                                    color = ElectricCyan,
                                    maxLines = 1
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.testBuzzer() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isBuzzerTesting) CautionAmber else ElectricCyan,
                                contentColor = PureBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("settings_test_buzzer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.isBuzzerTesting) "Pin 8 ON" else "Test Buzzer",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    if (uiState.arduinoState is ArduinoConnectionState.Connected) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.disconnectArduino() },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, DangerCoral),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("disconnect_arduino_button")
                        ) {
                            Text(
                                text = stringResource(R.string.arduino_disconnect),
                                color = DangerCoral,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Discovered / Paired Devices List
                    val deviceList = if (settings.arduinoMode == ArduinoConnectionMode.BLUETOOTH_SPP) {
                        uiState.bluetoothDevices
                    } else {
                        uiState.usbDevices
                    }

                    if (deviceList.isEmpty()) {
                        Surface(
                            color = SlateSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (settings.arduinoMode == ArduinoConnectionMode.BLUETOOTH_SPP) {
                                    "No paired HC-05 / HC-06 modules listed. Tap 'Scan Bluetooth' or pair HC-05 in Android Bluetooth settings."
                                } else {
                                    "No Arduino USB OTG serial device detected. Connect your Arduino Uno via USB OTG adapter and tap 'Refresh USB Ports'."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            deviceList.forEach { device ->
                                HardwareDeviceRow(
                                    device = device,
                                    onConnect = {
                                        if (settings.arduinoMode == ArduinoConnectionMode.BLUETOOTH_SPP) {
                                            viewModel.connectBluetoothDevice(device.id)
                                        } else {
                                            viewModel.connectUsbDevice(device.id)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Expandable Arduino Pin 8 Wiring & Sketch Helper
                    Surface(
                        color = SlateSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SlateOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showArduinoSketch = !showArduinoSketch }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Code,
                                        contentDescription = null,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Arduino Uno Pin 8 Sketch & Wiring",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                }
                                Icon(
                                    imageVector = if (showArduinoSketch) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = ElectricCyan
                                )
                            }

                            AnimatedVisibility(visible = showArduinoSketch) {
                                Column(
                                    modifier = Modifier.padding(top = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Wiring: Active Buzzer (+) -> Pin 8, (-) -> GND. HC-05 TX -> RX (Pin 0), HC-05 RX -> TX (Pin 1) via voltage divider (9600 baud), or direct USB OTG.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                    Surface(
                                        color = PureBlack,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = ARDUINO_UNO_SKETCH,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                lineHeight = 16.sp
                                            ),
                                            color = SafeTeal,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Obstacle Category Filters
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_filters),
                    icon = Icons.Filled.Warning
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ObstacleCategoryRow(
                            title = "Chair",
                            subtitle = settings.language.let { ObstacleCategory.CHAIR.alertPhrase(it) },
                            icon = Icons.Filled.Chair,
                            accent = CautionAmber,
                            checked = settings.enableChair,
                            testTag = "filter_chair_switch",
                            onCheckedChange = { viewModel.toggleCategoryFilter(ObstacleCategory.CHAIR, it) }
                        )
                        ObstacleCategoryRow(
                            title = "Table",
                            subtitle = settings.language.let { ObstacleCategory.TABLE.alertPhrase(it) },
                            icon = Icons.Filled.TableRestaurant,
                            accent = TableViolet,
                            checked = settings.enableTable,
                            testTag = "filter_table_switch",
                            onCheckedChange = { viewModel.toggleCategoryFilter(ObstacleCategory.TABLE, it) }
                        )
                        ObstacleCategoryRow(
                            title = "Person",
                            subtitle = settings.language.let { ObstacleCategory.PERSON.alertPhrase(it) },
                            icon = Icons.Filled.Person,
                            accent = ElectricCyan,
                            checked = settings.enablePerson,
                            testTag = "filter_person_switch",
                            onCheckedChange = { viewModel.toggleCategoryFilter(ObstacleCategory.PERSON, it) }
                        )
                        ObstacleCategoryRow(
                            title = "Other Obstacles",
                            subtitle = settings.language.let { ObstacleCategory.OTHER.alertPhrase(it) },
                            icon = Icons.Filled.Warning,
                            accent = SafeTeal,
                            checked = settings.enableOther,
                            testTag = "filter_other_switch",
                            onCheckedChange = { viewModel.toggleCategoryFilter(ObstacleCategory.OTHER, it) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = SlateSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SlateOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .semantics { heading() }
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ElectricCyan.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
            content()
        }
    }
}

@Composable
private fun LanguageOptionCard(
    language: AlertLanguage,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) CyanTint else SlateSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) ElectricCyan else SlateOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("lang_${language.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                RadioButton(
                    selected = selected,
                    onClick = onClick,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = ElectricCyan,
                        unselectedColor = TextSecondary
                    )
                )
                Column {
                    Text(
                        text = if (language == AlertLanguage.ENGLISH) {
                            language.nativeName
                        } else {
                            "${language.nativeName} (${language.englishName})"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) ElectricCyan else TextPrimary
                    )
                    Text(
                        text = "\"${ObstacleCategory.CHAIR.alertPhrase(language)}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = ElectricCyan,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun ArduinoStatusBanner(
    state: ArduinoConnectionState,
    lastSignalSent: Char
) {
    val (statusText, accentColor) = when (state) {
        is ArduinoConnectionState.Connected ->
            "Connected to ${state.deviceName} (${state.mode.label})" to SafeTeal
        is ArduinoConnectionState.Connecting ->
            "Connecting to ${state.deviceName}…" to CautionAmber
        is ArduinoConnectionState.Error ->
            state.reason to DangerCoral
        is ArduinoConnectionState.Disconnected ->
            state.message to TextSecondary
    }

    Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "STATUS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = SlateBackground,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, SlateOutline)
            ) {
                Text(
                    text = "TX '$lastSignalSent'",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (lastSignalSent == '1') DangerCoral else SafeTeal,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun HardwareDeviceRow(
    device: HardwareDeviceItem,
    onConnect: () -> Unit
) {
    Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SlateOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = device.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onConnect,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = PureBlack
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Connect", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ObstacleCategoryRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (checked) accent.copy(alpha = 0.45f) else SlateOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureBlack,
                    checkedTrackColor = ElectricCyan,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SlateBackground
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

private const val ARDUINO_UNO_SKETCH = """const int BUZZER_PIN = 8;

void setup() {
  Serial.begin(9600);
  pinMode(BUZZER_PIN, OUTPUT);
  digitalWrite(BUZZER_PIN, LOW);
}

void loop() {
  if (Serial.available() > 0) {
    char cmd = Serial.read();
    if (cmd == '1') {
      digitalWrite(BUZZER_PIN, HIGH);
    } else if (cmd == '0') {
      digitalWrite(BUZZER_PIN, LOW);
    }
  }
}"""
