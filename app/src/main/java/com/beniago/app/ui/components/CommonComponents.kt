package com.beniago.app.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

object DateUtil {
    private val localeId = Locale("id", "ID")

    fun formatDate(millis: Long, pattern: String = "dd/MM/yyyy"): String {
        return try {
            SimpleDateFormat(pattern, localeId).format(Date(millis))
        } catch (_: Exception) {
            SimpleDateFormat("dd/MM/yyyy", localeId).format(Date(millis))
        }
    }

    fun formatDateTime(millis: Long, datePattern: String = "dd/MM/yyyy"): String {
        return "${formatDate(millis, datePattern)} ${SimpleDateFormat("HH:mm", localeId).format(Date(millis))}"
    }

    fun startOfToday(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfToday(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun showDatePicker(context: Context, initialMillis: Long, onSelected: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val result = Calendar.getInstance().apply {
                    timeInMillis = initialMillis
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                onSelected(result.timeInMillis)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun showTimePicker(context: Context, initialMillis: Long, onSelected: (Long, String) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val result = Calendar.getInstance().apply {
                    timeInMillis = initialMillis
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                }
                val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
                onSelected(result.timeInMillis, formatted)
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            true
        ).show()
    }
}

object LocalLogoStorage {
    fun saveUriToInternalLogos(context: Context, uri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "logos")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, "logo_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
fun BusinessLogoAvatar(
    logoPath: String?,
    businessName: String,
    size: Dp = 44.dp
) {
    val bitmap = remember(logoPath) {
        if (!logoPath.isNullOrBlank() && File(logoPath).exists()) {
            BitmapFactory.decodeFile(logoPath)
        } else null
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Logo $businessName",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        val initial = businessName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "B"
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun RupiahInputField(
    value: Long,
    onValueChange: (Long) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var textValue by remember(value) {
        mutableStateOf(if (value == 0L) "" else value.toString())
    }

    OutlinedTextField(
        value = textValue,
        onValueChange = { raw ->
            val digitsOnly = raw.filter { it.isDigit() }
            textValue = digitsOnly
            onValueChange(digitsOnly.toLongOrNull() ?: 0L)
        },
        label = { Text(label) },
        prefix = { Text("Rp ") },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun DoubleInputField(
    value: Double,
    onValueChange: (Double) -> Unit,
    label: String,
    suffix: String = "",
    modifier: Modifier = Modifier
) {
    var textValue by remember(value) {
        mutableStateOf(
            if (value == 0.0) ""
            else if (value % 1.0 == 0.0) value.toLong().toString()
            else value.toString()
        )
    }

    OutlinedTextField(
        value = textValue,
        onValueChange = { raw ->
            val sanitized = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
            textValue = sanitized
            onValueChange(sanitized.toDoubleOrNull() ?: 0.0)
        },
        label = { Text(label) },
        suffix = if (suffix.isNotBlank()) ({ Text(suffix) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}
