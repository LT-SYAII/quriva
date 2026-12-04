package com.quriva.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.BuildConfig
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current

    Surface(modifier = Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        androidx.compose.foundation.layout.WindowInsetsSides.Top +
                            androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                    )
                )
        ) {
            FeatureTopBar(
                title = "Pengaturan aplikasi",
                subtitle = "Tampilan, bahasa, dan aksesibilitas",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = LocalDockPadding.current
                )
            ) {
                item(key = "hero") {
                    EditorialCard(radius = 26.dp, tint = 0.18f) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.onSurface.fade(0.08f)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_tune),
                                    contentDescription = null,
                                    tint = colors.onSurface,
                                    modifier = Modifier.padding(12.dp).size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Sesuaikan Quriva",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "Perubahan langsung tersimpan di perangkat ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }

                item(key = "appearance-heading") {
                    EditorialHeading(
                        title = "Tampilan",
                        subtitle = "Mode warna dan kenyamanan membaca"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "theme") {
                    SettingsCard(title = "Mode tampilan") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "system" to "Sistem",
                                "light" to "Terang",
                                "dark" to "Gelap"
                            ).forEach { (value, label) ->
                                EditorialPill(
                                    text = label,
                                    selected = prefs.themeMode == value,
                                    onClick = { prefs.updateThemeMode(value) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "accessibility") {
                    SettingsCard(title = "Aksesibilitas") {
                        SettingsSwitchRow(
                            title = "Kontras tinggi",
                            subtitle = "Garis dan permukaan lebih tegas",
                            checked = prefs.highContrast,
                            onCheckedChange = { enabled ->
                                prefs.updateAccessibility(
                                    highContrast = enabled,
                                    largeControls = prefs.largeControls,
                                    reduceMotion = prefs.reduceMotion
                                )
                            }
                        )
                        SettingsSwitchRow(
                            title = "Kontrol besar",
                            subtitle = "Teks dan tombol lebih mudah dijangkau",
                            checked = prefs.largeControls,
                            onCheckedChange = { enabled ->
                                prefs.updateAccessibility(
                                    highContrast = prefs.highContrast,
                                    largeControls = enabled,
                                    reduceMotion = prefs.reduceMotion
                                )
                            }
                        )
                        SettingsSwitchRow(
                            title = "Kurangi animasi",
                            subtitle = "Transisi dibuat langsung tanpa gerak",
                            checked = prefs.reduceMotion,
                            onCheckedChange = { enabled ->
                                prefs.updateAccessibility(
                                    highContrast = prefs.highContrast,
                                    largeControls = prefs.largeControls,
                                    reduceMotion = enabled
                                )
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "language-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Bahasa",
                        subtitle = "Bahasa antarmuka aplikasi"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "language") {
                    SettingsCard(title = "Bahasa antarmuka") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "system" to "Sistem",
                                "id" to "Indonesia",
                                "en" to "English"
                            ).forEach { (value, label) ->
                                EditorialPill(
                                    text = label,
                                    selected = prefs.uiLanguage == value,
                                    onClick = { prefs.updateUiLanguage(value) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "audio-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Audio",
                        subtitle = "Pengaturan unduhan murottal"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "audio") {
                    SettingsCard(title = "Unduhan audio") {
                        SettingsSwitchRow(
                            title = "Hanya lewat Wi-Fi",
                            subtitle = "Hemat kuota seluler saat mengunduh",
                            checked = prefs.audioWifiOnly,
                            onCheckedChange = { prefs.updateAudioWifiOnly(it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "about-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Tentang",
                        subtitle = "Informasi aplikasi dan izin sistem"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "about") {
                    SettingsCard(title = "Quriva") {
                        InfoRow("Versi", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        InfoRow("Paket", context.packageName)
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.onSurface,
                            contentColor = colors.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Buka pengaturan Android",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(radius = 22.dp) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface
        )
    }
}