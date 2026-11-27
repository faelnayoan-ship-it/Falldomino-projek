package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NexBlue
import com.example.ui.theme.NexCyan
import com.example.ui.theme.NexEmerald
import com.example.ui.viewmodel.WorkspaceViewModel

@Composable
fun AdminDashboardScreen(
    viewModel: WorkspaceViewModel
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val isAdmin = profile?.adminAccess == true

    DisposableEffect(isAdmin) {
        viewModel.enableAdminStreams(isAdmin)
        onDispose { viewModel.enableAdminStreams(false) }
    }

    if (!isAdmin) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStatePanel(
                title = "Admin Access Restricted",
                subtitle = "Owner or Admin privileges are required to view platform analytics and billing approvals."
            )
        }
        return
    }

    val users by viewModel.allUsersAdmin.collectAsStateWithLifecycle()
    val billingRequests by viewModel.allBillingAdmin.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Payments", "Users", "Config")

    var banner by remember(appConfig.announcementBanner) { mutableStateOf(appConfig.announcementBanner.orEmpty()) }
    var maintenance by remember(appConfig.maintenanceMode) { mutableStateOf(appConfig.maintenanceMode) }
    var dana by remember(appConfig.danaNumber) { mutableStateOf(appConfig.danaNumber) }
    var gopay by remember(appConfig.gopayNumber) { mutableStateOf(appConfig.gopayNumber) }
    var proPrice by remember(appConfig.proPriceIdr) { mutableStateOf(appConfig.proPriceIdr.toString()) }
    var ultraPrice by remember(appConfig.ultraPriceIdr) { mutableStateOf(appConfig.ultraPriceIdr.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Owner SaaS Console", style = MaterialTheme.typography.titleLarge)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                val freeCount = users.count { it.plan == "free" }.coerceAtLeast(0)
                val proCount = users.count { it.plan == "pro" }.coerceAtLeast(0)
                val ultraCount = users.count { it.plan == "ultra" }.coerceAtLeast(0)
                val pendingCount = billingRequests.count { it.status == "pending" }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricBox("Users", "${users.size}", Modifier.weight(1f))
                    MetricBox("Paid", "${proCount + ultraCount}", Modifier.weight(1f))
                    MetricBox("Pending", "$pendingCount", Modifier.weight(1f))
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Tier Distribution (Free / Pro / Ultra)", style = MaterialTheme.typography.titleMedium)
                        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                            val counts = listOf(freeCount, proCount, ultraCount)
                            val colors = listOf(NexCyan, NexBlue, NexEmerald)
                            val maxVal = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
                            val barW = size.width / 5f
                            counts.forEachIndexed { idx, count ->
                                val barH = (count.toFloat() / maxVal.toFloat()) * (size.height * 0.78f)
                                val x = (idx + 1) * (size.width / 4f) - barW / 2f
                                val y = size.height - barH - 8.dp.toPx()
                                drawRoundRect(
                                    color = colors[idx],
                                    topLeft = Offset(x, y),
                                    size = Size(barW, barH.coerceAtLeast(8.dp.toPx())),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )
                            }
                        }
                        Text(
                            "Free: $freeCount  •  Pro: $proCount  •  Ultra: $ultraCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            1 -> {
                if (billingRequests.isEmpty()) {
                    EmptyStatePanel("No payment submissions", "Upgrade requests from users appear here for verification.")
                } else {
                    billingRequests.forEach { req ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(req.email, style = MaterialTheme.typography.labelLarge)
                                    StatusBadge(
                                        req.status.uppercase(),
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    "${req.targetPlan.uppercase()} • ${req.paymentMethod} • Rp ${req.amountIdr} (${req.referenceNote ?: "-"})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (req.status == "pending") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { viewModel.adminProcessBilling(req, true) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Approve") }
                                        OutlinedButton(
                                            onClick = { viewModel.adminProcessBilling(req, false) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Reject") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                users.forEach { u ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${u.username} (${u.email})", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Role: ${u.role} • Plan: ${u.plan} • Quota: ${u.dailyUsedCount}/${u.dailyLimit}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("free", "pro", "ultra").forEach { plan ->
                                    FilterChip(
                                        selected = u.plan == plan,
                                        onClick = { viewModel.adminUpdateUser(u.uid, u.role, plan) },
                                        label = { Text(plan.uppercase()) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                OutlinedTextField(
                    value = banner,
                    onValueChange = { banner = it },
                    label = { Text("Global Announcement Banner") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Maintenance Mode", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                }
                OutlinedTextField(
                    value = dana,
                    onValueChange = { dana = it },
                    label = { Text("DANA Number") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gopay,
                    onValueChange = { gopay = it },
                    label = { Text("GoPay Number") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proPrice,
                        onValueChange = { proPrice = it.filter(Char::isDigit) },
                        label = { Text("Pro IDR") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ultraPrice,
                        onValueChange = { ultraPrice = it.filter(Char::isDigit) },
                        label = { Text("Ultra IDR") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        viewModel.adminSaveGlobalConfig(
                            banner = banner,
                            maintenance = maintenance,
                            dana = dana,
                            gopay = gopay,
                            proPrice = proPrice.toLongOrNull() ?: 49000L,
                            ultraPrice = ultraPrice.toLongOrNull() ?: 149000L
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_save_config_button")
                ) {
                    Text("Save Global Config")
                }
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
