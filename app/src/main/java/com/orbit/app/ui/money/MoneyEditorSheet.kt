package com.orbit.app.ui.money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.MoneyTransaction
import com.orbit.app.ui.components.ConnectedSelector
import com.orbit.app.ui.components.DatePickerModal
import com.orbit.app.ui.components.Fmt
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency
import kotlinx.coroutines.launch

@Composable
fun MoneyEditorSheet(transaction: MoneyTransaction?, defaultIncome: Boolean, defaultMonth: YearMonth, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val categories by app.money.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val currency = LocalCurrency.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val defaultDate = if (defaultMonth == YearMonth.now()) LocalDate.now() else defaultMonth.atEndOfMonth()
    var isIncome by rememberSaveable { mutableStateOf(transaction?.isIncome ?: defaultIncome) }
    var amount by rememberSaveable { mutableStateOf(transaction?.let { MoneyFmt.toInput(it.amountCents) } ?: "") }
    var categoryId by rememberSaveable { mutableStateOf(transaction?.categoryId) }
    var place by rememberSaveable { mutableStateOf(transaction?.place ?: "") }
    var note by rememberSaveable { mutableStateOf(transaction?.note ?: "") }
    var date by rememberSaveable { mutableStateOf(transaction?.date ?: defaultDate.toEpochDay()) }
    var repeat by rememberSaveable { mutableStateOf(false) }
    var amountError by rememberSaveable { mutableStateOf(false) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val symbol = runCatching { Currency.getInstance(currency).symbol }.getOrDefault(currency)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (transaction == null) R.string.money_new_movement else R.string.money_edit_movement),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            ConnectedSelector(
                options = listOf(false, true),
                selected = isIncome,
                label = { stringResource(if (it) R.string.money_income else R.string.money_expense) },
                onSelect = { if (it != isIncome) { isIncome = it; categoryId = null } },
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it; amountError = false },
                label = { Text(stringResource(R.string.money_amount)) },
                suffix = { Text(symbol) },
                isError = amountError,
                supportingText = if (amountError) {{ Text(stringResource(R.string.money_amount_invalid)) }} else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.money_category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.filter { it.isIncome == isIncome }.forEach { c ->
                    FilterChip(
                        selected = c.id == categoryId,
                        onClick = { categoryId = if (categoryId == c.id) null else c.id },
                        label = { Text(c.label()) },
                        leadingIcon = { Icon(categoryIcon(c), null, Modifier.size(18.dp), tint = Color(c.color)) },
                    )
                }
            }
            OutlinedTextField(
                value = place,
                onValueChange = { place = it },
                label = { Text(stringResource(if (isIncome) R.string.money_source else R.string.money_place)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.money_reason)) },
                modifier = Modifier.fillMaxWidth(),
            )
            InputChip(
                selected = true,
                onClick = { pickDate = true },
                label = { Text(Fmt.relativeDay(context, LocalDate.ofEpochDay(date))) },
                leadingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
            )
            if (transaction?.recurringId == null) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.money_repeat_monthly), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.money_repeat_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = repeat, onCheckedChange = { repeat = it })
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (transaction != null) OutlinedButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.delete)) }
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    val cents = MoneyFmt.parse(amount)
                    if (cents == null) { amountError = true; return@Button }
                    val t = (transaction ?: MoneyTransaction(isIncome = isIncome, amountCents = 0, date = date)).copy(
                        isIncome = isIncome, amountCents = cents, date = date, categoryId = categoryId,
                        place = place.trim(), note = note.trim(),
                    )
                    app.appScope.launch { app.money.saveTransaction(t, repeatMonthly = repeat) }
                    onDismiss()
                }) { Text(stringResource(R.string.save)) }
            }
        }
    }

    if (pickDate) DatePickerModal(LocalDate.ofEpochDay(date), onDismiss = { pickDate = false }) { date = it.toEpochDay() }
    if (confirmDelete && transaction != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.money_delete_title)) },
        text = { Text(stringResource(R.string.cant_undo)) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                app.appScope.launch { app.money.deleteTransaction(transaction) }
                onDismiss()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
