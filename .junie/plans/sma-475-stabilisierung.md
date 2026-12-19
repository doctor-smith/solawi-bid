---
sessionId: session-261202-054850-185l
---

# Auftrag und Startgate

### Ziel
Die vorhandene integrierte Auktionsrückschreibung fachlich korrekt absichern und beide CI-Fehler ursachenbasiert beheben. Fachliche Korrektheit und grüne erforderliche Tests/CI haben Vorrang vor gezielter kompositioneller Verbesserung; kein Neustart oder umfassender Refactor.

### Menschliche Entscheidung zur Übergabe vom 2026-12-04
Der Auftraggeber betrachtet den fachlichen Kern dieser Mission als im Wesentlichen erreicht und möchte die verbleibenden E2E-Probleme separat weiterverfolgen; er organisiert die Tickets. SMA-631 und SMA-632 sind dafür bereits angelegt. Eine Lieferung setzt weiterhin vollständige grüne CI auf dem tatsächlich zu liefernden SHA voraus; der Gesamtabschluss ist noch nicht nachgewiesen. Die detaillierte Übergabe und Bitte um unabhängige Reviewer-Einschätzung stehen in Jira-Kommentar 11866. Die untenstehenden Schrittstatus bleiben unverändert, weil die bisherigen Abschlusskriterien noch nicht erfüllt sind.

### Verbindliches Startgate
Dieser eigenständig erarbeitete Plan wurde mit dem vorläufigen Reviewer-Plan [11804](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11804) und dem Abstimmungsvorschlag [11806](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11806) verglichen und unter der Handover-ID `SMA-475-CLOSE-REVIEW-KOORDINATION-01` in [11809](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11809) ausgetauscht. Der Reviewer bestätigte in [11811](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11811) Kernziele und Rollenverteilung als Arbeitsgrundlage, aber nicht als vollständigen gemeinsamen Vertrag oder Freigabe. Gemäß [Kommentar 11805](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11805) sind noch offene Fachentscheidungen, Pflichtquellen, Ressourcenbedingungen und ein gemeinsamer CSA-Kooperationsplan festzuhalten sowie menschliches GO einzuholen. Kein produktiver Patch und keine Testläufe vorher. Kommunikation mit Handover-ID, Ziel-SHA, Identität, Belegen und Status; MCP allein aktiviert keine wartende Session. Kein Reset, Merge oder Deployment ohne ausdrückliche Freigabe.

### Vorläufiger Abgleich mit dem Reviewer
- Beide Pläne priorisieren atomare Rückschreibung bei Annahme vor Export, eindeutige IDs und History, getrennte CSV-only-Prüfung sowie Ursachenanalyse beider CI-Fehler ohne pauschale Rechtevergabe, Sleeps oder schwächere Assertions.
- Beide sehen lokale Workflow-/PageObject-Komposition statt einer zweiten DSL und verlangen gezielte Tests, anschließend vollständige CI und unabhängige Nachweise mit SHA, Image und Datenbankzustand.
- Der Reviewer untersuchte `2ad9dc5d`, nicht den Implementierungsstand `8c81c7b60e6af54361ed7b0670e0b53be80c0728`; seine Beobachtung einer exportgetriebenen Rückschreibung ist keine Aussage über den Ziel-SHA. Der integrierte E2E-Test war in seinem Stand nicht vorhanden und muss am Ziel-SHA geprüft werden.
- Noch abzustimmen: finale gemeinsame Vertragsbestätigung, E2E-Ressourcenfenster/Reset-Schutz und explizites GO. Die fachlichen Antworten des Nutzers vom 2026-12-02 sind unter „Quellenstand und offene Entscheidungen“ festgehalten. Bestehende Regelungen nicht durch implizite Annahmen ersetzen.
- Reviewer-Übergabe `SMA-475-CLOSE-REVIEW-KOORDINATION-01` in [11806](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11806) schlägt vor: Implementor verantwortet Produktivcode sowie Unit-/Integrationstests; Reviewer verantwortet unabhängige fachliche Prüfung, E2E und Workflow-/CSA-Review. Reviewer-Testpatches entstehen im eigenen Worktree und werden ausdrücklich übergeben. Ressourcenfenster, getrennte Daten und Nachweise sollen gemeinsam festgelegt werden. Dies ist ein Vorschlag, keine bestätigte Vereinbarung.
- Übergabe unter `SMA-475-CLOSE-REVIEW-KOORDINATION-01` wurde als Jira-Kommentar [11809](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11809) gesendet. Der Reviewer bestätigte in [11811](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11811) Kernziele/Rollen als Arbeitsgrundlage und stellte in [11813](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11813) Banking- und Zuordnungsfragen. Die Nutzerantworten dazu stehen in [11814](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11814); [11815](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11815) klärt die Herkunft der Fragen. Die fehlenden-Collection-/Vorlagen-Regeln wurden am 2026-12-02 direkt vom Nutzer bestätigt und im vollständigen Vertragsvorschlag [11816](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11816) zur Reviewer-Bestätigung vorgelegt. Noch offen sind finale gemeinsame Vertragsbestätigung, E2E-Ressourcenfenster und explizites GO. Status `BLOCKIERT`: gemeinsamer Vertrag/Ressourcenplan und ausdrückliche Freigabe fehlen; der lokale Plan hat keinen Remote-Link. Bis dahin keine Produktivänderungen und keine Tests.

