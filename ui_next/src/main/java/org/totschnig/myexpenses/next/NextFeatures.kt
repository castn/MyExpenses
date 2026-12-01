package org.totschnig.myexpenses.next

import androidx.compose.runtime.ProvidedValue
import org.totschnig.myexpenses.activity.BaseActivity
import org.totschnig.myexpenses.next.analysis.AnalysisFeature
import org.totschnig.myexpenses.next.attachments.AttachmentsFeature
import org.totschnig.myexpenses.next.balance.BalanceFeature
import org.totschnig.myexpenses.next.budgets.BudgetsFeature
import org.totschnig.myexpenses.next.categories.CategoriesFeature
import org.totschnig.myexpenses.next.categories.CategorySettings
import org.totschnig.myexpenses.next.contracts.ContractsFeature
import org.totschnig.myexpenses.next.debts.DebtsFeature
import org.totschnig.myexpenses.next.groups.GroupsFeature
import org.totschnig.myexpenses.next.guidance.GuidanceFeature
import org.totschnig.myexpenses.next.guidance.HintSettings
import org.totschnig.myexpenses.next.merchants.MerchantSettings
import org.totschnig.myexpenses.next.merchants.MerchantsFeature
import org.totschnig.myexpenses.next.receipts.ReceiptSettings
import org.totschnig.myexpenses.next.receipts.ReceiptsFeature
import org.totschnig.myexpenses.next.settings.AreaSettings
import org.totschnig.myexpenses.next.settings.InsightSetting
import org.totschnig.myexpenses.next.settings.NextSettings
import org.totschnig.myexpenses.next.setup.SetupFeature
import org.totschnig.myexpenses.next.setup.SetupSettings
import org.totschnig.myexpenses.next.tags.TagSettings
import org.totschnig.myexpenses.next.tags.TagsFeature
import org.totschnig.myexpenses.next.tips.SavingTipsFeature
import org.totschnig.myexpenses.next.transactions.TransactionsFeature

/**
 * The features of the new UI, the only place that lists them. A feature needs the features it is
 * given here, so they come first; [all] is the order in which the shell shows their parts, e.g. the
 * sections of the details and the tabs. Each area adds its entry here, see [NextFeature].
 */
class NextFeatures(activity: BaseActivity, data: NextData = NextData.of(activity)) {
    val merchants = MerchantsFeature(activity, data)
    val contracts = ContractsFeature(activity, data)
    val balance = BalanceFeature(activity, data, contracts)
    val categories = CategoriesFeature(activity, data)
    val tags = TagsFeature(activity, data)
    val attachments = AttachmentsFeature(activity, data)
    val debts = DebtsFeature(activity, data)
    val groups = GroupsFeature(activity, data)
    val transactions =
        TransactionsFeature(activity, data, attachments::attach) { tagIds, onChange ->
            tags.TagField(tagIds, onChange)
        }
    val budgets = BudgetsFeature(activity, data)
    val guidance =
        GuidanceFeature(activity, data, { categories.isAsking() }, explained = NextKey.Analysis)
    val savingTips = SavingTipsFeature(activity, data, contracts, tags) { guidance.PendingTips(it) }
    val analysis = AnalysisFeature(activity, data, guidance) { tagId, label, navigation ->
        groups.TripCard(tagId, label, navigation)
    }
    val receipts = ReceiptsFeature(activity, data) { contracts.isContractPayment(it) }
    val setup = SetupFeature(
        activity,
        data,
        contracts = { contracts.Suggestions() },
        incomes = { contracts.Incomes() }
    )

    val all: List<NextFeature> = listOf(
        setup,
        categories,
        tags,
        contracts,
        budgets,
        receipts,
        attachments,
        debts,
        groups,
        guidance,
        merchants,
        balance,
        analysis,
        savingTips
    )

    companion object {
        /** What the areas provide to all screens of the new UI, also outside of the main screen, see [NextTheme] */
        val locals: Array<ProvidedValue<*>> get() = arrayOf(
            CategoriesFeature.picker,
            ReceiptsFeature.editor
        )

        /** The settings of the areas, in the order they are listed in their groups, see [NextSettings] */
        val settings: List<AreaSettings.Factory> get() =
            listOf(
                SetupSettings,
                CategorySettings,
                TagSettings,
                HintSettings,
                MerchantSettings,
                ReceiptSettings
            )

        /**
         * The settings only ui_next has: the consent, then those of the areas in the order of
         * [settings], see [org.totschnig.myexpenses.next.settings.SettingsCatalog]
         */
        val insightSettings: List<InsightSetting> get() =
            listOf(InsightSetting.CONSENT) + settings.flatMap { it.settings }
    }
}
