# Depots und Wertpapiergeschäfte

Anforderungen an Depots, an Geschäfte mit Wertpapieren, Kryptowährungen und Rohstoffen, an ihren Import aus einer Datei und an den Wert eines Depots. Ein Depot beantwortet „Was besitze ich an Anlagen, und was ist es wert?“.

Pfadangaben unter **Quelle** sind abgekürzt:

- `main:` steht für `myExpenses/src/main/java/org/totschnig/myexpenses/`
- `test:` steht für `myExpenses/src/test/java/org/totschnig/myexpenses/`
- `next:` steht für `next/`, z. B. `next:data/portfolio/…` für `next/data/portfolio/src/main/java/org/totschnig/myexpenses/next/data/portfolio/…`
- `shell:` steht für `ui_next/src/main/java/org/totschnig/myexpenses/next/`

Begriffe:

- **Depot** (im Code „portfolio“): ein Konto, das Anlagen und Geld für Anlagen zusammenfasst. Es hat selbst keine Buchungen mit Wirkung, sondern Unterkonten.
- **Anlage** (im Code „asset“ oder „commodity“): ein Wertpapier, eine Kryptowährung oder ein Rohstoff. Die App führt eine Anlage wie eine eigene Währung mit Code, Bezeichnung und Nachkommastellen (siehe [prices.md](prices.md), PRC-001).
- **Bestand**: wie viel einer Anlage ein Depot hält, als Saldo des Unterkontos dieser Anlage.
- **Geld des Depots**: der Saldo des Unterkontos für Geld, in der Währung des Depots.
- **Geschäft** (im Code „trade“): Kauf, Verkauf, Einzahlung, Auszahlung oder Übertrag einer Anlage in ein anderes Depot. Gespeichert wird es als Splitbuchung im Depot mit dem Betrag 0, deren Teile Umbuchungen in die Unterkonten sind.
- **Wert** (im Code „principal“): Menge mal Kurs, in der Währung des Depots.
- **Herkunft des Geldes** (im Code „funding“): woher das Geld für einen Kauf kommt oder wohin es nach einem Verkauf geht: das Geld des Depots, ein anderes Konto der App oder außerhalb der App.

