package com.bloo.bluelink.ui

import com.bloo.uicommon.FullScreenDialog
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsNote




import com.bloo.uicommon.SheetLoad
import com.bloo.uicommon.SheetNote
import com.bloo.uicommon.SheetList
import com.bloo.uicommon.SheetRow

import com.bloo.bluelink.data.brand
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.bloo.bluelink.data.ChargeOrder
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.formatKwh
import com.bloo.bluelink.data.formatMoney
import com.bloo.bluelink.suspendRunCatching
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.RevealText
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** This month's paid charging sessions for [v] from Hyundai's in-app charging (read-only); earlier months not offered yet. */
@Composable
internal fun ChargeHistoryDialog(vm: AppViewModel, v: Vehicle, onDismiss: () -> Unit) {
    var orders by remember(v.vin) { mutableStateOf<List<ChargeOrder>?>(null) }
    var error by remember(v.vin) { mutableStateOf<String?>(null) }
    val month = remember { LocalDate.now().withDayOfMonth(1) }
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    LaunchedEffect(v.vin) {
        val f = DateTimeFormatter.ofPattern("yyyyMMdd")
        suspendRunCatching { vm.canadaRepo(v.brand).chargeOrders(v, month.format(f), month.withDayOfMonth(month.lengthOfMonth()).format(f)) }
            .onSuccess { orders = it }
            .onFailure { error = it.message ?: strings.chargeHistoryFetchFailed }
    }
    val monthName = month.month.getDisplayName(java.time.format.TextStyle.FULL, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])
    FullScreenDialog(title = strings.chargingHistory, onDismiss = onDismiss) {
        DsNote(strings.paidSessionsMonthTpl.replace("%1\$s", monthName).replace("%2\$s", month.year.toString()))
        SheetLoad(orders, error, empty = strings.noPaidSessions) { list ->
            val kwh = list.sumOf { it.kwh ?: 0.0 }
            val spent = list.sumOf { it.total ?: 0.0 }
            val currency = list.firstNotNullOfOrNull { it.currency }
            DsText(
                "${if (list.size == 1) strings.sessionsCountOneTpl else strings.sessionsCountManyTpl}".replace("%1\$s", list.size.toString()) + " · ${formatKwh(kwh)} · ${formatMoney(spent, currency)}",
                role = DsTextRole.CardTitle,
                weight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = GapRow),
            )
            SheetList { list.forEach { ChargeOrderRow(it) } }
        }
    }
}

@Composable
private fun ChargeOrderRow(o: ChargeOrder) {
    SheetRow(
        title = o.place ?: com.bloo.bluelink.ui.strings.LocalBlooStrings.current.chargingSessionFallback,
        lines = listOf(
            listOfNotNull(o.started, o.address).joinToString(" · "),
            listOfNotNull(o.kwh?.let(::formatKwh), o.total?.let { formatMoney(it, o.currency) }).joinToString(" · "),
        ),
    )
}
