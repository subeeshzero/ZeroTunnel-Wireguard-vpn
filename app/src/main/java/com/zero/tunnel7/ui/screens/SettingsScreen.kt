package com.zero.tunnel7.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zero.tunnel7.data.AppSettings
import com.zero.tunnel7.data.InstalledAppInfo
import com.zero.tunnel7.data.PrefsManager
import com.zero.tunnel7.ui.theme.AmberWarn
import com.zero.tunnel7.ui.theme.BgDeep
import com.zero.tunnel7.ui.theme.CardBg
import com.zero.tunnel7.ui.theme.CardBorder
import com.zero.tunnel7.ui.theme.CyanNeon
import com.zero.tunnel7.ui.theme.GreenGood
import com.zero.tunnel7.ui.theme.TextPrimary
import com.zero.tunnel7.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isBatteryUnrestricted: Boolean,
    onRequestBatteryProtection: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    var showSplitDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Settings",
            color = TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        SectionCard(title = "CONNECTION") {
            SettingActionRow(
                title = "Background Protection",
                subtitle = "Prevents phone from killing VPN when screen is off",
                value = if (isBatteryUnrestricted) "Allowed" else "Allow Now",
                valueColor = if (isBatteryUnrestricted) GreenGood else AmberWarn,
                onClick = { onRequestBatteryProtection() }
            )
            HorizontalDivider(color = CardBorder)
            SettingToggleRow(
                title = "Kill Switch",
                subtitle = "Opens Android Always-on VPN guard",
                checked = settings.killSwitch,
                onCheckedChange = { enabled ->
                    onUpdateSettings(settings.copy(killSwitch = enabled))
                    if (enabled) {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
                        }
                    }
                }
            )
            HorizontalDivider(color = CardBorder)
            SettingToggleRow(
                title = "Auto-Connect",
                subtitle = "Connect automatically on phone reboot",
                checked = settings.autoConnect,
                onCheckedChange = { onUpdateSettings(settings.copy(autoConnect = it)) }
            )
            HorizontalDivider(color = CardBorder)
            SettingToggleRow(
                title = "Split Tunneling",
                subtitle = "${settings.excludedPackages.size} apps bypassed (tap to pick)",
                checked = settings.splitTunneling,
                onCheckedChange = { enabled ->
                    onUpdateSettings(settings.copy(splitTunneling = enabled))
                    if (enabled) showSplitDialog = true
                },
                onRowClick = { showSplitDialog = true }
            )
        }

        SectionCard(title = "SECURITY & PRIVACY") {
            SettingToggleRow(
                title = "Ad & Malware Blocker",
                subtitle = "Off by default for max speed (AdGuard DNS when On)",
                checked = settings.adBlocker,
                onCheckedChange = { onUpdateSettings(settings.copy(adBlocker = it)) }
            )
            HorizontalDivider(color = CardBorder)
            SettingToggleRow(
                title = "DNS Leak Protection",
                subtitle = "Enforces fast 1.1.1.1 encrypted tunnel DNS",
                checked = settings.dnsLeakProtection,
                onCheckedChange = { onUpdateSettings(settings.copy(dnsLeakProtection = it)) }
            )
            HorizontalDivider(color = CardBorder)
            SettingActionRow(
                title = "WireGuard Keys",
                subtitle = "Regenerate fresh WARP credentials",
                value = "Reset",
                valueColor = TextSecondary,
                onClick = {
                    PrefsManager(context).clearWarpCredentials()
                    Toast.makeText(context, "Keys reset. Reconnect to generate fresh keys.", Toast.LENGTH_SHORT).show()
                }
            )
        }

        SectionCard(title = "DEVELOPER INFO") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openInstagramProfile(context, "subeesh.zero") }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Developer",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Instagram • @subeesh.zero",
                        color = CyanNeon,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Open",
                        color = CyanNeon,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = "Open Instagram",
                        tint = CyanNeon,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            HorizontalDivider(color = CardBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "App Version",
                    color = TextPrimary,
                    fontSize = 14.sp
                )
                Text(
                    text = "v1.2",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }

    if (showSplitDialog) {
        SplitTunnelDialog(
            excluded = settings.excludedPackages,
            onDismiss = { showSplitDialog = false },
            onSave = { updated ->
                onUpdateSettings(settings.copy(excludedPackages = updated, splitTunneling = updated.isNotEmpty()))
                showSplitDialog = false
            }
        )
    }
}

private fun openInstagramProfile(context: Context, username: String) {
    val profileUrl = "https://www.instagram.com/$username/"
    val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/_u/$username")).apply {
        setPackage("com.instagram.android")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(appIntent)
    } catch (_: Exception) {
        runCatching {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(profileUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }.onFailure {
            Toast.makeText(context, "Unable to open Instagram", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardBg,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = title,
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onRowClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onRowClick != null) Modifier.clickable { onRowClick() } else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BgDeep,
                checkedTrackColor = CyanNeon,
                uncheckedThumbColor = TextPrimary,
                uncheckedTrackColor = CardBorder
            )
        )
    }
}

@Composable
private fun SettingActionRow(
    title: String,
    subtitle: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
        }
    }
}

@Composable
private fun SplitTunnelDialog(
    excluded: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var selected by remember { mutableStateOf(excluded) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    InstalledAppInfo(pkg, info.loadLabel(pm).toString())
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Bypass VPN for Selected Apps", color = TextPrimary, fontSize = 17.sp) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items(apps, key = { it.packageName }) { app ->
                    val isChecked = selected.contains(app.packageName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = if (isChecked) selected - app.packageName else selected + app.packageName
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = {
                                selected = if (it) selected + app.packageName else selected - app.packageName
                            },
                            colors = CheckboxDefaults.colors(checkedColor = CyanNeon, checkmarkColor = BgDeep)
                        )
                        Column {
                            Text(app.label, color = TextPrimary, fontSize = 14.sp)
                            Text(app.packageName, color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected) }) {
                Text("Save", color = CyanNeon)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
