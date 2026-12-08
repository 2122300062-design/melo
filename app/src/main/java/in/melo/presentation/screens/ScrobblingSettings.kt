/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.scrobbling.LastFm
import `in`.melo.data.scrobbling.ListenBrainz
import `in`.melo.data.scrobbling.ScrobbleAccount
import `in`.melo.data.scrobbling.ScrobbleAccounts
import `in`.melo.data.scrobbling.ScrobbleRetry
import `in`.melo.data.scrobbling.ScrobbleService
import `in`.melo.data.scrobbling.lastFm
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import `in`.melo.presentation.components.MeloTextField

/** Scrobbling: the connected services, and when a play counts as a listen. */
@Composable
internal fun ScrobblingSettings(model: MeloModel, navController: NavHostController) {
    val context = LocalContext.current
    val store = remember { ScrobbleAccounts.get(context) }
    val accounts by store.accounts.collectAsStateWithLifecycle()
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    // Saveable, so the dialog is still open when the user comes back from approving Melo in the browser.
    var signingIn by rememberSaveable { mutableStateOf<ScrobbleService?>(null) }
    var disconnecting by remember { mutableStateOf<ScrobbleService?>(null) }
    val pending = remember(accounts) { ScrobbleRetry.pendingCount() }

    SettingsScaffold(stringResource(R.string.scrobbling_title), navController) {
        SettingsSection(
            stringResource(R.string.scrobbling_services),
            footer = if (pending > 0) stringResource(R.string.scrobbling_pending, pending) else stringResource(R.string.scrobbling_services_footer),
        ) {
            ScrobbleService.entries.forEach { service ->
                val account = accounts[service]
                if (account == null) {
                    ActionSettingsItem(
                        title = service.label,
                        subtitle = stringResource(R.string.scrobbling_not_connected),
                        icon = { Icon(MeloIcons.ShowChart, null, tint = MaterialTheme.colorScheme.secondary) },
                        primaryActionLabel = stringResource(R.string.scrobbling_connect),
                        onPrimaryAction = { signingIn = service },
                    )
                } else {
                    SwitchSettingItem(
                        title = service.label,
                        subtitle = stringResource(R.string.scrobbling_connected_as, account.username),
                        checked = account.enabled,
                        onCheckedChange = { store.setEnabled(service, it); if (it) ScrobbleRetry.flushAsync() },
                        leadingIcon = { Icon(MeloIcons.ShowChart, null, tint = MaterialTheme.colorScheme.secondary) },
                    )
                }
            }
        }

        if (accounts.isNotEmpty()) SettingsSection(null) {
            accounts.keys.forEach { service ->
                SettingsDestructiveRow(stringResource(R.string.scrobbling_disconnect, service.label)) { disconnecting = service }
            }
        }

        val secondsFormat = stringResource(R.string.scrobbling_seconds)
        SettingsSection(stringResource(R.string.scrobbling_rules), footer = stringResource(R.string.scrobbling_rules_footer)) {
            var minDuration by remember(settings.scrobbleMinDuration) { mutableFloatStateOf(settings.scrobbleMinDuration.toFloat()) }
            SliderSettingsItem(
                label = stringResource(R.string.scrobbling_min_duration),
                value = minDuration, valueRange = 0f..120f, steps = 11,
                onValueChange = { minDuration = it },
                onValueChangeFinished = { model.ui.updateSettings { it.copy(scrobbleMinDuration = minDuration.roundToInt()) } },
                valueText = { secondsFormat.format(it.roundToInt()) },
            )
            var percent by remember(settings.scrobbleDelayPercent) { mutableFloatStateOf(settings.scrobbleDelayPercent) }
            SliderSettingsItem(
                label = stringResource(R.string.scrobbling_percent),
                value = percent, valueRange = 0.1f..1f, steps = 8,
                onValueChange = { percent = it },
                onValueChangeFinished = { model.ui.updateSettings { it.copy(scrobbleDelayPercent = percent) } },
                valueText = { "${(it * 100).roundToInt()}%" },
            )
            var delaySeconds by remember(settings.scrobbleDelaySeconds) { mutableFloatStateOf(settings.scrobbleDelaySeconds.toFloat()) }
            SliderSettingsItem(
                label = stringResource(R.string.scrobbling_delay),
                value = delaySeconds, valueRange = 30f..600f, steps = 18,
                onValueChange = { delaySeconds = it },
                onValueChangeFinished = { model.ui.updateSettings { it.copy(scrobbleDelaySeconds = delaySeconds.roundToInt()) } },
                valueText = { secondsFormat.format(it.roundToInt()) },
            )
        }

        SettingsSection(null) {
            SwitchSettingItem(
                title = stringResource(R.string.scrobbling_now_playing),
                subtitle = stringResource(R.string.scrobbling_now_playing_subtitle),
                checked = settings.scrobbleNowPlaying,
                onCheckedChange = { on -> model.ui.updateSettings { it.copy(scrobbleNowPlaying = on) } },
            )
            SwitchSettingItem(
                title = stringResource(R.string.scrobbling_primary_artist),
                subtitle = stringResource(R.string.scrobbling_primary_artist_subtitle),
                checked = settings.scrobblePrimaryArtistOnly,
                onCheckedChange = { on -> model.ui.updateSettings { it.copy(scrobblePrimaryArtistOnly = on) } },
            )
        }
    }

    signingIn?.let { service ->
        SignInDialog(service, onDismiss = { signingIn = null }, onSignedIn = { account ->
            store.save(account)
            signingIn = null
        })
    }
    disconnecting?.let { service ->
        SettingsConfirmDialog(
            title = stringResource(R.string.scrobbling_disconnect, service.label),
            text = stringResource(R.string.scrobbling_disconnect_message),
            confirm = stringResource(R.string.scrobbling_disconnect_confirm),
            onConfirm = {
                ScrobbleRetry.clear(service)
                store.remove(service)
            },
            onDismiss = { disconnecting = null },
        )
    }
}

