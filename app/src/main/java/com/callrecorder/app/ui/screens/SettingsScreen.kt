package com.callrecorder.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callrecorder.app.data.AudioQualityOption
import com.callrecorder.app.data.AudioSourceOption
import com.callrecorder.app.data.RecorderSettings
import com.callrecorder.app.data.RecordingItem
import com.callrecorder.app.data.RetentionOption
import com.callrecorder.app.util.AppReadinessStatus
import com.callrecorder.app.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: RecorderSettings,
    readiness: AppReadinessStatus,
    allRecordings: List<RecordingItem>,
    onBack: () -> Unit,
    onAutoRecordChange: (Boolean) -> Unit,
    onAudioSourceChange: (AudioSourceOption) -> Unit,
    onAudioQualityChange: (AudioQualityOption) -> Unit,
    onAutoSpeakerphoneChange: (Boolean) -> Unit,
    onRetentionChange: (RetentionOption) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenBatteryOptimization: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    var showSourceDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showRetentionDialog by remember { mutableStateOf(false) }

    val totalSize = remember(allRecordings) { allRecordings.sumOf { it.fileSizeBytes } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionCard(title = "إعدادات التسجيل") {
                    SwitchSettingRow(
                        title = "التسجيل التلقائي للمكالمات",
                        subtitle = "بدء التسجيل تلقائياً فور الرد على المكالمات الواردة والصادرة",
                        checked = settings.autoRecordEnabled,
                        onCheckedChange = onAutoRecordChange
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ClickableSettingRow(
                        title = "مصدر الصوت",
                        value = settings.audioSource.labelAr,
                        subtitle = settings.audioSource.descriptionAr,
                        onClick = { showSourceDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ClickableSettingRow(
                        title = "جودة الصوت (M4A / AAC)",
                        value = settings.audioQuality.labelAr,
                        onClick = { showQualityDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SwitchSettingRow(
                        title = "تفعيل مكبر الصوت تلقائياً",
                        subtitle = "يساعد في وضوح صوت الطرف الآخر على الأجهزة المقيدة",
                        checked = settings.autoSpeakerphone,
                        onCheckedChange = onAutoSpeakerphoneChange
                    )
                }
            }

            item {
                SectionCard(title = "الصلاحيات والنظام") {
                    ClickableSettingRow(
                        title = "صلاحيات الميكروفون والهاتف",
                        value = if (readiness.hasCorePermissions) "ممنوحة" else "غير مكتملة — اضغط للتفعيل",
                        onClick = onRequestPermissions
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ClickableSettingRow(
                        title = "خدمة مساعد التسجيل (إمكانية الوصول)",
                        value = if (readiness.isAccessibilityEnabled) "مفعّلة" else "غير مفعّلة — موصى بتفعيلها",
                        subtitle = "تُحسّن تسجيل المكالمات على أندرويد 10 فأحدث",
                        onClick = onOpenAccessibility
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ClickableSettingRow(
                        title = "استثناء من توفير البطارية",
                        value = if (readiness.isIgnoringBatteryOptimizations) "مفعّل" else "غير مفعّل",
                        subtitle = "يمنع النظام من إيقاف التسجيل التلقائي في الخلفية",
                        onClick = onOpenBatteryOptimization
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ClickableSettingRow(
                        title = "إعدادات التطبيق في النظام",
                        value = "فتح صفحة التطبيق",
                        onClick = onOpenAppSettings
                    )
                }
            }

            item {
                SectionCard(title = "التخزين والتنظيف التلقائي") {
                    ClickableSettingRow(
                        title = "الاحتفاظ بالتسجيلات",
                        value = settings.retention.labelAr,
                        subtitle = "التسجيلات المفضلة (ذات النجمة) لا تُحذف تلقائياً أبداً",
                        onClick = { showRetentionDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "إجمالي التسجيلات المحفوظة",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${allRecordings.size} ملف (${Formatters.formatFileSize(totalSize)})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showSourceDialog) {
        RadioOptionDialog(
            title = "اختر مصدر الصوت",
            options = AudioSourceOption.entries,
            selected = settings.audioSource,
            label = { it.labelAr },
            description = { it.descriptionAr },
            onSelect = {
                onAudioSourceChange(it)
                showSourceDialog = false
            },
            onDismiss = { showSourceDialog = false }
        )
    }

    if (showQualityDialog) {
        RadioOptionDialog(
            title = "اختر جودة الصوت",
            options = AudioQualityOption.entries,
            selected = settings.audioQuality,
            label = { it.labelAr },
            description = { null },
            onSelect = {
                onAudioQualityChange(it)
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false }
        )
    }

    if (showRetentionDialog) {
        RadioOptionDialog(
            title = "مدة الاحتفاظ بالتسجيلات",
            options = RetentionOption.entries,
            selected = settings.retention,
            label = { it.labelAr },
            description = { null },
            onSelect = {
                onRetentionChange(it)
                showRetentionDialog = false
            },
            onDismiss = { showRetentionDialog = false }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp, start = 4.dp)
        )
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ClickableSettingRow(
    title: String,
    value: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun <T> RadioOptionDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    description: (T) -> String?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) }
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(text = label(option), style = MaterialTheme.typography.bodyMedium)
                            description(option)?.let { desc ->
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}
