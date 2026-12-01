package not.really.bevy2.ui.main

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import not.really.bevy2.R
import not.really.bevy2.data.model.ChapterTeamMembership
import not.really.bevy2.ui.common.ChapterLogo

/** The user's chapters with their role on each; picking one switches the whole app to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterSwitcherSheet(
    memberships: List<ChapterTeamMembership>,
    activeChapterId: Long?,
    onSelect: (ChapterTeamMembership) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            stringResource(R.string.chapter_switcher_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        LazyColumn(Modifier.padding(bottom = 16.dp)) {
            items(memberships, key = { it.id }) { membership ->
                val selected = membership.chapter.id == activeChapterId
                ListItem(
                    headlineContent = { Text(membership.chapter.title) },
                    supportingContent = {
                        Text(listOfNotNull(membership.role.name, membership.chapter.chapterLocation).joinToString(" · "))
                    },
                    leadingContent = { ChapterLogo(name = membership.chapter.title, logoUrl = null, size = 40.dp) },
                    trailingContent = {
                        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .clip(MaterialTheme.shapes.large)
                        .selectable(selected = selected, role = Role.RadioButton) {
                            scope.launch { sheetState.hide() }.invokeOnCompletion {
                                onDismiss()
                                if (!selected) onSelect(membership)
                            }
                        },
                )
            }
        }
    }
}
