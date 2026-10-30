package not.really.bevy2.ui.team

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import not.really.bevy2.R
import not.really.bevy2.ui.common.asString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.GroupOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import not.really.bevy2.AppContainer
import not.really.bevy2.data.Roles
import not.really.bevy2.data.model.TeamMember
import not.really.bevy2.ui.common.EmptyState
import not.really.bevy2.ui.common.FullScreenError
import not.really.bevy2.ui.common.FullScreenLoading
import not.really.bevy2.ui.common.InitialsAvatar
import not.really.bevy2.ui.common.ListDetailPanes
import not.really.bevy2.ui.theme.ExpressiveShapes

/**
 * Chapter team. Adding a member is a dialog on phones; on large screens ([wide])
 * the form is a pane next to the list.
 */
@Composable
fun TeamScreen(container: AppContainer, wide: Boolean) {
    val vm: TeamViewModel = viewModel(
        factory = viewModelFactory { initializer { TeamViewModel(container.repository) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var showAdd by remember { mutableStateOf(false) }
    val formPane = wide && state.canAdd

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it.asString(resources)); vm.consumeMessage() }
    }
    // Unfolded with the dialog open: the pane takes over (a picked member carries over).
    LaunchedEffect(formPane) { if (formPane) showAdd = false }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (state.canAdd && !formPane) {
                MediumExtendedFloatingActionButton(
                    onClick = { vm.resetMemberSearch(); showAdd = true },
                    icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                    text = { Text(stringResource(R.string.team_add_member)) },
                )
            }
        },
    ) { padding ->
        val list: @Composable () -> Unit = {
            when {
                state.loading -> FullScreenLoading()
                state.error != null -> FullScreenError(state.error!!, onRetry = vm::load)
                state.members.isEmpty() -> EmptyState(stringResource(R.string.team_empty), icon = Icons.Outlined.GroupOff)
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // Room for the FAB, when there is one.
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (formPane) 24.dp else 104.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    itemsIndexed(state.members, key = { _, m -> m.id }) { index, member ->
                        TeamRow(
                            member = member,
                            shapes = ListItemDefaults.segmentedShapes(index, state.members.size),
                            canChange = state.canChange && member.userCanEdit,
                            canDelete = state.canDelete && member.userCanEdit,
                            roleNames = state.roles.associate { it.id to it.name },
                            onChangeRole = { roleId -> vm.changeRole(member, roleId) },
                            onRemove = { vm.remove(member) },
                        )
                    }
                }
            }
        }
        if (formPane) {
            ListDetailPanes(
                list = list,
                detail = {
                    AddTeamMemberPane(
                        roles = state.roles,
                        working = state.working,
                        search = state.memberSearch,
                        onSearchQuery = vm::onMemberQuery,
                        onPickMember = vm::pickMember,
                        onReset = vm::resetMemberSearch,
                        onConfirm = vm::addMember,
                        modifier = Modifier.padding(end = 16.dp, top = 8.dp, bottom = 16.dp),
                    )
                },
                modifier = Modifier.padding(padding),
                // Rows carry a role chip, so the list needs more room than the form.
                listFraction = 0.6f,
                maxListWidth = 480.dp,
            )
        } else {
            Box(Modifier.fillMaxSize().padding(padding)) { list() }
        }
    }

    if (showAdd && !formPane) {
        AddTeamMemberDialog(
            roles = state.roles,
            working = state.working,
            search = state.memberSearch,
            onSearchQuery = vm::onMemberQuery,
            onPickMember = vm::pickMember,
            onDismiss = { showAdd = false },
            onConfirm = { userId, title, roleId ->
                vm.addMember(userId, title, roleId)
                showAdd = false
            },
        )
    }
}

@Composable
private fun roleColors(roleId: Int): Pair<Color, Color> = when (roleId) {
    Roles.ORGANIZER -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    Roles.CHECK_IN_STAFF -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TeamRow(
    member: TeamMember,
    shapes: ListItemShapes,
    canChange: Boolean,
    canDelete: Boolean,
    roleNames: Map<Int, String>,
    onChangeRole: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    SegmentedListItem(
        shapes = shapes,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        leadingContent = {
            Box(contentAlignment = Alignment.Center) {
                InitialsAvatar(member.user.displayName, size = 48.dp)
                // Photo on top of the initials; transparent until it loads (or if there is none).
                AsyncImage(
                    model = member.user.avatar?.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(ExpressiveShapes.Cookie),
                )
            }
        },
        supportingContent = member.title?.takeIf { it.isNotBlank() }?.let { t ->
            { Text(t, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        trailingContent = {
            Box {
                val (chipContainer, chipContent) = roleColors(member.role.id)
                AssistChip(
                    onClick = { if (canChange || canDelete) menuOpen = true },
                    label = { Text(member.role.name) },
                    trailingIcon = if (canChange || canDelete) {
                        { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.team_manage), modifier = Modifier.size(16.dp)) }
                    } else null,
                    shape = MaterialTheme.shapes.small,
                    border = null,
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = chipContainer,
                        labelColor = chipContent,
                        trailingIconContentColor = chipContent,
                    ),
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = MaterialTheme.shapes.large,
                ) {
                    if (canChange) {
                        // Quick action: promote/assign to Check-in Staff.
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.team_make_checkin_staff)) },
                            onClick = { menuOpen = false; onChangeRole(Roles.CHECK_IN_STAFF) },
                        )
                        roleNames.forEach { (id, name) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.team_set_role, name)) },
                                onClick = { menuOpen = false; onChangeRole(id) },
                            )
                        }
                    }
                    if (canDelete) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.team_remove), color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onRemove() },
                        )
                    }
                }
            }
        },
    ) {
        Text(member.user.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
