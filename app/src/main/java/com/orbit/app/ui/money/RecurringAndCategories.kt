package com.orbit.app.ui.money

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.MoneyCategory
import com.orbit.app.data.RecurringRule
import com.orbit.app.ui.components.ConnectedSelector
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.SectionTitle
import com.orbit.app.ui.components.contentColorFor
import com.orbit.app.ui.theme.TagPalette
import kotlinx.coroutines.launch

@Composable
fun RecurringScreen(onBack: () -> Unit) {
    val app = LocalContext.current.container
    val rules by app.money.rules.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by app.money.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    val byId = remember(categories) { categories.associateBy { it.id } }
    val currency = LocalCurrency.current
    var deleting by remember { mutableStateOf<RecurringRule?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.money_recurring)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item { EmptyText(stringResource(R.string.money_recurring_hint)) }
            if (rules.isEmpty()) item { EmptyText(stringResource(R.string.money_recurring_empty)) }
            items(rules, key = { it.id }) { rule ->
                val cat = rule.categoryId?.let { byId[it] }
                ListItem(
                    headlineContent = { Text(rule.place.ifBlank { cat.label() }) },
                    supportingContent = {
                        Text(
                            (if (rule.isIncome) "+" else "−") + MoneyFmt.format(rule.amountCents, currency) + " · " +
                                stringResource(R.string.money_every_month_on, rule.dayOfMonth)
                        )
                    },
                    leadingContent = { Icon(categoryIcon(cat), null, tint = cat?.let { Color(it.color) } ?: MaterialTheme.colorScheme.outline) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = rule.active, onCheckedChange = { on ->
                                app.appScope.launch {
                                    app.money.updateRule(rule.copy(active = on))
                                    if (on) app.money.generateRecurring()
                                }
                            })
                            IconButton(onClick = { deleting = rule }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                        }
                    },
                )
            }
        }
    }
    deleting?.let { rule ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.money_delete_recurring_title)) },
            text = { Text(stringResource(R.string.money_delete_recurring_message)) },
            confirmButton = {
                TextButton(onClick = { app.appScope.launch { app.money.deleteRule(rule) }; deleting = null }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun MoneyCategoriesScreen(onBack: () -> Unit) {
    val app = LocalContext.current.container
    val categories by app.money.categories.collectAsStateWithLifecycle(initialValue = emptyList())
    var editing by remember { mutableStateOf<MoneyCategory?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<MoneyCategory?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.money_categories)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, stringResource(R.string.money_new_category)) }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            listOf(false, true).forEach { income ->
                item(key = "h$income") { SectionTitle(stringResource(if (income) R.string.money_income else R.string.money_expenses)) }
                items(categories.filter { it.isIncome == income }, key = { it.id }) { c ->
                    ListItem(
                        headlineContent = { Text(c.label()) },
                        leadingContent = {
                            Box(Modifier.size(36.dp).background(Color(c.color).copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(categoryIcon(c), null, tint = Color(c.color), modifier = Modifier.size(20.dp))
                            }
                        },
                        trailingContent = if (c.builtInKey == null) {{
                            IconButton(onClick = { deleting = c }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                        }} else null,
                        modifier = Modifier.clickable { editing = c },
                    )
                }
            }
            item { androidx.compose.foundation.layout.Spacer(Modifier.size(88.dp)) }
        }
    }

    if (creating || editing != null) CategoryDialog(
        category = editing,
        onDismiss = { creating = false; editing = null },
        onSave = { c -> app.appScope.launch { app.money.saveCategory(c) }; creating = false; editing = null },
    )
    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.money_delete_category_title)) },
            text = { Text(stringResource(R.string.money_delete_category_message)) },
            confirmButton = {
                TextButton(onClick = { app.appScope.launch { app.money.deleteCategory(c) }; deleting = null }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun CategoryDialog(category: MoneyCategory?, onDismiss: () -> Unit, onSave: (MoneyCategory) -> Unit) {
    val builtIn = category?.builtInKey != null
    var name by rememberSaveable { mutableStateOf(category?.name ?: "") }
    var color by rememberSaveable { mutableStateOf(category?.color ?: TagPalette[9]) }
    var income by rememberSaveable { mutableStateOf(category?.isIncome ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (category == null) stringResource(R.string.money_new_category) else category.label()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (!builtIn) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text(stringResource(R.string.tag_name)) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (category == null) ConnectedSelector(
                        options = listOf(false, true), selected = income,
                        label = { stringResource(if (it) R.string.money_income else R.string.money_expense) },
                        onSelect = { income = it },
                    )
                }
                Text(stringResource(R.string.tag_color), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TagPalette.forEach { c ->
                        val selected = c == color
                        Box(
                            Modifier.size(36.dp).background(Color(c), CircleShape)
                                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = c },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Filled.Check, null, tint = contentColorFor(Color(c)), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = builtIn || name.isNotBlank(),
                onClick = {
                    onSave((category ?: MoneyCategory(isIncome = income, color = color)).copy(name = name.trim(), color = color, isIncome = category?.isIncome ?: income))
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
