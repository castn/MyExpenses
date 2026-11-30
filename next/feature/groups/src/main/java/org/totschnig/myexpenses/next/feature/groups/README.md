# Groups

The screens of expenses shared with others. The rules are in `:next:data:groups`, see its
[README](../../../../../../../../../../data/groups/src/main/java/org/totschnig/myexpenses/next/data/groups/README.md).

## Pages

`GroupsFlow`, opened by the shell from the card on the overview (`GroupOverviewCard`), from the
menu item "Shared expenses", from the details of a transaction and from a trip, with its own back
stack (`GroupKey`); `GroupStart` says where it starts:

- the list, open groups first, then settled ones
- a group (`GroupDetailPage`): total, share of the user and what they paid; while open who pays
  whom, the balances and the expenses, which can be added and changed, and settling; once settled
  what is open with each member, the debt behind it and forgiving what is left. The menu shares a
  summary as text, reopens or deletes the group.
- the form of a group (`GroupFormPage`): name, currency while it has no expenses, the others by
  name, the category and tag of the settlement. A member with an expense cannot be removed.
- the form of an expense (`ExpenseFormPage`): what for, amount, day, who paid, the transaction of
  the user that paid it (picked from the debits of the last months, `expenseCandidates`), and how
  it is shared
- settling (`SettlePage`): the payee for each member something is open with, and the value in the
  home currency for a group in another currency

`GroupsViewModel` holds the pages; what can be done is split into `GroupActions`,
`ExpenseActions` and `SettleActions`. The drafts live in the `SavedStateHandle`.

## Elsewhere

- in the details of a transaction: `GroupSection` shows the group of an expense it paid and the
  share of the user; `GroupChip` shares a debit with an open group, which opens the form of an
  expense with its amount and day
- in the evaluation of a trip: `TripGroupCard` shows the group with the tag of the trip, or starts
  a new one with its name and tag
