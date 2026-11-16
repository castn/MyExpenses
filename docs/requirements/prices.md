# Kurse und Anlagen

Anforderungen an Anlagen, die die App wie eigene Währungen führt, an gespeicherte Kurse, ihre Quellen und ihren Verlauf und an das Neuberechnen nach einem Wechsel der Hauptwährung. Kurse beantworten „Was ist eine Einheit davon heute in meiner Währung wert?“, für Fremdwährungen wie für Wertpapiere.

Pfadangaben unter **Quelle** sind abgekürzt wie in [trades.md](trades.md):

- `main:` steht für `myExpenses/src/main/java/org/totschnig/myexpenses/`
- `test:` steht für `myExpenses/src/test/java/org/totschnig/myexpenses/`
- `shell:` steht für `ui_next/src/main/java/org/totschnig/myexpenses/next/`

Begriffe:

- **Anlage** (im Code „commodity“): alles, was einen Kurs haben kann. Die Art ist Währung, Wertpapier, Kryptowährung oder Rohstoff.
- **Kurs** (im Code „price“): der Wert einer Einheit einer Anlage in einer Basis, für einen Tag und aus einer Quelle. Gespeichert wird er als Verhältnis der kleinsten Einheiten, gezeigt als Verhältnis der Haupteinheiten („echter Kurs“).
- **Basis**: die Währung, in der der Kurs angegeben ist. Meist die Hauptwährung, bei Anlagen eines Depots die Währung des Depots.
- **Quelle**: woher ein Kurs stammt: von Hand, Import, Download (Frankfurter, Open Exchange Rates, CoinAPI) oder Berechnung.
- **Gegenwert**: der Betrag einer Buchung in der Hauptwährung, gespeichert bei Konten mit tagesaktuellem Kurs.

