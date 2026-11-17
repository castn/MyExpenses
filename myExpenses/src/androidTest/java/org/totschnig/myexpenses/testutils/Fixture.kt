package org.totschnig.myexpenses.testutils

import android.annotation.SuppressLint
import android.app.Instrumentation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import org.totschnig.myexpenses.MyApplication
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.db2.Repository
import org.totschnig.myexpenses.db2.addAttachments
import org.totschnig.myexpenses.db2.createSplitTransaction
import org.totschnig.myexpenses.db2.createTemplate
import org.totschnig.myexpenses.db2.entities.Template
import org.totschnig.myexpenses.db2.entities.Transaction
import org.totschnig.myexpenses.db2.findAccountType
import org.totschnig.myexpenses.db2.findCategory
import org.totschnig.myexpenses.db2.insertTransaction
import org.totschnig.myexpenses.db2.insertTransfer
import org.totschnig.myexpenses.db2.requireParty
import org.totschnig.myexpenses.db2.saveTagsForTransaction
import org.totschnig.myexpenses.db2.setGrouping
import org.totschnig.myexpenses.db2.storeExchangeRate
import org.totschnig.myexpenses.model.CrStatus
import org.totschnig.myexpenses.model.CurrencyUnit
import org.totschnig.myexpenses.model.Grouping
import org.totschnig.myexpenses.model.PREDEFINED_NAME_BANK
import org.totschnig.myexpenses.model.PREDEFINED_NAME_CASH
import org.totschnig.myexpenses.model.generateUuid
import org.totschnig.myexpenses.model2.Account
import org.totschnig.myexpenses.myApplication
import org.totschnig.myexpenses.provider.BaseTransactionProvider
import org.totschnig.myexpenses.provider.KEY_BUDGET
import org.totschnig.myexpenses.provider.KEY_LABEL
import org.totschnig.myexpenses.provider.KEY_ONE_TIME
import org.totschnig.myexpenses.provider.KEY_SECOND_GROUP
import org.totschnig.myexpenses.provider.KEY_YEAR
import org.totschnig.myexpenses.provider.SPLIT_CATID
import org.totschnig.myexpenses.provider.TransactionProvider
import org.totschnig.myexpenses.viewmodel.data.Budget
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ThreadLocalRandom
import org.totschnig.myexpenses.test.R as RT

val debugAttachment: Uri = Uri.parse("file:///android_asset/screenshot.jpg")

fun Repository.addDebugAttachment(transactionId: Long) {
    addAttachments(
        transactionId,
        listOf(debugAttachment)
    )
}

@SuppressLint("InlinedApi")
class Fixture(inst: Instrumentation) {
    private val testContext: Context = inst.context
    private val appContext: MyApplication = inst.targetContext.myApplication
    lateinit var repository: Repository
    lateinit var account1: Account
        private set
    lateinit var account2: Account
        private set
    lateinit var account3: Account
        private set
    private var budgetId: Long = 0L

    val syncAccount1 by lazy {
        "Drive - " + appContext.getString(R.string.encrypted)
    }

    val syncAccount2 by lazy {
        "Dropbox - " + testContext.getString(RT.string.testData_sync_backend_2_name)
    }

    val syncAccount3 by lazy {
        "WebDAV - https://my.private.cloud/webdav/MyExpenses"
    }

