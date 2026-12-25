package com.vknxworks.textctrl.ui.components

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.textctrl.AppContainer
import com.vknxworks.textctrl.R
import com.vknxworks.textctrl.container
import com.vknxworks.textctrl.ui.theme.CtrlColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tries everything that can't be opened once more, and says so when that didn't help. */
private fun AppContainer.tryAgain() = runTask {
    val ok = withContext(Dispatchers.IO) { reloadUnreadable() }
    if (!ok) Toast.makeText(context, context.getString(R.string.unreadable_still), Toast.LENGTH_LONG).show()
}

/** Says that something saved can't be opened, what that means, and lets you try again. */
@Composable
fun UnreadableNotice(title: String, body: String, onDismiss: (() -> Unit)? = null, onOpen: (() -> Unit)? = null) {
    val c = LocalContext.current.container
    Group {
        GroupRow(title, icon = Icons.Outlined.Lock, iconTint = CtrlColors.Error, showChevron = onOpen != null, onClick = onOpen)
        // Not as the row's subtitle: that is cut off after three lines.
        Text(body, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
        GroupRow(stringResource(R.string.unreadable_retry), icon = Icons.Outlined.Refresh, onClick = { c.tryAgain() })
        if (onDismiss != null) GroupRow(stringResource(R.string.unreadable_dismiss), icon = Icons.Outlined.VisibilityOff, onClick = onDismiss)
    }
}

/**
 * Lists of chats, only when it can be told which chats you hid. When it can't, this says so, and shows every chat only
 * after you confirm it with the phone's own screen lock (when it has one). [header] is above both.
 */
@Composable
fun HiddenGate(header: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val unknown by c.chats.hiddenUnknown.collectAsStateWithLifecycle()
    if (!unknown) {
        header()
        content()
        return
    }
    val activity = LocalActivity.current
    val nothing by c.chats.unreadable.collectAsStateWithLifecycle()
    // Scrolls as one page, so nothing is cut off with large text, and ends clear of the "New chat" button.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        header()
        CompositionLocalProvider(LocalBottomClearance provides 0.dp) { MessageView(
            Icons.Outlined.VisibilityOff,
            stringResource(if (nothing) R.string.chats_unreadable else R.string.hidden_unreadable),
            stringResource(if (nothing) R.string.chats_unreadable_body else R.string.hidden_unreadable_body),
            actionLabel = stringResource(R.string.unreadable_retry),
            onAction = { c.tryAgain() },
        ) }
        CtrlSecondaryButton(
            stringResource(if (nothing) R.string.chats_unreadable_start else R.string.hidden_unreadable_show),
            onClick = {
                confirmOwner(activity ?: context) {
                    if (!nothing) c.chats.showAllChats()
                    else c.runTask { if (!c.startChatsNew()) Toast.makeText(context, context.getString(R.string.chats_unreadable_failed), Toast.LENGTH_LONG).show() }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 96.dp + LocalBottomClearance.current),
        )
    }
}

/** Asks for the phone's own PIN, pattern or password; straight on when it has none. */
private fun confirmOwner(context: Context, onYes: () -> Unit) {
    if (context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure != true) {
        onYes()
        return
    }
    try {
        BiometricPrompt.Builder(context)
            .setTitle(context.getString(R.string.hidden_unreadable_show))
            .setSubtitle(context.getString(R.string.lock_reset_prompt_subtitle))
            .setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
            .authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onYes()
            })
    } catch (e: Exception) {
        Toast.makeText(context, e.message ?: context.getString(R.string.lock_prompt_failed), Toast.LENGTH_LONG).show()
    }
}
