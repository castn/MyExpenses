package org.totschnig.myexpenses.compose.transactions

import android.content.Context
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.add
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Loupe
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.paging.compose.LazyPagingItems
import myiconpack.IcActionTemplateAdd
import org.totschnig.myexpenses.R
import org.totschnig.myexpenses.compose.MenuEntry
import org.totschnig.myexpenses.compose.MenuEntry.Companion.delete
import org.totschnig.myexpenses.compose.MenuEntry.Companion.edit
import org.totschnig.myexpenses.compose.MenuEntry.Companion.select
import org.totschnig.myexpenses.compose.SubMenuEntry
import org.totschnig.myexpenses.compose.UiText
import org.totschnig.myexpenses.model.CrStatus
import org.totschnig.myexpenses.model.PreDefinedPaymentMethod.Companion.translateIfPredefined
import org.totschnig.myexpenses.util.ICurrencyFormatter
import org.totschnig.myexpenses.util.crashreporting.CrashHandler.Companion.report
import org.totschnig.myexpenses.util.formatMoney
import org.totschnig.myexpenses.viewmodel.data.HeaderDataResult
import org.totschnig.myexpenses.viewmodel.data.Transaction2

/**
 * What the account page hands to the list of its transactions, while filters, selection and
 * transaction events keep being handled by the page
 */
class TransactionListContent(
    val lazyPagingItems: LazyPagingItems<Transaction2>,
    val headerData: HeaderDataResult,
    val selectionHandler: SelectionHandler?,
    val onEvent: TransactionEventHandler,
    val modificationAllowed: Boolean,
    val accountCount: Int,
    val isFiltered: Boolean,
    val futureCriterion: FutureCriterion,
)

enum class FutureCriterion {
    EndOfDay, Current
}

enum class TransactionEvent {
    ShowDetails,
    UnArchive,
    Delete,
    Edit,
    CreateTemplate,
    UnDelete,
    Select,
    Ungroup,
    Unlink,
    TransformToTransfer,
    AddFilterCategory,
    AddFilterPayee,
    AddFilterAmount,
    AddFilterMethod,
    AddFilterTag,
    AddFilterComment
}

interface TransactionEventHandler {
    operator fun invoke(event: TransactionEvent, transaction: Transaction2)
}

val mainScreenPadding
    @Composable get() = dimensionResource(id = R.dimen.padding_main_screen)

interface SelectionHandler {
    fun toggle(transaction: Transaction2)
    fun isSelected(transaction: Transaction2): Boolean
    fun select(transaction: Transaction2)
    val selectionCount: Int
    fun isSelectable(transaction: Transaction2): Boolean