    fun setup(
        withPicture: Boolean,
        repository: Repository,
        defaultCurrency: CurrencyUnit
    ) {
        this.repository = repository
        val currencyContext = appContext.appComponent.currencyContext()
        val foreignCurrency =
            currencyContext[if (defaultCurrency.code == "GBP") "EUR" else "GBP"]
        // relative to EUR (in case of GBP) or GBP (in all other cases)
        val exchangeRate = when(defaultCurrency.code) {
            "USD" -> 1.33
            "EUR" -> 1.19
            "GBP" -> 0.84
            "SAR" -> 5.01
            "BRL" -> 6.73
            "PLN" -> 5.18
            "RUB" -> 111.87
            "CZK" -> 28.85
            "RON" -> 6.3
            "HUF" -> 430.95
            "ILS" -> 4.13
            "TRY" -> 65.51
            "TWD" -> 43.25
            "DKK" -> 8.86
            "JPY" -> 210.51
            "KHR" -> 5421.09
            "INR" -> 126.57
            "KRW" ->  1774.56
            "MYR" ->  5.44
            "LKR" -> 441.73
            "VND" -> 34514.50
            "CNY" ->  8.9
            "BYN" -> 4.02
            "BDT" -> 164.07
            "CAD" -> 1.88
            "SGD" -> 1.71
            "ZAR" -> 21.97
            "MXN" -> 24.6
            "IDR" -> 24061.04
            "HKD" -> 10.46
            "AUD" -> 1.92
            "SEK" -> 13.24
            "THB" -> 44.92
            "UAH" -> 60.13
            "PKR" -> 368.93
            else -> throw IllegalArgumentException("Exchange rate missing for: ${defaultCurrency.code}")
        }
        val accountTypeCash = repository.findAccountType(PREDEFINED_NAME_CASH)!!
        val accountTypeBank = repository.findAccountType(PREDEFINED_NAME_BANK)!!
        account1 = Account(
            label = appContext.getString(R.string.testData_account1Label),
            currency = defaultCurrency.code,
            openingBalance = 90000,
            description = appContext.getString(R.string.testData_account1Description),
            type = accountTypeCash,
            syncAccountName = syncAccount1
        ).createIn(repository)
        repository.setGrouping(account1.id, Grouping.WEEK)
        val formatter = DateTimeFormatter.ofPattern("MMMM yyyy")
        account2 = Account(
            label = appContext.getString(R.string.testData_account2Label),
            currency = foreignCurrency.code,
            openingBalance = 50000,
            description = formatter.format(LocalDate.now()),
            type = accountTypeCash,
            color = testContext.resources.getColor(RT.color.material_red),
            syncAccountName = syncAccount2
        ).createIn(repository)
        repository.storeExchangeRate(
            account2.id,
            exchangeRate,
            account2.currency,
            defaultCurrency.code
        )
        account3 = Account(
            label = appContext.getString(R.string.testData_account3Label),
            currency = defaultCurrency.code,
            openingBalance = 200000,
            description = appContext.getString(R.string.testData_account3Description),
            type = accountTypeBank,
            color = testContext.resources.getColor(RT.color.material_blue),
            grouping = Grouping.DAY,
            syncAccountName = syncAccount3
        ).createIn(repository)

        val johnDoe = appContext.getString(R.string.testData_templatePayee)

        //set up categories
        setUpCategories(appContext.contentResolver)
        //set up transactions
        val offset = LocalDateTime.now().minusMinutes(1)
        //are used twice
        val mainCat1 = findCat(
            testContext.getString(RT.string.testData_transaction1MainCat),
            null
        )
        val mainCat2 = findCat(
            testContext.getString(RT.string.testData_transaction2MainCat),
            null
        )
        val mainCat3 = findCat(
            testContext.getString(RT.string.testData_transaction3MainCat),
            null
        )
        val mainCat6 = findCat(
            testContext.getString(RT.string.testData_transaction6MainCat),
            null
        )
        repeat(14) {
            val offset = offset.minusDays(it.toLong())
            //Transaction 1
            val builder = TransactionBuilder()
                .accountId(account1.id)
                .amount(-random(12000))
                .catId(
                    findCat(
                        RT.string.testData_transaction1SubCat,
                        mainCat1
                    )
                )
                .date(offset)
            val transaction = builder.persist()
            if (withPicture) {
                repository.addDebugAttachment(transaction)
            }

            //Transaction 2
            TransactionBuilder()
                .accountId(account1.id)
                .amount(-random(2200L))
                .catId(
                    findCat(
                        RT.string.testData_transaction2SubCat,
                        mainCat2
                    )
                )
                .date(offset.minusHours(3))
                .comment(appContext.getString(R.string.testData_transaction2Comment))
                .persist()

            TransactionBuilder()
                .accountId(account1.id)
                .amount(-random(2500L))
                .catId(
                    findCat(
                        RT.string.testData_transaction3SubCat,
                        mainCat3
                    )
                )
                .date(offset.minusHours(6))
                .persist()

            TransactionBuilder()
                .accountId(account1.id)
                .amount(-random(5000L))
                .catId(
                    findCat(
                        RT.string.testData_transaction4SubCat,
                        mainCat2
                    )
                )
                .payee(appContext.getString(R.string.testData_transaction4Payee))
                .date(offset.minusHours(9))
                .persist()

            TransactionBuilder()
                .accountId(account1.id)
                .amount(-random(10000L))
                .date(offset.minusHours(12))
                .payee(johnDoe)
                .persist()

            TransactionBuilder()
                .accountId(account1.id)
                .amount(-10000L)
                .catId(mainCat6)
                .date(offset.minusHours(15))
                .persist()

            //Salary
            TransactionBuilder()
                .accountId(account3.id)
                .amount(200000)
                .date(offset.minusHours(18))
                .persist()

            //Transfer
            repository.insertTransfer(
                accountId = account1.id, transferAccountId = account3.id, amount = 25000, date = offset
            )
        }

        //Second account foreign Currency
        TransactionBuilder()
            .accountId(account2.id)
            .amount(-random(34567))
            .date(offset)
            .persist()

        //Transaction 8: Split
        val split = repository.createSplitTransaction(
            Transaction(
                accountId = account1.id,
                amount = -8967L,
                categoryId = SPLIT_CATID,
                uuid = generateUuid()
            ), listOf(
                Transaction(
                    accountId = account1.id,
                    categoryId = mainCat2,
                    amount = -4523L,
                    uuid = generateUuid()
                ),
                Transaction(
                    accountId = account1.id,
                    categoryId = mainCat6,
                    amount = -4444L,
                    uuid = generateUuid()
                )
            )
        )
        val label = appContext.getString(R.string.testData_tag_project)
        repository.saveTagsForTransaction(listOf(saveTag(label)), split.id)

        // Template
        val templateSubCat = testContext.getString(RT.string.testData_templateSubCat)
        val template = Template(
            accountId = account3.id,
            title = templateSubCat,
            amount = -90000L,
            payeeId = repository.requireParty(johnDoe),
            categoryId = findCat(
                templateSubCat,
                findCat(
                    testContext.getString(RT.string.testData_templateMainCat),
                    null
                )
            ),
            uuid = generateUuid()
        )

        repository.createTemplate(template)
        val budget = Budget(
            0L,
            account1.id,
            appContext.getString(R.string.testData_account1Description),
            "DESCRIPTION",
            defaultCurrency.code,
            Grouping.MONTH,
            -1,
            null as LocalDate?,
            null as LocalDate?,
            account1.label,
            true
        )
        budgetId = ContentUris.parseId(
            appContext.contentResolver.insert(
                TransactionProvider.BUDGETS_URI,
                budget.toContentValues(200000L)
            )!!
        )
        setCategoryBudget(budgetId, mainCat1, 50000)
        setCategoryBudget(budgetId, mainCat2, 40000)
        setCategoryBudget(budgetId, mainCat3, 30000)
        setCategoryBudget(budgetId, mainCat6, 20000)
    }

