# Groups

Expenses shared with others, e.g. a holiday with friends: who paid what, who owes whom, and the
debts with the others once the group is settled. Only the user keeps a group; the others need no
app and get a summary as text. The screens are in `:next:feature:groups`.

![groups](groups.puml)

## Model

`ExpenseGroup` (`Groups.kt`) has its members, the user first, its expenses in one currency, the
category and tag its settlement books, and the `GroupSettlement` once it is settled. A
`GroupExpense` was paid by one member and is shared by a `ShareSplit`: equally, by shares or by
fixed amounts. An expense the user paid can point to the transaction that paid it.

Groups are stored as JSON in the data store (`GroupStore`), which is part of the backup (rule
`data-backup`), not in the database of the app, so the schema stays as it is. A group that cannot
be read, e.g. of a later version, is kept as it was.

## Who owes whom

`GroupBalances.kt`, pure functions with tests:

- `shares`: the share of each member in an expense, rounded down, the cents left over to the
  largest remainders
- `balances`: what each member paid and what their shares add up to
- `settlementPlan`: who pays whom, the one who owes most pays the one who is owed most, so there
  are few transfers
- `openWithMe`: what is left of the plan between the user and each member

## Settling

`GroupSettling` makes a debt (`:next:data:debts`) with each member something is open with, in the
currency of the group, with the payee the user picks, e.g. as the bank shows them, and for another
currency its value in the home currency, suggested from the transactions of the user that paid
expenses. The group is locked then. It can be opened again, deleting its debts, as long as nothing
was paid.

From then on the debts do the rest: a transfer from the bank or a payment in the cash account is
linked to its debt in the details of the transaction. `settlementStates` reads the debts and their
payments for each member: open, partly paid, settled, or forgiven if the user closes the debt with
something left.

## Booking

So that only the share of the user counts as spending, the payments of the debts get the category
and tag of the group (`dueBookings`, a pure planner, applied by `GroupRepository.appliedBookings`
through `GroupBookings` of the shell, collected by `NextData.applyAutomaticDecisions`). A payment
gets them once (`GroupSettlement.booked`), so a change by the user afterwards stays. The analyses
already net a credit in a category of expenses against the debits, e.g. 600 € paid for the flat
and 300 € paid back by a friend count as 300 € spent.