Die Angaben stammen aus dem Code des Forks vom 15.11.2026 (develop 8b8bcfd052) und vor allem aus den Tests, die das Verhalten festhalten (`test:db2/RepositoryCommodityTest.kt`, `test:db2/RepositoryPricesTest.kt`, `test:util/ExchangeRateHandlerTest.kt`, `test:viewmodel/PriceHistoryViewModelTest.kt`, `test:viewmodel/PriceRecalculationTest.kt`). Stellen, die die Tests mit „Looks like a bug“ markieren, stehen unter **Anmerkungen** mit ⚠️ und gesammelt in [Mögliche Fehler](#mögliche-fehler).

Für upstream beschreibt der Branch `upstream-anforderungen` Teile davon schon in `currency.md` (CUR-003 bis CUR-005, CUR-012 bis CUR-016). Diese Datei ist für sich lesbar und ergänzt, was die Tests des Forks festhalten. Paket W1 entfernt Kursverlauf, Zeitraum-Download und Kursdienste. Die Tabelle der Kurse und die Spalten der Anlagen bleiben in der Datenbank.

---

## Anlagen

### PRC-001 – Arten von Anlagen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich Wertpapiere, Kryptowährungen und Rohstoffe wie Währungen führen, damit sie Bestand und Kurs haben können.

**Akzeptanzkriterien:**
- [ ] Jede Anlage hat eine Art: Währung, Wertpapier, Kryptowährung oder Rohstoff.
- [ ] Die Edelmetalle Gold (XAU), Silber (XAG), Platin (XPT) und Palladium (XPD) sind von Anfang an da, als Rohstoff mit 8 Nachkommastellen. Bekannte Währungen haben ihre eigenen Nachkommastellen, z. B. EUR 2.
- [ ] Eine eigene Anlage braucht Code, Bezeichnung, Art und Nachkommastellen von 0 bis 8 (Vorgabe 8 bei Kryptowährungen, sonst 2). Ein Code lässt sich nur einmal anlegen.
- [ ] Der Kurs eines Edelmetalls behält seinen echten Wert, obwohl Basis und Anlage verschieden viele Nachkommastellen haben (z. B. 2.500,50 EUR je Unze).

**Quelle:** `main:db2/RepositoryCurrency.kt` (`insertCurrency`); `main:model/CurrencyEnum.kt` (`PRECIOUS_METALS`); `main:compose/currencies/EditCurrencyDialog.kt`; Tests `test:db2/RepositoryCommodityTest.kt` (`preciousMetalsAreSeededAsCommodities`, `metalsHaveEightDigitsAndOtherCurrenciesTheirOwn`, `priceOfAMetalKeepsItsRealValue`, `customAssetKeepsItsType`, `codeCanOnlyBeInsertedOnce`)
**Abhängigkeiten:** keine
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Neue Anlagen entstehen auch im Formular für Geschäfte (TRD-013). Entspricht CUR-003 in upstream.

### PRC-002 – Anlage ändern

**Status:** beobachtet
**Priorität:** kann

**Beschreibung:**
Als Nutzer möchte ich Code, Bezeichnung, Art und Nachkommastellen einer eigenen Anlage ändern, ohne dass Bestände oder Kurse falsch werden.

**Akzeptanzkriterien:**
- [ ] Mehr Nachkommastellen skalieren die Beträge der Konten in dieser Anlage (z. B. 2 → 4: 10,00 bleibt 10,00, gespeichert 1000 → 100000). Die App meldet die Zahl der geänderten Währungen und Konten.
- [ ] Gespeicherte Kurse behalten dabei ihren echten Wert: Kurse der Anlage werden umgerechnet, Kurse mit der Anlage als Basis in die andere Richtung.
- [ ] Eine neue Bezeichnung benennt die Unterkonten der Anlage in Depots mit um, andere Konten nicht.
- [ ] Ein neuer Code wird in Kursen und Konten übernommen.
- [ ] Die Art lässt sich ändern.

**Quelle:** `main:db2/RepositoryCurrency.kt` (`updateCurrency`); `main:provider/BaseTransactionProvider.kt`; Tests `test:db2/RepositoryCommodityTest.kt` (`changingTheDigitsKeepsTheRealPrice`, `changingTheDigitsScalesThePosition`, `changingTheDigitsOfABaseScalesItsPricesTheOtherWay`, `renamingTheLabelRenamesTheAssetAccounts`, `renamingTheCodeMovesPricesAndAccounts`, `renamingTheCodeOfABaseWithPricesFails`, `changingTheType`)
**Abhängigkeiten:** PRC-001
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Entspricht CUR-004 in upstream, dort steht noch, dass Kurse nicht umgerechnet werden; im Fork werden sie es. ⚠️ Hat die Anlage Kurse als Basis, scheitert ein neuer Code mit einem Fehler der Datenbank, weil dieser Fremdschlüssel kein ON UPDATE hat.

### PRC-003 – Anlage löschen

**Status:** beobachtet
**Priorität:** kann

**Beschreibung:**
Als Nutzer möchte ich eine eigene Anlage löschen, die ich nicht mehr brauche.

**Akzeptanzkriterien:**
- [ ] Bekannte Währungen und Edelmetalle lassen sich nicht löschen.
- [ ] Eine Anlage gilt als verwendet, wenn ein Konto sie hat oder Kurse für sie gespeichert sind. Verwendete Anlagen löscht die Oberfläche nicht.
- [ ] Wird eine Anlage gelöscht, die Basis von Kursen ist, verschwinden diese Kurse mit.

**Quelle:** `main:db2/RepositoryCurrency.kt` (`deleteCurrency`, `isCurrencyUsed`); Tests `test:db2/RepositoryCommodityTest.kt` (`knownCurrencyCanNotBeDeleted`, `assetInUseByAnAccountIsNotDeleted`, `unusedAssetIsDeleted`, `assetWithPricesCountsAsUsed`, `deletingAnAssetLeavesItsPricesBehind`, `deletingABaseDeletesItsPrices`)
**Abhängigkeiten:** PRC-001
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Entspricht CUR-005 in upstream. ⚠️ Ohne die Prüfung der Oberfläche löscht die Datenbank auch eine Anlage mit Kursen, und ihre Kurse als Anlage bleiben verwaist stehen (nur die Basis hat einen Fremdschlüssel).

---

## Gespeicherte Kurse

### PRC-004 – Kurs speichern

**Status:** beobachtet
**Priorität:** muss

**Beschreibung:**
Als Nutzer möchte ich, dass ein Kurs genau so gespeichert wird, wie ich ihn kenne, auch bei Währungen mit verschieden vielen Nachkommastellen.

**Akzeptanzkriterien:**
- [ ] Ein Kurs gehört zu Basis, Anlage, Tag und Quelle.
- [ ] Er wird als echter Kurs eingegeben und als Verhältnis der kleinsten Einheiten gespeichert: 1 JPY = 0,0063 EUR wird 0,63, 1 EUR = 158,73 JPY wird 1,5873. Gelesen wird wieder der echte Kurs.
- [ ] Ein Kurs muss größer 0 sein. 0 und negative Werte sind ein Fehler.
- [ ] Ein neuer Kurs für denselben Tag und dieselbe Quelle ersetzt den alten.

**Quelle:** `main:db2/RepositoryPrices.kt` (`savePrice`); Tests `test:db2/RepositoryPricesTest.kt` (`priceInMajorUnitsIsStoredInMinorUnits`, `priceAgainstACurrencyWithMoreDigitsIsScaledTheOtherWay`, `priceMustBePositive`, `sameDayAndSourceReplaces`)
**Abhängigkeiten:** keine
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Gespeichert wird als Gleitkommazahl.

### PRC-005 – Rangfolge der Quellen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich, dass ein von mir eingegebener Kurs nicht von einem Download überschrieben wird.

**Akzeptanzkriterien:**
- [ ] Gibt es für einen Tag Kurse aus mehreren Quellen, gilt ein Kurs „von Hand“ vor allen anderen und eine Berechnung erst, wenn es nichts anderes gibt.
- [ ] Zwischen Import und Downloads entscheidet der Name der Quelle, absteigend sortiert: Open Exchange Rates vor Import vor Frankfurter vor CoinAPI.
- [ ] Liste und neuester Kurs zeigen je Tag nur den gültigen Kurs. Die anderen bleiben gespeichert.
- [ ] Wird der gültige Kurs gelöscht, gilt wieder der nächste. Löschen braucht Tag, Quelle, Basis und Anlage genau.

**Quelle:** `main:provider/BaseTransactionDatabase.kt` (`priceSort`); `main:db2/RepositoryPrices.kt` (`loadPrice`, `deletePrice`); `main:provider/BaseTransactionProvider.kt` (`PRICES_URI`, `LATEST_PRICES_URI`); Tests `test:db2/RepositoryPricesTest.kt` (`userWinsOverImportOverDownloadOverCalculation`, `amongDownloadsTheSourceNameDecides`, `listAndLatestShowOnlyTheWinnerOfADay`, `deletingOneSourceBringsTheNextOneBack`, `deletingNeedsTheExactKey`)
**Abhängigkeiten:** PRC-004
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Die Reihenfolge zwischen Import und Downloads ergibt sich aus der Sortierung nach Namen, nicht aus einer fachlichen Regel. Der Test prüft Import nur gegen Frankfurter und heißt deshalb „Import vor Download“; ein Kurs von Open Exchange Rates schlägt einen Import aber (aus dem Code gelesen, nicht getestet).

### PRC-006 – Kurs für einen Tag finden

**Status:** beobachtet
**Priorität:** muss

**Beschreibung:**
Als Nutzer möchte ich, dass Bewertungen den passenden Kurs verwenden, auch an Tagen ohne eigenen Kurs.

**Akzeptanzkriterien:**
- [ ] Der Kurs eines bestimmten Tages wird nur für genau diesen Tag gefunden und nicht umgekehrt (EUR je USD ist nicht USD je EUR). Mit Angabe einer Quelle zählt nur diese.
- [ ] Der neueste Kurs bis zu einem Stichtag ist je Paar aus Basis und Anlage der Kurs des Stichtags oder, wenn es keinen gibt, des nächsten früheren Tages. Gibt es keinen früheren, gibt es keinen Kurs.
- [ ] Ohne Stichtag gilt heute. Kurse in der Zukunft zählen nicht.

**Quelle:** `main:db2/RepositoryPrices.kt` (`loadPrice`); `main:provider/BaseTransactionProvider.kt` (`LATEST_PRICES_URI`); Tests `test:db2/RepositoryPricesTest.kt` (`loadPriceFindsOnlyTheExactDate`, `loadPriceIsNotInverted`, `loadPriceWithSourceReadsOnlyThatSource`, `latestPriceFallsBackToTheNearestEarlierDate`, `latestPriceIgnoresTheFutureByDefault`, `latestPriceIsPerPair`)
**Abhängigkeiten:** PRC-005
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Den neuesten Kurs verwendet die Bewertung von Depots (TRD-015).

### PRC-007 – Gegenwerte aus einem neuen Kurs

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer mit einem Konto in Fremdwährung und tagesaktuellem Kurs möchte ich, dass ein neuer Kurs die Gegenwerte der Buchungen dieses Tages nachzieht.

**Akzeptanzkriterien:**
- [ ] Ein gespeicherter Kurs mit der Hauptwährung als Basis setzt den Gegenwert aller Buchungen dieses Tages in Konten mit tagesaktuellem Kurs in dieser Währung. Die Zahl der geänderten Buchungen wird zurückgegeben.
- [ ] Konten mit festem Kurs, Kurse gegenüber einer anderen Basis und Buchungen anderer Tage bleiben unberührt, auch wenn der Kurs für sie der neueste wäre.
- [ ] Ein Kurs mit niedrigerem Rang setzt den Gegenwert mit dem gültigen Kurs des Tages, nicht mit sich selbst (PRC-005).
- [ ] Die Einstellung „Gegenwerte automatisch aktualisieren“ (Vorgabe: an) schaltet das ab.

**Quelle:** `main:db2/RepositoryPrices.kt` (`savePrice`); `main:provider/BaseTransactionProvider.kt` (`METHOD_RECALCULATE_EQUIVALENT_AMOUNTS_FOR_DATE`); `main:preference/PrefKey.kt` (`EQUIVALENT_AMOUNTS_AUTOMATIC_UPDATE`); Tests `test:db2/RepositoryPricesTest.kt` (`savingUpdatesEquivalentAmountsOfThatDay`, `savingLeavesStaticAccountsAlone`, `updatingEquivalentAmountsCanBeSwitchedOff`, `priceAgainstAnotherBaseUpdatesNothing`, `deletingAPriceKeepsTheEquivalentAmounts`, `lowerRankedPriceStillOverwritesWithTheWinner`)
**Abhängigkeiten:** PRC-004
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. ⚠️ Wird der Kurs gelöscht, bleiben die Gegenwerte, die aus ihm berechnet wurden.

---

## Kurse laden

### PRC-008 – Kurs beschaffen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich, dass die App einen fehlenden Kurs aus dem Netz holt und gespeicherte Kurse nicht unnötig neu lädt.

**Akzeptanzkriterien:**
- [ ] Ohne Angabe einer Quelle gilt ein gespeicherter Kurs des Tages, ohne Anfrage ins Netz. Ein Kurs eines anderen Tages ist kein Ersatz.
- [ ] Fehlt er, fragt die App die erste passende Quelle (PRC-009) und speichert die Antwort unter dem Tag, den der Dienst nennt (z. B. Freitag für eine Anfrage am Samstag).
- [ ] Mit Angabe einer Quelle zählen nur Kurse dieser Quelle.
- [ ] Bei Frankfurter genügt ein gespeicherter Kurs auch für heute. Bei Quellen ohne Tageslimit (CoinAPI) fragt die App für heute erneut, für vergangene Tage nicht.
- [ ] Braucht die Quelle einen Schlüssel und ist keiner eingetragen, ist das ein eigener Fehler. Unterstützt keine Quelle die Anlage (z. B. ein Wertpapier), ebenfalls.

**Quelle:** `main:util/ExchangeRateHandler.kt` (`loadExchangeRate`); `main:retrofit/ExchangeRateService.kt`; Tests `test:util/ExchangeRateHandlerTest.kt` (`storedPriceIsUsedWithoutGivenSource`, `missingPriceIsDownloadedFromTheBestSourceAndStoredUnderTheDateOfTheAnswer`, `priceOfAnotherDayIsNotAFallback`, `givenSourceIgnoresPricesOfOtherSources`, `storedPriceOfALimitedSourceIsUsedEvenForToday`, `unlimitedSourceAsksAgainForTodayButNotForThePast`, `sourceWithoutKeyFails`, `commodityThatNoSourceSupportsFails`)
**Abhängigkeiten:** PRC-004, PRC-009
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Für Wertpapiere gibt es keine Quelle; ihre Kurse kommen nur aus Geschäften (TRD-007), von Hand oder aus einem Import.

### PRC-009 – Quellen wählen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich festlegen, welche Dienste die App nach Kursen fragt.

**Akzeptanzkriterien:**
- [ ] Zur Wahl stehen Frankfurter, Open Exchange Rates und CoinAPI, mehrere gleichzeitig. Ohne Einstellung gilt Frankfurter, eine leere Auswahl heißt keine Quelle. Open Exchange Rates und CoinAPI brauchen einen eigenen Schlüssel.
- [ ] Für eine Anlage kommen die gewählten Quellen in Frage, die sie unterstützen. Gold z. B. nur CoinAPI.
- [ ] Ist für eine Anlage eine Quelle für den täglichen Download festgelegt (PRC-010) und gewählt, ist sie die einzige. Eine festgelegte Quelle, die nicht gewählt ist, oder „abgeschaltet“ wird übergangen.

**Quelle:** `main:util/ExchangeRateHandler.kt` (`relevantSources`); `main:retrofit/ExchangeRateService.kt` (`ExchangeRateApi`); `main:fragment/preferences/PreferenceDataFragment.kt`; Tests `test:util/ExchangeRateHandlerTest.kt` (`frankfurterIsTheDefault`, `emptyConfigurationMeansNoSource`, `configuredSourcesThatSupportThePairAreRelevant`, `supportIsCheckedAgainstTheHomeCurrencyNotTheBaseOfThePortfolio`, `sourceChosenForAutomaticDownloadIsTheOnlyOne`, `chosenSourceThatIsNotConfiguredOrDeactivatedIsIgnored`)
**Abhängigkeiten:** keine
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Entspricht CUR-012 in upstream. ⚠️ Ob eine Quelle das Paar unterstützt, prüft die App gegen die Hauptwährung, nicht gegen die Basis: Ein USD-Depot bekommt keine Quelle, wenn die Hauptwährung VND ist und die Quelle VND nicht kennt.

### PRC-010 – Kurse täglich laden

**Status:** beobachtet
**Priorität:** kann

**Beschreibung:**
Als Nutzer mit Konten in Fremdwährung möchte ich, dass die App jeden Tag die aktuellen Kurse holt.

**Akzeptanzkriterien:**
- [ ] Die Funktion lässt sich einschalten. Sie setzt die Lizenz für den automatischen Download oder einen laufenden Test voraus. Läuft der Test ab, schaltet sie sich aus und weist mit einer Benachrichtigung auf die Lizenz hin.
- [ ] Täglich ab 12 Uhr lädt die App mit Netzverbindung die Kurse der Währungen von Konten mit tagesaktuellem Kurs, die nicht die Hauptwährung sind, für die es heute noch keinen Kurs gibt und für die eine Quelle festgelegt ist. Je Quelle geht eine Anfrage für alle ihre Währungen.
- [ ] Gespeichert wird gegenüber der Hauptwährung unter dem Tag, den der Dienst nennt.
- [ ] Bei Fehlern versucht die App es später erneut, mit wachsendem Abstand ab 40 Minuten. Beim siebten Versuch gibt sie auf und benachrichtigt.

**Quelle:** `main:service/DailyExchangeRateDownloadService.kt`; `main:fragment/preferences/PreferenceDataFragment.kt`; `main:util/ExchangeRateHandler.kt` (`AUTOMATIC_EXCHANGE_RATE_DOWNLOAD_PREF_KEY_PREFIX`)
**Abhängigkeiten:** PRC-009
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Kein Test gefunden. Entspricht CUR-013 in upstream; dort fehlt, dass nur Währungen mit festgelegter Quelle geladen werden. Unterkonten von Anlagen haben einen tagesaktuellen Kurs und zählen damit mit, gespeichert wird aber gegenüber der Hauptwährung, nicht der Währung des Depots (TRD-015). ⚠️ Die Benachrichtigung ist fest auf Englisch und spricht von fünf Fehlversuchen.

---

## Kursverlauf

### PRC-011 – Kursverlauf ansehen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich die gespeicherten Kurse einer Anlage Tag für Tag sehen und Lücken erkennen.

**Akzeptanzkriterien:**
- [ ] Der Kursverlauf gilt für ein Paar aus Anlage und Basis. Basis ist die Hauptwährung, außer der Aufruf nennt eine andere (z. B. die Währung eines Depots). Geöffnet wird er aus den Einstellungen (je Paar mit Kursen) und aus dem Menü eines Kontos.
- [ ] Die Liste beginnt heute und zeigt jeden Tag, das Neueste zuerst, auch Tage ohne Kurs. Sie endet am früheren von ältestem Kurs und ältester Buchung eines Kontos mit tagesaktuellem Kurs in dieser Währung. Konten mit festem Kurs verlängern sie nicht.
- [ ] Ohne Kurs und ohne Buchung zeigt sie nur heute.
- [ ] Je Tag zeigt sie den gültigen Kurs (PRC-005) als echten Kurs mit seiner Quelle.
- [ ] Die Kurse lassen sich umgekehrt anzeigen (z. B. USD je EUR statt EUR je USD). Die Wahl wird je Anlage gemerkt.
- [ ] Im Menü wählt der Nutzer die Quelle für Downloads unter den Quellen, die die Anlage unterstützen. Vorgabe ist die erste.

**Quelle:** `main:activity/PriceHistory.kt`; `main:viewmodel/PriceHistoryViewModel.kt` (`pricesWithMissingDates`, `fillInMissingDates`, `inverseRate`, `relevantSources`, `effectiveSource`); `shell:MainActivity.kt` (`AccountEvent.ViewPriceHistory`); `main:fragment/preferences/PreferenceDataFragment.kt`; Tests `test:viewmodel/PriceHistoryViewModelTest.kt` (`gapsAreFilledNewestFirstDownToTheOldestPrice`, `theEarlierOfEndAndOldestPriceIsTheLastDay`, `withoutAnythingOnlyTheFirstDayIsListed`, `onlyPriceAfterTheFirstDayEmptiesTheList`, `priceAfterTheFirstDayIsNotListed`, `pricesAreListedInRealValuesForThePairOnly`, `valueRespectsTheFractionDigits`, `listReachesBackToTheOldestTransactionOfADynamicAccount`, `staticAccountDoesNotExtendTheList`, `baseIsTheHomeCurrencyUnlessGiven`, `inverseRateIsRememberedPerCommodity`, `sourceDependsOnWhatIsConfiguredAndSupported`)
**Abhängigkeiten:** PRC-005, PRC-009
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Entspricht CUR-014 in upstream. ⚠️ Gibt es nur einen Kurs in der Zukunft, ist die Liste ganz leer, nicht einmal heute erscheint.

### PRC-012 – Kurs eines Tages pflegen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer möchte ich im Kursverlauf einen Kurs eingeben, laden oder löschen.

**Akzeptanzkriterien:**
- [ ] Für jeden Tag lässt sich ein Kurs größer 0 eingeben, in der gewählten Richtung der Anzeige. Er wird als Kurs „von Hand“ gespeichert (PRC-004) und zieht Gegenwerte nach (PRC-007). Die App meldet die Zahl der neu berechneten Gegenwerte.
- [ ] Für jeden Tag lässt sich der Kurs aus der gewählten Quelle laden. Unterstützt keine Quelle das Paar, sagt die App das.
- [ ] Ein Kurs lässt sich löschen. Gelöscht wird genau der Kurs dieser Quelle; der Erfolg wird gemeldet.

**Quelle:** `main:activity/PriceHistory.kt`; `main:viewmodel/PriceHistoryViewModel.kt` (`savePrice`, `deletePrice`); Tests `test:viewmodel/PriceHistoryViewModelTest.kt` (`savedPriceIsAUserPriceInMinorUnits`, `savingReportsTheUpdatedEquivalentAmounts`, `deletingAPriceNeedsItsSource`)
**Abhängigkeiten:** PRC-011
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Kein Test zur Oberfläche.

### PRC-013 – Kurse für einen Zeitraum laden

**Status:** beobachtet
**Priorität:** kann

**Beschreibung:**
Als Nutzer möchte ich fehlende Kurse für einen ganzen Zeitraum auf einmal laden.

**Akzeptanzkriterien:**
- [ ] Im Kursverlauf lässt sich ein Zeitraum wählen und aus der gewählten Quelle laden. Bei Diensten mit Kontingent warnt ein Dialog vorher und nennt den Dienst.
- [ ] Fragt die Quelle Tag für Tag (Open Exchange Rates), überspringt die App Tage, für die es schon einen Kurs gibt. Liefert die Quelle eine Zeitreihe (Frankfurter), lädt sie den ganzen Zeitraum.
- [ ] Was ankommt, wird gespeichert, auch wenn ein Teil scheitert. Die Meldung nennt die Zahl der geladenen Kurse und gegebenenfalls den Fehler.

**Quelle:** `main:dialog/BatchPriceDownloadDialogFragment.kt`; `main:viewmodel/PriceHistoryViewModel.kt` (`loadTimeSeries`, `batchDownloadResult`); `main:util/ExchangeRateHandler.kt` (`loadTimeSeries`); Tests `test:util/ExchangeRateHandlerTest.kt` (`timeSeriesStoresWhatArrivedAndPassesOnTheFailure`), `test:viewmodel/PriceHistoryViewModelTest.kt` (`timeSeriesSkipsKnownDatesOnlyForSourcesThatRequestDayByDay`)
**Abhängigkeiten:** PRC-011
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Entspricht CUR-015 in upstream.

### PRC-014 – Kurse als CSV austauschen

**Status:** beobachtet
**Priorität:** kann

**Beschreibung:**
Als Nutzer möchte ich Kurse aus einer Datei übernehmen, z. B. Fondskurse von meiner Bank, und den Verlauf in eine Datei schreiben.

**Akzeptanzkriterien:**
- [ ] Format je Zeile: `Datum,Kurs`, Datum nur als ISO (`2025-01-31`). Leerzeichen um die Werte werden ignoriert, weitere Spalten auch.
- [ ] Vor dem Import fragt die App nach. Übernommene Kurse haben die Quelle „Import“.
- [ ] Zeilen mit fehlendem Feld, anderem Datumsformat, ungültiger Zahl oder einem Kurs von 0 oder weniger werden übersprungen und gezählt. Eine Kopfzeile zählt ebenfalls als fehlerhaft.
- [ ] Die Meldung nennt die Zahl der übernommenen und der fehlerhaften Zeilen, bei leerer Datei „keine Daten“. Fehlt die Datei, ist das ein Fehler.
- [ ] Der Export schreibt die gespeicherten Kurse ohne Kopfzeile, das Älteste zuerst. Der Dateiname enthält Anlage, Basis und einen Zeitstempel.

**Quelle:** `main:viewmodel/PriceHistoryViewModel.kt` (`importPricesFromUri`, `export`); `main:activity/PriceHistory.kt` (`showImportConfirmationDialog`); Tests `test:viewmodel/PriceHistoryViewModelTest.kt` (`importedPricesAreStoredWithTheSourceImport`, `linesThatFailAreCountedAndTheOthersKept`, `onlyIsoDatesAreAccepted`, `emptyFileHasNoData`, `missingFileIsAFailure`, `exportWritesTheKnownPricesOldestFirst`, `exportWithoutSubscriberWritesNothing`)
**Abhängigkeiten:** PRC-011
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Entspricht CUR-016 in upstream. ⚠️ Der Export schreibt, was die Liste gerade geladen hat, und fragt die Kurse nicht selbst ab. Ohne offene Liste ist die Datei leer.

---

## Wechsel der Hauptwährung

### PRC-015 – Kurse und Gegenwerte neu berechnen

**Status:** beobachtet
**Priorität:** soll

**Beschreibung:**
Als Nutzer, der die Hauptwährung wechselt, möchte ich, dass Kurse und Gegenwerte zur neuen Hauptwährung passen, ohne alles neu zu laden.

**Akzeptanzkriterien:**
- [ ] Aus den Kursen gegenüber der alten Hauptwährung berechnet die App Kurse gegenüber der neuen, je Tag: den Kehrwert (EUR je USD 2,0 → USD je EUR 0,5) und Kurse über die alte Hauptwährung (EUR je USD 2,0 und EUR je CHF 3,0 → USD je CHF 1,5). Unterschiedliche Nachkommastellen werden beachtet.
- [ ] Berechnete Kurse haben die Quelle „Berechnung“. Sie dienen nicht als Grundlage weiterer Berechnungen. Alle anderen Quellen dienen als Grundlage.
- [ ] Gibt es den Kurs gegenüber der neuen Hauptwährung schon, wird er weder ersetzt noch gezählt, dient aber als Grundlage.
- [ ] Nur Kurse desselben Tages werden verbunden. Ohne Verbindung zur neuen Hauptwährung entsteht nichts. Ein zweiter Lauf findet nichts mehr zu tun. Die App meldet die Zahl der berechneten Kurse.
- [ ] Danach werden die Gegenwerte neu berechnet: Jede Buchung eines Kontos mit tagesaktuellem Kurs nimmt den neuesten Kurs bis zu ihrem Tag, am selben Tag bevorzugt den Kurs „von Hand“. Das Berechnen der Kurse allein ändert keine Gegenwerte.
- [ ] Der Kurs eines solchen Kontos wird auf den Kurs am Tag seiner ersten Buchung oder davor gesetzt.

**Quelle:** `main:viewmodel/PriceCalculationViewModel.kt` (`reCalculatePrices`, `reCalculateEquivalentAmounts`); `main:activity/HomeCurrencyChange.kt`; Tests `test:viewmodel/PriceRecalculationTest.kt` (alle)
**Abhängigkeiten:** PRC-004, PRC-005
**Anmerkungen:** Priorität vorläufig, aus dem Code geschätzt. Den Wechsel selbst beschreibt CUR-002 in upstream. ⚠️ Die Abfrage für den Kurs des Kontos ist nicht sortiert und nimmt die erste Zeile statt des nächstgelegenen Tages.

---

## Mögliche Fehler

Verhalten, das die Tests festhalten, aber als wahrscheinlich falsch markieren („Looks like a bug“). Beim Neubau soll das richtige Verhalten gelten, sofern der Nutzer nichts anderes entscheidet.

| Anforderung | Was passiert | Test |
|---|---|---|
| PRC-002 | Neuer Code einer Anlage, die Basis von Kursen ist, scheitert mit einem Fehler der Datenbank | `RepositoryCommodityTest.renamingTheCodeOfABaseWithPricesFails` |
| PRC-003 | Gelöschte Anlage hinterlässt ihre Kurse als Anlage | `RepositoryCommodityTest.deletingAnAssetLeavesItsPricesBehind` |
| PRC-007 | Gelöschter Kurs hinterlässt die Gegenwerte, die aus ihm berechnet wurden | `RepositoryPricesTest.deletingAPriceKeepsTheEquivalentAmounts` |
| PRC-009 | Unterstützung wird gegen die Hauptwährung statt gegen die Basis geprüft | `ExchangeRateHandlerTest.supportIsCheckedAgainstTheHomeCurrencyNotTheBaseOfThePortfolio` |
| PRC-011 | Nur ein Kurs in der Zukunft leert die Liste ganz | `PriceHistoryViewModelTest.onlyPriceAfterTheFirstDayEmptiesTheList` |
| PRC-014 | Export ohne offene Liste schreibt eine leere Datei | `PriceHistoryViewModelTest.exportWithoutSubscriberWritesNothing` |
| PRC-015 | Kurs eines Kontos nimmt die erste Zeile statt des nächstgelegenen Tages | `PriceRecalculationTest.accountRateTakesTheOldestPriceUpToItsFirstTransaction` |

Fehler bei Kursen aus Geschäften und bei der Bewertung von Depots stehen in [trades.md](trades.md#mögliche-fehler).

---

## Offene Fragen

- **Kurse für Wertpapiere (PRC-008):** Soll ein Neubau eine Quelle für Wertpapierkurse bekommen? Heute kommen sie nur aus Geschäften, von Hand oder aus einer Datei.
- **Täglicher Download für Depots (PRC-010):** Soll gegenüber der Währung des Depots geladen werden statt gegenüber der Hauptwährung?
- **Rangfolge zwischen Import und Downloads (PRC-005):** Soll eine fachliche Reihenfolge gelten statt der Sortierung nach Namen, z. B. Import immer vor jedem Download?
- **Kopfzeile beim Kursimport (PRC-014):** Soll eine Kopfzeile erkannt und nicht als Fehler gezählt werden?
- **Feste englische Texte (PRC-010):** Soll die Benachrichtigung übersetzt werden?
