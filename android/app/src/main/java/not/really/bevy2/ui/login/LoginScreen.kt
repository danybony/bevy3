package not.really.bevy2.ui.login

import not.really.bevy2.ui.common.asString
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import not.really.bevy2.R
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import not.really.bevy2.AppContainer
import not.really.bevy2.BuildConfig
import not.really.bevy2.data.model.AuthProvider
import not.really.bevy2.ui.common.ShapedIcon
import not.really.bevy2.ui.theme.ExpressiveShapes

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoginScreen(container: AppContainer) {
    val vm: LoginViewModel = viewModel(
        factory = viewModelFactory { initializer { LoginViewModel(container.repository) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Consume an SSO token captured by the deep-link redirect.
    val pendingToken by container.pendingSsoToken.collectAsStateWithLifecycle()
    LaunchedEffect(pendingToken, state.discovery) {
        val t = pendingToken
        if (!t.isNullOrBlank() && state.discovery != null) {
            vm.loginWithToken(t)
            container.pendingSsoToken.value = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(top = 64.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LoginHero()
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
        Text(
            stringResource(R.string.login_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))

        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val discovery = state.discovery
                if (discovery == null && !state.editingDomain) {
                    // Loading the remembered community, or it failed to load.
                    if (state.busy) {
                        LoadingIndicator()
                    } else {
                        Button(
                            onClick = vm::discover,
                            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                        ) { Text(stringResource(R.string.login_retry), style = MaterialTheme.typography.titleMedium) }
                        TextButton(onClick = vm::reset, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.login_other_community))
                        }
                    }
                } else if (discovery == null) {
                    OutlinedTextField(
                        value = state.domain,
                        onValueChange = vm::onDomainChange,
                        label = { Text(stringResource(R.string.login_domain)) },
                        placeholder = { Text(stringResource(R.string.login_domain_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(onGo = { vm.discover() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = vm::discover,
                        enabled = !state.busy && state.domain.isNotBlank(),
                        shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                    ) { Text(stringResource(R.string.login_continue), style = MaterialTheme.typography.titleMedium) }
                } else {
                    Text(
                        discovery.url.ifBlank { state.domain }.removePrefix("https://").removeSuffix("/"),
                        style = MaterialTheme.typography.titleMedium,
                    )

                    discovery.authenticationProviders.filter { it.external }.forEach { provider ->
                        Button(
                            onClick = { openSso(context, provider) },
                            enabled = !state.busy,
                            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                        ) { Text(stringResource(R.string.login_continue_with, provider.name), style = MaterialTheme.typography.titleMedium) }
                    }

                    PasswordLogin(enabled = !state.busy, onSubmit = vm::loginWithPassword)

                    TextButton(onClick = vm::reset, shapes = ButtonDefaults.shapes(), enabled = !state.busy) {
                        Text(stringResource(R.string.login_other_community))
                    }
                }
            }
        }

        // While the remembered community loads, the indicator is in the card.
        if (state.busy && (state.discovery != null || state.editingDomain)) {
            Spacer(Modifier.height(8.dp))
            LoadingIndicator()
        }
        state.error?.let {
            Text(it.asString(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Slowly turning sunny-shaped badge. */
@Composable
private fun LoginHero() {
    val turn by rememberInfiniteTransition(label = "hero").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 24_000, easing = LinearEasing)),
        label = "turn",
    )
    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(128.dp)
                .rotate(turn)
                .clip(ExpressiveShapes.Sunny)
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        ShapedIcon(
            Icons.Outlined.Groups,
            container = MaterialTheme.colorScheme.primary,
            content = MaterialTheme.colorScheme.onPrimary,
            size = 80.dp,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PasswordLogin(enabled: Boolean, onSubmit: (String, String) -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.login_password_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text(stringResource(R.string.login_username)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.login_password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = { onSubmit(username.trim(), password) },
            enabled = enabled && username.isNotBlank() && password.isNotBlank(),
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(R.string.login_sign_in)) }
    }
}

private fun openSso(context: android.content.Context, provider: AuthProvider) {
    // Opens the provider login in a Custom Tab with a `next` pointing at Bevy's
    // mobile redirect page. After auth the backend serves
    // /mobile-app-redirect/<scheme>/ which redirects to
    //   <scheme>://token/<token>
    // captured by MainActivity's intent filter. The scheme must be one Bevy
    // whitelists (see BuildConfig.AUTH_SCHEME).
    val next = "/mobile-app-redirect/${BuildConfig.AUTH_SCHEME}"
    // Mirror the legacy app's URL exactly (it stringified `next` without
    // percent-encoding the slashes), appending as a raw query param.
    val sep = if (provider.loginUrl.contains("?")) "&" else "?"
    val url = Uri.parse("${provider.loginUrl}${sep}next=$next")
    CustomTabsIntent.Builder().build().launchUrl(context, url)
}
