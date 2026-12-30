package com.dirtymangotini.babybook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dirtymangotini.babybook.core.data.ChildEntity
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.design.ScreenTitle
import com.dirtymangotini.babybook.core.design.SproutCard
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.FormatStyle
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun childDisplayName(child: ChildEntity): String =
    listOf(child.firstName, child.surname).filter { it.isNotBlank() }.joinToString(" ")

/** Compact active-child chip: a small avatar and first name in the header, tap to switch. */
@Composable
fun ActiveChildHeader(
    child: ChildEntity,
    onSwitch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val switchLabel = stringResource(R.string.switch_child)
    Surface(
        modifier = modifier
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClickLabel = switchLabel, onClick = onSwitch),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChildAvatar(child.firstName, compact = true)
            Spacer(Modifier.width(6.dp))
            Text(
                text = child.firstName.ifBlank { childDisplayName(child) },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Header title with the compact child chip at the end, so the chip takes no extra vertical block. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScreenTitle(text = title, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

/** Back button and compact child chip share one slim top row. */
@Composable
fun ScreenBackBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onClick = onBack)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
fun ActiveChildBar(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onAdd: (() -> Unit)? = null,
) {
    val children by viewModel.children.collectAsStateWithLifecycle()
    val child by viewModel.activeChild.collectAsStateWithLifecycle()
    var showSwitcher by rememberSaveable { mutableStateOf(false) }
    val active = child ?: return
    ActiveChildHeader(child = active, onSwitch = { showSwitcher = true }, modifier = modifier)
    if (showSwitcher) {
        ChildSwitcherSheet(
            children = children,
            activeId = active.id,
            onSelect = {
                showSwitcher = false
                viewModel.setActiveChild(it)
            },
            onAdd = onAdd ?: {},
            onDismiss = { showSwitcher = false },
            showAdd = onAdd != null,
        )
    }
}

/** Small icon toggle that keeps helper text and notes out of the way until the user asks. */
@Composable
fun InfoToggle(text: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(if (open) R.string.action_hide_info else R.string.action_more_info)
    Column(modifier = modifier) {
        Surface(
            onClick = { open = !open },
            shape = MaterialTheme.shapes.medium,
            color = if (open) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (open) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            border = BorderStroke(
                1.dp,
                if (open) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            ),
        ) {
            Box(
                modifier = Modifier.size(MinTouchTarget),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = label,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (open) {
            Column(
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                text.split("\n\n").filter { it.isNotBlank() }.forEach { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun ChildAvatar(name: String, modifier: Modifier = Modifier, compact: Boolean = false) {
    val avatarSize = if (compact) 28.dp else 44.dp
    Box(
        modifier = modifier.size(avatarSize),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(avatarSize),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = name.trim().take(1).uppercase(Locale.getDefault()).ifBlank { "•" },
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildSwitcherSheet(
    children: List<ChildEntity>,
    activeId: String?,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
    showAdd: Boolean = true,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.choose_child),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            children.forEach { child ->
                val selected = child.id == activeId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button) {
                            onSelect(child.id)
                            onDismiss()
                        }
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChildAvatar(child.firstName)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(childDisplayName(child), style = MaterialTheme.typography.bodyLarge)
                        if (selected) {
                            Text(
                                text = stringResource(R.string.active_child),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            if (showAdd) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onAdd()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .heightIn(min = MinTouchTarget),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_child))
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
fun FieldButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = value,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * A localized date button. The picker shows dates in the current app language. Future
 * dates are blocked when allowFuture is false. No date is hard-coded in a text field.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    isoDate: String?,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    allowFuture: Boolean = false,
    emptyText: String = stringResource(R.string.not_set),
) {
    val locale = LocalConfiguration.current.locales[0]
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val selected = isoDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val shown = selected?.let {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(it)
    } ?: emptyText

    FieldButton(label = label, value = shown, onClick = { showPicker = true }, modifier = modifier)

    if (showPicker) {
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selected?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = allowFuture || utcTimeMillis <= todayUtc
                override fun isSelectableYear(year: Int): Boolean = allowFuture || year <= LocalDate.now().year
            },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onDateSelected(picked)
                        }
                        showPicker = false
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeFields(
    epochMillis: Long,
    onEpochChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    allowFuture: Boolean = true,
) {
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val context = LocalContext.current
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldButton(
            label = stringResource(R.string.log_when),
            value = formatEpochDateTime(epochMillis, locale, zone),
            onClick = { showDate = true },
        )
        FieldButton(
            label = stringResource(R.string.log_time),
            value = formatEpochTime(epochMillis, locale, zone),
            onClick = { showTime = true },
        )
    }

    if (showDate) {
        val localDate = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        val todayUtc = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = allowFuture || utcTimeMillis <= todayUtc
                override fun isSelectableYear(year: Int): Boolean = allowFuture || year <= LocalDate.now().year
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            val time = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime()
                            onEpochChange(picked.atTime(time).atZone(zone).toInstant().toEpochMilli())
                        }
                        showDate = false
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }

    if (showTime) {
        val current = Instant.ofEpochMilli(epochMillis).atZone(zone)
        val timeState = rememberTimePickerState(
            initialHour = current.hour,
            initialMinute = current.minute,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text(stringResource(R.string.time_picker_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TimeInput(state = timeState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
                        val time = LocalTime.of(timeState.hour, timeState.minute)
                        onEpochChange(date.atTime(time).atZone(zone).toInstant().toEpochMilli())
                        showTime = false
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = 8.dp),
    )
}

@Composable
fun InfoBanner(text: String, modifier: Modifier = Modifier) {
    SproutCard(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        borderColor = MaterialTheme.colorScheme.tertiary,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ActionButtonWithIcon(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTouchTarget),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.action_back)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = MinTouchTarget)
            .semantics { contentDescription = label },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label)
    }
}
