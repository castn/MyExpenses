package org.totschnig.myexpenses.next.data.groups

import java.time.LocalDate
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Test
import org.totschnig.myexpenses.next.core.common.withTestDataStore

class GroupStoreTest {

    private val full = ExpenseGroup(
        id = "holiday",
        name = "Urlaub",
        currency = "NOK",
        members = listOf(GroupMember("me", "Ich", true), GroupMember("anna", "Anna")),
        expenses = listOf(
            GroupExpense(
                id = "flat",
                label = "Ferienwohnung",
                date = LocalDate.of(2026, 7, 1),
                amount = 60000,
                paidBy = "me",
                split = ShareSplit(SplitMode.WEIGHTS, mapOf("me" to 2L, "anna" to 1L)),
                transactionId = 12
            )
        ),
        categoryId = 3,
        tagId = 4,
        settlement = GroupSettlement(LocalDate.of(2026, 8, 1), mapOf("anna" to 5L), setOf(6L))
    )

    private val plain = ExpenseGroup(
        id = "flat-share",
        name = "WG",
        currency = "EUR",
        members = listOf(GroupMember("me", "Ich", true))
    )

    @Test
    fun codecKeepsAllFields() {
        assertEquals(listOf(full, plain), parseGroups(serializeGroups(listOf(full, plain))))
    }

    @Test
    fun unreadableGroupsAreLeftOutAndKept() {
        val member = """{"id":"me","name":"Ich","me":true}"""
        val expense = """{"id":"e","label":"L","date":"2026-01-01","amount":1,""" +
            """"paidBy":"me","mode":"LATER","shares":{}}"""
        val later =
            """{"id":"x","name":"X","currency":"EUR","members":[$member],"expenses":[$expense]}"""
        val json = "[$later]"
        assertEquals(emptyList<ExpenseGroup>(), parseGroups(json))
        val written = serializeGroups(listOf(plain), json)
        assertEquals(listOf(plain), parseGroups(written))
        assert(written.contains("LATER"))
    }

    @Test
    fun savesUpdatesAndDeletes() = withTestDataStore { dataStore ->
        val store = GroupStore(dataStore)
        store.save(plain)
        store.save(full)
        assertEquals(listOf(full, plain), store.groups.first())
        store.update(plain.id) { it.copy(name = "WG Küche") }
        assertEquals("WG Küche", store.groups.first()[1].name)
        store.delete(full.id)
        assertEquals(listOf(plain.id), store.groups.first().map { it.id })
    }
}
