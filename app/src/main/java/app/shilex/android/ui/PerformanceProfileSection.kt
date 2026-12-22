package app.shilex.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.shilex.android.data.DeviceHardwareReport
import app.shilex.android.data.DevicePerformanceProfile

/**
 * Reusable Device Performance Profile selector (Phase 18) shared between
 * initial Onboarding and Settings so real hardware detection & overrides stay consistent.
 */
@Composable
fun DevicePerformanceSelector(
    selected: DevicePerformanceProfile,
    report: DeviceHardwareReport,
    onSelect: (DevicePerformanceProfile) -> Unit,
) {
    val glass = RinGlass
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(glass.accent.copy(alpha = 0.12f))
                .border(1.dp, glass.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Detected: ${report.totalRamMb / 1024.0.let { if (it < 1) 1.0 else it }.toInt()} GB RAM · ${report.cpuCores} CPU Cores" +
                        (if (report.powerSaveMode) " · Battery Saver ON" else ""),
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.accent,
                )
                Text(
                    "প্রস্তাবিত প্রোফাইল: ${report.recommendedProfile.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
        DevicePerformanceProfile.entries.forEach { profile ->
            val isSelected = selected == profile
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) glass.accent.copy(alpha = 0.14f) else glass.glassFill)
                    .border(
                        width = if (isSelected) 1.8.dp else 1.dp,
                        color = if (isSelected) glass.accent else glass.glassBorder,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { onSelect(profile) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("perf_profile_${profile.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RadioButton(selected = isSelected, onClick = { onSelect(profile) })
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(profile.label, style = MaterialTheme.typography.titleMedium)
                        if (profile == report.recommendedProfile) {
                            Box(Modifier.size(6.dp).background(glass.accent, CircleShape))
                            Text("Recommended", style = MaterialTheme.typography.labelMedium, color = glass.accent)
                        }
                    }
                    Text(profile.bnTitle, style = MaterialTheme.typography.bodySmall)
                    Text(profile.bnDetail, style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
        }
    }
}
