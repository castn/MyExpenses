# Anforderungen

Dieses Verzeichnis beschreibt, **was** die Software leisten soll – fachlich, unabhängig von der technischen Umsetzung. Es dient als gemeinsame Referenz für Mitwirkende, Reviewer und Nutzer.

Die Anforderungen wurden teilweise aus dem bestehenden Code und den Tests rekonstruiert. Solche Einträge sind als `beobachtet` markiert, bis sie von den Maintainern bestätigt wurden.

---

## Inhalt

- [Übersicht der Bereiche](#übersicht-der-bereiche)
- [Aufbau einer Anforderung](#aufbau-einer-anforderung)
- [IDs](#ids)
- [Status](#status)
- [Priorität](#priorität)
- [Vorlage](#vorlage)
- [Mitwirken](#mitwirken)

---

## Übersicht der Bereiche

Jeder Bereich hat ein Präfix, das allen Anforderungen dieses Bereichs vorangestellt wird. Die Präfixe sind Abkürzungen der englischen Bereichsnamen.

| Präfix | Steht für | Bereich | Datei | Beschreibung | Anzahl |
|--------|-----------|---------|-------|--------------|-------:|
| `TRD` | Trades | Depots & Wertpapiergeschäfte | [trades.md](trades.md) | Depots, Kauf, Verkauf, Ein- und Auszahlung, Übertrag, Import und Bewertung | 15 |
| `PRC` | Prices | Kurse & Anlagen | [prices.md](prices.md) | Anlagen als eigene Währungen, gespeicherte Kurse, Kursquellen, Kursverlauf, Neuberechnung | 15 |
| `PRT` | Print | Druck als PDF | [print.md](print.md) | Buchungsliste, Vermögensübersicht und Schuldenübersicht als PDF, Seiten- und Spaltenlayout | 13 |

> Die Tabelle wird bei jeder neuen Anforderung bzw. jedem neuen Bereich aktualisiert.

Die übrigen Bereiche (`ACC`, `TX`, `CLS`, `PLN`, `IMP`, `REP`, `ATT`, `CUR`, `SEC`) beschreiben upstream und liegen auf dem Branch `upstream-anforderungen`. Die drei Bereiche hier fehlten dort oder waren nur angerissen (IMP-044, IMP-045, CUR-003 bis CUR-005, CUR-012 bis CUR-016). Sie beschreiben den Stand des Forks, bevor Paket W1 sie entfernt, und dienen als Grundlage, wenn sie in der neuen Architektur neu entstehen. Der Code dazu bleibt über den Tag `removed/trades-prices-print` erreichbar.

---

## Aufbau einer Anforderung

Jede Datei enthält die Anforderungen **eines** Fachbereichs. Jede Anforderung ist ein Abschnitt mit einer Überschrift der Ebene 3 und folgenden Feldern:

| Feld | Pflicht | Beschreibung |
|------|:-------:|--------------|
| **Überschrift** | ✅ | `### <ID> – <Kurztitel>`, wobei ID die eindeutige Kennung (Identifier) der Anforderung ist, siehe [IDs](#ids) |
| **Status** | ✅ | siehe [Status](#status) |
| **Priorität** | ✅ | siehe [Priorität](#priorität) |
| **Beschreibung** | ✅ | Was soll das System tun? Gern als User Story: *Als … möchte ich …, damit …* |
| **Akzeptanzkriterien** | ✅ | Überprüfbare Bedingungen als Liste. Jedes Kriterium muss sich testen lassen. |
| **Quelle** | – | Woher stammt die Anforderung? Code-Stelle, Test, Issue, Diskussion |
| **Abhängigkeiten** | – | IDs anderer Anforderungen, auf die diese aufbaut |
| **Anmerkungen** | – | Offene Fragen, Randfälle, Hintergrund |

**Grundsätze:**

- Beschreibe das *Was* und *Warum*, nicht das *Wie*. Technische Entscheidungen gehören in einen Architecture Decision Record (ADR), also ein kurzes Dokument, das eine Architekturentscheidung samt Begründung festhält.
- Eine Anforderung = ein überprüfbarer Sachverhalt. Lieber zwei kleine als eine große.
- Konkrete Werte statt vager Begriffe: „innerhalb von 2 Sekunden" statt „schnell".
- Randfälle explizit nennen: Rundung, negative Beträge, Nullbeträge, Währungen, Datums- und Zeitzonengrenzen.

---

## IDs

Format: `<PRÄFIX>-<NUMMER>`, z. B. `TX-004`.

- Das Präfix entspricht dem Bereich aus der [Übersicht](#übersicht-der-bereiche).
- Nummern werden fortlaufend vergeben und **niemals wiederverwendet**, auch nicht, wenn eine Anforderung entfällt.
- IDs sind stabil. Wird eine Anforderung verschoben oder umbenannt, bleibt die ID gleich.

Die ID wird verwendet in:

- **Pull Requests:** `Implements TX-004` oder `Refs TX-004`
- **Issues:** zur Verknüpfung von Bugs und Feature-Wünschen
- **Tests:** als Kommentar oder im Testnamen, z. B. `test_tx004_unbalanced_transaction_is_rejected`

---

## Status

| Status | Bedeutung |
|--------|-----------|
| `vorgeschlagen` | Neue Anforderung, noch nicht abgestimmt |
| `beobachtet` | Aus bestehendem Code/Tests abgeleitet, noch nicht bestätigt |
| `bestätigt` | Von den Maintainern abgestimmt, gilt als Soll-Verhalten |
| `umgesetzt` | Implementiert und durch Tests abgedeckt |
| `veraltet` | Gilt nicht mehr; bleibt zur Nachvollziehbarkeit stehen. Grund und ggf. Nachfolger-ID angeben |

---

## Priorität

| Priorität | Bedeutung |
|-----------|-----------|
| `muss` | Unverzichtbar; ohne sie ist die Software fehlerhaft oder unbrauchbar |
| `soll` | Wichtig, aber eine Version kann auch ohne sie erscheinen |
| `kann` | Wünschenswert, nachrangig |

---

## Vorlage

Neue Anforderungen am Ende der passenden Bereichsdatei einfügen:

```markdown
### TX-000 – Kurztitel

**Status:** vorgeschlagen
**Priorität:** muss

**Beschreibung:**
Als <Rolle> möchte ich <Funktion>, damit <Nutzen>.

**Akzeptanzkriterien:**
- [ ] <überprüfbare Bedingung>
- [ ] <überprüfbare Bedingung>

**Quelle:** <Datei/Test/Issue-Link>
**Abhängigkeiten:** <IDs oder „keine">
**Anmerkungen:** <offene Fragen, Randfälle>
```

Neuer Bereich? Datei nach dem Muster `<bereich>.md` anlegen, mit einer Überschrift der Ebene 1 und einem kurzen Einleitungssatz beginnen und die [Übersicht](#übersicht-der-bereiche) ergänzen.

---

## Mitwirken

1. **Neue Idee:** Zuerst ein Issue oder eine Discussion eröffnen. Erst nach Abstimmung die Anforderung als `vorgeschlagen` per Pull Request eintragen.
2. **Bestehendes Verhalten dokumentieren:** Direkt per Pull Request als `beobachtet` eintragen und die Quelle im Code angeben.
3. **Statuswechsel** (`bestätigt`, `umgesetzt`, `veraltet`) erfolgen per Pull Request und werden von einem Maintainer abgenommen.
4. **Übersicht aktualisieren:** Die Anzahl in der Tabelle oben im selben Pull Request anpassen.
5. **Widersprüche zwischen Code und Anforderung** als Issue melden, statt eine Seite stillschweigend anzupassen. Oft ist unklar, ob der Code oder die Anforderung falsch ist.
