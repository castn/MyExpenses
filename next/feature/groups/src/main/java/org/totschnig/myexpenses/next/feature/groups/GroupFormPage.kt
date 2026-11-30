package org.totschnig.myexpenses.next.feature.groups

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.totschnig.myexpenses.designsystem.AutocompleteField
import org.totschnig.myexpenses.designsystem.DetailCard
import org.totschnig.myexpenses.designsystem.DetailScaffold
import org.totschnig.myexpenses.designsystem.FormPickerField
import org.totschnig.myexpenses.designsystem.FormTextField
import org.totschnig.myexpenses.designsystem.HintRow
import org.totschnig.myexpenses.designsystem.LinkRow
import org.totschnig.myexpenses.designsystem.PickDialog
import org.totschnig.myexpenses.designsystem.SectionTitle
import org.totschnig.myexpenses.designsystem.Spacing
import org.totschnig.myexpenses.next.core.common.R
import org.totschnig.myexpenses.next.core.model.ledger.TagInfo
import org.totschnig.myexpenses.next.core.ui.categories.LocalCategoryPicker
import org.totschnig.myexpenses.next.data.groups.GroupDraft
import org.totschnig.myexpenses.next.data.groups.GroupProblem
import org.totschnig.myexpenses.next.data.groups.MemberDraft
import org.totschnig.myexpenses.next.data.groups.involvedMembers

/**
 * The form of a group: name, currency (only while it has no expenses), the others who take part,
 * and the category and tag the payments of its settlement get. A member who paid or shares an
 * expense cannot be removed.
 */
@Composable
internal fun GroupFormPage(viewModel: GroupsViewModel, onBack: () -> Unit) {
    val form by viewModel.groupForm.collectAsStateWithLifecycle()
    val draft = form.draft ?: return
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val existing = groups?.find { it.group.id == draft.id }?.group
    val me = stringResource(R.string.next_group_me)
    DetailScaffold(
        onBack = onBack,
        title = stringResource(
            if (draft.id == null) R.string.next_group_form_new else R.string.next_group_form_edit
        ),
        actions = {
            Button(onClick = { viewModel.saveGroup(me) }) {
                Text(stringResource(R.string.next_group_save))
            }
        }
    ) {
        GroupFields(
            draft = draft,
            problems = form.problems,
            canChangeCurrency = existing?.expenses.isNullOrEmpty(),
            involved = existing?.involvedMembers().orEmpty(),
            viewModel = viewModel
        )
    }
}

@Composable
private fun GroupFields(
    draft: GroupDraft,
    problems: Set<GroupProblem>,
    canChangeCurrency: Boolean,
    involved: Set<String>,
    viewModel: GroupsViewModel
) {
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    var pickTag by rememberSaveable { mutableStateOf(false) }
    val onChange = viewModel::changeGroup
    val pickCategory = rememberLauncherForActivityResult(LocalCategoryPicker.current) { picked ->
        picked?.let { (id, path) -> onChange(draft.copy(categoryId = id, categoryPath = path)) }
    }
    Column(
        modifier = Modifier.padding(horizontal = Spacing.screen, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FormTextField(
            label = stringResource(R.string.next_group_name),
            value = draft.name,
            onValueChange = { onChange(draft.copy(name = it)) },
            isError = GroupProblem.Name in problems,
            supportingText = stringResource(R.string.next_group_name_missing)
                .takeIf { GroupProblem.Name in problems }
        )
        val currency = currencies.find { it.code == draft.currency }
        if (canChangeCurrency && currency != null && currencies.size > 1) {
            AutocompleteField(
                label = stringResource(R.string.next_group_currency),
                selected = currency,
                options = currencies,
                optionLabel = { "${it.code} (${it.symbol})" },
                onSelect = { onChange(draft.copy(currency = it.code)) }
            )
        }
    }
    SectionTitle(stringResource(R.string.next_group_members))
    Column(
        modifier = Modifier.padding(horizontal = Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        draft.members.forEachIndexed { index, member ->
            val canRemove = member.id == null || member.id !in involved
            FormTextField(
                label = stringResource(R.string.next_group_member),
                value = member.name,
                onValueChange = { name ->
                    onChange(
                        draft.copy(members = draft.members.replace(index, member.copy(name = name)))
                    )
                },
                isError = GroupProblem.Members in problems && index == 0,
                supportingText = stringResource(R.string.next_group_members_missing)
                    .takeIf { GroupProblem.Members in problems && index == 0 },
                trailing = if (canRemove && draft.members.size > 1) {
                    {
                        IconButton(onClick = {
                            onChange(
                                draft.copy(
                                    members = draft.members.filterIndexed { i, _ -> i != index }
                                )
                            )
                        }) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(
                                    R.string.next_group_member_remove,
                                    member.name
                                )
                            )
                        }
                    }
                } else {
                    null
                }
            )
        }
    }
    DetailCard(Modifier.padding(top = 8.dp)) {
        HintRow(stringResource(R.string.next_group_members_hint), isFirst = true)
        LinkRow(
            stringResource(R.string.next_group_member_add),
            onClick = { onChange(draft.copy(members = draft.members + MemberDraft())) }
        )
    }
    SectionTitle(stringResource(R.string.next_group_booking))
    Column(
        modifier = Modifier.padding(horizontal = Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FormPickerField(
            label = stringResource(R.string.next_group_category),
            value = draft.categoryPath ?: stringResource(R.string.next_group_category_none),
            onClick = { pickCategory.launch(false) }
        )
        val tag = tags.find { it.id == draft.tagId }
        FormPickerField(
            label = stringResource(R.string.next_group_tag),
            value = tag?.label ?: stringResource(R.string.next_group_tag_none),
            onClick = { pickTag = true }
        )
    }
    DetailCard(Modifier.padding(top = 8.dp)) {
        HintRow(stringResource(R.string.next_group_booking_hint), isFirst = true)
    }
    if (pickTag) {
        val none = remember { TagInfo(NO_TAG, "") }
        PickDialog(
            title = stringResource(R.string.next_group_tag_pick),
            options = listOf(none) + tags,
            label = {
                if (it.id == NO_TAG) {
                    stringResource(R.string.next_group_tag_none)
                } else {
                    it.label
                }
            },
            onSelect = {
                onChange(draft.copy(tagId = it.id.takeIf { id -> id != NO_TAG }))
                pickTag = false
            },
            onDismiss = { pickTag = false }
        )
    }
}

/** Stands for no tag in the choice of tags */
private const val NO_TAG = -1L

private fun List<MemberDraft>.replace(index: Int, member: MemberDraft) =
    mapIndexed { i, old -> if (i == index) member else old }
