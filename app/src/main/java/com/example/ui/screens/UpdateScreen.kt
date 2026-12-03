package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FiberNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BuiltInModCatalog
import com.example.data.DownloadState
import com.example.data.ExecutionMethod
import com.example.data.UpdateChangelogEntry
import com.example.ui.components.BloomDownloadProgressCard
import com.example.ui.components.BloomInstallingCard
import com.example.ui.theme.ProModTheme

@Composable
fun UpdateScreen(
    downloadStates: Map<String, DownloadState>,
    downloadedPackIds: Set<String>,
    executionMethod: ExecutionMethod,
    localFix0ZipAvailable: Boolean,
    installingPackTitle: String?,
    onFixUpdateClicked: () -> Unit,
    onCancelDownload: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ProModTheme.colors
    val entries = BuiltInModCatalog.changelogEntries
    val completedDownloads = downloadStates.values.filterIsInstance<DownloadState.Completed>()
    val fix0ZipState = downloadStates[BuiltInModCatalog.fixUpdate0ZipPack.id] ?: DownloadState.Idle
    val isFix0ZipCached = localFix0ZipAvailable ||
        downloadedPackIds.contains(BuiltInModCatalog.fixUpdate0ZipPack.id) ||
        fix0ZipState is DownloadState.Completed

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Cập nhật ứng dụng",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Theo dõi các bản vá & gói Fix Update 0.zip",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.accentFill)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "v1.4.0",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!installingPackTitle.isNullOrBlank()) {
                item {
                    BloomInstallingCard(
                        targetTitle = installingPackTitle,
                        executionBadge = executionMethod.shortBadge
                    )
                }
            }

            // Fix Update 0.zip Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceCard)
                        .border(1.5.dp, colors.accentFill.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.accentFill.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = colors.accentText
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fix Lỗi Update • 0.zip",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isFix0ZipCached) {
                                    "Đã có sẵn 0.zip trên máy • Bấm để tự động cài vào game (${executionMethod.shortBadge})"
                                } else {
                                    "Tải chạy ngầm 0.zip từ MediaFire kèm Bloom 0–100% và tự động cài vào Liên Quân."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isFix0ZipCached) colors.success else colors.textSecondary
                            )
                        }
                    }

                    if (fix0ZipState is DownloadState.Downloading || fix0ZipState is DownloadState.Resolving) {
                        BloomDownloadProgressCard(
                            downloadState = fix0ZipState,
                            onCancel = { onCancelDownload(BuiltInModCatalog.fixUpdate0ZipPack.id) }
                        )
                    }

                    Button(
                        onClick = onFixUpdateClicked,
                        enabled = fix0ZipState !is DownloadState.Downloading &&
                            fix0ZipState !is DownloadState.Resolving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .testTag("update_fix_0zip_button"),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentFill,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Icon(
                            imageVector = if (isFix0ZipCached) Icons.Rounded.Bolt else Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isFix0ZipCached) {
                                "Đã có 0.zip • Tự cài ngay vào LQ"
                            } else {
                                "Tải & Fix Update (0.zip)"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.surfaceBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(colors.accentFill.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = colors.accentText
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trạng thái tệp đã tải",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        val count = maxOf(downloadedPackIds.size, completedDownloads.size)
                        Text(
                            text = if (count == 0) {
                                "Chưa có tệp nào được tải xuống trong phiên này."
                            } else {
                                "Đã tải $count gói mod vào thư mục Downloads/ProModSkin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (count == 0) colors.textSecondary else colors.success
                        )
                    }
                }
            }

            items(entries, key = { it.version }) { entry ->
                ChangelogCard(entry = entry)
            }
        }
    }
}

@Composable
private fun ChangelogCard(entry: UpdateChangelogEntry) {
    val colors = ProModTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceCard)
            .border(1.dp, colors.surfaceBorder, RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FiberNew,
                    contentDescription = null,
                    tint = colors.accentText
                )
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accentFill.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = entry.badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentText,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = "Phiên bản ${entry.version} • Ngày ${entry.date}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            entry.highlights.forEach { bullet ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colors.success,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Gói nổi bật: [adr] 30-11 Allain Vtk dạng thần.zip • mod.tar",
                style = MaterialTheme.typography.labelMedium,
                color = colors.accentText
            )
        }
    }
}
