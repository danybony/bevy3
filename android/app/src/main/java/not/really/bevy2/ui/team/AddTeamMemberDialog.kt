package not.really.bevy2.ui.team

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import not.really.bevy2.ui.theme.ExpressiveShapes

/**
 * Adds a chapter team member in a chosen role. Defaults to Check-in Staff
 * (role id 3), which is the primary new feature.
 *
 * Find the person by name (community member search, see
 * BevyRepository.searchMembers); picking a result fills their Bevy user id,
 * which can also be typed directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    var userId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var roleId by remember { mutableIntStateOf(Roles.CHECK_IN_STAFF) }
    var roleMenuOpen by remember { mutableStateOf(false) }

    // Picking a search result fills the id field; clearing the pick clears it
    // again unless it was edited by hand in the meantime.
    var pickedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(search.selected) {
        val id = search.selected?.userId?.toString()
        if (id != null) {
            userId = id
            pickedId = id
        } else if (pickedId != null) {
            if (userId == pickedId) userId = ""
            pickedId = null
        }
    }

    val roleOptions = roles.ifEmpty {
        listOf(
            Role(Roles.ORGANIZER, "Organizer"),
            Role(Roles.TEAM_MEMBER, "Team Member"),
            Role(Roles.CHECK_IN_STAFF, "Check-in Staff"),
        )
    }
    val selectedRoleName = roleOptions.firstOrNull { it.id == roleId }?.name ?: "Check-in Staff"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add team member") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                MemberSearchField(search, onSearchQuery)

                val selected = search.selected
                if (selected != null) {
                    SelectedMember(selected)
                } else {
                    MemberResults(search, onPickMember)
                }

                OutlinedTextField(
                    value = userId,
                    onValueChange = { userId = it.filter(Char::isDigit) },
                    label = { Text("Bevy user ID") },
                    supportingText = { Text("Filled in when you pick someone above") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Volunteer)") },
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
                        label = { Text("Role") },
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
                                onClick = { roleId = role.id; roleMenuOpen = false },
                            )
                        }
                    }
                }
                Text(
                    "Check-in Staff can scan and check in attendees only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !working && userId.isNotBlank(),
                onClick = { userId.toLongOrNull()?.let { onConfirm(it, title, roleId) } },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MemberSearchField(search: MemberSearchState, onSearchQuery: (String) -> Unit) {
    OutlinedTextField(
        value = search.query,
        onValueChange = onSearchQuery,
        label = { Text("Name") },
        placeholder = { Text("Search community members") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            when {
                search.searching -> LoadingIndicator(Modifier.size(28.dp))
                search.query.isNotEmpty() -> IconButton(onClick = { onSearchQuery("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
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
        search.error != null -> search.error
        !search.searching && search.query.trim().length >= 2 && hits.isEmpty() -> "No members found"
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
