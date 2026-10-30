package not.really.bevy2.ui.team

import androidx.compose.ui.res.stringResource
import not.really.bevy2.R
import not.really.bevy2.ui.common.asString
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import not.really.bevy2.data.Roles
import not.really.bevy2.data.model.MemberHit
import not.really.bevy2.data.model.Role
import not.really.bevy2.ui.common.InitialsAvatar
import not.really.bevy2.ui.common.ShapedIcon
import not.really.bevy2.ui.theme.ExpressiveShapes

/** Add-member form fields, shared by the dialog (phones) and the side pane (large screens). */
@Stable
class AddMemberFormState(userId: String = "", title: String = "", roleId: Int = Roles.CHECK_IN_STAFF) {
    var userId by mutableStateOf(userId)
    var title by mutableStateOf(title)
    var roleId by mutableIntStateOf(roleId)

    /** Id filled in by picking a search result, as opposed to typed by hand. */
    var pickedId by mutableStateOf<String?>(null)

    val canSubmit: Boolean get() = userId.toLongOrNull() != null

    fun reset() {
        userId = ""
        title = ""
        roleId = Roles.CHECK_IN_STAFF
        pickedId = null
    }

    companion object {
        val Saver = listSaver<AddMemberFormState, Any?>(
            save = { listOf(it.userId, it.title, it.roleId, it.pickedId) },
            restore = {
                AddMemberFormState(it[0] as String, it[1] as String, it[2] as Int).apply { pickedId = it[3] as String? }
            },
        )
    }
}

@Composable
fun rememberAddMemberFormState(): AddMemberFormState =
    rememberSaveable(saver = AddMemberFormState.Saver) { AddMemberFormState() }

/**
 * Adds a chapter team member in a chosen role. Defaults to Check-in Staff
 * (role id 3), which is the primary new feature.
 *
 * Find the person by name (community member search, see
 * BevyRepository.searchMembers); picking a result fills their Bevy user id,
 * which can also be typed directly.
 */
