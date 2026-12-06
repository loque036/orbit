package com.orbit.app.ui.settings

import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.ui.components.SectionTitle
import com.orbit.app.ui.diary.DiaryAuth
import com.orbit.app.ui.money.CURRENCIES
import java.util.Currency

@Composable
fun MoneyDiarySettings() {
    val context = LocalContext.current
    val app = context.container
    val activity = LocalActivity.current as FragmentActivity
    val currency by app.prefs.currency.collectAsStateWithLifecycle()
    val lock by app.prefs.diaryLock.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }

    fun name(code: String) = runCatching { "${Currency.getInstance(code).displayName} (${Currency.getInstance(code).symbol})" }.getOrDefault(code)

    SectionTitle(stringResource(R.string.module_money))
    Box {
        ListItem(
            headlineContent = { Text(stringResource(R.string.money_currency)) },
            supportingContent = { Text(name(currency)) },
            leadingContent = { Icon(Icons.Outlined.Payments, null) },
            modifier = Modifier.clickable { menu = true },
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            CURRENCIES.forEach { code ->
                DropdownMenuItem(text = { Text(name(code)) }, onClick = { app.prefs.setCurrency(code); menu = false })
            }
        }
    }

    SectionTitle(stringResource(R.string.module_diary))
    val title = stringResource(R.string.diary_unlock_title)
    val subtitle = stringResource(R.string.diary_turn_off_lock_subtitle)
    val unavailable = stringResource(R.string.diary_no_lock_available)
    ListItem(
        headlineContent = { Text(stringResource(R.string.diary_lock_setting)) },
        supportingContent = { Text(stringResource(R.string.diary_lock_setting_hint)) },
        leadingContent = { Icon(Icons.Outlined.Fingerprint, null) },
        trailingContent = {
            Switch(checked = lock, onCheckedChange = { on ->
                when {
                    on -> {
                        if (!DiaryAuth.available(activity)) Toast.makeText(context, unavailable, Toast.LENGTH_LONG).show()
                        app.prefs.setDiaryLock(true)
                    }
                    // Turning the lock off needs the fingerprint too, otherwise anyone could do it.
                    DiaryAuth.available(activity) -> DiaryAuth.authenticate(activity, title, subtitle, onSuccess = { app.prefs.setDiaryLock(false) })
                    else -> app.prefs.setDiaryLock(false)
                }
            })
        },
    )
}
