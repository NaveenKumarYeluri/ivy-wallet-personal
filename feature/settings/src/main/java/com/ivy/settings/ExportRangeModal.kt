package com.ivy.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.legacy.ivyWalletCtx
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.White
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalPositiveButton
import com.ivy.wallet.ui.theme.modal.ModalTitle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

enum class ExportRangeType(val label: String) {
    FULL("Full"),
    YEARLY("Yearly"),
    MONTHLY("Monthly"),
    CUSTOM("Custom")
}

data class ExportDateRange(
    val startInstant: Instant? = null,
    val endInstant: Instant? = null,
    val fileSuffix: String = ""
)

@Composable
fun BoxWithConstraintsScope.ExportRangeModal(
    visible: Boolean,
    title: String,
    dismiss: () -> Unit,
    onConfirm: (ExportDateRange) -> Unit
) {
    val modalId = remember { UUID.randomUUID() }
    val ivyContext = ivyWalletCtx()
    val today = remember { LocalDate.now() }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US) }

    var rangeType by remember(visible) { mutableStateOf(ExportRangeType.FULL) }
    var selectedYear by remember(visible) { mutableIntStateOf(today.year) }
    var selectedYearMonth by remember(visible) { mutableStateOf(YearMonth.from(today)) }
    var customStartDate by remember(visible) { mutableStateOf(today.withDayOfMonth(1)) }
    var customEndDate by remember(visible) { mutableStateOf(today) }

    val customRangeValid = !customStartDate.isAfter(customEndDate)

    IvyModal(
        id = modalId,
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            ModalPositiveButton(
                text = "Export",
                iconStart = R.drawable.ic_check,
                enabled = rangeType != ExportRangeType.CUSTOM || customRangeValid
            ) {
                val zone = ZoneId.systemDefault()
                val range = when (rangeType) {
                    ExportRangeType.FULL -> ExportDateRange()
                    ExportRangeType.YEARLY -> {
                        val start = LocalDate.of(selectedYear, 1, 1)
                        val end = LocalDate.of(selectedYear, 12, 31)
                        ExportDateRange(
                            startInstant = start.atStartOfDay(zone).toInstant(),
                            endInstant = end.atTime(LocalTime.MAX).atZone(zone).toInstant(),
                            fileSuffix = "_$selectedYear"
                        )
                    }
                    ExportRangeType.MONTHLY -> {
                        val start = selectedYearMonth.atDay(1)
                        val end = selectedYearMonth.atEndOfMonth()
                        ExportDateRange(
                            startInstant = start.atStartOfDay(zone).toInstant(),
                            endInstant = end.atTime(LocalTime.MAX).atZone(zone).toInstant(),
                            fileSuffix = "_$selectedYearMonth"
                        )
                    }
                    ExportRangeType.CUSTOM -> {
                        ExportDateRange(
                            startInstant = customStartDate.atStartOfDay(zone).toInstant(),
                            endInstant = customEndDate.atTime(LocalTime.MAX).atZone(zone).toInstant(),
                            fileSuffix = "_${customStartDate}_to_${customEndDate}"
                        )
                    }
                }
                onConfirm(range)
                dismiss()
            }
        }
    ) {
        Spacer(Modifier.height(32.dp))

        ModalTitle(text = title)

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExportRangeType.entries.forEach { type ->
                    val selected = rangeType == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(UI.shapes.rFull)
                            .background(if (selected) UI.colors.primary else UI.colors.medium)
                            .clickable { rangeType = type }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = type.label,
                            style = UI.typo.c.style(
                                color = if (selected) White else UI.colors.pureInverse,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            when (rangeType) {
                ExportRangeType.FULL -> {
                    Text(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        text = "Export all recorded transactions and data.",
                        style = UI.typo.c.style(color = UI.colors.gray)
                    )
                }

                ExportRangeType.YEARLY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(UI.shapes.r3)
                            .background(UI.colors.medium)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            modifier = Modifier
                                .clip(UI.shapes.rFull)
                                .clickable { selectedYear -= 1 }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            text = "<",
                            style = UI.typo.b1.style(
                                color = UI.colors.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Text(
                            text = "$selectedYear",
                            style = UI.typo.b1.style(
                                color = UI.colors.pureInverse,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Text(
                            modifier = Modifier
                                .clip(UI.shapes.rFull)
                                .clickable { selectedYear += 1 }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            text = ">",
                            style = UI.typo.b1.style(
                                color = UI.colors.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }
                }

                ExportRangeType.MONTHLY -> {
                    val label = "${selectedYearMonth.month.getDisplayName(TextStyle.FULL, Locale.US)} ${selectedYearMonth.year}"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(UI.shapes.r3)
                            .background(UI.colors.medium)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            modifier = Modifier
                                .clip(UI.shapes.rFull)
                                .clickable { selectedYearMonth = selectedYearMonth.minusMonths(1) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            text = "<",
                            style = UI.typo.b1.style(
                                color = UI.colors.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Text(
                            text = label,
                            style = UI.typo.b2.style(
                                color = UI.colors.pureInverse,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Text(
                            modifier = Modifier
                                .clip(UI.shapes.rFull)
                                .clickable { selectedYearMonth = selectedYearMonth.plusMonths(1) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            text = ">",
                            style = UI.typo.b1.style(
                                color = UI.colors.primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }
                }

                ExportRangeType.CUSTOM -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(UI.shapes.r3)
                            .background(UI.colors.medium)
                            .clickable {
                                ivyContext.datePicker(
                                    initialDate = customStartDate
                                ) { picked ->
                                    customStartDate = picked
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "From",
                            style = UI.typo.c.style(
                                color = UI.colors.gray,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = customStartDate.format(dateFormatter),
                            style = UI.typo.b2.style(
                                color = UI.colors.pureInverse,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(UI.shapes.r3)
                            .background(UI.colors.medium)
                            .clickable {
                                ivyContext.datePicker(
                                    initialDate = customEndDate
                                ) { picked ->
                                    customEndDate = picked
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "To",
                            style = UI.typo.c.style(
                                color = UI.colors.gray,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = customEndDate.format(dateFormatter),
                            style = UI.typo.b2.style(
                                color = UI.colors.pureInverse,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
