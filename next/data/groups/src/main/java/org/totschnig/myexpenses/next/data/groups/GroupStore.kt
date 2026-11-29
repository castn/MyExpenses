package org.totschnig.myexpenses.next.data.groups

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import org.totschnig.myexpenses.next.core.common.longs
import org.totschnig.myexpenses.next.core.common.parseJsonArray
import org.totschnig.myexpenses.next.core.common.toJsonArray

/** The groups of the user, stored in the data store, which is part of the backup */
class GroupStore(private val dataStore: DataStore<Preferences>) {

    /** The latest first, as the user added them */
    val groups: Flow<List<ExpenseGroup>> = dataStore.data.map { preferences ->
        preferences[KEY_GROUPS]?.let(::parseGroups) ?: emptyList()
    }

    /** Adds [group] at the top, or replaces the group with its id in its place */
    suspend fun save(group: ExpenseGroup) = edit { groups ->
        if (groups.any { it.id == group.id }) {
            groups.map { if (it.id == group.id) group else it }
        } else {
            listOf(group) + groups
        }
    }

    suspend fun delete(id: String) = edit { groups -> groups.filter { it.id != id } }

    /** Changes the group with [id], if it is still there */
    suspend fun update(id: String, change: (ExpenseGroup) -> ExpenseGroup) = edit { groups ->
        groups.map { if (it.id == id) change(it) else it }
    }

    private suspend fun edit(block: (List<ExpenseGroup>) -> List<ExpenseGroup>) {
        dataStore.edit { preferences ->
            val groups = preferences[KEY_GROUPS]?.let(::parseGroups) ?: emptyList()
            preferences[KEY_GROUPS] = serializeGroups(block(groups), preferences[KEY_GROUPS])
        }
    }

    private companion object {
        /** JSON array of [ExpenseGroup]s */
        val KEY_GROUPS = stringPreferencesKey("next_groups")
    }
}

/*
 * How groups are stored as JSON. A group that cannot be read, e.g. with a mode of splitting from a
 * later version, is left out, and written back as it was when the stored JSON is passed as
 * `previous`.
 */

fun parseGroups(json: String): List<ExpenseGroup> = parseJsonArray(json, ::groupOf)

private fun groupOf(json: JSONObject) = with(json) {
    ExpenseGroup(
        id = getString("id"),
        name = getString("name"),
        currency = getString("currency"),
        members = getJSONArray("members").objects().map { member ->
            GroupMember(
                id = member.getString("id"),
                name = member.getString("name"),
                isMe = member.optBoolean("me")
            )
        },
        expenses = optJSONArray("expenses")?.objects()?.map(::expenseOf) ?: emptyList(),
        categoryId = if (has("category")) getLong("category") else null,
        tagId = if (has("tag")) getLong("tag") else null,
        settlement = optJSONObject("settlement")?.let { settlement ->
            GroupSettlement(
                date = LocalDate.parse(settlement.getString("date")),
                debts = settlement.getJSONObject("debts").let { debts ->
                    debts.keys().asSequence().associateWith { debts.getLong(it) }
                },
                booked = settlement.optJSONArray("booked")?.longs() ?: emptySet()
            )
        }
    ).also { group ->
        require(group.members.any { it.isMe }) { "A group without the user cannot be shown" }
    }
}

private fun expenseOf(json: JSONObject) = with(json) {
    val values = getJSONObject("shares")
    GroupExpense(
        id = getString("id"),
        label = getString("label"),
        date = LocalDate.parse(getString("date")),
        amount = getLong("amount"),
        paidBy = getString("paidBy"),
        split = ShareSplit(
            SplitMode.valueOf(getString("mode")),
            values.keys().asSequence().associateWith { values.getLong(it) }
        ),
        transactionId = if (has("transaction")) getLong("transaction") else null
    )
}

fun serializeGroups(groups: List<ExpenseGroup>, previous: String? = null): String =
    groups.toJsonArray(previous, ::groupOf) { group ->
        JSONObject().apply {
            put("id", group.id)
            put("name", group.name)
            put("currency", group.currency)
            put(
                "members",
                JSONArray(
                    group.members.map { member ->
                        JSONObject().apply {
                            put("id", member.id)
                            put("name", member.name)
                            if (member.isMe) put("me", true)
                        }
                    }
                )
            )
            if (group.expenses.isNotEmpty()) {
                put("expenses", JSONArray(group.expenses.map(::expenseJson)))
            }
            group.categoryId?.let { put("category", it) }
            group.tagId?.let { put("tag", it) }
            group.settlement?.let { settlement ->
                put(
                    "settlement",
                    JSONObject().apply {
                        put("date", settlement.date.toString())
                        put("debts", JSONObject(settlement.debts))
                        if (settlement.booked.isNotEmpty()) {
                            put("booked", JSONArray(settlement.booked.toList()))
                        }
                    }
                )
            }
        }
    }

private fun expenseJson(expense: GroupExpense) = JSONObject().apply {
    put("id", expense.id)
    put("label", expense.label)
    put("date", expense.date.toString())
    put("amount", expense.amount)
    put("paidBy", expense.paidBy)
    put("mode", expense.split.mode.name)
    put("shares", JSONObject(expense.split.values))
    expense.transactionId?.let { put("transaction", it) }
}

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
