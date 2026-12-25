package com.toquetraduz.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toquetraduz.app.data.AppSettings
import com.toquetraduz.app.data.AutoAudioMode
import com.toquetraduz.app.data.Languages
import com.toquetraduz.app.data.ReadingTheme
import com.toquetraduz.app.ui.theme.AppColors

private val POPULAR_OFFLINE_LANGS = listOf("pt", "en", "es", "fr", "de", "it", "ja", "ko", "zh-CN", "ru", "ar")

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    cacheCount: Int,
    downloadedModels: Set<String>,
    downloadingModels: Set<String>,
    onPickSourceLang: () -> Unit,
    onPickTargetLang: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onTestVoice: () -> Unit,
    onClearCache: () -> Unit,
    onDownloadModel: (String) -> Unit,
    onDeleteModel: (String) -> Unit
) {
    val context = LocalContext.current
    val srcLang = Languages.findByCode(settings.sourceLang)
    val tgtLang = Languages.findByCode(settings.targetLang)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Configurações",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Default Languages
        item {
            SettingsCard(title = "Idiomas padrão") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onPickSourceLang)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Idioma do texto (origem)", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${srcLang.flag} ${srcLang.namePt}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onPickTargetLang)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Traduzir para (destino)", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${tgtLang.flag} ${tgtLang.namePt}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
        }

        // Audio behavior
        item {
            SettingsCard(title = "Áudio ao tocar nas palavras") {
                AutoAudioMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateSettings { it.copy(autoAudioMode = mode) } }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.autoAudioMode == mode,
                            onClick = { onUpdateSettings { it.copy(autoAudioMode = mode) } }
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(mode.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Velocidade da voz", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(String.format("%.2fx", settings.speechRate), fontWeight = FontWeight.Bold, color = AppColors.TealAudio)
                }
                Slider(
                    value = settings.speechRate,
                    onValueChange = { v -> onUpdateSettings { it.copy(speechRate = v) } },
                    valueRange = 0.5f..1.6f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tom da voz", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(String.format("%.2f", settings.speechPitch), fontWeight = FontWeight.Bold, color = AppColors.TealAudio)
                }
                Slider(
                    value = settings.speechPitch,
                    onValueChange = { v -> onUpdateSettings { it.copy(speechPitch = v) } },
                    valueRange = 0.7f..1.4f
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Áudio online automático", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            "Se o celular não tiver a voz instalada, usa áudio da internet automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoFallbackOnlineAudio,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(autoFallbackOnlineAudio = enabled) }
                        }
                    )
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.TealAudio),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Testar Voz")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Vozes Android")
                    }
                }
            }
        }

        // Reading appearance
        item {
            SettingsCard(title = "Aparência do leitor") {
                Text("Tema da leitura", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ReadingTheme.entries.forEachIndexed { idx, theme ->
                        SegmentedButton(
                            selected = settings.readingTheme == theme,
                            onClick = { onUpdateSettings { it.copy(readingTheme = theme) } },
                            shape = SegmentedButtonDefaults.itemShape(idx, ReadingTheme.entries.size)
                        ) {
                            Text(theme.label)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tamanho da fonte", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("${settings.fontSizeSp.toInt()} sp", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.fontSizeSp,
                    onValueChange = { v -> onUpdateSettings { it.copy(fontSizeSp = v) } },
                    valueRange = 14f..30f
                )
            }
        }

        // Offline ML Kit Models
        item {
            SettingsCard(title = "Tradução offline (pacotes no celular)") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Priorizar modo offline", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            "Usa os pacotes baixados antes de consultar a internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.preferOffline,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(preferOffline = enabled) }
                        }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Baixe os idiomas que usa com frequência (~30 MB cada) para traduzir sem internet:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(POPULAR_OFFLINE_LANGS, key = { "offline_$it" }) { code ->
            val lang = Languages.findByCode(code)
            val mlCode = Languages.normalizeForMlKit(code)
            val isDownloaded = mlCode != null && mlCode in downloadedModels
            val isDownloading = code in downloadingModels

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(lang.flag, fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(lang.namePt, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (isDownloaded) "Baixado (pronto offline)" else "Disponível para download",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDownloaded) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    when {
                        isDownloading -> CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        isDownloaded -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(20.dp))
                                IconButton(onClick = { onDeleteModel(code) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover pacote")
                                }
                            }
                        }
                        else -> {
                            IconButton(onClick = { onDownloadModel(code) }) {
                                Icon(Icons.Rounded.Download, contentDescription = "Baixar pacote", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Cache management
        item {
            SettingsCard(title = "Cache e armazenamento") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Traduções salvas em cache", fontWeight = FontWeight.Medium)
                        Text(
                            "$cacheCount termo(s) disponível(is) instantaneamente sem internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        enabled = cacheCount > 0,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Limpar")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}
