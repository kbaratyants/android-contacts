package ru.kbaratyants.contacts

import android.Manifest.permission.READ_CONTACTS
import android.content.pm.PackageManager.PERMISSION_GRANTED
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale
import androidx.core.content.ContextCompat.checkSelfPermission
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.ImmutableList

@Composable
fun ContactsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@Composable
fun ContactsScreen(
    viewModel: ContactsViewModel,
    onDial: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permission = rememberContactsPermission(onOpenSettings)

    if (permission.isGranted) {
        LaunchedEffect(viewModel) { viewModel.loadOnce() }
    }

    Scaffold(Modifier.fillMaxSize()) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
            val currentState = state
            when {
                !permission.isGranted -> PermissionMissing(permission)
                currentState is ContactsState.Loaded -> ContactList(currentState.contacts, onDial)
                currentState is ContactsState.Failed -> Text(stringResource(R.string.load_failed))
                else -> CircularProgressIndicator()
            }
        }
    }
}

private class ContactsPermission(
    val isGranted: Boolean,
    val needsSettings: Boolean,
    val request: () -> Unit,
)

/** Asks for the permission once on the first launch and tracks changes made in system settings. */
@Composable
private fun rememberContactsPermission(onOpenSettings: () -> Unit): ContactsPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isGranted by rememberSaveable {
        mutableStateOf(checkSelfPermission(context, READ_CONTACTS) == PERMISSION_GRANTED)
    }
    var wasRequested by rememberSaveable { mutableStateOf(false) }
    // The system stops showing the dialog after repeated denials, only settings can help then.
    var needsSettings by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        isGranted = granted
        needsSettings = !granted && activity != null &&
            !shouldShowRequestPermissionRationale(activity, READ_CONTACTS)
    }

    LifecycleResumeEffect(context) {
        isGranted = checkSelfPermission(context, READ_CONTACTS) == PERMISSION_GRANTED
        onPauseOrDispose {}
    }

    LaunchedEffect(Unit) {
        if (!isGranted && !wasRequested) {
            wasRequested = true
            launcher.launch(READ_CONTACTS)
        }
    }

    return ContactsPermission(
        isGranted = isGranted,
        needsSettings = needsSettings,
        request = { if (needsSettings) onOpenSettings() else launcher.launch(READ_CONTACTS) },
    )
}

@Composable
private fun PermissionMissing(permission: ContactsPermission) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.no_permission), textAlign = TextAlign.Center)
        Button(onClick = permission.request) {
            Text(
                stringResource(
                    if (permission.needsSettings) R.string.open_settings else R.string.grant_permission,
                ),
            )
        }
    }
}

@Composable
private fun ContactList(contacts: ImmutableList<Contact>, onDial: (String) -> Unit) {
    if (contacts.isEmpty()) {
        Text(stringResource(R.string.no_contacts))
        return
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            text = pluralStringResource(R.plurals.contacts_found, contacts.size, contacts.size),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        HorizontalDivider()
        LazyColumn(Modifier.weight(1f)) {
            items(contacts, key = Contact::id) { contact -> ContactItem(contact, onDial) }
        }
    }
}

@Composable
private fun ContactItem(contact: Contact, onDial: (String) -> Unit) {
    val phoneNumber = contact.phoneNumber
    ListItem(
        modifier = Modifier.clickable(enabled = phoneNumber != null) { phoneNumber?.let(onDial) },
        supportingContent = phoneNumber?.let { { Text(it) } },
    ) {
        Text(contact.name ?: stringResource(R.string.unnamed_contact))
    }
}
