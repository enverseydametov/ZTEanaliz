package com.zteanaliz.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.data.advisor.RamCleanupResult
import com.zteanaliz.app.data.model.AppProcessInfo
import com.zteanaliz.app.data.model.ProcessSortBy
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed

enum class ProcessCategoryFilter {
    ALL, USER, SYSTEM, WHITELIST
}

@Composable
fun AppsScreen(
    processes: List<AppProcessInfo>,
    isRoot: Boolean,
    whitelistPackages: Set<String> = emptySet(),
    cleanupResult: RamCleanupResult? = null,
    onDismissCleanup: () -> Unit = {},
    onForceStopApp: (packageName: String, appName: String) -> Unit,
    onKillAllApps: () -> Unit,
    onToggleWhitelist: (packageName: String, appName: String) -> Unit = { _, _ -> }
) {
    var searchQuery by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(ProcessSortBy.CPU) }
    var categoryFilter by remember { mutableStateOf(ProcessCategoryFilter.ALL) }

    val userAppsCount = remember(processes, whitelistPackages) {
        processes.count { !it.isSystemApp && it.packageName != "com.zteanaliz.app" && !whitelistPackages.contains(it.packageName) }
    }
    val systemAppsCount = remember(processes) {
        processes.count { it.isSystemApp }
    }
    val whitelistCount = remember(processes, whitelistPackages) {
        processes.count { whitelistPackages.contains(it.packageName) }
    }

    val filteredList = remember(processes, searchQuery, sortBy, categoryFilter, whitelistPackages) {
        var list = processes

        if (searchQuery.isNotBlank()) {
            list = list.filter {
                it.appName.contains(searchQuery, ignoreCase = true) ||
                        it.packageName.contains(searchQuery, ignoreCase = true)
            }
        }

        list = when (categoryFilter) {
            ProcessCategoryFilter.ALL -> list
            ProcessCategoryFilter.USER -> list.filter { !it.isSystemApp && !whitelistPackages.contains(it.packageName) }
            ProcessCategoryFilter.SYSTEM -> list.filter { it.isSystemApp }
            ProcessCategoryFilter.WHITELIST -> list.filter { whitelistPackages.contains(it.packageName) }
        }

        when (sortBy) {
            ProcessSortBy.CPU -> list.sortedByDescending { it.cpuPercent }
            ProcessSortBy.RAM -> list.sortedByDescending { it.ramRssMb }
            ProcessSortBy.BATTERY_DRAIN -> list.sortedByDescending { it.estimatedDrainMa }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Баннер результата очистки RAM
        if (cleanupResult != null) {
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = AccentGreen.copy(alpha = 0.12f)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Очищено ${cleanupResult.ramFreedMb} МБ ОЗУ",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AccentGreen
                                )
                                Text(
                                    text = "Закрыто ${cleanupResult.killedAppsCount} приложений • Свободно: ${cleanupResult.ramAvailAfterMb} МБ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismissCleanup,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрыть",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Блок управления: Поиск и кнопка Очистки
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Поле поиска
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 13.sp
                                ),
                                cursorBrush = SolidColor(PrimaryNeon),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Поиск...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    inner()
                                }
                            )
                        }
                    }

                    // Кнопка быстрой очистки всех сторонних приложений
                    ElevatedButton(
                        onClick = onKillAllApps,
                        colors = ButtonDefaults.elevatedButtonColors(
                            containerColor = PrimaryRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ОЧИСТИТЬ ($userAppsCount)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Фильтры категорий
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        listOf(
                            ProcessCategoryFilter.ALL to "Все (${processes.size})",
                            ProcessCategoryFilter.USER to "Пользовательские ($userAppsCount)",
                            ProcessCategoryFilter.WHITELIST to "Белый список ($whitelistCount)",
                            ProcessCategoryFilter.SYSTEM to "Системные ($systemAppsCount)"
                        )
                    ) { (filter, title) ->
                        FilterChip(
                            selected = categoryFilter == filter,
                            onClick = { categoryFilter = filter },
                            label = { Text(title, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (filter == ProcessCategoryFilter.WHITELIST) AccentGreen else PrimaryNeon,
                                selectedLabelColor = Color.Black,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }
            }
        }

        // Список процессов
        items(filteredList, key = { it.pid to it.packageName }) { app ->
            val isWhitelisted = whitelistPackages.contains(app.packageName)
            ProcessItemCard(
                app = app,
                isRoot = isRoot,
                isWhitelisted = isWhitelisted,
                onForceStop = { onForceStopApp(app.packageName, app.appName) },
                onToggleWhitelist = { onToggleWhitelist(app.packageName, app.appName) }
            )
        }
    }
}

@Composable
fun ProcessItemCard(
    app: AppProcessInfo,
    isRoot: Boolean,
    isWhitelisted: Boolean,
    onForceStop: () -> Unit,
    onToggleWhitelist: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isWhitelisted) Color(0xFF101C17) else MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isWhitelisted) AccentGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Иконка приложения
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (app.appIcon != null) {
                        Image(
                            bitmap = app.appIcon,
                            contentDescription = app.appName,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (app.isSystemApp) Icons.Default.Android else Icons.Default.Apps,
                            contentDescription = null,
                            tint = if (app.isSystemApp) MaterialTheme.colorScheme.onSurfaceVariant else PrimaryNeon,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${app.ramRssMb.toInt()} МБ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (app.cpuPercent > 0.1) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "• ${String.format("%.1f", app.cpuPercent)}% CPU",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (app.cpuPercent > 10) PrimaryRed else PrimaryNeon
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!app.isSystemApp && app.packageName != "com.zteanaliz.app") {
                    // Кнопка Белого списка (Замочек)
                    IconButton(
                        onClick = onToggleWhitelist,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = if (isWhitelisted) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Исключить",
                            tint = if (isWhitelisted) AccentGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    // Кнопка остановки
                    IconButton(
                        onClick = onForceStop,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.StopCircle,
                            contentDescription = "Остановить",
                            tint = PrimaryRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
