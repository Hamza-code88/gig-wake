package com.hamzacode.gigwake.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzacode.gigwake.data.DefaultKeywords
import com.hamzacode.gigwake.data.GigWakeSettings
import com.hamzacode.gigwake.data.InstalledAppInfo
import com.hamzacode.gigwake.data.InstalledAppsLoader
import com.hamzacode.gigwake.ui.theme.GigWakeColors

@Composable
fun AppsAndFilterScreen(
    settings: GigWakeSettings,
    onTogglePackage: (String) -> Unit,
    onUpdateAlarmKeywords: (List<String>) -> Unit,
    onUpdateIgnoreKeywords: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        isLoading = true
        apps = InstalledAppsLoader.loadLaunchableApps(context)
        isLoading = false
    }

    val filteredApps = remember(apps, searchQuery, settings.watchedPackages) {
        val q = searchQuery.trim().lowercase()
        apps
            .filter {
                q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.packageName in settings.watchedPackages }
                    .thenByDescending { it.isSuggested }
                    .thenBy { it.label.lowercase() }
            )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GigWakeColors.GroupedBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = GigWakeColors.TextMuted
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = GigWakeColors.TextMuted
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GigWakeColors.CardSurface,
                    unfocusedContainerColor = GigWakeColors.CardSurface,
                    focusedBorderColor = GigWakeColors.Blue,
                    unfocusedBorderColor = GigWakeColors.HairlineBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            KeywordEditorCard(
                title = "Ring when you see these words",
                subtitle = "Leave empty to ring on any message from watched apps.",
                keywords = settings.alarmKeywords,
                chipBackground = GigWakeColors.Green.copy(alpha = 0.14f),
                chipTextColor = GigWakeColors.GreenText,
                onAddKeyword = { word ->
                    onUpdateAlarmKeywords((settings.alarmKeywords + word).distinct())
                },
                onRemoveKeyword = { word ->
                    onUpdateAlarmKeywords(settings.alarmKeywords.filterNot { it == word })
                },
                onResetDefaults = {
                    onUpdateAlarmKeywords(DefaultKeywords.ALARM)
                }
            )
        }

        item {
            KeywordEditorCard(
                title = "Stay quiet for promo words",
                subtitle = "Skip words always win. If an alert has these words, it never rings.",
                keywords = settings.ignoreKeywords,
                chipBackground = GigWakeColors.Red.copy(alpha = 0.12f),
                chipTextColor = GigWakeColors.RedText,
                onAddKeyword = { word ->
                    onUpdateIgnoreKeywords((settings.ignoreKeywords + word).distinct())
                },
                onRemoveKeyword = { word ->
                    onUpdateIgnoreKeywords(settings.ignoreKeywords.filterNot { it == word })
                },
                onResetDefaults = {
                    onUpdateIgnoreKeywords(DefaultKeywords.IGNORE)
                }
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Installed Apps (${settings.watchedPackages.size} selected)",
                    style = MaterialTheme.typography.labelMedium,
                    color = GigWakeColors.TextSecondary
                )
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = GigWakeColors.Blue)
                }
            }
        } else if (filteredApps.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GigWakeColors.CardSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No installed apps matched \"$searchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                val isSelected = app.packageName in settings.watchedPackages
                AppSelectionRow(
                    app = app,
                    isSelected = isSelected,
                    onClick = { onTogglePackage(app.packageName) }
                )
            }
        }
    }
}

@Composable
private fun AppSelectionRow(
    app: InstalledAppInfo,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) GigWakeColors.Blue.copy(alpha = 0.45f) else GigWakeColors.HairlineBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon.asImageBitmap(),
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GigWakeColors.GroupedBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = app.label.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = GigWakeColors.Blue
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GigWakeColors.TextPrimary
                    )
                    if (app.isSuggested) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = GigWakeColors.Blue.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "Suggested",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GigWakeColors.Blue,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (isSelected) "Watching alerts" else app.packageName,
                    fontSize = 11.sp,
                    color = GigWakeColors.TextMuted
                )
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) GigWakeColors.Blue else GigWakeColors.GroupedBackground),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordEditorCard(
    title: String,
    subtitle: String,
    keywords: List<String>,
    chipBackground: Color,
    chipTextColor: Color,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onResetDefaults: () -> Unit
) {
    var newWord by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = GigWakeColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onResetDefaults,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Reset",
                        fontSize = 12.sp,
                        color = GigWakeColors.Blue
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                keywords.forEach { word ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = chipBackground
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable { onRemoveKeyword(word) }
                                .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = word,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = chipTextColor
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove $word",
                                tint = chipTextColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = GigWakeColors.HairlineBorder)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newWord,
                    onValueChange = { newWord = it },
                    placeholder = { Text("Add a word") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GigWakeColors.Blue,
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val clean = newWord.trim().lowercase()
                            if (clean.isNotEmpty()) {
                                onAddKeyword(clean)
                                newWord = ""
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add keyword",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