Die Angaben stammen aus dem Code des Forks vom 15.11.2026 (develop 8b8bcfd052) und vor allem aus den Tests, die das Verhalten festhalten (`test:viewmodel/TradeSaveTest.kt`, `TradeLoadTest.kt`, `PortfolioValuationTest.kt`, `ImportTradesParseTest.kt`, Testdaten in `BaseTradeTest.kt`). Stellen, die die Tests mit „Looks like a bug“ markieren, stehen unter **Anmerkungen** mit ⚠️ und gesammelt in [Mögliche Fehler](#mögliche-fehler). Das Erfassungsformular ist schon in der neuen Oberfläche gebaut (`next:feature/portfolio`, `next:data/portfolio`), Depot einrichten und Import sind noch Dialoge in `:myExpenses`.

Nach Paket W1 bleibt der Kontotyp „Investitionen“ bestehen, ohne die Funktionen dieser Datei. Die Tabellen und Spalten für Geschäfte, Kurse und Anlagen bleiben unverändert in der Datenbank.

---

## Depots

### TRD-001 – Depot anlegen und ändern

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer mit Wertpapieren möchte ich ein Depot anlegen, damit ich Käufe und Verkäufe getrennt von meinen Girokonten führen kann.

**Akzeptanzkriterien:**
- [ ] Ein Depot hat eine Bezeichnung (Pflicht), eine Währung (Vorgabe: Hauptwährung), einen Kontotyp (Vorgabe: Investitionen) und eine Farbe.
- [ ] Bei einer Währung, die nicht die Hauptwährung ist, braucht das Depot einen festen Kurs größer 0 oder die Wahl „tagesaktueller Kurs“. Vorgabe für den festen Kurs ist 1.
- [ ] Mit tagesaktuellem Kurs speichert eine Änderung den eingegebenen festen Kurs nicht. Der zuletzt gespeicherte bleibt stehen.
- [ ] Ein neues Depot wird sofort ausgewählt.
- [ ] Das erste Depot ist frei. Für jedes weitere braucht der Nutzer die Lizenz „Professional“, ohne Testzeitraum.
- [ ] Beim Ändern listet der Dialog die Unterkonten der Anlagen, jedes lässt sich löschen (Folgen siehe TRD-010).

**Quelle:** `main:compose/accounts/PortfolioSetupDialog.kt`; `main:viewmodel/MainViewModel.kt` (`canCreatePortfolio`); `main:model/ContribFeature.kt` (`PORTFOLIO`); Tests `test:viewmodel/PortfolioValuationTest.kt` (`createdPortfolioIsSelectedAndAContainer`, `createdPortfolioInForeignCurrencyStoresTheRate`, `updatingAPortfolioStoresARateUnlessItIsDynamic`)
**Abhängigkeiten:** keine
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Kein Test für den Dialog selbst.

### TRD-002 – Unterkonten eines Depots

**Status:** beobachtet
**Priorität:** muss

**Beschreibung:**
Als Nutzer möchte ich, dass das Depot Bestand und Geld getrennt führt, ohne dass ich dafür Konten anlegen muss.

**Akzeptanzkriterien:**
- [ ] Das erste Geschäft mit einer Anlage legt ein Unterkonto für sie an: Bezeichnung der Anlage, Währung = Code der Anlage, Kontotyp Investitionen, tagesaktueller Kurs.
- [ ] Das erste Geschäft, das Geld des Depots bewegt, legt ein Unterkonto für Geld an: Währung des Depots, Kontotyp Bargeld, fester Kurs.
- [ ] Je Depot gibt es höchstens ein Unterkonto je Anlage und eines für Geld. Spätere Geschäfte verwenden sie wieder. Zwei Depots teilen keine Unterkonten.
- [ ] Die Kontoliste zeigt das Depot mit seinen Unterkonten darunter.
- [ ] Kurze Kontolisten (z. B. zur Auswahl eines Kontos) lassen Depots und Unterkonten weg, außer der Aufrufer fragt ausdrücklich nach Depots.

**Quelle:** `main:db2/TradeSaver.kt`; `main:viewmodel/MainViewModel.kt` (`accountsMinimal`); Tests `test:viewmodel/TradeSaveTest.kt` (`subAccountsAreCreatedWithTheirRoles`, `subAccountsAreReusedAcrossSavesAndOnePerAsset`, `portfoliosDoNotShareSubAccounts`), `test:viewmodel/PortfolioValuationTest.kt` (`accountListNestsAndValuesAPortfolio`, `minimalListHidesPortfoliosAndSubAccountsUnlessAsked`)
**Abhängigkeiten:** TRD-001
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Bei Finanzierung von außen oder aus einem Konto entsteht kein Unterkonto für Geld.

---

## Geschäfte

### TRD-003 – Kauf und Verkauf

**Status:** beobachtet
**Priorität:** muss

**Beschreibung:**
Als Nutzer möchte ich Käufe und Verkäufe einer Anlage erfassen, damit Bestand und Geld des Depots stimmen.

**Akzeptanzkriterien:**
- [ ] Ein Kauf erhöht den Bestand um die Menge und verringert das Geld um den Wert plus Kosten. Beispiel: 10 Stück zu 150,00, Kosten 10,00 → Bestand +10, Geld −1.510,00.
- [ ] Ein Verkauf verringert den Bestand um die Menge und erhöht das Geld um den Wert minus Kosten.
- [ ] Das Depot selbst bleibt bei 0: Das Geschäft ist eine Splitbuchung mit dem Betrag 0, ihre Teile sind der Wert (Umbuchung ins Unterkonto der Anlage), das Geld (Umbuchung ins Unterkonto für Geld oder ins Konto der Herkunft) und je Kostenposition ein Teil ohne Gegenkonto.
- [ ] Ein Verkauf von mehr als dem Bestand wird gespeichert, der Bestand wird negativ. Das Formular weist nur darauf hin (TRD-012).
- [ ] Das Geld des Depots darf negativ werden.
- [ ] Mehrere Geschäfte lassen sich auf einmal speichern, mit Fortschritt je Geschäft.

**Quelle:** `main:db2/TradeSaver.kt`; `main:viewmodel/data/TradeIntent.kt`; Tests `test:viewmodel/TradeSaveTest.kt` (`buyMovesCashIntoTheAssetAccount`, `sellMovesTheAssetBackIntoCashMinusTheFee`, `sellingMoreThanIsHeldGoesNegative`, `cashMayGoNegativeWhenBuying`, `saveTradesReportsProgressPerIntent`)
**Abhängigkeiten:** TRD-002
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt.

### TRD-004 – Herkunft des Geldes

**Status:** beobachtet
**Priorität:** muss

**Beschreibung:**
Als Nutzer möchte ich angeben, woher das Geld für einen Kauf kommt, damit auch das bezahlende Konto stimmt und eine importierte Abbuchung nicht doppelt zählt.

**Akzeptanzkriterien:**
- [ ] Zur Wahl stehen: Geld des Depots, ein Konto der App oder außerhalb der App.
- [ ] Außerhalb der App bewegt nur den Bestand. Kein Unterkonto für Geld wird angelegt oder verändert.
- [ ] Ein Konto der App wird als Gegenkonto einer Umbuchung belastet bzw. erhält das Geld.
- [ ] Eine vorhandene Buchung dieses Kontos lässt sich als Gegenseite verknüpfen, z. B. die Abbuchung aus dem Bankimport. Sie wird dann zur Umbuchung ins Depot, und das Konto wird nicht ein zweites Mal belastet.
- [ ] Gibt es die zu verknüpfende Buchung nicht mehr, wird das Geschäft ohne Verknüpfung gespeichert. Das Konto wird dann nicht belastet.
- [ ] Das Formular bietet zum Verknüpfen Buchungen des gewählten Kontos mit gleichem Betrag am gleichen Tag an, für einen Kauf Ausgaben, für einen Verkauf Einnahmen. Gibt es genau eine, wird sie sofort verknüpft und bleibt es, solange sie passt. Der Nutzer kann die Verknüpfung lösen.

**Quelle:** `main:db2/TradeSaver.kt`; `next:data/portfolio/MatchQuery.kt`, `TradeDraft.kt` (`matchQuery`, `linkAfter`); Tests `test:viewmodel/TradeSaveTest.kt` (`externalFundingTouchesNoCashAccount`, `accountFundingMovesThePeerAccount`, `linkedTransactionBecomesTheFundingLeg`, `linkedTransactionThatIsGoneLeavesTheFundingLegUnlinked`), `next/data/portfolio/src/test/…/TradeDraftTest.kt` (`matchingLooksForMoneyOutOfTheFundingAccountForABuy`, `theOnlyMatchIsLinkedAndALinkedOneStaysWhileItMatches`), `next/feature/portfolio/src/test/…/TradeEditViewModelTest.kt` (`theOnlyMatchOfTheFundingAccountIsLinkedAndCanBeUnlinked`)
**Abhängigkeiten:** TRD-003
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Dass eine verschwundene Buchung still zu „keine Belastung“ führt, ist pragmatisch, aber nicht angekündigt.

### TRD-005 – Ein- und Auszahlung

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich Geld in ein Depot einzahlen und daraus abheben.

**Akzeptanzkriterien:**
- [ ] Eine Einzahlung erhöht das Geld des Depots um den Betrag, eine Auszahlung verringert es. Kosten gehen zusätzlich ab.
- [ ] Das Geld kommt von außerhalb der App oder aus einem Konto der App, nie aus dem Depot selbst. Der Versuch ist ein Fehler.
- [ ] Bei Ein- und Auszahlung entsteht kein Unterkonto für eine Anlage.
- [ ] Wird das Geschäft wieder gelesen, ist die Anlage die Währung des Depots und der Kurs 1.

**Quelle:** `main:db2/TradeSaver.kt`; `main:viewmodel/data/TradeIntent.kt`; Tests `test:viewmodel/TradeSaveTest.kt` (`depositAddsTheQuantityToCash`, `withdrawalTakesTheQuantityFromCash`, `depositFromAccountMovesThePeerAccount`, `cashMovementCanNotBeFundedFromThePortfolio`, `cashMovementStoresAPriceOfTheCurrencyInItself`), `test:viewmodel/TradeLoadTest.kt` (`depositIsReadBackWithAPriceOfOne`, `withdrawalFromAccountHasTheAccountAsPeer`)
**Abhängigkeiten:** TRD-004
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Eine Einzahlung speichert einen Kurs der Währung in sich selbst (z. B. EUR in EUR = 1).

### TRD-006 – Kosten eines Geschäfts

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich Gebühren und Steuern eines Geschäfts mit Kategorie erfassen, damit sie in meinen Auswertungen als Ausgaben erscheinen.

**Akzeptanzkriterien:**
- [ ] Ein Geschäft hat beliebig viele Kostenpositionen, jede mit Betrag und optionaler Kategorie. Die Kosten sind die Summe der Positionen.
- [ ] Positionen mit Betrag 0 werden nicht gespeichert. Die Herkunft des Geldes trägt nur die übrigen Kosten.
- [ ] Die Kategorien der Kosten des zuletzt gespeicherten Geschäfts werden gemerkt und füllen die Kosten eines neuen Geschäfts vor. Ein Geschäft ohne Kategorien leert die Erinnerung. Gelöschte Kategorien fallen dabei weg.
- [ ] Ein Übertrag hat keine Kosten und ändert die gemerkten Kategorien nicht.

**Quelle:** `main:db2/TradeSaver.kt` (`saveTrades`, `loadLastFeeCategories`); `main:preference/PrefKey.kt` (`LAST_TRADE_FEE_CATEGORIES`); Tests `test:viewmodel/TradeSaveTest.kt` (`feeIsTheSumOfTheCostLegs`, `feeConstructorDropsAFeeOfZero`, `costLegOfZeroIsNotSavedButFundingUsesTheRest`, `categoriesOfTheLastTradeAreRemembered`, `saveReturnsTheFeeCategoriesOfTheLastTrade`, `transfersReturnNoFeeCategories`, `rememberedFeeCategoriesAreLoadedWithTheirPath`), `TradeDraftTest.kt` (`costsAreAddedChangedAndRemoved`)
**Abhängigkeiten:** TRD-003
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Beim Lesen gilt ein Geschäft ohne Kostenposition als „keine Kosten“, nicht als Kosten 0.

### TRD-007 – Kurs aus einem Geschäft

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich, dass der Kurs eines Kaufs oder Verkaufs als Kurs der Anlage für diesen Tag gilt, damit der Wert des Depots ohne Download stimmt.

**Akzeptanzkriterien:**
- [ ] Ein Geschäft mit Kurs größer 0 speichert ihn als Kurs „von Hand“ des Tages, gegenüber der Währung des Depots.
- [ ] Ein zweites Geschäft am selben Tag ersetzt den Kurs. Beim Import gewinnt die spätere Zeile.
- [ ] Ein Geschäft ohne Kurs (0) speichert keinen.
- [ ] Ist die Währung des Depots die Hauptwährung, erhält der Teil des Bestands einen Gegenwert aus diesem Kurs. Bei anderer Währung bleibt er ohne Gegenwert.
- [ ] Beim Lesen wird der Kurs aus Wert ÷ Menge berechnet (8 Nachkommastellen), nicht aus den gespeicherten Kursen gelesen.

**Quelle:** `main:db2/TradeSaver.kt`; `main:db2/RepositoryTransaction.kt` (`loadTrade`); Tests `test:viewmodel/TradeSaveTest.kt` (`tradeStoresThePriceAsUserPriceOfTheDay`, `secondTradeOfTheDayReplacesThePrice`, `tradeWithoutAPriceStoresNone`, `priceIsStoredAgainstThePortfolioCurrency`, `priceGivesTheAssetLegItsEquivalentAmount`, `priceAgainstAForeignPortfolioGivesNoEquivalentAmount`), `test:viewmodel/TradeLoadTest.kt` (`priceIsCalculatedFromThePrincipalNotReadFromThePrices`), `test:viewmodel/ImportTradesParseTest.kt` (`laterPriceOfTheSameDayInAFileWins`)
**Abhängigkeiten:** TRD-003, PRC-004
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Ein Kurs von 33,34 bei 3 Stück für 100,00 wird als 33,33333333 wieder gelesen.

### TRD-008 – Übertrag zwischen Depots

**Status:** beobachtet
**Priorität:** kann

**Beschreibung:**
Als Nutzer möchte ich Anlagen von einem Depot in ein anderes übertragen, z. B. bei einem Wechsel der Bank.

**Akzeptanzkriterien:**
- [ ] Ein Übertrag verringert den Bestand im abgebenden Depot und erhöht ihn im empfangenden. Geld bewegt sich nicht, im Ziel entsteht kein Unterkonto für Geld.
- [ ] Ein Übertrag hat keine Kosten. Eingegebene Kosten werden verworfen.
- [ ] Er erscheint in beiden Depots, im abgebenden als ausgehender, im empfangenden als eingehender Übertrag, jeweils mit dem anderen Depot als Gegenseite.
- [ ] Der Kurs wird nur für das Depot gespeichert, in dem der Übertrag erfasst wird.
- [ ] Ohne Zieldepot wird nichts gespeichert, auch kein Unterkonto und kein Kurs.

**Quelle:** `main:db2/TradeSaver.kt`; Tests `test:viewmodel/TradeSaveTest.kt` (`transferMovesThePositionAndNoCash`, `transferWithoutPeerIsDroppedSilently`, `transferDropsItsCosts`, `transferStoresThePriceOnlyForTheCurrentPortfolio`, `transferToAPortfolioInAnotherCurrencyDoesNotConvertTheValuation`), `test:viewmodel/TradeLoadTest.kt` (`transferIsReadBackFromBothSides`)
**Abhängigkeiten:** TRD-003
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Zwischen Depots verschiedener Währung wird nicht umgerechnet: 1.500 EUR kommen als 1.500 USD an. ⚠️ Ohne Zieldepot wird still nichts gespeichert, ohne Meldung.

### TRD-009 – Geschäft ändern

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich ein erfasstes Geschäft korrigieren.

**Akzeptanzkriterien:**
- [ ] Die Buchung des Geschäfts bleibt erhalten, ihre Teile werden ersetzt. Bestand, Geld und Gegenkonten stimmen danach, als wäre nur die neue Fassung gespeichert worden.
- [ ] Die Art bleibt in ihrer Gruppe: Ein Kauf kann zum Verkauf werden und umgekehrt, eine Einzahlung zur Auszahlung, ein Übertrag bleibt ein Übertrag mit seinem anderen Depot und seiner Richtung.
- [ ] Ein Wechsel der Herkunft des Geldes stellt das vorherige Konto wieder her. Ein Wechsel der Anlage verschiebt den Bestand.
- [ ] Ein Wechsel des Datums speichert den Kurs am neuen Tag.
- [ ] Geöffnet wird ein Geschäft aus der Liste des Depots oder aus den Details seiner Buchung. Ist es inzwischen gelöscht, sagt das Formular das.

**Quelle:** `main:db2/TradeSaver.kt`; `next:data/portfolio/TradeDraft.kt` (`withKind`); `next:feature/portfolio/TradeEditViewModel.kt`; Tests `test:viewmodel/TradeSaveTest.kt` (`editKeepsTheParentAndReplacesTheLegs`, `editChangingTheFundingRestoresTheCash`, `editChangingTheAssetMovesThePosition`, `editChangingTheDateLeavesThePriceOfTheOldDate`), `TradeDraftTest.kt` (`changedTradeKeepsItsGroupOfKinds`, `transferKeepsItsDirectionWhenChosenAgain`), `TradeEditViewModelTest.kt` (`editShowsTheTradeAndCountsWhatItSoldAsAvailable`, `editOfATradeThatIsGoneShowsSo`)
**Abhängigkeiten:** TRD-003
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Der Kurs, den die alte Fassung am alten Tag gespeichert hat, bleibt stehen.

### TRD-010 – Geschäft, Depot oder Unterkonto löschen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich Geschäfte und Depots löschen, ohne dass falsche Salden zurückbleiben.

**Akzeptanzkriterien:**
- [ ] Ein gelöschtes Geschäft nimmt seine Wirkung auf Bestand, Geld und Gegenkonto zurück. Unterkonten und gespeicherte Kurse bleiben.
- [ ] Ein gelöschter Übertrag verschwindet auf beiden Seiten, wenn er über die App gelöscht wird (die App sucht die andere Seite).
- [ ] Ein gelöschtes Depot nimmt seine Unterkonten und Geschäfte mit. Die Seite eines Gegenkontos bleibt als normale Buchung ohne Umbuchung stehen, sein Saldo ändert sich nicht. Kurse bleiben.
- [ ] Wird das Konto gelöscht, aus dem ein Geschäft bezahlt wurde, bleibt das Geschäft ohne Gegenseite.
- [ ] Vor dem Löschen fragt die App nach.

**Quelle:** `main:db2/RepositoryTransaction.kt` (`deleteTransaction`); `main:viewmodel/ContentResolvingAndroidViewModel.kt` (`deleteTransactions`); `shell:MainActivity.kt` (`delete`); Tests `test:viewmodel/TradeLoadTest.kt` (`deletingATradeRevertsThePositionAndKeepsThePrice`, `deletingAnAccountFundedTradeRevertsThePeerAccount`, `deletingATransferThroughTheViewModelDeletesBothSides`, `deletingOneSideOfATransferInTheRepositoryLeavesTheOtherSide`, `deletingThePortfolioTakesTheSubAccountsAndKeepsThePeerAccountsLeg`, `deletingTheFundingAccountLeavesATradeWithoutPeer`, `deletingTheAssetAccountTurnsTheBuyIntoAWithdrawal`)
**Abhängigkeiten:** TRD-003
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Wird das Unterkonto einer Anlage gelöscht (möglich im Dialog von TRD-001), liest die App einen Kauf danach als Auszahlung, weil nur der Teil mit dem Geld übrig ist.

---

## Anzeigen und Erfassen

### TRD-011 – Geschäfte eines Depots anzeigen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich die Geschäfte eines Depots als Liste sehen.

**Akzeptanzkriterien:**
- [ ] Die Seite eines Depots zeigt seine Geschäfte, das neueste zuerst, ohne Filter und ohne Nachladen. Buchungen im Depot, die keine Geschäfte sind, erscheinen nicht.
- [ ] Je Geschäft sind Art, Anlage, Menge, Wert, Kosten, Gegenseite (Unterkonto für Geld, Konto oder anderes Depot), Datum und Notiz bekannt. Bei Herkunft außerhalb der App gibt es keine Gegenseite.
- [ ] Die Geschäfte lassen sich nach Datum oder Wert sortieren, auf- oder absteigend.
- [ ] Tippen öffnet ein Geschäft zum Ändern. Ein abgeschlossenes Depot zeigt seine Geschäfte nur an.

**Quelle:** `main:db2/RepositoryTransaction.kt` (`loadTrades`, `loadTrade`); `next:feature/portfolio/PortfolioTradesFlow.kt`, `PortfolioTradesViewModel.kt`; Tests `test:viewmodel/TradeLoadTest.kt` (`buyIsReadBack`, `sellIsReadBack`, `tradeWithoutCostHasNoFee`, `tradeOfNoQuantityIsReadBackAsSellWithoutPrice`, `portfolioFundedTradeHasTheCashAccountAsPeer`, `externallyFundedTradeHasNoPeer`, `accountFundedTradeHasTheAccountAsPeer`, `transactionsThatAreNotTradesAreLeftOut`, `tradesAreSortedByAmountOrDate`), `PortfolioTradesViewModelTest.kt`
**Abhängigkeiten:** TRD-003
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Die Richtung wird aus dem Vorzeichen der Menge gelesen: Ein Kauf der Menge 0 erscheint als Verkauf ohne Kurs.

### TRD-012 – Formular für ein Geschäft

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich ein Geschäft in einem Formular erfassen, das mir Wert, Kosten und verfügbaren Bestand gleich ausrechnet.

**Akzeptanzkriterien:**
- [ ] Felder: Art, Tag und Uhrzeit, Anlage mit Menge und Kurs (bei Ein- und Auszahlung nur der Betrag), Kostenpositionen mit Kategorie, Herkunft des Geldes, bei Übertrag das andere Depot, Notiz.
- [ ] Ein neues Geschäft beginnt mit der ersten Anlage des Depots, ihrem neuesten Kurs und den gemerkten Kostenkategorien (TRD-006). Ein- und Auszahlung haben keinen Kurs, ein Übertrag keine Kosten.
- [ ] Die Wahl einer Anlage setzt ihren neuesten Kurs ein, außer beim Ändern eines Geschäfts.
- [ ] Der Wert ist Menge mal Kurs, gerundet auf die Nachkommastellen der Depotwährung. Die Rundungsart (Vorgabe: kaufmännisch) gilt je Depot und wird gemerkt. Sie wird nur angeboten, wenn der Wert mehr Nachkommastellen hat als die Währung.
- [ ] Bei Kauf und Einzahlung zeigt das Formular Wert plus Kosten, bei Verkauf und Auszahlung Wert minus Kosten.
- [ ] Bei Verkauf, Auszahlung und ausgehendem Übertrag zeigt es, wie viel verfügbar ist, und weist auf eine Überschreitung hin, ohne das Speichern zu verhindern. Beim Ändern zählt, was das Geschäft selbst herausgenommen hat, wieder als verfügbar.
- [ ] Zahlen dürfen Komma oder Punkt als Dezimaltrenner haben. Stehen beide im Text, ist der letzte der Dezimaltrenner. Ein wiederholter Trenner gruppiert Tausender.
- [ ] Speichern geht erst mit Menge, Anlage und bei Übertrag dem anderen Depot. „Speichern und neu“ behält Art, Tag, Anlage und Herkunft des Geldes.
- [ ] Das Eingegebene übersteht das Beenden der App durch das System. Ein Fehler beim Speichern wird gezeigt, die Eingaben bleiben.

**Quelle:** `next:feature/portfolio/TradeForm.kt`, `TradeEditViewModel.kt`, `TradeEditorFlow.kt`; `next:data/portfolio/TradeDraft.kt`, `TradeFigures.kt`, `DecimalText.kt`; `main:viewmodel/MyExpensesViewModel.kt` (`getRoundingMode`, `setRoundingMode`); Tests `TradeDraftTest.kt` (`newTradeStartsWithFirstHoldingItsPriceAndTheLastFeeCategories`, `newCashMovementHasNoPriceAndATransferNoCosts`, `choosingAnAssetFillsItsLatestPriceButNotForTheTradeChanged`, `figuresRoundThePrincipalAndAddCostsToABuy`, `sellReceivesThePrincipalWithoutCostsAndShowsWhatIsHeld`, `whatTheTradeChangedSoldCountsAsAvailableAgain`, `withdrawalShowsTheCashOfThePortfolio`, `canSaveNeedsQuantityAssetAndTheOtherPortfolioOfATransfer`, `saveAndNewKeepsKindDayAssetAndFunding`), `DecimalTextTest.kt`, `TradeEditViewModelTest.kt`, `test:viewmodel/PortfolioValuationTest.kt` (`roundingModeIsHalfUpAndKeptPerAccount`)
**Abhängigkeiten:** TRD-003 bis TRD-008
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt.

### TRD-013 – Neue Anlage beim Erfassen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich eine Anlage, die die App noch nicht kennt, direkt aus dem Formular anlegen.

**Akzeptanzkriterien:**
- [ ] Eine neue Anlage braucht Code, Bezeichnung, Art (Wertpapier, Kryptowährung, Rohstoff) und Nachkommastellen von 0 bis 8. Vorgabe ist 8 bei Kryptowährungen, sonst 2.
- [ ] Ist der Code schon vergeben, sagt das Formular das. Sonst wird die neue Anlage gleich gewählt.

**Quelle:** `next:feature/portfolio/AssetDialog.kt`; `next:data/portfolio/AssetDraft.kt`; Tests `AssetDraftTest.kt` (`cryptoStartsWithEightDecimals`, `assetNeedsCodeNameAndDecimalsUpToEight`), `TradeEditViewModelTest.kt` (`newAssetIsChosenAndATakenCodeIsShown`)
**Abhängigkeiten:** PRC-001
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt.

---

## Import

### TRD-014 – Geschäfte aus einer CSV-Datei importieren

**Status:** beobachtet
**Priorität:** kann

**Beschreibung:**
Als Nutzer möchte ich die Geschäfte aus dem Export meines Brokers übernehmen, statt sie einzeln abzutippen.

**Akzeptanzkriterien:**
- [ ] Die Datei ist CSV mit Kopfzeile. Spalten werden ohne Rücksicht auf Groß- und Kleinschreibung erkannt: `Date`, `Type`, `Asset`, `Quantity` oder `Qty`, `Price` oder `Unit Price`, `Total`, `Principal` oder `Value`, `Fee` oder `Commission`.
- [ ] Art ist `BUY`/`B` oder `SELL`/`S`. Andere Arten (z. B. `DIVIDEND`) zählen als fehlerhafte Zeile.
- [ ] Aus zwei der drei Angaben Menge, Kurs und Wert wird die dritte berechnet. Ein Kurs aus Wert ÷ Menge hat 10 Nachkommastellen. Sind Menge und Kurs da, gilt Menge × Kurs, auch wenn ein Wert in der Datei steht.
- [ ] Gerundet wird mit der Rundungsart des Depots (TRD-012).
- [ ] Zeilen ohne genug Angaben oder mit Zahlen, die sich nicht lesen lassen (z. B. `1,5`), zählen als fehlerhaft. Eine Gebühr, die sich nicht lesen lässt, gilt als keine Gebühr.
- [ ] Anlagen, die die App nicht kennt, werden je Code gezählt (Groß- und Kleinschreibung zählt) und nicht importiert.
- [ ] Das Datumsformat wählt der Nutzer (US, EU, Jahr-Monat-Tag). Zweistellige Jahre und Datum ohne Trenner werden erkannt, eine Uhrzeit bleibt erhalten.
- [ ] Die Herkunft des Geldes gilt für alle Zeilen der Datei.
- [ ] Eine Vorschau listet die erkannten Geschäfte und meldet die Zahl der erkannten und der fehlerhaften Zeilen, die unbekannten Anlagen, einen Abbruch mit Zeilennummer (z. B. unpaariges Anführungszeichen) oder „keine Daten“. Danach speichert der Import mit Fortschritt (TRD-003).
- [ ] Fehlt die Datei, ist das ein Abbruch.

**Quelle:** `main:io/ImportTradesParser.kt`; `main:compose/transactions/ImportTradesDialog.kt`; `main:io/ImportUtils.kt`; Tests `test:viewmodel/ImportTradesParseTest.kt` (alle)
**Abhängigkeiten:** TRD-003, TRD-004
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Fehlt eine Pflichtspalte, wird jede Zeile still übersprungen, und der Nutzer liest „keine Daten“ statt der fehlenden Spalte. ⚠️ Ein Datum, das sich nicht lesen lässt, wird zu heute statt zum Fehler. ⚠️ Das Datum wird nachsichtig gelesen: Monat 13 von 2025 wird Januar 2026. ⚠️ Negative Mengen werden übernommen: Ein Verkauf mit −10 Stück erhöht den Bestand.

---

## Bewertung

### TRD-015 – Wert eines Depots

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich sehen, was mein Depot heute wert ist, und es in Summen über alle Konten mitzählen.

**Akzeptanzkriterien:**
- [ ] Der Wert eines Depots ist die Summe seiner Unterkonten: Bestand jeder Anlage mal ihr neuester Kurs gegenüber der Währung des Depots, plus das Geld des Depots.
- [ ] Es zählt der neueste Kurs bis heute, Kurse in der Zukunft nicht. Der Kurs aus einem Geschäft zählt wie jeder andere (TRD-007).
- [ ] Ein Unterkonto mit festem Kurs wird zu diesem Kurs bewertet.
- [ ] Ist die Währung des Depots nicht die Hauptwährung, wird der Wert noch einmal umgerechnet: mit tagesaktuellem Kurs zum neuesten Kurs, sonst zum festen Kurs des Depots.
- [ ] Kurse sind auf die kleinste Einheit bezogen, die Nachkommastellen der Anlage verfälschen den Wert nicht (z. B. 2,5 Unzen Gold mit 8 Nachkommastellen).
- [ ] Nach dem Verkauf aller Anlagen ist der Wert das verbleibende Geld.
- [ ] Für den automatischen Download von Kursen zählt jede Anlage eines Depots gegenüber der Währung ihres Depots (PRC-010).
- [ ] Einstandswerte, Gewinne und Verluste berechnet die App nicht.

**Quelle:** `main:viewmodel/data/FullAccount.kt` (`enrich`); `main:viewmodel/MyExpensesViewModel.kt` (`accountDataV2`); `main:provider/BaseTransactionProvider.kt` (`DYNAMIC_CURRENCIES_URI`); Tests `test:viewmodel/PortfolioValuationTest.kt` (alle)
**Abhängigkeiten:** TRD-002, PRC-006
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Fehlt ein Kurs gegenüber der Währung des Depots, zählt der Bestand eins zu eins als Geld: 10 Aktien gelten als 10 EUR. Ein Kurs gegenüber einer anderen Währung wird nicht verwendet.

---

## Mögliche Fehler

Verhalten, das die Tests festhalten, aber als wahrscheinlich falsch markieren („Looks like a bug“). Beim Neubau soll das richtige Verhalten gelten, sofern der Nutzer nichts anderes entscheidet.

| Anforderung | Was passiert | Test |
|---|---|---|
| TRD-005 | Eine Einzahlung speichert einen Kurs der Depotwährung in sich selbst | `TradeSaveTest.cashMovementStoresAPriceOfTheCurrencyInItself` |
| TRD-008 | Übertrag zwischen Depots verschiedener Währung rechnet nicht um | `TradeSaveTest.transferToAPortfolioInAnotherCurrencyDoesNotConvertTheValuation` |
| TRD-009 | Datum geändert: Kurs der alten Fassung bleibt am alten Tag stehen | `TradeSaveTest.editChangingTheDateLeavesThePriceOfTheOldDate` |
| TRD-010 | Unterkonto der Anlage gelöscht: Kauf wird als Auszahlung gelesen | `TradeLoadTest.deletingTheAssetAccountTurnsTheBuyIntoAWithdrawal` |
| TRD-011 | Kauf der Menge 0 wird als Verkauf gelesen | `TradeLoadTest.tradeOfNoQuantityIsReadBackAsSellWithoutPrice` |
| TRD-014 | Fehlende Pflichtspalte meldet „keine Daten“ | `ImportTradesParseTest.missingColumnSkipsEveryRowWithoutAWord` |
| TRD-014 | Unlesbares Datum wird zu heute | `ImportTradesParseTest.dateThatDoesNotParseBecomesToday` |
| TRD-014 | Datum wird nachsichtig gelesen (Monat 13) | `ImportTradesParseTest.dateInTheWrongFormatRollsOver` |
| TRD-014 | Negative Menge bei Verkauf erhöht den Bestand | `ImportTradesParseTest.negativeNumbersAreTakenAsTheyAre` |
| TRD-015 | Ohne passenden Kurs zählt der Bestand eins zu eins als Geld | `PortfolioValuationTest.priceAgainstAnotherCurrencyThanThePortfolioIsNotUsed` |

Die Markierung in `BaseTradeTest.kt` erklärt nur das Wort. Weitere Fehler zu Kursen stehen in [prices.md](prices.md#mögliche-fehler).

---

## Offene Fragen

- **Bewertung ohne Kurs (TRD-015):** Soll ein Bestand ohne Kurs gar nicht zählen, mit dem letzten Kurs aus einem Geschäft oder als „Wert unbekannt“ erscheinen?
- **Verkauf über den Bestand (TRD-003):** Soll ein Leerverkauf möglich bleiben oder verhindert werden?
- **Einstandswert und Gewinn (TRD-015):** Soll ein Neubau Einstandswerte und Gewinne berechnen? Heute tut die App das nicht.
- **Dividenden und andere Arten (TRD-014):** Sollen Dividenden, Splits oder Zinsen als eigene Arten kommen? Heute sind sie im Import Fehler.
- **Übertrag zwischen Währungen (TRD-008):** Mit welchem Kurs soll umgerechnet werden?