    fun selectConditional(transaction: Transaction2) {
        if (isSelectable(transaction)) select(transaction)
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun transactionMenu(
    modificationAllowed: Boolean,
    accountCount: Int,
    context: Context,
    currencyFormatter: ICurrencyFormatter,
    transaction: Transaction2,
    onEvent: TransactionEventHandler,
) = buildList {
    add(
        MenuEntry(
            label = R.string.details,
            command = "DETAILS",
            icon = Icons.Filled.Loupe
        ) {
            onEvent(TransactionEvent.ShowDetails, transaction)
        })
    if (modificationAllowed) {
        if (transaction.isArchive) {
            add(
                MenuEntry(
                    label = R.string.menu_unpack,
                    command = "UNPACK_ARCHIVE",
                    icon = Icons.Filled.Unarchive
                ) {
                    onEvent(TransactionEvent.UnArchive, transaction)
                })
            add(delete("DELETE_ARCHIVE") {
                onEvent(TransactionEvent.Delete, transaction)
            })
        } else {
            if (!transaction.isTrade) {
                add(
                    MenuEntry(
                        label = R.string.menu_create_template_from_transaction,
                        command = "CREATE_TEMPLATE_FROM_TRANSACTION",
                        icon = IcActionTemplateAdd
                    ) { onEvent(TransactionEvent.CreateTemplate, transaction) }
                )
            }
            if (transaction.crStatus == CrStatus.VOID) {
                add(
                    MenuEntry(
                        label = R.string.menu_undelete_transaction,
                        command = "UNDELETE_TRANSACTION",
                        icon = Icons.Filled.RestoreFromTrash
                    ) {
                        onEvent(TransactionEvent.UnDelete, transaction)
                    })
            } else {
                add(edit("EDIT_TRANSACTION") {
                    onEvent(TransactionEvent.Edit, transaction)
                })
            }
            add(delete("DELETE_TRANSACTION") {
                onEvent(TransactionEvent.Delete, transaction)
            })
            add(select("SELECT_TRANSACTION") {
                onEvent(TransactionEvent.Select, transaction)
            })
            when {
                transaction.isSplit && !transaction.isPortfolio -> {
                    add(
                        MenuEntry(
                            label = R.string.menu_ungroup_split_transaction,
                            command = "UNGROUP_SPLIT",
                            icon = Icons.AutoMirrored.Filled.CallSplit
                        ) {
                            onEvent(TransactionEvent.Ungroup, transaction)
                        })
                }

                transaction.isTransfer -> {
                    add(
                        MenuEntry(
                            label = R.string.menu_unlink_transfer,
                            command = "UNLINK_TRANSFER",
                            icon = Icons.Filled.LinkOff
                        ) {
                            onEvent(TransactionEvent.Unlink, transaction)
                        })
                }

                else -> {
                    if (accountCount >= 2 && !transaction.isTrade) {
                        add(
                            MenuEntry(
                                label = R.string.menu_transform_to_transfer,
                                command = "TRANSFORM_TRANSFER",
                                icon = Icons.Filled.Link
                            ) {
                                onEvent(TransactionEvent.TransformToTransfer, transaction)
                            })
                    }
                }
            }
        }
    }
    if (!transaction.isTrade) {
        add(
            SubMenuEntry(
                label = R.string.filter,
                subMenu = buildList {
                    if (transaction.catId != null && !transaction.isSplit) {
                        if (transaction.categoryPath != null) {
                            add(
                                MenuEntry(
                                    label = UiText.StringValue(
                                        transaction.categoryPath
                                    ),
                                    command = "FILTER_FOR_CATEGORY"
                                ) {
                                    onEvent(TransactionEvent.AddFilterCategory, transaction)
                                })
                        } else {
                            report(
                                IllegalStateException(
                                    "Category path is null for ${transaction.id} / ${transaction.catId}"
                                )
                            )
                        }
                    }
                    if (transaction.party?.id != null) {
                        add(
                            MenuEntry(
                                label = UiText.StringValue(
                                    transaction.party.name
                                ),
                                command = "FILTER_FOR_PAYEE"
                            ) {
                                onEvent(TransactionEvent.AddFilterPayee, transaction)
                            }
                        )
                    }
                    if (transaction.methodId != null) {
                        val label =
                            transaction.methodLabel!!.translateIfPredefined(context)
                        add(
                            MenuEntry(
                                label = UiText.StringValue(
                                    label
                                ),
                                command = "FILTER_FOR_METHOD"
                            ) {
                                onEvent(TransactionEvent.AddFilterMethod, transaction)
                            }
                        )
                    }
                    if (transaction.tagList.isNotEmpty()) {
                        val label =
                            transaction.tagList.joinToString { it.label }
                        add(
                            MenuEntry(
                                label = UiText.StringValue(
                                    label
                                ),
                                command = "FILTER_FOR_METHOD"
                            ) {
                                onEvent(TransactionEvent.AddFilterTag, transaction)
                            }
                        )
                    }
                    add(
                        MenuEntry(
                            label = UiText.StringValue(
                                currencyFormatter.formatMoney(
                                    transaction.displayAmount
                                )
                            ),
                            command = "FILTER_FOR_AMOUNT"
                        ) {
                            onEvent(TransactionEvent.AddFilterAmount, transaction)
                        }
                    )
                    if (!transaction.comment.isNullOrEmpty()) {
                        add(
                            MenuEntry(
                                label = UiText.StringValue(
                                    transaction.comment
                                ),
                                command = "FILTER_FOR_AMOUNT"
                            ) {
                                onEvent(TransactionEvent.AddFilterComment, transaction)
                            }
                        )
                    }
                },
                icon = Icons.Filled.Search
            )
        )
    }
}
