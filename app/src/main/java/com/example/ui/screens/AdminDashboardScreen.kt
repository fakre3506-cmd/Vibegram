package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlatformConfig
import com.example.data.SecurityUtils
import com.example.ui.VeloUiState
import com.example.ui.VeloViewModel
import com.example.ui.components.MediaRenderer
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCoral
import com.example.ui.theme.VeloTeal

private enum class AdminTab(val label: String) {
    STATS("Overview"),
    USERS("Users"),
    REELS("Reels"),
    CATEGORIES("Categories"),
    REPORTS("Reports"),
    CONTENT("Content"),
    SETTINGS("Settings"),
}

@Composable
fun AdminDashboardScreen(
    state: VeloUiState,
    viewModel: VeloViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val currentUser = state.currentUser ?: return
    if (!currentUser.isAdmin) {
        onBack()
        return
    }
    var activeTab by remember { mutableStateOf(AdminTab.STATS) }
    var userSearch by remember { mutableStateOf("") }
    var newCategoryName by remember { mutableStateOf("") }
    var newCategoryIcon by remember { mutableStateOf("🎬") }
    var categoryError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Admin Dashboard", style = MaterialTheme.typography.headlineMedium)
        }
        ScrollableTabRow(selectedTabIndex = activeTab.ordinal, edgePadding = 12.dp) {
            AdminTab.entries.forEach { tab ->
                val openContentReports = state.reelContentReports.count { it.status == "OPEN" }
                val badge = when {
                    tab == AdminTab.REPORTS && state.stats.openReports > 0 -> " (${state.stats.openReports})"
                    tab == AdminTab.REELS && openContentReports > 0 -> " ($openContentReports)"
                    else -> ""
                }
                Tab(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    text = { Text("${tab.label}$badge") },
                    modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}"),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                AdminTab.STATS -> {
                    val s = state.stats
                    item {
                        Text("Live Platform Metrics", style = MaterialTheme.typography.titleLarge)
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Total Users", s.totalUsers.toString(), VeloTeal, Modifier.weight(1f))
                            MetricCard("Suspended", s.suspendedUsers.toString(), VeloCoral, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Posts", s.totalPosts.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            MetricCard("Reels", s.totalReels.toString(), VeloAmber, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Active Stories", s.activeStories.toString(), VeloTeal, Modifier.weight(1f))
                            MetricCard("Open Reports", s.openReports.toString(), VeloCoral, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Total Likes", s.totalLikes.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            MetricCard("Comments", s.totalComments.toString(), VeloAmber, Modifier.weight(1f))
                        }
                    }
                    item {
                        val totalReelViews = state.creatorStatsById.values.sumOf { it.totalViews }
                        val featuredCreators = state.creatorStatsById.values.count { it.isFeatured }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Reel Views", totalReelViews.toString(), VeloTeal, Modifier.weight(1f))
                            MetricCard("Categories", state.reelCategories.count { it.isActive }.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        }
                    }
                    item {
                        val openReelReports = state.reelContentReports.count { it.status == "OPEN" }
                        val featuredCreators = state.creatorStatsById.values.count { it.isFeatured }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Featured Creators", featuredCreators.toString(), VeloAmber, Modifier.weight(1f))
                            MetricCard("Reel Reports", openReelReports.toString(), VeloCoral, Modifier.weight(1f))
                        }
                    }
                }

                AdminTab.USERS -> {
                    item {
                        OutlinedTextField(
                            value = userSearch,
                            onValueChange = { userSearch = it },
                            placeholder = { Text("Search users by handle, email, or ID…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val q = userSearch.trim().lowercase()
                    val filtered = state.allUsers.filter {
                        q.isEmpty() || it.username.contains(q) || it.email.contains(q) || it.userHandleId.lowercase().contains(q)
                    }
                    items(filtered, key = { it.id }) { user ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    UserAvatar(user = user, size = 44.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("@${user.username}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            if (user.isVerified) VerifiedBadge(size = 14.dp)
                                            if (state.creatorStatsById[user.id]?.isFeatured == true) {
                                                Text("FEATURED", style = MaterialTheme.typography.labelSmall, color = VeloAmber)
                                            }
                                            if (user.isAdmin) {
                                                Text("ADMIN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            if (user.isSuspended) {
                                                Text("SUSPENDED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        Text("${user.email} · ${user.userHandleId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                val isFeaturedCreator = state.creatorStatsById[user.id]?.isFeatured == true
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { viewModel.adminSetUserVerified(user.id, !user.isVerified) },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (user.isVerified) "Unverify" else "Verify", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.adminSetCreatorFeatured(user.id, !isFeaturedCreator) },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_feature_creator_${user.id}"),
                                    ) {
                                        Icon(
                                            if (isFeaturedCreator) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = null,
                                            tint = if (isFeaturedCreator) VeloAmber else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isFeaturedCreator) "Featured" else "Feature", maxLines = 1)
                                    }
                                }
                                if (user.id != currentUser.id) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { viewModel.adminSetUserAdmin(user.id, !user.isAdmin) },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) { Text(if (user.isAdmin) "Revoke Admin" else "Make Admin", maxLines = 1) }
                                        Button(
                                            onClick = { viewModel.adminSetUserSuspended(user.id, !user.isSuspended) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (user.isSuspended) VeloTeal else MaterialTheme.colorScheme.error,
                                            ),
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) { Text(if (user.isSuspended) "Restore" else "Suspend", maxLines = 1) }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.REELS -> {
                    val openReports = state.reelContentReports.filter { it.status == "OPEN" }
                    if (openReports.isNotEmpty()) {
                        item(key = "open_reel_reports_header") {
                            Text(
                                "Reported Reels (${openReports.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = VeloCoral,
                            )
                        }
                        items(openReports, key = { "rep_${it.id}" }) { rep ->
                            val reporter = state.usersById[rep.reporterId]
                            val reel = state.adminReels.find { it.id == rep.reelId }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        reel?.caption?.take(60)?.ifBlank { "Reel ${rep.reelId.take(6)}" } ?: "Reel removed",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                    )
                                    Text("Reason: ${rep.reason}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Reported by @${reporter?.username ?: "user"} · ${SecurityUtils.formatRelativeTime(rep.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { viewModel.adminResolveContentReport(rep, "REMOVE") },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_remove_reported_reel_${rep.id}"),
                                        ) { Text("Remove Reel", maxLines = 1) }
                                        OutlinedButton(
                                            onClick = { viewModel.adminResolveContentReport(rep, "DISMISS") },
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_dismiss_reported_reel_${rep.id}"),
                                        ) { Text("Dismiss", maxLines = 1) }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "admin_reels_header") {
                        Text("All Reels (${state.adminReels.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (state.adminReels.isEmpty()) {
                        item(key = "admin_reels_empty") {
                            Text(
                                "No reels uploaded yet. Uploaded reels appear here for curation and moderation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(state.adminReels, key = { "reel_${it.id}" }) { reel ->
                            val creator = state.usersById[reel.creatorId]
                            val meta = state.reelMetaById[reel.id]
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        MediaRenderer(
                                            mediaUri = reel.thumbnailUri.ifBlank { reel.mediaUri },
                                            mediaType = if (reel.thumbnailUri.isNotBlank()) "PHOTO" else "VIDEO",
                                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text("@${creator?.username ?: "creator"}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                if (reel.isFeatured) Text("FEATURED", style = MaterialTheme.typography.labelSmall, color = VeloAmber)
                                                if (meta?.isPinnedTrending == true) Text("PINNED", style = MaterialTheme.typography.labelSmall, color = VeloCoral)
                                                if (reel.isRemoved) Text("REMOVED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                            }
                                            Text(
                                                reel.caption.ifBlank { "No caption" },
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "${meta?.categoryIcon ?: "🎬"} ${meta?.categoryName ?: "General"} · ${reel.region}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                "Views: ${meta?.authenticViewCount ?: 0} · Completion: ${(meta?.avgCompletionPercent ?: 0f).toInt()}% · Score: ${"%.1f".format(meta?.trendingScore ?: 0.0)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VeloTeal,
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { viewModel.adminSetReelFeatured(reel.id, !reel.isFeatured) },
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_feature_reel_${reel.id}"),
                                        ) {
                                            Icon(
                                                if (reel.isFeatured) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (reel.isFeatured) "Unfeature" else "Feature", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val nextPin = !(meta?.isPinnedTrending ?: false)
                                                viewModel.adminSetReelPinnedTrending(reel.id, nextPin, if (nextPin) 200.0 else 0.0)
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_pin_reel_${reel.id}"),
                                        ) {
                                            Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (meta?.isPinnedTrending == true) "Unpin" else "Pin Trend", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = { viewModel.adminSetReelRemoved(reel.id, !reel.isRemoved) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (reel.isRemoved) VeloTeal else MaterialTheme.colorScheme.error,
                                            ),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_toggle_remove_reel_${reel.id}"),
                                        ) {
                                            Icon(
                                                if (reel.isRemoved) Icons.Rounded.Restore else Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (reel.isRemoved) "Restore" else "Remove", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.deletePost(reel.postId) },
                                            modifier = Modifier.height(48.dp),
                                        ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.CATEGORIES -> {
                    item(key = "add_category_card") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Category, contentDescription = null, tint = VeloCoral)
                                    Text("Add Dynamic Reel Category", style = MaterialTheme.typography.titleSmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = newCategoryIcon,
                                        onValueChange = { newCategoryIcon = it.take(4) },
                                        label = { Text("Icon") },
                                        singleLine = true,
                                        modifier = Modifier.width(72.dp),
                                    )
                                    OutlinedTextField(
                                        value = newCategoryName,
                                        onValueChange = {
                                            newCategoryName = it
                                            categoryError = null
                                        },
                                        label = { Text("Category name") },
                                        placeholder = { Text("e.g., Street Food") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("admin_new_category_input"),
                                    )
                                }
                                if (categoryError != null) {
                                    Text(categoryError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                                }
                                Button(
                                    onClick = {
                                        viewModel.adminAddReelCategory(newCategoryName, newCategoryIcon) { ok, msg ->
                                            if (ok) {
                                                newCategoryName = ""
                                                newCategoryIcon = "🎬"
                                                categoryError = null
                                            } else {
                                                categoryError = msg
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_add_category_button"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Category")
                                }
                            }
                        }
                    }
                    item(key = "categories_header") {
                        Text(
                            "Reel Categories (${state.reelCategories.count { it.isActive }} active / ${state.reelCategories.size} total)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    items(state.reelCategories, key = { "cat_${it.id}" }) { cat ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(cat.icon, style = MaterialTheme.typography.titleLarge)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (cat.isDefault) "Default · /${cat.slug}" else "Custom · /${cat.slug}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = cat.isActive,
                                    onCheckedChange = { viewModel.adminSetReelCategoryActive(cat.id, it) },
                                )
                                if (!cat.isDefault) {
                                    IconButton(
                                        onClick = { viewModel.adminDeleteCustomReelCategory(cat.id) },
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete custom category ${cat.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.REPORTS -> {
                    if (state.reports.isEmpty()) {
                        item {
                            Text(
                                "No reported content. Everything looks clean!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    } else {
                        items(state.reports, key = { it.report.id }) { item ->
                            val r = item.report
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (r.status == "OPEN") MaterialTheme.colorScheme.errorContainer
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                        ) {
                                            Text(
                                                text = "${item.targetLabel} · ${r.status}",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                        Text(SecurityUtils.formatRelativeTime(r.createdAt), style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("Target: ${item.targetPreview}", style = MaterialTheme.typography.titleSmall)
                                    Text("Reason: ${r.reason}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Reported by @${item.reporter?.username ?: "unknown"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (r.status == "OPEN") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (r.targetType in listOf("POST", "COMMENT", "STORY")) {
                                                Button(
                                                    onClick = { viewModel.adminResolveReport(r, "DELETE_CONTENT") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier.weight(1f).height(48.dp),
                                                ) { Text("Delete", maxLines = 1) }
                                            }
                                            if (r.targetType == "USER" || r.targetType == "POST") {
                                                OutlinedButton(
                                                    onClick = { viewModel.adminResolveReport(r, "SUSPEND_USER") },
                                                    modifier = Modifier.weight(1f).height(48.dp),
                                                ) { Text("Suspend", maxLines = 1) }
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.adminResolveReport(r, "DISMISS") },
                                                modifier = Modifier.height(48.dp),
                                            ) { Text("Dismiss") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.CONTENT -> {
                    if (state.allAdminPosts.isEmpty()) {
                        item {
                            Text("No posts or reels on the platform yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(state.allAdminPosts, key = { it.post.id }) { p ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MediaRenderer(
                                        mediaUri = p.post.mediaUri,
                                        mediaType = p.post.type,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("@${p.author.username} · ${p.post.type}", style = MaterialTheme.typography.titleSmall)
                                        Text(p.post.caption.ifBlank { "No caption" }, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                        if (p.post.isHidden) {
                                            Text("Hidden by auto-moderation", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    if (p.post.isHidden) {
                                        IconButton(onClick = { viewModel.adminRestorePost(p.post.id) }) {
                                            Icon(Icons.Rounded.Restore, contentDescription = "Restore post", tint = VeloTeal)
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deletePost(p.post.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete post", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.SETTINGS -> {
                    val cfg = state.platformConfig
                    item {
                        SettingToggleCard(
                            title = "Allow New Registrations",
                            subtitle = "Enable or pause new account sign-ups",
                            checked = cfg.allowRegistrations,
                            onCheckedChange = { viewModel.adminUpdateSetting(PlatformConfig.KEY_ALLOW_REG, it.toString()) },
                        )
                    }
                    item {
                        SettingToggleCard(
                            title = "Auto-Hide Reported Content",
                            subtitle = "Automatically hide posts when flagged until reviewed",
                            checked = cfg.autoHideReported,
                            onCheckedChange = { viewModel.adminUpdateSetting(PlatformConfig.KEY_AUTO_HIDE, it.toString()) },
                        )
                    }
                    item {
                        SettingToggleCard(
                            title = "Maintenance Banner Mode",
                            subtitle = "Display platform maintenance alert inside the app",
                            checked = cfg.maintenanceMode,
                            onCheckedChange = { viewModel.adminUpdateSetting(PlatformConfig.KEY_MAINTENANCE, it.toString()) },
                        )
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Max Caption Length: ${cfg.maxCaptionLength}", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(280, 500, 1000).forEach { limit ->
                                        if (cfg.maxCaptionLength == limit) {
                                            Button(onClick = {}, modifier = Modifier.weight(1f).height(48.dp)) {
                                                Text(limit.toString())
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { viewModel.adminUpdateSetting(PlatformConfig.KEY_MAX_CAPTION, limit.toString()) },
                                                modifier = Modifier.weight(1f).height(48.dp),
                                            ) { Text(limit.toString()) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineLarge,
                color = accent,
            )
        }
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
