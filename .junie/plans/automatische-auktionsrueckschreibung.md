---
sessionId: session-261201-124938-1ovx
---

# Ziel

### Ziel
Bei Annahme einer integrierten Auktion die zugeordneten Ergebnisse automatisch und atomar auf die jeweiligen `ShareSubscriptions` zurückschreiben – ohne CSV-Export.

Die vorhandene Zuordnung `ShareSubscription → Bidder → Bid` wird verwendet und überprüft. CSV-only bleibt unabhängig vom Share Management. Browser-E2E übernimmt weiterhin der Review-Agent.

# Technisches Vorgehen

### Bestehender Stand
- Der Import in `share-auction.kt` verknüpft Zeichnungen bereits über IDs mit Bietenden; die Rückschreibung wird bisher durch den Export ausgelöst.
- `bid-round.kt` nimmt die Runde bislang ohne diese Rückschreibung an.
- Im Arbeitsbaum ergänzt `share-auction-routing-tests.kt` bereits Assertions unmittelbar nach der Annahme. Der gezielte Test schlug bei Zeile 124 fehl; das ist der Ausgangsnachweis für die noch fehlende Rückschreibung.

### Änderungen
- `bid-round.kt`: Actor an die Annahme übergeben und die Rückschreibung innerhalb derselben Datenbanktransaktion auslösen.
- `share-auction.kt`: bestehende ID-Zuordnung und validierte Rückschreibung als eigenständige Operation nutzen; Ergebnisse einschließlich vorheriger Runden anhand der Bieter-ID zuordnen.
- Schreibberechtigung, Organisation, Status und Ergebnis prüfen; bei Fehlern müssen Annahme und sämtliche Änderungen zurückrollen.
- Das bestehende Idempotenzflag beibehalten. Der Export bleibt für neu angenommene Auktionen lesend und erhält die Wiederherstellung für bereits angenommene Altfälle mit ausstehender Rückschreibung.

```mermaid
graph LR
  Import --> Zuordnung
  Gebote --> Zuordnung
  Annahme --> Transaktion
  Zuordnung --> Transaktion
  Transaktion --> Zeichnungen
  Export --> Ergebnisse
  Export --> AltfallRecovery
```

### Risiken
Bestehende uncommittete Teständerungen erhalten. Das Altfall-Recovery darf ausstehende Rückschreibungen nicht verlieren; Berechtigungen und Atomarität müssen dabei gewahrt bleiben.

# Prüfungen

### Backend
- `ShareAuctionRoutingTests` erweitert prüfen: unterschiedliche Ergebnisse gleichnamiger Zeichnungen stehen unmittelbar nach Annahme und vor Export korrekt in Preis, Status und Historie.
- Fehlende, fremde oder doppelte Zuordnung, ungültiger Status und fehlende Schreibrechte lehnen die Annahme ohne Teiländerungen ab. Wiederholte Exporte ändern nichts; CSV-only funktioniert weiterhin.
- Gezielter Lauf: `./gradlew :solawi-bid-backend:apiTest --tests org.solyton.solawi.bid.module.bid.routing.ShareAuctionRoutingTests -PignoreFailuresInTests=false`. Ressourcenlage vor dem Lauf prüfen und keine parallelen Builds starten.

### Übergabe
Ergebnisse und offene Nachweise dokumentieren. Kein E2E-Lauf und kein Eingriff in die gemeinsame Review-Instanz; den Review-Agenten mit dem Fix-Commit und dem Prüfauftrag zur automatischen Rückschreibung vor Export beauftragen.

# Delivery Steps

### ✓ Step 1: Rückschreibung bei Annahme implementieren
Die Annahme einer integrierten Auktion schreibt Ergebnisse ohne Export atomar zurück.

- Bestehende ID-Zuordnung und validierte Rückschreibung in `share-auction.kt` wiederverwenden.
- `bid-round.kt` um Actor, Berechtigungsprüfung und Rückschreibung in derselben Transaktion ergänzen.
- Die vorhandenen Assertions unmittelbar nach Annahme erhalten und gezielt prüfen.

### ✓ Step 2: Altfall und Fehlerfälle absichern
Wiederholungen bleiben idempotent und ungültige Annahmen verändern keine Daten.

- Export als lesenden Pfad für neue Annahmen und als Recovery für bereits angenommene Altfälle erhalten.
- `share-auction-routing-tests.kt` um Zuordnungs-, Status-, Berechtigungs-, Rollback-, Wiederholungs- und CSV-only-Fälle erweitern.
- Bei sicherer Speicherlage den gezielten Routingtest ausführen und tatsächliche Ergebnisse dokumentieren.

### ✓ Step 3: Prüfstand an Review übergeben
Der Review-Agent erhält einen nachvollziehbaren Prüfauftrag für den korrigierten Stand.

- Befunde, Testbefehle und offene Nachweise im Fortschrittsdokument festhalten.
- Prüfbaren Stand committen und eine eindeutige Übergabe mit Fix-Commit und erwartetem E2E-Nachweis erstellen.
- Die gemeinsame E2E-Instanz nicht selbst verwenden.