    private fun setCategoryBudget(budgetId: Long, categoryId: Long, amount: Long) {
        val result = appContext.contentResolver.update(
            BaseTransactionProvider.budgetAllocationUri(budgetId, categoryId),
            ContentValues().apply {
                put(KEY_BUDGET, amount)
                put(KEY_YEAR, LocalDate.now().year)
                put(KEY_SECOND_GROUP, 0)
                put(KEY_ONE_TIME, 0)
            }, null, null
        )
        Timber.d("Insert category budget: %d", result)
    }

    private fun findCat(resId: Int, parent: Long): Long {
        return findCat(testContext.getString(resId), parent)
    }

    private fun findCat(label: String, parent: Long?): Long {
        val result = repository.findCategory(label, parent)
        if (result == -1L) {
            throw RuntimeException("Could not find category")
        }
        return result
    }

    private fun random(n: Long): Long {
        return ThreadLocalRandom.current().nextLong(n)
    }

    private inner class TransactionBuilder {
        private var accountId: Long = 0
        private var parentId: Long? = null
        private var amount: Long = 0
        private var catId: Long? = null
        private var date: LocalDateTime? = null
        private var crStatus: CrStatus? = null
        private var comment: String? = null
        private var payee: String? = null
        fun accountId(accountId: Long): TransactionBuilder {
            this.accountId = accountId
            return this
        }

        fun amount(amountMinor: Long): TransactionBuilder {
            amount = amountMinor
            return this
        }

        fun catId(catId: Long): TransactionBuilder {
            this.catId = catId
            return this
        }

        fun date(date: LocalDateTime): TransactionBuilder {
            this.date = date
            return this
        }

        fun payee(payee: String): TransactionBuilder {
            this.payee = payee
            return this
        }

        fun comment(comment: String): TransactionBuilder {
            this.comment = comment
            return this
        }

        fun persist() = repository.insertTransaction(
            accountId = accountId,
            amount = amount,
            categoryId = catId,
            date = date ?: LocalDateTime.now(),
            crStatus = crStatus ?: CrStatus.UNRECONCILED,
            payeeId = payee?.let { repository.requireParty(it) },
            comment = comment,
            parentId = parentId
        ).id
    }

    private fun saveTag(label: String?): Long {
        val values = ContentValues()
        values.put(KEY_LABEL, label)
        val uri = appContext.contentResolver.insert(TransactionProvider.TAGS_URI, values)
        return ContentUris.parseId(uri!!)
    }

    companion object {
        fun setUpCategories(contentResolver: ContentResolver) {
            val integerIntegerPair = contentResolver
                .call(
                    TransactionProvider.DUAL_URI,
                    TransactionProvider.METHOD_SETUP_CATEGORIES,
                    null,
                    null
                )!!.getSerializable(TransactionProvider.KEY_RESULT) as Pair<Int, Int>?
            Timber.d("Set up %d categories", integerIntegerPair!!.first)
        }
    }
}