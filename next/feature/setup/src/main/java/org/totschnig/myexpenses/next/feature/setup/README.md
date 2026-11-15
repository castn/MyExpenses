# Setup

The screens of the guided setup after the first start. The logic is in `:next:data:setup` (see its
README): which steps there are, which payees come first, how much of the money has a category,
time estimates, progress.

## Pages

`SetupFlow` is the single entry, with its own back stack (`SetupKey`):

| Page | What it shows |
| --- | --- |
| `Start` | what the setup brings, the steps with what they take (`GuideStepRow`), "Get started" or "Go on", "Skip setup" closes it for good |
| `Income` | the regular incomes to confirm and the choice of the salary the shell hands in (`incomes`), finish or skip; only if incomes were found |
| `Cash` | how cash is kept, on one card (`CashDecision`) with the bar "Later" / "Next" (`SetupCashPage`); unless there is a cash account |
| `Categories` | `GuideProgressHeader` with the share of the money with a category, a mark at 80 % and the time left; first the backlog question (`Banner`), then one payee after the other (`DecisionCard`) with the bar "Later" / "Next" below, at the target "Next" or "Go on" |
| `Transactions` | the debits without category of one payee, or the cash withdrawals without category (`SetupCash.KEY`), through the `FixedTransactions` of the shell (`SetupTransactions`); it leaves once they all have a category |
| `Differs` | the debits without category of one payee with checkboxes ("Different"), to give those that belong together a category without a rule; it leaves once they all have one |
| `Automatic` | how many of the recent debits now get their category without asking |
| `Contracts` | the suggestions of contracts the shell hands in (`contracts`), finish or skip; `Income` and `Contracts` share `SetupSectionPage` |
| `Done` | back to the overview; the setup is closed if no step is left |

A step that is over leaves the back stack, so that back returns to the overview of the steps.

## A payee

Nothing on the card decides: the user chooses, then confirms with "Next". The buttons stay in their
places, so that a tap does what it did on the card before (`PayeeDecision`, `PayeeCardActions`).

- At the top, once something was decided, "Last: REWE → Groceries" with "Change"
  (`LastDecisionRow`, `CategoriesStep.last`): it takes back the last decision of the visit
  (`SetupRepository.takeBack`) and shows its card first again, as it was answered. Pressed again,
  it goes further back. A new card slides in, so that the change is seen.
- The card shows the payee, the money spent there without category and since when, then "What
  applies?" (`SegmentedChoice` of `PayeeAnswer`): one category, different ("Unterschiedlich") or
  don't know ("Weiß ich nicht"); the part of the answer below changes with an animation.
- For one category a field opens the category picker, which only fills it in. A certain suggestion
  (`SetupSuggestion.isCertain`) is filled in with the hint "Suggestion"; an uncertain one is only
  offered as a chip that fills it in; without one the field is empty (variant C), so that the
  quick way is there only where the suggestion is reliable. "Also for later transactions" adds a
  rule ("Immer so machen"), on at first.
- Below, its last three debits with the purposes from the bank (`EntryPreview`), which tell e.g.
  the merchant behind a direct debit; "Show all 7 transactions" opens them with their details.
  They come last, so that their length moves nothing above.
- A bar at the bottom of the page, outside the card: "Later" puts the payee off until the others
  are done, "Next" confirms the answer. "Different" opens the page of its debits, "Don't know"
  marks the payee as unclear (`CategoryDecisions.unclear`): its money no longer counts and nothing
  asks about it again.
- "Next" is never disabled, since a disabled button takes no tap. Tapped while something is
  missing, e.g. the category, it vibrates and the field lights up (`Highlighted`), scrolled into
  view, with an error below it that screen readers read out (`CardInput.missingTaps`); on the cash
  card the field higher up lights up first.

## Cash

Cash withdrawals are not shown with their payee, nor among the payees, but in a step of their own
(`SetupCashPage`), on one card (`CashDecision`, `CashCard`, `SetupViewModel.cash`): the money
taken, about how much a month and since when. In the same way as for a payee, the user chooses with
segments to keep them as spending, chosen at first since it needs nothing more of the user, or in a
new cash account in the app, typing what it holds now; each option says in a sentence what it means
and when it suits, and what it brings and costs (`ProsAndCons`), e.g. that every cash payment is
then entered by hand. The user confirms
with "Next" in the same bar as on the categories step; the withdrawals so far get the category on
the card either way, filled in or offered as for a payee ("Bargeldabhebung"). Without a way to
create a cash account only the category is asked (`CashActions`). Below, as on the card of a
payee, the last three withdrawals without category with their purposes, and "Show all", with the
title "Recognised as withdrawals, still without category" above and a line below that a wrong one
can be changed later in its details without touching the choice here (`TitledPreview`); they show
what was taken for cash, since it is told only by the booking text of the bank.

Without withdrawals (`CashCard.cash` is null) the card asks only "Bargeldkonto anlegen" or "Kein
Bargeldkonto", since they may be on an account not synchronized yet. "Next" ends the step, "Later"
leaves it open; the next step is found by the order of the steps, since the cash step is gone once
there is a cash account.

## State

`SetupViewModel` implements `SetupActions`, `PayeeCardActions`, `CashActions` and
`SetupCardActions`. `setupOverview` and `categoriesStep` are pure functions of the repository's
flows and the visit:

- Payees decided on in this visit are hidden at once and their money counted in, since the ledger
  knows their categories only a moment later.
- The visit (`SetupVisit`: decided, unclear and put off payees, going on after the target, the
  payee gone back to, the last decision), what is chosen on the card and not confirmed
  (`PayeeDraft`, `CashDraft`), the decisions to go back to, "always" and the card waiting for the
  category picker are in the `SavedStateHandle`, so that the picker can return to a new process.
  Values with a flow are set to null rather than removed, which would detach the flow.
- Decisions are written and taken back one after the other (a `Mutex`), so that going back right
  after a decision finds it.
- The time of a decision runs from `cardShown` to "Next" and goes to `SetupStore.recordDecision`
  (`Pace`); a payee gone back to does not count twice. `clock` is a parameter for tests.

## On the overview

`SetupCard` shows what `SetupViewModel.offer` says: until the setup was opened the big
`ActionCard` with "Skip setup", while the overview shows nothing else (`takesOverOverview`); then
an `InviteCard` with the steps left, the time and a ring of the steps done above budgets and
balance. Its close button puts it away (`SetupCardActions.dismissCard`) or, after the longest
pause, asks whether to stop reminding (`ConfirmDialog`). Opening the setup marks it as opened
(`SetupCardActions.opened`). The shell adds "Resume setup", "Restart setup" and "Cash" to the insights
settings (`SetupSettings`). "Cash" tells how cash is kept now (`cashChoiceText`) and opens
`CashSettingsPage` (`CashSettingsViewModel`): the same choice as in the cash step, applied with
"Apply" to future withdrawals only. The cash card says that it can be changed there.