/**
 * Signs in to one service. Last.fm and Libre.fm sign in on the web: Melo asks for a request token,
 * the user taps Allow on the service's site, and on coming back Melo trades the token for a session
 * key. ListenBrainz takes the user's token, read from the clipboard after a trip to its settings.
 * Typing a username and password (never stored) or a token stays available as a fallback.
 */
@Composable
private fun SignInDialog(service: ScrobbleService, onDismiss: () -> Unit, onSignedIn: (ScrobbleAccount) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val windowInfo = LocalWindowInfo.current
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var apiSecret by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val needsKey = service.usesLastFmProtocol && service.builtInCredentials() == null
    var showKey by rememberSaveable { mutableStateOf(needsKey) }
    val onWeb = service.signsInOnWeb
    // The other ways to sign in start folded away when there is a one-tap way.
    var showOtherWays by rememberSaveable { mutableStateOf(!onWeb) }
    // The request token waiting for the user's approval, and whether the user was sent off to approve it.
    var pendingToken by rememberSaveable { mutableStateOf<String?>(null) }
    var awaitingApproval by rememberSaveable { mutableStateOf(false) }
    // Set while the user is away fetching a ListenBrainz token; the last one tried, so it is not retried.
    var awaitingClipboard by rememberSaveable { mutableStateOf(false) }
    var triedToken by rememberSaveable { mutableStateOf<String?>(null) }
    val genericError = stringResource(R.string.scrobbling_sign_in_failed)
    val noKeyError = stringResource(R.string.scrobbling_key_required)
    val wrongLogin = stringResource(R.string.scrobbling_wrong_login)
    val notApproved = stringResource(R.string.scrobbling_web_not_approved, service.label)
    val expired = stringResource(R.string.scrobbling_web_expired)
    val noBrowser = stringResource(R.string.scrobbling_no_browser)

    fun open(url: String): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (_: ActivityNotFoundException) {
        error = noBrowser
        false
    }

    /** Asks for a request token and opens the page where the user approves it. */
    fun startWebSignIn() {
        if (checking) return
        val client = service.lastFm() ?: run { error = noKeyError; return }
        checking = true
        error = null
        scope.launch {
            client.getToken().onSuccess { requested ->
                pendingToken = requested
                awaitingApproval = open(client.authUrl(requested))
            }.onFailure { failure -> error = failure.message?.takeIf { it.isNotBlank() } ?: genericError }
            checking = false
        }
    }

    /**
     * Trades the approved token for a session. The user may come back a moment before the service
     * has recorded the tap on Allow, so a not-yet-approved token is tried [retries] more times.
     */
    fun finishWebSignIn(retries: Int) {
        val requested = pendingToken ?: return
        if (checking) return
        val client = service.lastFm() ?: run { error = noKeyError; return }
        checking = true
        error = null
        scope.launch {
            var attempt = 0
            while (true) {
                val result = client.getSession(requested)
                val failure = result.exceptionOrNull()
                if (failure == null) {
                    val session = result.getOrThrow().session
                    pendingToken = null
                    awaitingApproval = false
                    onSignedIn(ScrobbleAccount(service, session.name, session.key))
                    break
                }
                val code = (failure as? LastFm.LastFmException)?.code
                if (code == LastFm.TOKEN_NOT_AUTHORIZED && attempt < retries) {
                    attempt++
                    delay(1_500)
                    continue
                }
                error = when (code) {
                    LastFm.TOKEN_NOT_AUTHORIZED -> notApproved
                    LastFm.TOKEN_EXPIRED, 4 -> {
                        pendingToken = null
                        awaitingApproval = false
                        expired
                    }
                    null -> genericError
                    else -> failure.message?.takeIf { it.isNotBlank() } ?: genericError
                }
                break
            }
            checking = false
        }
    }

    fun signInWithToken(value: String) {
        val candidate = value.trim()
        if (candidate.isEmpty() || checking) return
        checking = true
        error = null
        scope.launch {
            ListenBrainz.validate(candidate).onSuccess { name ->
                onSignedIn(ScrobbleAccount(service, name, candidate))
            }.onFailure { failure -> error = failure.message?.takeIf { it.isNotBlank() } ?: genericError }
            checking = false
        }
    }

    fun signInWithPassword() {
        if (checking) return
        val client = service.lastFm(apiKey, apiSecret) ?: run { error = noKeyError; return }
        checking = true
        error = null
        scope.launch {
            client.getMobileSession(username.trim(), password, asAuthToken = service == ScrobbleService.LIBREFM).onSuccess { auth ->
                password = ""
                onSignedIn(ScrobbleAccount(service, auth.session.name, auth.session.key, apiKey = apiKey.trim(), apiSecret = apiSecret.trim()))
            }.onFailure { failure ->
                val code = (failure as? LastFm.LastFmException)?.code
                error = when (code) {
                    4 -> wrongLogin
                    10, 26 -> noKeyError
                    null -> genericError
                    else -> failure.message?.takeIf { it.isNotBlank() } ?: genericError
                }
            }
            checking = false
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (awaitingApproval && pendingToken != null) {
            finishWebSignIn(retries = 3)
        } else if (awaitingClipboard) {
            awaitingClipboard = false
            scope.launch {
                // Android lets an app read the clipboard only once one of its windows has focus.
                withTimeoutOrNull(2_000) { snapshotFlow { windowInfo.isWindowFocused }.first { it } }
                val found = context.clipboardToken() ?: return@launch
                if (found == triedToken) return@launch
                triedToken = found
                token = found
                signInWithToken(found)
            }
        }
    }

    MeloAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scrobbling_sign_in_title, service.label)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                if (onWeb && !showOtherWays) {
                    Text(
                        if (pendingToken == null) stringResource(R.string.scrobbling_web_message, service.label)
                        else stringResource(R.string.scrobbling_web_waiting, service.label),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (pendingToken != null) {
                        MeloButton(
                            text = stringResource(R.string.scrobbling_web_open_again, service.label),
                            onClick = {
                                val requested = pendingToken
                                val client = service.lastFm()
                                if (requested != null && client != null) awaitingApproval = open(client.authUrl(requested))
                            },
                            enabled = !checking,
                            size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                        )
                    }
                }
                if (service.signsInWithPassword) {
                    if (onWeb) {
                        MeloButton(
                            text = stringResource(if (showOtherWays) R.string.scrobbling_other_ways_hide else R.string.scrobbling_other_ways),
                            onClick = { showOtherWays = !showOtherWays; error = null },
                            size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                        )
                    }
                    if (showOtherWays) {
                        MeloTextField(
                            value = username, onValueChange = { username = it; error = null },
                            label = { Text(stringResource(R.string.scrobbling_username)) },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                        MeloTextField(
                            value = password, onValueChange = { password = it; error = null },
                            label = { Text(stringResource(R.string.scrobbling_password)) },
                            singleLine = true, visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (showKey) {
                            Text(
                                stringResource(if (needsKey) R.string.scrobbling_key_needed else R.string.scrobbling_key_optional, service.label),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MeloTextField(
                                value = apiKey, onValueChange = { apiKey = it; error = null },
                                label = { Text(stringResource(R.string.scrobbling_api_key)) },
                                singleLine = true, modifier = Modifier.fillMaxWidth(),
                            )
                            MeloTextField(
                                value = apiSecret, onValueChange = { apiSecret = it; error = null },
                                label = { Text(stringResource(R.string.scrobbling_api_secret)) },
                                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            service.apiKeyUrl?.let { url ->
                                MeloButton(
                                    text = stringResource(R.string.scrobbling_get_key),
                                    onClick = { open(url) },
                                    size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                                )
                            }
                        } else {
                            MeloButton(
                                text = stringResource(R.string.scrobbling_use_own_key),
                                onClick = { showKey = true },
                                size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                            )
                        }
                    }
                } else {
                    Text(stringResource(R.string.scrobbling_token_message_auto), style = MaterialTheme.typography.bodyMedium)
                    MeloButton(
                        text = stringResource(R.string.scrobbling_get_token),
                        onClick = { error = null; awaitingClipboard = open(LISTENBRAINZ_SETTINGS_URL) },
                        enabled = !checking,
                        size = MeloButtonSize.Medium, style = MeloButtonStyle.Tonal,
                    )
                    MeloTextField(
                        value = token, onValueChange = { token = it; error = null },
                        label = { Text(stringResource(R.string.scrobbling_token)) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                MeloButton(
                    text = stringResource(R.string.scrobbling_create_account),
                    onClick = { open(service.signUpUrl) },
                    size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
            }
        },
        confirmButton = {
            val webMode = onWeb && !showOtherWays
            val label = when {
                checking && webMode && pendingToken != null -> stringResource(R.string.scrobbling_web_checking)
                checking -> stringResource(R.string.scrobbling_signing_in)
                webMode && pendingToken != null -> stringResource(R.string.scrobbling_web_finish)
                webMode -> stringResource(R.string.scrobbling_web_connect, service.label)
                else -> stringResource(R.string.scrobbling_sign_in)
            }
            MeloButton(
                text = label,
                enabled = !checking,
                onClick = {
                    when {
                        webMode && pendingToken != null -> finishWebSignIn(retries = 0)
                        webMode -> startWebSignIn()
                        service.signsInWithPassword -> signInWithPassword()
                        else -> signInWithToken(token)
                    }
                },
                size = MeloButtonSize.Medium,
            )
        },
        dismissButton = {
            MeloButton(
                text = stringResource(R.string.common_cancel), onClick = onDismiss,
                size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
            )
        },
    )
}

private const val LISTENBRAINZ_SETTINGS_URL = "https://listenbrainz.org/settings/"

/** ListenBrainz user tokens are UUIDs. */
private val LISTENBRAINZ_TOKEN = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

/** A ListenBrainz user token on the clipboard, or null. */
private fun Context.clipboardToken(): String? = runCatching {
    val clip = getSystemService(ClipboardManager::class.java)?.primaryClip ?: return@runCatching null
    (0 until clip.itemCount).firstNotNullOfOrNull { index ->
        clip.getItemAt(index).coerceToText(this)?.let { LISTENBRAINZ_TOKEN.find(it)?.value }
    }
}.getOrNull()
