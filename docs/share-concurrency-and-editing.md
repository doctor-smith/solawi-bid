# Gleichzeitige Bearbeitung und Shares

Stand: 29.11.2026. Diese Notiz unterscheidet die laufende technische Absicherung von einer späteren Benutzerfunktion.

## 1. Warum gibt es zwei verschiedene Probleme?

Zwei Personen können nahezu gleichzeitig mit demselben Anteilsangebot arbeiten. Beispielsweise ändert eine Person das Geschäftsjahr, während eine andere ein Abo für das bisherige Jahr anlegt. Ohne eine gemeinsame Absicherung können beide Aktionen ihre Prüfungen bestehen, obwohl Angebot und Abo am Ende auf unterschiedliche Jahre zeigen.

Davon zu unterscheiden ist die Benutzeroberfläche: Dort soll später erkennbar sein, dass jemand einen Datensatz bearbeitet, und eine gleichzeitige Bearbeitung gesperrt werden. Diese Funktion ist noch nicht implementiert.

## 2. Fachliche Regel

Der Nutzer hat bestätigt: **Das Geschäftsjahr eines Anteilsangebots darf nicht geändert werden, sobald ein Abo dieses Angebot referenziert.** Für ein Angebot ohne Abos bleibt eine Jahresänderung möglich. Andere zulässige Änderungen, etwa am Preis, sollen dadurch nicht generell blockiert werden.

## 3. Datenbank-Transaktionen

Eine Datenbanktransaktion fasst Prüfungen und Änderungen zusammen: Entweder werden sie gemeinsam übernommen (`Commit`) oder bei einem Fehler zurückgenommen (`Rollback`). Bei gleichzeitigen Transaktionen genügt es allerdings nicht, nur nach bestehenden Abos zu suchen: Eine andere Transaktion könnte unmittelbar danach ein Abo anlegen.

Der implementierte Schutz verwendet eine gemeinsame Zeilensperre auf dem betroffenen Angebot. Die beteiligten Schreibwege fordern diese Sperre **vor** dem Lesen und Prüfen der maßgeblichen Werte an und halten sie bis zum Ende ihrer Transaktion:

1. Angebotsänderung: Angebot sperren, aktuelle Daten lesen, nach referenzierenden Abos suchen und eine unzulässige Jahresänderung ablehnen.
2. Aboanlage oder -änderung: Zielangebot sperren, aktuelles Angebotsjahr prüfen und erst danach das Abo speichern.
3. Import und Rollover: dieselbe Sperrregel vor dem Zuordnen beziehungsweise Erstellen eines Abos verwenden. Bei mehreren Angeboten ist eine einheitliche Reihenfolge der Sperren wichtig, um Deadlocks zu vermeiden.

Eine zweite Transaktion, die dasselbe Angebot benötigt, wartet auf die erste. Danach muss sie die **aktuellen** Daten erneut prüfen; bereits vorher geladene Werte können veraltet sein. Verschiedene Angebote müssen nicht unnötig gegenseitig blockiert werden.

**Status:** Die Prüfung verweigert eine Jahresänderung bei bestehenden Abos mit HTTP `409 Conflict`. Angebot, Aboanlage und -änderung, Import und Rollover verwenden die gemeinsame Angebotssperre. Bestehende, möglicherweise bereits abweichende Daten werden dadurch nicht automatisch repariert. Parallele Änderungen von Zuständen oder Berechtigungen außerhalb dieser Jahresregel sind durch den Nachweis nicht generell abgesichert.

## 4. Concurrency-Tests

H2-Tests allein belegen nicht, wie sich MySQL-Sperren verhalten. Für den Nachweis wurde eine separate temporäre Datenbank im isolierten E2E-MySQL-Container angelegt und nur das Schema ohne bestehende Nutzdaten übernommen; die vorhandene E2E- und die Entwicklungsdatenbank blieben dabei unangetastet. Der Nutzer hat das Anlegen und anschließende Löschen dieser separaten Datenbank freigegeben; sie wurde danach entfernt.

Der Container meldet MySQL `9.7.0` und `InnoDB`. Die Tests verwenden ausdrücklich die von der Anwendung konfigurierte Isolation `READ_COMMITTED`, statt sich auf den abweichenden Server-Standard zu verlassen. Zwei unabhängige Transaktionen werden kontrolliert koordiniert; anschließend wird der gespeicherte Zustand geprüft.

Acht MySQL-Tests bestehen: Angebotsänderung gegenüber Aboanlage, Abo-Umhängen, Import und Rollover in jeweils beiden Reihenfolgen. Für die neu hinzugefügten Konfliktfälle wurde der Fehler vor der jeweiligen Korrektur reproduziert. Außerdem bestanden sieben Shares-API-, 28 Import- und sechs Rollover-Tests sowie die vollständigen Backend-Testgruppen und 36 E2E-Tests. Der MySQL-Nachweis deckt noch nicht alle Varianten ab, insbesondere Import-Override und parallele Mehrfachimporte; die Sicherheitsabnahme insgesamt bleibt offen.

## 5. Später: Bearbeitungssperre und WebSocket

Nach der SMA-596-Abnahme soll eine eigene Funktion anzeigen, welcher Datensatz gerade bearbeitet wird, und andere Nutzer währenddessen am Bearbeiten hindern. Die Kommunikation soll über WebSockets erfolgen; die Implementierung soll den funktionalen Vorgaben des [CSA-Entwurfs](https://github.com/doctor-smith/compositional-software-architecture) folgen. Der Entwurf ist per SSH erreichbar, wurde für diese Notiz aber noch nicht ausgewertet.

Der Nutzer hat festgelegt, dass die Bearbeitungssperren in einer Datenbanktabelle gespeichert werden sollen. Dafür ist bei der späteren Implementierung eine Migration erforderlich. Weder diese Tabelle noch die Migration oder die WebSocket-Funktion sind bisher implementiert. Die kurzfristigen Transaktionssperren aus Abschnitt 3 verwenden dagegen Zeilensperren auf den bestehenden Tabellen und benötigen keine eigene Lock-Tabelle.

Ein WebSocket ist eine dauerhafte Verbindung, über die Server und Browser Ereignisse austauschen können, ohne für jede Änderung eine neue Anfrage zu starten. Eine denkbare Folge ist: Bearbeitung anfordern, Berechtigung und Sperre serverseitig prüfen, Ergebnis an berechtigte Beteiligte melden und die Sperre beim Abschluss wieder freigeben. Verhalten bei Verbindungsabbruch, mehreren Browser-Tabs, Zeitüberschreitung und Neustart sowie die genaue Anzeige und der Datenumfang sind noch zu entwerfen und abzustimmen.

Eine WebSocket-Benachrichtigung allein garantiert keine sichere Sperre: Verbindungen können ausfallen und direkte API-Aufrufe die Oberfläche umgehen. Die fachliche Regel und ihre transaktionale Durchsetzung müssen deshalb unabhängig von der späteren Benutzerfunktion bestehen bleiben.

## 6. Offene Sicherheitsprüfung

Bei Shares-Schreiboperationen werden Berechtigungen für gespeicherte Zuordnungen derzeit in einer anderen Transaktion als die eigentliche Änderung ermittelt. Ändert sich eine maßgebliche Zuordnung gleichzeitig, kann eine Zeitlücke zwischen Prüfung und Verwendung entstehen. **Die Ausnutzbarkeit und konkrete Auswirkung sind noch nicht nachgewiesen** und müssen unabhängig von der Geschäftsjahrregel bewertet werden.