@Composable
fun AddTeamMemberDialog(
    roles: List<Role>,
    working: Boolean,
    search: MemberSearchState,
    onSearchQuery: (String) -> Unit,
    onPickMember: (MemberHit) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (userId: Long, title: String, roleId: Int) -> Unit,
) {
    val form = rememberAddMemberFormState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.team_add_title)) },
        text = {
            AddTeamMemberFields(
                form = form,
                roles = roles,
                search = search,
                onSearchQuery = onSearchQuery,
                onPickMember = onPickMember,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(
                enabled = !working && form.canSubmit,
                onClick = { form.userId.toLongOrNull()?.let { onConfirm(it, form.title, form.roleId) } },
            ) { Text(stringResource(R.string.team_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * The same form, always visible as the detail pane next to the team list on
 * large screens. It clears itself after each add.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddTeamMemberPane(
    roles: List<Role>,
    working: Boolean,
    search: MemberSearchState,
    onSearchQuery: (String) -> Unit,
    onPickMember: (MemberHit) -> Unit,
    onReset: () -> Unit,
    onConfirm: (userId: Long, title: String, roleId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = rememberAddMemberFormState()
    val clear = {
        form.reset()
        onReset()
    }
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShapedIcon(
                        Icons.Filled.PersonAdd,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                        size = 48.dp,
                        shape = ExpressiveShapes.Cookie,
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.team_add_title), style = MaterialTheme.typography.headlineSmall)
                }
                AddTeamMemberFields(
                    form = form,
                    roles = roles,
                    search = search,
                    onSearchQuery = onSearchQuery,
                    onPickMember = onPickMember,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = clear) { Text(stringResource(R.string.team_clear)) }
                    Button(
                        enabled = !working && form.canSubmit,
                        shapes = ButtonDefaults.shapes(),
                        onClick = {
                            form.userId.toLongOrNull()?.let { onConfirm(it, form.title, form.roleId) }
                            clear()
                        },
                    ) { Text(stringResource(R.string.team_add)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTeamMemberFields(
    form: AddMemberFormState,
    roles: List<Role>,
    search: MemberSearchState,
    onSearchQuery: (String) -> Unit,
    onPickMember: (MemberHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var roleMenuOpen by remember { mutableStateOf(false) }

    // Picking a search result fills the id field; clearing the pick clears it
    // again unless it was edited by hand in the meantime.
    LaunchedEffect(search.selected) {
        val id = search.selected?.userId?.toString()
        if (id != null) {
            form.userId = id
            form.pickedId = id
        } else if (form.pickedId != null) {
            if (form.userId == form.pickedId) form.userId = ""
            form.pickedId = null
        }
    }

    val roleOptions = roles.ifEmpty {
        listOf(
            Role(Roles.ORGANIZER, "Organizer"),
            Role(Roles.TEAM_MEMBER, "Team Member"),
            Role(Roles.CHECK_IN_STAFF, "Check-in Staff"),
        )
    }
    val selectedRoleName = roleOptions.firstOrNull { it.id == form.roleId }?.name ?: "Check-in Staff"

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        MemberSearchField(search, onSearchQuery)

        val selected = search.selected
        if (selected != null) {
            SelectedMember(selected)
        } else {
            MemberResults(search, onPickMember)
        }

        OutlinedTextField(
            value = form.userId,
            onValueChange = { form.userId = it.filter(Char::isDigit) },
            label = { Text(stringResource(R.string.team_user_id)) },
            supportingText = { Text(stringResource(R.string.team_user_id_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.title,
            onValueChange = { form.title = it },
            label = { Text(stringResource(R.string.team_member_title)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        ExposedDropdownMenuBox(
            expanded = roleMenuOpen,
            onExpandedChange = { roleMenuOpen = it },
        ) {
            OutlinedTextField(
                value = selectedRoleName,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.team_role)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuOpen) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = roleMenuOpen,
                onDismissRequest = { roleMenuOpen = false },
            ) {
                roleOptions.forEach { role ->
                    DropdownMenuItem(
                        text = { Text(role.name) },
                        onClick = { form.roleId = role.id; roleMenuOpen = false },
                    )
                }
            }
        }
        Text(
            stringResource(R.string.team_checkin_staff_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MemberSearchField(search: MemberSearchState, onSearchQuery: (String) -> Unit) {
    OutlinedTextField(
        value = search.query,
        onValueChange = onSearchQuery,
        label = { Text(stringResource(R.string.team_search_name)) },
        placeholder = { Text(stringResource(R.string.team_search_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            when {
                search.searching -> LoadingIndicator(Modifier.size(28.dp))
                search.query.isNotEmpty() -> IconButton(onClick = { onSearchQuery("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.team_search_clear))
                }
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MemberResults(search: MemberSearchState, onPickMember: (MemberHit) -> Unit) {
    val hits = search.results.filter { it.userId != null }
    val message = when {
        search.error != null -> search.error.asString()
        !search.searching && search.query.trim().length >= 2 && hits.isEmpty() -> stringResource(R.string.team_search_empty)
        else -> null
    }
    if (message != null) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = if (search.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    AnimatedVisibility(visible = hits.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            hits.forEachIndexed { index, hit ->
                SegmentedListItem(
                    onClick = { onPickMember(hit) },
                    shapes = ListItemDefaults.segmentedShapes(index, hits.size),
                    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                    leadingContent = { MemberAvatar(hit, 40.dp) },
                    supportingContent = hit.subtitle.takeIf { it.isNotBlank() }?.let { sub ->
                        { Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    },
                ) {
                    Text(hit.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SelectedMember(member: MemberHit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MemberAvatar(
                member,
                44.dp,
                container = MaterialTheme.colorScheme.secondary,
                content = MaterialTheme.colorScheme.onSecondary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(member.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                member.subtitle.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MemberAvatar(
    member: MemberHit,
    size: Dp,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Box(contentAlignment = Alignment.Center) {
        InitialsAvatar(member.displayName, size = size, container = container, content = content)
        if (member.avatarUrl != null) {
            AsyncImage(
                model = member.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(ExpressiveShapes.Cookie),
            )
        }
    }
}