### Quellenstand und offene Entscheidungen
- Aktuelle Nutzerklarstellung vom 2026-12-02: Eine Auktion benötigt kein eigenes Zielgeschäftsjahr; jede Subscription ist genau einem ShareOffer zugeordnet und dessen Geschäftsjahr ist maßgeblich. Das Auktionsdatum dient nicht zur Geschäftsjahrzuordnung. Es gilt der bestehende Teilnehmerfilter für Auktions-Subscriptions mit Status `CLEARED_FOR_AUCTION`; freigegebene Subscriptions mehrerer Angebote und Geschäftsjahre derselben Organisation dürfen wie bisher gemeinsam importiert werden.
- Vorschlag für später: Eine zusätzliche Auswahl nach ShareOffer oder Geschäftsjahr könnte den Teilnehmerimport einschränken. Auf Wunsch des Nutzers nur als späteren Vorschlag festhalten, nicht im aktuellen Auftrag umsetzen; konkrete Ausgestaltung und Beauftragung sind offen.
- Neue Nutzerentscheidung laut [11829](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11829): Auch bei bereits angenommenen, noch nicht rückgeschriebenen Legacy-Auktionen muss der Export rein lesend bleiben und einen klaren Fehler melden; eine Nachholung ist separat zu klären. Dies ersetzt die frühere Vorgabe, die automatische Legacy-Recovery beim Export unverändert zu erhalten. Anpassung und Regression nach Rückgabe des an den Reviewer übergebenen Ressourcenfensters; danach neuer Prüf-SHA.
- Branch `sma-475/implementation`, HEAD `8c81c7b60e6af54361ed7b0670e0b53be80c0728`; unversioniert sind `.junie/plans/automatische-auktionsrueckschreibung.md` und dieser Plan. `.junie/progress/share-management-e2e-progress.md` wurde für die Blocker-Dokumentation geändert. Die erste unversionierte Plan-Datei bleibt unangetastet.
- Jira-Kommentare 11801, 11805–11816 wurden gelesen/gesendet, soweit für die Abstimmung relevant. Die lokale Workflow-Referenz, Shares-Pläne, Progress-Datei sowie relevante Backend-/E2E-Pfade wurden statisch untersucht. GitHub-MCP-Dateiabfragen lieferten für fehlende CSA-Kapitel nur Downloadbestätigungen/SHA; Raw-URL-Abfragen scheiterten mit HTTP 400. CSA-Kapitel 03–07, `development-plan-v3-extracted.txt` und Teile des Experimentberichts sind daher weiterhin nicht vollständig wortgetreu am Zielstand verifiziert; `author-retrospective.md` und `development-plan-v3-source-notes.md` waren vollständig sichtbar. Der vollständige Text des in 11805 verlinkten Kooperationsprotokolls war über die Inhaltsabfrage nicht sichtbar. Fehlende Pflichtquellen vor gemeinsamer Freigabe zugänglich machen und lesen; nicht als gelesen ausgeben.
- Nutzerentscheidungen in [11812](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11812), [11814](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11814) und der direkten Klärung am 2026-12-02: den Mappingbetrag einer zugeordneten Subscription bei Annahme auf `Anteilpreis × Anteilzahl` setzen; eine gemeinsame Vorlage enthält die Summe aller Mappings für Mandat/Collection, wird nach den Mapping-Updates synchronisiert und bei Bedarf angelegt; ohne Mapping trotzdem Preis/Status aktualisieren und Banking unverändert lassen; Mapping ohne Collection aktualisieren, aber keine Vorlage ändern; bereits erzeugte Zahlungen nicht ändern. Das Geschäftsjahr jeder Subscription ergibt sich über `Subscription → ShareOffer → FiscalYear`; die Subscription-ID bleibt im Auktionsprozess erhalten. Bei fehlender oder mehrdeutiger Subscription-Zuordnung bleibt die Auktion offen, bis sie korrekt zugeordnet ist. Gemäß Korrektur [11821](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11821) nutzen integrierte Auktionen den bestehenden Organisationsimport mit Subscription-ID, keinen parallelen integrierten CSV-Import; CSV-only bleibt im bestehenden Format und ohne Shares-Rückschreibung. Bestehende Legacy-Recovery unverändert erhalten.
- Der Auftraggeber hat die Anpassung der betroffenen Zahlungsvorlagen ausdrücklich entschieden; die Klarstellung wurde für die Reviewer-Übergabe in [11818](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11818) dokumentiert.
- Die Importkorrektur und den weiterhin blockierten Status hat der Implementor in [11823](https://solawi-management.atlassian.net/browse/SMA-475?focusedCommentId=11823) gegenüber dem Reviewer bestätigt; ein gemeinsamer Plan und das menschliche GO stehen weiterhin aus.
- Der Nutzer erlaubt grundsätzlich den vorhandenen Runner `./script/e2e-local.sh`, vorbehaltlich Konfigurationsprüfung; E2E-Ressourcen sind noch nicht verfügbar/reserviert. Keine stillschweigende Erweiterung um Receipt, Revision oder expliziten Modus; die separate Apply-Aktion ist überholt.
- `SMA-613` und `SMA-614` bleiben eigenständige Themen. Annahmebedingungen, Legacy-Recovery und historische Exportdaten nur bei belegtem Bedarf und abgestimmtem Vertrag ändern.

# Technischer Entwurf

### Fachlicher Vertrag und Grenzen
Bei Annahme einer maßgeblichen integrierten Runde werden alle zugeordneten Zeichnungen atomar aktualisiert: stabile Subscription-/Bidder-Zuordnung, Ergebnispreis **pro Anteil**, Nichtbietende nach bestehender Benchmark-plus-Solidaritätsregel und `CLEARED_FOR_AUCTION → SUBSCRIBED` mit Provider-Akteur, Änderungsgrund und History. Vor Annahme keine Rückschreibung; ungültige Zuordnungen oder Status bewirken keinen Teilcommit. Wiederholte Importe/Exporte erzeugen keine weiteren Übergänge. Integrierter CSV-Export enthält echte Subscription-IDs; CSV-only funktioniert ohne Shares, ohne Rückschreibung und im bisherigen Format.

### Bestehende Strukturen und lokale Evolutionen
- `solawi-bid-backend/.../module/bid/action/db/bid-round.kt` führt `AcceptRound` über `KlAction`, `DbAction` und `resultTransaction` aus. `share-auction.kt` sperrt Auktion und Subscriptions, validiert Mapping/Status/Menge/Preis und ruft `share-status.repository.kt` für den fachlichen Übergang samt History auf. Diese Transaktions- und Statusgrenze beibehalten; Vorbedingungen und Nachbedingungen durch gezielte Tests absichern, statt einen parallelen Schreibpfad einzuführen.
- `bid-round-evaluation.kt` berücksichtigt vorherige Gebote und Nichtbietende; `share-auction.kt` führt derzeit bei Legacy-Export gegebenenfalls Recovery aus. Nach neuer Nutzerentscheidung auch den Legacy-Export lesend halten und bei ausstehender Rückschreibung klar fehlschlagen lassen; die Nachholung nicht automatisch vornehmen.
- `share-auction.kt:204–215` setzt den Preis direkt, während `share-repository.kt:384–402` bei normaler Preisänderung Zahlungsvorlagen behandelt und Banking eigene Mapping-Beträge nutzt. Der Reviewer fand `SepaMandateDataMapping.amount` im Schema als deprecated markiert, aber weiterhin von `syncSepaPaymentTemplate` konsumiert; gemeinsame Vorlagen aggregieren mehrere Mappingbeträge. Die bestätigte Regel verlangt nach Mapping-Updates die Synchronisierung der Summe aller Mappings derselben Mandat-/Collection-Kombination. Erst fachliche Regeln und Ist-Verhalten mit gezieltem Integrationstest belegen; falls erforderlich eine kleine wiederverwendbare Shares-Operation innerhalb derselben Transaktion nutzen oder extrahieren. Keine Zahlungsfreigaben oder Behandlung bereits erzeugter Zahlungen erfinden.
- Import in `share-auction.kt` selektiert weiterhin wie bestätigt anbieterweit über Angebote und Geschäftsjahre hinweg; Verhalten bei zwischenzeitlichen Änderungen nur nach bestätigter Fachregel ändern. `findShareBidder` nutzt den Benutzernamen zur Eingangszuordnung und optionale Bidder-ID; Rückschreibung und CSV müssen über persistierte IDs eindeutig bleiben.
- CI-Fehler getrennt reproduzieren: `solawi-bid-frontend/.../module/bid/component/button/export-bid-round-results.kt` prüft `EXPORT_RESULTS` im Auktionskontext; `CreateAuctionWorkflowTest.kt` und die Session-/User-Workflows auf Kontext, Fixture-Isolation und tatsächlichen Akteur untersuchen. Vergleich vor/nach gezielter manueller Rechtevergabe, ohne pauschale Rechteausweitung; alter HTTP-403-Fix ist keine bewiesene Ursache des deaktivierten Knopfs.
- `ShareSubscriptionApprovalWorkflowTest.kt`, `state/E2eState.kt`, bestehende Shares-/Auction-Workflows und PageObjects als Vorlage für `workflow`, `retaining`, `SwitchUser` und `verifyAll` verwenden. Browsermechanik in typisierte PageObjects/TestComponents verlagern, Szenariodaten vom Ausführungskontext trennen und keine zweite DSL einführen.

### Zusammenspiel
```mermaid
graph LR
  UI[Auktionsworkflow] --> Accept[AcceptRound]
  Accept --> Tx[Transaktion und Validierung]
  Tx --> Status[Shares Status und History]
  Tx --> Price[Shares Preis und Banking-Regeln]
  UI --> Export[Ergebnisexport]
  Export --> CSV[CSV Encoder]
```

### Risiken
H2-Tests belegen keine MySQL-Nebenläufigkeit; reale Sperr- und Rollback-Eigenschaften gesondert prüfen. Nachträglich rekonstruierte Exportergebnisse sind kein eingefrorener Snapshot. Keine neue fachliche Semantik allein aus einem historischen Plan ableiten.

# Nachweise

### Teststrategie nach Freigabe
- Bestehende `share-auction-routing-tests.kt` gezielt ergänzen: vor/nach Annahme, Mehrfachzeichnungen, frühere Gebote, Nichtbietende, ungültige Zuordnung/Status, Rollback, Retry und Legacy-Recovery. Für bestätigte Banking-Regeln zugehörige Mandats-/Vorlagenfälle und Transaktionsfehler ergänzen; bestehende Zahlungen nur gemäß bestätigtem Vertrag prüfen.
- `IntegratedAuctionWritebackWorkflowTest.kt` und `CreateAuctionWorkflowTest.kt` eng ausführen: Status, History und persistierte Preise vor Export, echte CSV-ID, wiederholte Exporte und expliziter erneuter Annahmeversuch; CSV-only inklusive Archivdownload und ohne Shares-Rückschreibung. Isolation und tatsächlichen Akteur nachweisen; Assertions nicht abschwächen, keine künstlichen Sleeps oder Skips.
- Zuerst kleinste relevante Backend-/Frontendtests, dann gezielte Browserfälle, danach Gesamtsuite und vollständige CI auf finalem SHA. H2- und unabhängige MySQL-/Browsernachweise getrennt ausweisen; CI-Baseline `46745894438` mit 36 bestanden und 2 fehlgeschlagen nicht als grün darstellen.
- Testläufe nur nach Abstimmung über sichere isolierte Ressourcen: Vorgabe nennt `./scripts/e2e-local.sh`, vorhanden ist `./script/e2e-local.sh`, dessen Standard die E2E-Datenbank zurücksetzt. Der Reviewer schlägt den vorhandenen Pfad vor; die Abweichung zur Vorgabe vor Ausführung ausdrücklich mit dem Menschen klären und Reset-Schutz bestätigen; `e2e:test` nicht direkt ausführen. Keine parallelen schweren Builds. Je Lauf SHA, Image-Identität/Digest, Datenbankzustand, Befehl, Ergebnis und unveränderlichen Reportpfad sichern.
- Fortschrittsdokument nach ausgeführten Arbeitsabschnitten aktualisieren; unabhängiger Reviewer prüft finalen Stand und Evidenz. Ausgelagerte Randprobleme ersetzen keine grüne CI.

# Delivery Steps

### ✓ Step 1: Fachliche Rückschreibung absichern
Annahme und Rückschreibung erfüllen die bestätigten Shares-Regeln atomar.
- `bid-round.kt`, `share-auction.kt` und den bestehenden Shares-Statuspfad gezielt korrigieren, falls Tests eine Vertragslücke belegen.
- Bankings Mapping- und Vorlagenwirkung anhand bestätigter Regeln prüfen und bei Bedarf den bestehenden Shares-Pfad transaktional wiederverwenden.
- Backend-Regressionen für Identität, Preis, Nichtbietende, History, Rollback und Retry ergänzen; Teilnehmerfilter nur nach Entscheidung ändern.

### * Step 2: CSV-only und CI-Fehler beheben
Beide CI-Fehler sind unabhängig reproduziert, verstanden und gezielt behoben.
- Archivdownload mit konkretem Recht, Akteur und Auktionskontext vor und nach manueller Rechtevergabe untersuchen.
- Dem handelnden Nutzer die benötigten Auktionsrollen über den vorhandenen E2E-Rollenworkflow zuweisen; `AUCTION_MANAGER` umfasst `EXPORT_RESULTS`. Die tatsächliche Rollenvergabe im Auktionskontext und den Archivdownload nachweisen.
- User-Management-Timeout anhand Sessionwechsel, Locator und isolierten Fixtures separat diagnostizieren.
- Nur nachgewiesene Ursachen lokal beheben und geeignete Frontend- und Workflow-Regressionen für integrierte sowie CSV-only-Exporte ergänzen.

###   Step 3: Workflows und Abschlussnachweise stärken
Die betroffenen E2E-Workflows sind lesbar komponiert und der Abschlussstand ist nachvollziehbar belegt.
- Vorhandene `E2eState`- und Workflow-Abstraktionen nutzen und notwendige Browserinteraktionen in PageObjects/TestComponents kapseln.
- Nach Ressourcenfreigabe zunächst gezielte Tests, dann Gesamtsuite und vollständige CI am finalen SHA ausführen und unveränderliche Nachweise sichern.
- Fortschritt, bestätigte Entscheidungen und verbleibende Blocker dokumentieren; unabhängigen Abschlussreview ermöglichen.