# DungeonCrawler – Plugin + Resource Pack für Paper 26.3

Ein Dungeon-Crawler-Modus in der Ego-Perspektive. Er ist nur in bestimmten Welten aktiv, außerhalb bleibt alles normales Minecraft.

![HUD-Vorschau](docs/hud-vorschau.png)

## Funktionen

| Bereich | Was es macht |
|---|---|
| **Lebenskugel** | Statt Herzen eine große Kugel links neben der Hotbar, mit Lebenspunkten als Zahl. Herzen, Hunger, Rüstung, Luft und Erfahrungsleiste werden vom Pack ausgeblendet. Rechts: Stufe (★) und Kristalle. |
| **Feste Slots** | 1 Nahkampfwaffe · 2 Bogen/Armbrust · 3–5 Artefakte · 6 Heiltrank · 7 und 8 Trankgürtel · 9 Ausrüstungsmenü · Nebenhand: dritter Trank (Taste F). Das Inventar ist gesperrt, Pfeile sind unendlich. |
| **Heiltrank** | Rechtsklick heilt 45 %, danach 25 s Abklingzeit (wird auf dem Item angezeigt). |
| **Artefakte** | 18 Artefakte, jedes mit eigener Abklingzeit: Heilkreis, Flammenwelle, Erdstoß, Windschritt, Pfeilhagel, Giftnebel, Donnerruf, Wolfsruf und neu Raureifring (Eissplitter frieren Gegner ein), Klingenwirbel (kreisende Klingen), Irrlichtlaterne (schwebende Laterne schießt auf Gegner), Bollwerkglocke (Lichtglocke, 40 % weniger Schaden für die Gruppe) und Sternenanker (Anker stürzt herab und zieht Gegner zusammen). Neu in 1.3.0: Zeitsanduhr (schwebende Sanduhr verlangsamt alle Gegner in der Zone), Glutmeteor (glühender Brocken schlägt am Ziel ein), Dornenranke (Ranken halten Gegner in einer Linie fest), Schattensprung (Sprung nach vorne, ein Schatten lenkt die Gegner ab) und das **Totem der Wiederkehr**. Die Effekte sind aus Block-Displays gebaut. |
| **Totem der Wiederkehr** | Einzigartiges Artefakt, deutlich teurer als andere (Preisfaktor 2,5) und seltener im Angebot. Es wirkt von selbst: Steckt es in einem Artefakt-Platz und ist bereit, fängt es tödlichen Schaden ab wie ein Totem, heilt auf 50 % und macht 10 Sekunden unverwundbar. In Missionen rettet es, bevor ein gemeinsames Leben verloren geht. Danach 240 s Abklingzeit (in `artifacts.yml` einstellbar). |
| **Ausrüstung** | 35 Waffen und Rüstungen mit *Stärke* und Seltenheit (gewöhnlich, selten, einzigartig). Neu: Knochenkeule, Dornenlanze, Glockenschläger, Mondsichel (Lebensraub), Funkenrapier (Feuerklinge), Sirenenbogen (Mehrfachschuss), Raureif-Armbrust (Frostpfeil). Neu in 1.3.0: Nebelklinge, Zahnradhammer, Wurzelstab, Richtbeil (Hinrichtung), Bebenkeule (Erschütterung), Dornenbogen, Echobogen (Abpraller), Funkenarmbrust (Sprengpfeil) und die Rüstungen Pilgerkutte, Moosmantel, Zahnradharnisch, Sternenwacht (Letztes Gefecht) und Kristallweste (Kristallmagnet). |
| **Ganze Rüstung** | Neu in 1.5.0: Wer eine Rüstung trägt, trägt das ganze Set sichtbar: Helm, Brustteil, Hose und Stiefel, mit eigenen Texturen aus dem Pack (Stile Leder, Kettenhemd, Platte, Robe, Kristall). Helm, Hose und Stiefel sind reine Optik, die Werte stecken im Brustteil. Abschalten mit `player.full-armor-set: false`. |
| **Beute-Waffen** | Neu in 1.5.0: 12 Waffen, die es **nur** als Beute von Spezialgegnern und Bossen gibt (nie im Shop, in Glückskisten, Geschenken oder Missionsbelohnungen): Ambosshammer, Schlackenspalter, Böenklinge, Gezeitendreizack, Sonnenzepter, Splitterdolche, Geistersäbel, Greifenschwinge, Skarabäusbogen, Prismabogen, Muschelarmbrust, Kanonenarmbrust. Jeder neue Boss lässt eine seiner zwei Waffen sicher fallen, die Spezialgegner seiner Mission mit kleiner Chance. In `items.yml` markiert `drop-only: true` eine Waffe als Beute-Waffe. |
| **Waffen-Drops** | Gegner lassen Waffen fallen, nach Drop-Tabellen pro Gegner in `loot.yml` (Chance, Item-Typen oder feste Item-Liste, Gewichte für gewöhnlich/selten/einzigartig). Bosse lassen immer eine Waffe fallen, jeder Boss aus seiner eigenen Themen-Liste. Die Waffe gehört dem Spieler mit dem letzten Treffer und kommt beim Aufheben ins Lager (ist es voll, gibt es Kristalle). |
| **Lebensleisten** | Über Monstern, Spezialgegnern und Mitspielern schwebt eine Lebensleiste (Text-Display mit Pack-Schrift). Spezialgegner haben eine orange, normale Monster eine rote, Spieler eine grüne Leiste mit Zahl. Die eigene Leiste sieht man nicht. Sichtweite 24 Blöcke, alles in `config.yml → healthbars` einstellbar. |
| **Geschenkladen** | Päckchenpackerin Lotte (`/dc shop setzen geschenkladen`) verpackt Ausrüstung aus dem Lager, Kristalle oder ein Überraschungspaket (zufälliges Item passend zur Stufe des Empfängers) in eines von 8 Geschenkpapieren und schickt es einem Mitspieler, **auch wenn er offline ist**. Offline-Spieler bekommen beim nächsten Login einen Hinweis. Das Papier wählt man auf einer eigenen Seite aus. Verpacken kostet 15 Kristalle. Der Empfänger bekommt eine Nachricht mit [Auspacken] und öffnet das Postfach im Laden oder mit `/dc geschenke`. Neben dem Laden steht ein Stapel Pakete aus Block-Displays. |
| **Verzauberungen** | 19 eigene Verzauberungen (Schärfe, Lebensraub, Mehrfachschuss, Vitalität …, neu: Erschütterung, Hinrichtung, Sprengpfeil, Abpraller, Letztes Gefecht, Kristallmagnet), jeweils Stufe I–III. Bezahlt wird mit Verzauberungspunkten aus Stufenaufstiegen. Beim Zerlegen bekommt man alle Punkte zurück. |
| **Währung** | Virtuelle *Kristalle*. Monster lassen sie fallen, man sammelt sie im Vorbeilaufen ein. Der Kontostand steht im HUD. |
| **Händler** | Schmiedin (Waffen, Bögen, Rüstung), Runenhändler (Artefakte), Verzauberin, Kartentisch (Missionen). Jeder Händler hat 3 Angebote, eine Glückskiste und „Angebote erneuern“. Mit jedem Kauf steigen die Preise. |
| **Trank-Händler** | Kräuterbrauer Fennick verkauft 9 wiederverwendbare Tränke, jeder mit eigenem Flaschen-Design: Glutsud (+30 % Schaden, 20 s, Abklingzeit 60 s), Windtinktur (+35 % Tempo, 20 s, 45 s), Steinhaut-Elixier (30 % weniger Schaden, 15 s, 50 s), Moostrunk (heilt 40 % über 10 s, 40 s) und Uhrwerk-Phiole (alle Artefakte sofort bereit, 90 s), neu in 1.3.0: Bernstein-Tonikum (Schild aus 35 % Extra-Leben), Blutbeerensaft (Treffer heilen 20 % des Schadens), Nebeltrunk (8 s getarnt, normale Gegner verlieren dich aus den Augen, bis du angreifst) und Dornensaft (60 % des Schadens gehen zurück). Einmal gekauft, bleibt ein Trank dauerhaft und wird wie der Heiltrank nicht verbraucht, sondern lädt sich wieder auf. Bis zu **3 Tränke** stecken gleichzeitig im Trankgürtel: Slot 7 und Slot 8 (Rechtsklick trinkt) und die Nebenhand (Taste F trinkt). Welche drei es sind, wählt man beim Händler durch Anklicken oder mit Schleichen + Rechtsklick auf Slot 7/8. Nach jedem Trank sind die anderen 3 s gesperrt, der Heiltrank bleibt davon unberührt. Alles in `shops.yml` einstellbar. |
| **Missionen** | 15 Missionen, am Kartentisch von leicht nach schwer sortiert. Neu in 1.6.0 sind drei Einstiegsmissionen, die leichter sind als alle bisherigen: *Verlassener Hof* (Stärke 1, Zombies und ein Anführer-Zombie), *Pilzgrotte* (Stärke 2, Spinnen und Schleime, kein Boss) und *Räuberlager* (Stärke 2, Plünderer mit einem Räuberhauptmann). Je drei kurze Wellen, wenige Spezialgegner. Neu in 1.5.0: Glutschlund, Sturmspitze, Gezeitentempel, Sonnengrab, Kristallkluft, Nebelhafen. Wellen mit Monstern, meist eine Bosswelle, 3 gemeinsame Leben für die Gruppe (statt zu sterben, wird man zurückgesetzt). Drei Schwierigkeitsgrade, Belohnung in Kristallen, Erfahrung und Items. Spieler im Umkreis von 10 Blöcken bekommen eine Einladung im Chat (Annehmen/Ablehnen, 20 Sekunden) und werden nicht mehr automatisch mitgezogen. |
| **Missions-Strukturen** | Neu in 1.4.0: Jede Mission hat eine eigene Struktur aus normalen Blöcken. Sie entsteht beim **ersten Start** der Mission in der Dungeon-Welt (rund 200 Blöcke vom Lager entfernt, möglichst trockenes und flaches Gelände) und wird danach immer wiederverwendet. Der Startpunkt liegt in der Struktur, die Gegner erscheinen an festen Punkten darin. *Stollenhalle* (Verfallene Mine: Abbauhalle mit Stützbalken, Erzadern, Gleis, Geröll und Förderkorb), *Pfahlwacht* (Sumpfwacht: Moorlager hinter einer Mangroven-Palisade mit Tümpeln, Wachturm auf Stelzen und Bohlensteg), *Eishof* (Frostzitadelle: Burghof aus Packeis mit Ecktürmen, Zinnen, gefrorenem Brunnen und Torhaus), *Netzhain* (Nebelforst: Lichtung zwischen Riesenbäumen mit Netzdach, Steinkreis, Eikokons und Jägerunterstand), *Gruftsaal* (Vergessene Gruft: Gewölbe mit Pfeilern, Grabnischen, Sarkophagen, Altar und vergitterter Treppe), *Zahnwerkhalle* (Uhrwerkhallen: Kupferhalle mit Zifferblatt im Boden, Zahnrädern an den Wänden, Rohren und Wartungsbühne). Neu in 1.5.0: *Aschekessel* (Glutschlund: Vulkankessel mit Lavagraben, Brücken und Essen), *Windkanzel* (Sturmspitze: Bergkanzel mit Säulenring, Wimpeln und Glockenwarte), *Flutsaal* (Gezeitentempel: Prismarinsaal mit Wasserbecken und Gezeitenaltar), *Sonnenhof* (Sonnengrab: Grabhof mit Sonnenscheibe, Obelisken und Grabkammer), *Splitterkrater* (Kristallkluft: aufgebrochener Geode mit Kristalltürmen), *Wrackhafen* (Nebelhafen: Holzsteg mit gestrandetem Geisterschiff). Neu in 1.6.0: *Gehöft* (Verlassener Hof: umzäunter Bauernhof mit Scheune, Feldern, Brunnen und Vogelscheuche), *Pilzhöhle* (Pilzgrotte: Höhle mit Riesenpilzen, Tropfsteinen und Sporentümpel), *Zeltlager* (Räuberlager: Palisade mit Stoffzelten, Lagerfeuer, Zielscheiben und Wachturm). Seit 1.6.0 ist jede Struktur um neue Bereiche rund um den bisherigen Kern erweitert (rund 55 statt 35 Blöcke Kantenlänge), siehe Änderungen. Eine unsichtbare Barriere (Wand am Rand, Decke darüber) hält alle im Missionsgebiet; abschaltbar mit `structures.barrier: false`. Eigene Missionen bekommen einen schlichten *Steinring*. Unsichtbare Lichtblöcke verhindern, dass darin von selbst Monster entstehen. Einstellungen in `config.yml → structures`, Bauplan pro Mission mit `structure:` in `missions.yml` (`none` = alter Startpunkt). |
| **Besonderheiten der Missionen** | Jede der 15 Missionen hat eine eigene Funktion, die den Kampf verändert: die große Uhr in den Uhrwerkhallen, Flut und Ebbe im Gezeitentempel, Sturmböen auf der Sturmspitze und mehr. Siehe *Besonderheiten der Missionen*. |
| **PvP-Arena** | Duelle eins gegen eins, erreichbar über den Kartentisch (Schwert-Symbol) oder `/dc arena`: Gegner suchen oder einen Mitspieler direkt herausfordern. Gekämpft wird mit der eigenen Ausrüstung, beide starten mit vollem Leben und ohne Abklingzeiten. **Wer verliert, verliert nichts**, auch keine Score-Punkte. Der Sieger bekommt Punkte, Kristalle, Erfahrung und mit etwas Glück ein Item, gewichtet nach dem Score-Unterschied (siehe *PvP-Arena*). Mit Rangliste. Ohne Mitspieler geht es gegen einen NPC in Spielerform, dessen Können und Ausrüstung du im Menü einstellst. Dazu kommen Team-Kämpfe: zwei Teams aus Spielern, NPCs und Monstern, beliebig gemischt. |
| **Quests** | Jeden Tag 3 und jede Woche 2 zufällige Aufgaben, dazu 15 einmalige Abenteuer (eine Quest pro Mission) und 15 Meilensteine. Belohnung: Kristalle, Erfahrung, Verzauberungspunkte und Items. Siehe *Quests*. |
| **Bosse & Spezialgegner** | 10 eigene Bosse mit mehreren Phasen und 22 Elite-Gegner, gebaut aus Block-Displays (keine eigenen Texturen nötig). Gefährliche Angriffe werden vorher am Boden angezeigt. Details siehe unten. |
| **Bedrock-Spieler** | Wer über Geyser verbunden ist, sieht eigene Item-Bilder, Rüstungen, Bosse und Effekte und kann alles bedienen. Details unter *Bedrock-Spieler*. |
| **Datensicherheit** | Das normale Inventar wird beim Betreten gesichert und beim Verlassen wiederhergestellt, auch nach einem Absturz oder Logout. |

## Installation

1. `DungeonCrawler-1.13.1.jar` (aus dem [Release](https://github.com/6wkjbnr5f7-arch/dungeon_crawler/releases/latest)) in den Ordner `plugins/` des Servers legen.
2. Server starten. Die Welt **`dungeon`** wird automatisch angelegt (in `config.yml → worlds` änderbar).
3. **Resource Pack:** Spieler laden das Pack direkt aus dem [GitHub-Release](https://github.com/6wkjbnr5f7-arch/dungeon_crawler/releases) der installierten Plugin-Version. Es muss kein Port geöffnet werden. Beim Start prüft das Plugin, ob die Datei erreichbar ist und zum Plugin passt, und warnt sonst im Log.
   - Eigenes Hosting: `plugins/DungeonCrawler/pack.zip` hochladen (Direktlink!) und die URL bei `resource-pack.url-override` eintragen.
   - Alter Weg ohne Internet-Download: `resource-pack.mode: builtin` startet den eingebauten Webserver auf Port 8163 (muss dann von außen erreichbar sein).
4. Spieler müssen in der Serverliste „Server-Ressourcenpakete: Aktiviert“ (bzw. „Abfragen“) eingestellt haben.

### Bedrock-Spieler (Geyser und Floodgate)

Läuft Geyser als Plugin auf demselben Server, ist nichts einzurichten: `Geyser-Spigot.jar` und `floodgate-spigot.jar` liegen wie gewohnt in `plugins/`, das Bedrock-Pack steckt im Plugin-JAR und wird von Geyser beim Verbinden verschickt. Benötigt wird ein aktuelles Geyser (API 2.11 oder neuer). Mit `/dc bedrock` sieht ein Admin, ob Pack, Items und Block-Modelle angemeldet sind.

Was für Bedrock-Spieler anders ist:

- **Anzeige:** Leben, Stufe und Kristalle stehen als einfache Zeile über der Hotbar, die Herzen bleiben sichtbar. Menüs haben normale Titel ohne Hintergrundbild, Lebensleisten bestehen aus farbigen Strichen.
- **Dritter Trank:** Statt Taste F schleichen und das Ausrüstungs-Item (Slot 9) benutzen.
- **Zerlegen:** Im Ausrüstungsmenü gibt es unten links einen Schalter für den Zerlegen-Modus.
- **Einladungen:** Ein Fenster mit *Annehmen* und *Ablehnen*, weil sich Chat-Links dort nicht anklicken lassen.

Läuft Geyser auf einem Proxy, erkennt das Plugin Bedrock-Spieler nur über Floodgate auf dem Paper-Server. Anzeige und Bedienung werden dann angepasst, eigene Item-Bilder und Boss-Modelle gibt es in diesem Aufbau nicht.

## Einrichtung im Spiel (als OP)

```
/mvtp dungeon            (oder ein anderer Weg in die Welt "dungeon")
/dc bauen                Baumodus: normales Inventar, Blöcke setzen erlaubt (bleibt an, auch nach Neuverbinden)
   … Lager bauen …
/dc setcamp              Lager = Rückkehrpunkt nach Missionen und nach dem Tod
/dc shop setzen schmiedin
/dc shop setzen runenhaendler
/dc shop setzen verzauberer
/dc shop setzen kartentisch
/dc shop setzen trankhaendler
/dc shop setzen geschenkladen
/dc shop setzen questgeberin
/dc bauen                Baumodus wieder aus
```

Missionen brauchen seit 1.4.0 keine Einrichtung mehr: Beim ersten Start entsteht ihre Struktur von selbst.
Wer eine Struktur an einer bestimmten Stelle haben will, stellt sich dort hin und nutzt `/dc mission struktur-hier <id>`
(der Block unter den Füßen wird zur Bodenhöhe). Mit `structures.enabled: false` oder `structure: none` gilt wieder der alte Weg
mit `/dc mission start-setzen <id>` und `/dc mission spawn-hinzu <id>`.

Spieler öffnen die Missionen am Kartentisch oder mit `/dc missionen`.

### Alle Befehle

| Befehl | Zweck |
|---|---|
| `/dc ausruestung` | Ausrüstung & Lager (auch über Hotbar-Slot 9) |
| `/dc missionen` | Missionsauswahl inkl. Schwierigkeit |
| `/dc kristalle` | Kontostand, Stufe, Punkte |
| `/dc verlassen` | Laufende Mission verlassen oder im Duell aufgeben |
| `/dc arena` | PvP-Arena öffnen; auch `/dc arena npc\|team\|suchen\|abbrechen\|fordern <spieler>\|annehmen\|ablehnen\|rangliste` |
| `/dc quests` | Quests ansehen und Belohnungen abholen |
| `/dc geschenke` | Postfach mit erhaltenen Geschenken |
| `/dc annehmen` / `/dc ablehnen` | Missions-Einladung annehmen oder ablehnen (auch per Klick im Chat) |
| `/dc bedrock` | Zeigt, ob Geyser und Floodgate erkannt sind und was angemeldet wurde (Admin) |
| `/dc setcamp` · `/dc bauen` · `/dc reload` · `/dc pack` | Admin |
| `/dc shop setzen <typ>` · `/dc shop entfernen` | Händler aufstellen/entfernen |
| `/dc mission liste\|neu\|start-setzen\|spawn-hinzu\|spawns-leeren\|starten <id>` | Missionen verwalten |
| `/dc mission struktur-hier\|struktur-neu\|struktur-tp\|struktur-vergessen <id>` | Missions-Struktur an der eigenen Position bauen, an derselben Stelle neu bauen, hinteleportieren, vergessen (beim nächsten Start entsteht eine neue; die alten Blöcke bleiben). Geht auch mit der Arena, ID `pvp-arena` |
| `/dc gegner liste` · `/dc gegner spawnen <id> [anzahl]` · `/dc gegner entfernen [radius]` | Bosse/Spezialgegner testen |
| `/dc quests neu <spieler>` · `/dc quests fertig <spieler> <id>` | Quests neu auswürfeln bzw. als geschafft setzen (Admin) |
| `/dc kristalle-geben <spieler> <menge>` · `/dc item <spieler> <id> [stärke]` · `/dc punkte <spieler> <n>` | Zum Testen |

Berechtigungen: `dungeoncrawler.play` (Standard: alle), `dungeoncrawler.admin` (Standard: OP).

## Besonderheiten der Missionen

Name und Kurzhinweis stehen am Kartentisch, die Erklärung kommt beim Start der Mission. Eine zweite Leiste oben zeigt den Stand.

| Mission | Besonderheit | Wirkung |
|---|---|---|
| Verlassener Hof | **Erntegaben** | Goldene Garben heilen die Gruppe und stärken, wer sie einsammelt. Erwischt sie ein Gegner, wird er stärker. |
| Pilzgrotte | **Sprungpilze** | Rote Pilze schleudern dich hoch, die Landung trifft alle Gegner ringsum. Überreife Pilze platzen. |
| Räuberlager | **Signalfeuer** | Daneben stehen löscht das Feuer, sonst kommt Verstärkung (ohne Beute). |
| Verfallene Mine | **Einsturzgefahr** | Brocken stürzen auf markierte Kreise und treffen auch Gegner, die du hineinlockst. |
| Nebelforst | **Klebriger Nebel** | Wer im Nebel stehen bleibt, klebt fest. Laternenlicht schützt, Gegner darin sind verwundbarer. |
| Sumpfwacht | **Wachfeuer** | Hell heilt und stärkt es euch, erloschen macht es die Gegner schneller und stärker. |
| Vergessene Gruft | **Ruhelose Seelen** | Acht eingesammelte Seelen lösen einen Seelensturm aus. Liegengebliebene stehen als Skelett wieder auf. |
| Glutschlund | **Schmiedehitze** | Ab 60 % Hitze 30 % mehr Schaden und brennende Gegner, bei 100 % verbrennst du. Blaue Becken kühlen. |
| Frostzitadelle | **Schneesturm** | Nur an Feuerschalen bist du sicher, und jede brennt nur kurz. |
| Sturmspitze | **Sturmböen** | Der Wind schiebt alle weg, danach schlagen Blitze ein. Hinter Säulen ist Windschatten. |
| Uhrwerkhallen | **Die große Uhr** | Ein Zeiger fegt über das Zifferblatt. Wer die goldene Stunde vor dem Gong berührt, hält für die Gegner die Zeit an. Sonst läuft sie für sie schneller. |
| Gezeitentempel | **Gezeiten** | Der Saal läuft regelmäßig mit Wasser voll. Darin sind Gegner gefährlicher, eine Perle macht dich schnell und stark. Bei Ebbe sind die Gegner kurz geschwächt. |
| Sonnengrab | **Mittagsglut** | Zur Mittagszeit verbrennt die Sonne alles unter freiem Himmel, auch Gegner. |
| Kristallkluft | **Kristalllied** | Vier Kristalle singen eine Tonfolge. Richtig nachgelaufen trifft ein Klangstoß alle Gegner, ein falscher Ton lässt Splitter regnen. |
| Nebelhafen | **Geisterschiff** | Kanonenkugeln fegen durch markierte Bahnen und treffen auch Gegner. |

- In Bosswellen kommen die Ereignisse etwas seltener. Bosse verlieren dadurch nur ein Fünftel des Lebensanteils.
- `config.yml → mechanics` schaltet alles ab oder ändert Schaden (`damage-multiplier`) und Abstände (`interval-multiplier`).
- `mechanic:` in `missions.yml` gibt einer Mission eine andere Besonderheit oder mit `none` keine. Das geht auch bei eigenen Missionen.

## PvP-Arena

Die Arena *Klingenrund* entsteht beim ersten Duell von selbst in der Dungeon-Welt. Es läuft immer ein Duell, weitere Paare warten der Reihe nach. Nach dem Kampf kommen beide dorthin zurück, wo sie vorher waren.

Jeder beginnt mit Score 0. Ein Sieg gegen einen gleich starken Gegner bringt 20 Punkte, 60 Kristalle, 40 Erfahrung und 20 % Chance auf ein Item. Alle vier Werte werden mit demselben Faktor gewichtet:

| Score des Gegners im Vergleich zu deinem | Faktor | Punkte | Kristalle |
|---|---|---|---|
| 200 höher | 1,82 | 36 | 109 |
| 100 höher | 1,52 | 30 | 91 |
| gleich | 1 | 20 | 60 |
| 100 niedriger | 0,48 | 10 | 29 |
| 200 niedriger | 0,18 | 4 | 11 |

- Nach 5 Minuten gewinnt, wer anteilig mehr Leben hat; bei Gleichstand ändert sich nichts.
- Wer aufgibt oder die Verbindung verliert, hat verloren (vor dem Startsignal wird das Duell nur abgebrochen).
- Ab dem vierten Sieg gegen denselben Gegner innerhalb einer Stunde halbieren sich Punkte und Belohnung mit jedem weiteren Sieg, damit sich abgesprochene Kämpfe nicht lohnen.
- Schaden zwischen Spielern ist halbiert, das Totem der Wiederkehr wirkt im Duell nicht, und die Ausrüstung lässt sich während des Kampfes nicht wechseln.

Alles steht in `config.yml → arena`, die Punkte liegen in `arena-rangliste.yml`.

### Kämpfe gegen NPCs

Im Arena-Menü (oder mit `/dc arena npc`) stellst du einen NPC-Gegner in Spielerform ein:

- **Können** in fünf Stufen (Anfänger, Geübt, Erfahren, Meister, Legende): Reaktion, Treffsicherheit, Ausweichen, Sprungtreffer und wie überlegt er Artefakte und Tränke einsetzt.
- **Ausrüstung** als fertiges Paket (Einfach, Solide, Stark, Meisterhaft, passend zur Stärke deiner eigenen) oder genau wie deine. Danach lässt sich jedes Teil einzeln ändern: Nahkampfwaffe, Fernkampfwaffe, Rüstung, drei Artefakte und drei Tränke; dazu Stärke und Verzauberungsstufe. Die Einstellung bleibt gespeichert.

Der NPC kämpft nach denselben Regeln wie ein Spieler: gleiche Schadensberechnung, gleiche Abklingzeiten, Heiltrank inklusive. Er findet um die Deckung herum und wechselt zwischen Nah- und Fernkampf. Das Totem der Wiederkehr steht für NPCs nicht zur Wahl.

Kämpfe gegen NPCs ändern den Score nicht. Ein Sieg bringt Kristalle, Erfahrung und eine kleine Chance auf ein Item, je nach Können des NPCs und seiner Ausrüstung im Vergleich zu deiner. Gegen einen erfahrenen NPC mit gleich starker, vollständiger Ausrüstung ist es rund 40 % der Belohnung eines Duells. Ab dem vierten Sieg innerhalb einer Stunde halbiert sie sich mit jedem weiteren. Einstellungen: `config.yml → arena → npc`.

### Team-Kämpfe

Im Arena-Menü (oder mit `/dc arena team`) stellst du zwei Teams zusammen, *Team Orange* und *Team Türkis*. Jedes Team hat bis zu fünf Plätze, und auf jeden Platz kann ein Spieler, ein NPC oder ein Monster, beliebig gemischt:

- **Spieler** werden eingeladen und sagen per Klick im Chat oder mit `/dc arena team annehmen` zu (`ablehnen`, `verlassen`). Der Kampf startet erst, wenn alle zugesagt haben. Du selbst kannst mitkämpfen oder nur zuschauen.
- **NPCs** stellst du einzeln ein wie im Kampf gegen einen NPC.
- **Monster** sind alle Bosse, Spezialgegner (außer dem Kristalldieb) und einige gewöhnliche Gegner, jeweils schwach, normal oder stark. „Normal“ entspricht einer Mission, die zu deiner Ausrüstung passt.

Regeln:

- Verbündete können sich nicht verletzen, Artefakte wie der Heilkreis helfen dem eigenen Team. Gerufene Wölfe und Beschwörungen gehören zur Seite dessen, der sie gerufen hat.
- Wer besiegt ist, schaut von den Rängen aus zu. Es gewinnt das Team, von dem zuletzt noch jemand steht; läuft die Zeit ab, das mit anteilig mehr Leben.
- Niemand verliert etwas. Die Gewinner bekommen eine Belohnung, die sich nach der Stärke beider Teams richtet: In der Überzahl gibt es weniger, in der Unterzahl mehr. Score-Punkte gibt es nur, wenn im anderen Team Spieler stehen; sonst gilt die kleinere Belohnung der NPC-Kämpfe. Zuschauer bekommen nichts.
- Gibt jemand auf, kämpft das Team ohne ihn weiter. Die Aufstellung bleibt danach für eine Revanche stehen.

Einstellungen: `config.yml → arena → team`.

## Quests

Zu finden am Kartentisch (Buch), im Ausrüstungsmenü, bei der Questgeberin Runa oder mit `/dc quests`. Fortschritt zählt von selbst. Ist eine Quest geschafft, kommt eine Nachricht, und die Belohnung lässt sich im Menü abholen.

| Art | Wie viele | Belohnung |
|---|---|---|
| **Täglich** | 3 zufällige aus 17, neu um 4 Uhr | Kristalle und Erfahrung |
| **Wöchentlich** | 2 zufällige aus 8, neu am Montag | mehr davon, dazu Verzauberungspunkte und ein zufälliges Item |
| **Abenteuer** | 15, eine pro Mission, einmalig | dazu ein Verzauberungspunkt und ein festes, zur Mission passendes Item |
| **Meilensteine** | 15 große Ziele, einmalig | bis zu 1000 Kristalle und 5 Verzauberungspunkte |

- Ziele sind zum Beispiel: Gegner, Spezialgegner oder Bosse besiegen (auch nur im Nahkampf, mit Bogen oder mit Artefakten), Missionen schaffen (auch ohne Lebensverlust oder auf Schwer), Kristalle aufsammeln, Kämpfe in der Arena gewinnen.
- In Missionen zählt jeder besiegte Gegner für die ganze Gruppe. Verlangt eine Quest eine bestimmte Waffe, zählt nur der eigene letzte Treffer. Beschworene Helfer ohne Beute zählen nicht.
- Kristalle und Erfahrung täglicher und wöchentlicher Quests steigen mit der Stufe (4 % pro Stufe).
- Ist das Lager voll, bleibt eine Belohnung mit Item liegen. Nicht abgeholte Belohnungen verfallen beim Wechsel nicht, sondern werden automatisch gutgeschrieben (bei vollem Lager 25 Kristalle statt des Items).
- Missionen und Siege aus der Zeit vor 1.11.0 zählen nicht mit.

## Bosse & Spezialgegner

Alle Modelle bestehen aus Block-Displays, die einem unsichtbaren Vanilla-Mob folgen (Trefferfläche und KI). Rote, grüne, blaue oder lila Partikelkreise und -linien am Boden kündigen Angriffe an: **raus aus der Markierung!**

| Boss | Mission | Mechaniken |
|---|---|---|
| **Schlackenkoloss** | verfallene-mine | Gedrungener Koloss aus Basalt und Magma, nur 2 Blöcke hoch. Stampfer (Kreis), Schlackenspalten (Linien, die aufbrechen), ruft Glutlinge. Unter 50 % glüht sein Kern und er wird schneller. Bei 25 % **Kernschmelze**: großer Kreis, 3 s Zeit zum Fliehen. *Überraschung:* Nach dem Tod zerfällt er in 2 Schlackenbrocken. |
| **Moorkönigin** | sumpfwacht | Hexe mit schwebender Krone. Wurzeln unter den Spielern, Schlammwelle, Moorleichen aus dem Boden. Teleportiert sich und lässt **Spiegelbilder** zurück: 1 Treffer genügt, aber sie platzen zu Giftwolken. Phase 2: Giftregen und 5 Spiegelbilder. |
| **Rostherz, der Uhrwerkriese** (neu) | uhrwerkhallen | Koloss aus Kupfer mit dampfendem Schornstein. Zahnradwurf (Kreise), Dampfstoß (Kegel), Stampfwelle. Unter 50 % rostet er sichtbar, ruft Zahnradlinge und entlädt Blitze (blaue Kreise unter allen Spielern). Unter 25 % ganz grün und schneller. *Überraschung:* Beim Tod rollen Zahnräder in vier Richtungen davon. |
| **Der Ambossfürst** (neu) | glutschlund | Schmiederiese mit Amboss-Hammer. Hammerschlag (Linie, danach brennt der Boden), Funkenregen (Kreise), ruft Schmiedefunken. Ab 50 % lodert die Esse und es regnet Ambosse. *Überraschung:* Die Esse birst in einem Glutring. |
| **Kaskarr, der Sturmgreif** (neu) | sturmspitze | Greif aus weißem Gefieder. Flügelschlag (Kegel, stößt weit weg), Federhagel, Sturzflug (Linie). Ab 50 % Wirbelsturm, der alle zur Mitte zieht, und Federlinge. *Überraschung:* Ein letzter Orkan. |
| **Nerith, die Gezeitenhüterin** (neu) | gezeitentempel | Prismarin-Gestalt mit Korallenkrone. Flutwelle (drei Linien breit), Blasenkerker (man schwebt hilflos), Scherenkrabben. Ab 50 % Strudel. *Überraschung:* Drei Ringwellen – drüberspringen! |
| **Aurex, der Sonnenwächter** (neu) | sonnengrab | Sandstein-Statue mit Sonnenscheibe. Sonnenstrahl, der sich wie ein Uhrzeiger dreht, Sandbeben, Sandlinge. Ab 50 % zwei Strahlen. *Überraschung:* Die Sonnenscheibe zerspringt in Splitter. |
| **Vitrea, die Splitterkönigin** (neu) | kristallkluft | Schwebende Kristallgestalt. Splitterfächer, Prismaschlag, ruft Resonanzsäulen (solange sie stehen, 70 % weniger Schaden). Ab 50 % Ringwellen. *Überraschung:* Sie zerspringt in acht Richtungen. |
| **Kapitän Grauflut** (neu) | nebelhafen | Geisterkapitän mit Säbel und Anker. Kanonensalve, Ankerwurf (hin und zurück), Deckmatrosen. Ab 50 % Nebelsprung hinter einen Spieler. *Überraschung:* Die Schiffsglocke läutet zur letzten Salve. |
| **Kryos, der Eisritter** | frostzitadelle | Eisritter mit Schwert. **Eisschild:** unverwundbar, solange seine 3 Frostwächter (Bogenschützen, Leuchteffekt) leben, Eisfäden zeigen die Verbindung. Schwerthieb (Kegel), Eisstacheln, Schneesturm (zieht heran), in Phase 2 Sprungangriff und erneutes Schild. *Überraschung:* Beim Tod ein Todesfrost-Ring. |

| Spezialgegner | Verhalten |
|---|---|
| **Kriegstrommler** | Hält Abstand und trommelt: Monster in der Nähe werden stärker und schneller. Zuerst erledigen! |
| **Schattenpirscher** | Unsichtbar. Hinter dir erscheint eine lila Warnung, dann taucht er dort auf. |
| **Sporenbalg** | Platzt beim Tod zu Giftwolke und 3 Sporlingen. |
| **Schildwächter** | Blockt 85 % von vorne, rammt mit dem Schild. Von der Seite oder von hinten angreifen. |
| **Kristalldieb** | Stiehlt Kristalle und flieht. Wird er erwischt, lässt er das **Doppelte** fallen, sonst sind sie weg. |
| **Funkenwerfer** | Wirft TNT-Bomben in hohem Bogen, die Landestelle wird markiert. |
| **Nebelweber** (neu) | Spinne mit Nebelsack, spuckt Netzklumpen. Im weißen Kreis bleibt man kleben. |
| **Kettenwärter** (neu) | Wirft einen Kettenhaken (graue Linie) und zieht dich zu sich heran. Zur Seite ausweichen! |
| **Wurzelhirte** (neu) | Waldschrat mit Ast-Geweih. Heilt alle Gegner im grünen Kreis um 25 %, hält Abstand. Zuerst erledigen! |
| **Aschenrufer** (1.5.0) | Hält Abstand und ruft Feuerregen auf drei Kreise. |
| **Glutpanzer** (1.5.0) | Magmakäfer, stürmt die gezeigte Linie entlang, die Spur brennt. |
| **Böenwirker** (1.5.0) | Bläst Spieler im weißen Kegel weit weg. |
| **Blitzruferin** (1.5.0) | Zwei Blitze nacheinander auf blaue Kreise. |
| **Muschelwächter** (1.5.0) | Schließt seine Schale und ist dann unverwundbar. |
| **Tiefenrufer** (1.5.0) | Blasenkerker: im hellblauen Kreis schwebt man hilflos nach oben. |
| **Sandwirbler** (1.5.0) | Sandhose: in der Nähe wird man geblendet und langsamer. |
| **Fluchbinder** (1.5.0) | Fluchmal am Spieler platzt nach 3 s und trifft alle Mitspieler daneben. |
| **Splitterschütze** (1.5.0) | Kristall-Bogenschütze, schießt zusätzlich Splitterlinien. |
| **Klangkristall** (1.5.0) | Sendet Ringwellen aus, drüberspringen. |
| **Ankerwerfer** (1.5.0) | Wirft seinen Anker auf einen Kreis, Getroffene sind verlangsamt. |
| **Irrgeist** (1.5.0) | Saugt über einen Faden Leben, mehr als 8 Blöcke Abstand reißen ihn. |
| **Grabschaufler** (neu) | Gräbt sich ein (unverwundbar), wühlt heran und bricht im braunen Kreis unter dir hervor. |

Werte (Leben, Schaden, Tempo, Größe, Beute) stehen in `mobs.yml`. In `missions.yml` kann man die IDs genauso wie Vanilla-Mobs in Wellen und als `boss:` eintragen (z. B. `kristalldieb: 1`, `boss: kryos`).

Ausprobieren ohne Mission: `/dc gegner spawnen kryos`, wegräumen mit `/dc gegner entfernen`.

## Konfiguration (`plugins/DungeonCrawler/`)

| Datei | Inhalt |
|---|---|
| `config.yml` | Welten, Pack-Server, Lebenspunkte (Standard 100), Schaden, Drops, Stufen, Schwierigkeitsgrade, Besonderheiten der Missionen (`mechanics`), PvP-Arena (`arena`), Bedrock-Spieler (`bedrock`) |
| `items.yml` | Waffen, Rüstungen, Artefakte (Werte, Seltenheit) und Startausrüstung |
| `artifacts.yml` | Abklingzeit und Werte jedes Artefakts |
| `shops.yml` | Händler (Name, Beruf, Sortiment, Preise), Tränke des Trank-Händlers und Einstellungen des Geschenkladens (`gift-settings`) |
| `loot.yml` | Waffen-Drops: Drop-Tabellen pro Gegner und Gegnerklasse (normal, Spezialgegner, Boss) |
| `missions.yml` | Missionen, Wellen, Bosse, Belohnungen, Besonderheit (`mechanic`). Bestehende Dateien werden beim Update einmalig auf die neuen Bosse umgestellt (`format: 2`), eigene Missionen bleiben unverändert. |
| `quests.yml` | Quests: Ziele, Mengen, Belohnungen, Anzahl pro Tag und Woche, Uhrzeit des Wechsels |
| `mobs.yml` | Werte der Bosse und Spezialgegner |

In allen Dateien stehen Einträge gleicher Art gemeinsam unter einer Überschrift (alle Bosse unter *Bosse*, alle Nahkampfwaffen unter *Nahkampf*, darin nach Seltenheit), egal in welcher Version sie dazukamen. Neue Einträge aus einem Update ergänzt das Plugin direkt in ihrer Gruppe, nicht am Ende der Datei.

Spielerdaten liegen in `players/<uuid>.yml`.

## Projekt bauen

Voraussetzungen: Java 25, Maven, Python 3 mit Pillow (nur für das Pack).

```bash
python3 tools/build_pack.py
```

```bash
python3 tools/build_bedrock_pack.py
```

```bash
mvn package
```

`build_pack.py` erzeugt den Ordner `resourcepack/` mit allen Texturen und Modellen neu. `build_bedrock_pack.py` erzeugt daraus `bedrockpack/` und die Zuordnungstabellen in `src/main/resources/bedrock/`; es muss laufen, wenn Items dazukommen oder Modelle neue Blöcke benutzen. `mvn package` packt beide Ordner als `pack.zip` und `bedrockpack.zip` ins Plugin-JAR.

**Eigene Texturen:** Einfach die PNGs in `resourcepack/assets/dungeon/textures/item/` ersetzen (16×16) und `mvn package` ausführen. `build_pack.py` danach nicht mehr laufen lassen, sonst werden die eigenen Bilder überschrieben.

### Bei Minecraft- und Paper-Updates

- **Plugin:** In `pom.xml` die Zeile `<paper.version>` auf die neue Paper-API-Version setzen und `mvn package` ausführen. Das Plugin nutzt nur die offizielle Paper-API und keinen Server-internen Code.
- **Pack:** `pack.mcmeta` akzeptiert die Formate 97 bis 140. Ändert Mojang Texturpfade, müssen nur die Namen in `tools/build_pack.py` angepasst werden.
- Die HUD-Position ist auf das Actionbar-Layout von 26.3 abgestimmt (68 Pixel über dem unteren Rand). Verschiebt Mojang das, ändert man die `ascent`-Werte in `build_pack.py → build_font()`.

## Technik in Kürze

- HUD: Actionbar-Text in einer eigenen Pack-Schrift (`dungeon:hud`). Bitmap-Zeichen mit negativem `ascent` schieben die Grafik nach unten, Leerzeichen mit negativer Breite positionieren sie.
- Menü-Hintergründe: ein 176×222 großes Zeichen im Inventartitel.
- Items: Vanilla-Materialien mit `item_model` → `assets/dungeon/items/<id>.json`. Werte stehen in den PersistentData des Items.
- Abklingzeiten: Vanilla-Cooldown-Gruppen (`use_cooldown`), deshalb zeigt der Client das Abklingen direkt auf dem Item.

- Bedrock: Geyser kennt keine Block-Displays. Zu jedem Block-Display der Modelle gehört deshalb ein leeres Text-Display, das nur Bedrock-Spieler sehen; Geyser macht daraus eine eigene Entity, die das Bedrock-Pack als Würfel zeichnet und bewegt. Die Block-Texturen stammen vom Client selbst, im Pack liegen keine Mojang-Dateien. `GeyserHook` ist die einzige Klasse, die Geyser kennt, und hat einen eigenen Klassenlader, weil Floodgate Kopien derselben Klassen mitbringt.

## Getestet

- Kompiliert gegen `paper-api 26.3.build.273-stable` (Java 25), ohne veraltete API-Aufrufe.
- Auf einem Paper-26.3-Server (Build 273): Plugin lädt fehlerfrei, die Welt wird erzeugt, der Pack-Download funktioniert (SHA-1 stimmt), Befehle, Reload und Neustart laufen.
- Alle Modell-, Textur- und Schrift-Verweise im Pack sind gegen die 26.3-Client-JAR geprüft.
- Bosse und Spezialgegner: mit einem Test-Bot auf dem Server geprüft. Alle 15 Typen spawnen, alle Boss-Fähigkeiten inklusive Phase 2 lösen ohne Fehler aus, Spezialgegner greifen an bzw. stehlen, und die Beschwörungen beim Tod funktionieren.
- **1.2.0:** kompiliert gegen dieselbe Paper-API (Java 25), das GitHub-Release baut mit Temurin 25. Ein Server-Test von 1.2.0 war in der Build-Umgebung nicht möglich (kein Java-25-Server verfügbar). Geschenkladen, Drops, Trankgürtel, Lebensleisten und die neuen Artefakte bitte zuerst auf einem Testserver ausprobieren.
- **1.2.1:** kompiliert gegen dieselbe Paper-API (Java 25). Kein Server-Test in der Build-Umgebung möglich, das Banknoten-Plugin des Servers war dort nicht vorhanden.
- **1.3.0:** kompiliert gegen dieselbe Paper-API (Java 25, GitHub-Build). Kein Server-Test in der Build-Umgebung möglich. Neue Gegner, Boss, Artefakte, Totem, Tränke und Offline-Geschenke bitte zuerst auf einem Testserver ausprobieren. Vorhandene `shops.yml`, `mobs.yml`, `loot.yml` und `missions.yml` bekommen die neuen Einträge beim Start automatisch ergänzt; die neuen Missionen brauchen noch einen Startpunkt (`/dc mission start-setzen <id>`).
- **1.3.1:** kompiliert gegen dieselbe Paper-API (Java 25). Kein Server-Test in der Build-Umgebung möglich.
- **1.4.0:** kompiliert gegen dieselbe Paper-API (Java 25, GitHub-Build). Kein Server-Test in der Build-Umgebung möglich. Die Strukturen bitte zuerst auf einem Testserver ansehen; unbekannte Blocknamen werden im Log gemeldet und durch Luft ersetzt.
- **1.6.0:** kompiliert gegen dieselbe Paper-API (Java 25). Kein Server-Test in der Build-Umgebung möglich. Alle 16 Baupläne wurden außerhalb des Servers in eine Schein-Welt gebaut, als Bild geprüft und darauf getestet, dass jeder Spawnpunkt vom Startpunkt aus zu Fuß erreichbar ist. Das Ergänzen der drei neuen Missionen in einer vorhandenen `missions.yml` ist mit der Datei von 1.5.1 geprüft.
- **1.6.1:** kompiliert gegen dieselbe Paper-API (Java 25). Kein Server-Test in der Build-Umgebung möglich. Baumodus, Neuverbinden, Reload, Absturz und Weltwechsel (mit und ohne nachgestelltes Inventar-Plugin pro Welt) wurden mit simulierten Spielern durchgespielt; mit 1.6.0 tritt der Fehler dabei auf, mit 1.6.1 nicht mehr.
- **1.7.0:** kompiliert gegen dieselbe Paper-API (Java 25). Kein Server-Test in der Build-Umgebung möglich. Geprüft wurde, dass die Barriere bei allen 16 Bauplänen außerhalb jedes gesetzten Blocks und innerhalb der freigeräumten Fläche liegt.
- **1.8.0:** auf Paper 26.3 (Build 273) mit Geyser 2.12.2 und Floodgate 2.2.5 gestartet und mit zwei simulierten Bedrock-Spielern geprüft: Beitritt, eigene Items und Rüstung, Anzeige, Menüs, Artefakt, Heiltrank, alle 32 Bosse und Spezialgegner erscheinen und verschwinden sauber (die laufende Animation am Ambossfürsten), Weltwechsel, Missionsstart und Einladungsfenster. Auch ohne Geyser bzw. nur mit Floodgate startet das Plugin. **Nicht** geprüft ist das Aussehen in einer echten Bedrock-App.
- **1.9.0:** auf Paper 26.3 (Build 273) mit drei simulierten Java-Spielern geprüft: Menü, Herausforderung, Gegnersuche, Bau der Arena, Schwert, Pfeil und alle Artefakte im Duell, Sieg, Gewichtung, Aufgeben, Logout, Weltwechsel, Zeitablauf, Unentschieden, Sperre neben Missionen und das Ergänzen einer `config.yml` von 1.8.0. **Nicht** geprüft sind Bedrock-Spieler im Duell und die Balance zwischen echten Spielern.
- **1.10.0:** auf Paper 26.3 (Build 273) mit simulierten Java-Spielern geprüft: Einstellungsmenü, NPC-Kämpfe in allen fünf Stufen, jedes Artefakt und jeder Trank durch den NPC, Wege um die Deckung, Sieg, Niederlage, Aufgeben, Logout, Warteschlange und das Ergänzen einer `config.yml` von 1.9.0. Die Duelle zwischen Spielern wurden vollständig erneut geprüft. **Nicht** geprüft sind das Aussehen der NPCs in einem echten Client und Kämpfe gegen NPCs auf Bedrock.
- **1.11.0:** auf Paper 26.3 (Build 273) mit zwei simulierten Java-Spielern geprüft: Quest-Menüs, Questgeberin, Zählen von Nahkampf, Bogen und Artefakten, eine ganze Mission zu zweit, Arena-Sieg gegen einen NPC, Kristalle, Abholen (auch mit vollem Lager), Tageswechsel, Neuverbinden, Reload und das Ergänzen einer `shops.yml` von 1.10.0. **Nicht** geprüft sind Bedrock-Spieler, das Aussehen in einem echten Client und die Höhe der Belohnungen im laufenden Spiel.
- **1.12.0:** auf Paper 26.3 (Build 273) mit simulierten Java-Spielern geprüft: alle 15 Missionen mit ihrer Besonderheit vom Start bis zum Sieg, Aufräumen nach jeder Welle, Flut und Trockenlegen (auch nach einer Niederlage und nach einem Absturz), zwei Spieler mit Verlassen, Abschalten und das Ergänzen einer `config.yml` von 1.8.0 und 1.10.0. **Nicht** geprüft sind Bedrock-Spieler, das Aussehen in einem echten Client und die Balance.
- **1.13.0:** auf Paper 26.3 (Build 273) mit drei simulierten Java-Spielern geprüft: Zusammenstellen, Einladen, Zusagen und Absagen, gemischter Team-Kampf mit Spielern, NPC und Monster, Ausscheiden, Sieg, Aufgeben, Logout, 5 gegen 5 mit Zuschauer, Boss-Kampf, alle 38 wählbaren Monster gegen NPCs und andere Monster und das Ergänzen einer `config.yml` von 1.8.0 und 1.10.0. Die Duelle zwischen Spielern und gegen NPCs wurden erneut geprüft. **Nicht** geprüft sind das Aussehen in einem echten Client, Bedrock-Spieler und die Balance.
- **1.13.1:** auf Paper 26.3 (Build 273) je vier Team-Kämpfe nacheinander gestartet, während niemand bei der Arena war: mit 1.13.0 fehlten jedes Mal die Spezialgegner und Bosse, mit 1.13.1 blieben alle. Die übrigen Prüfungen der Team-Kämpfe und Duelle wurden wiederholt.
- **Nicht** getestet ist das Spielen mit einem echten Client (Aussehen im Spiel, Kampfgefühl, Balancing). Für Version 26.3 gab es keinen Test-Client. Bitte zuerst auf einem Testserver ausprobieren.

## Änderungen

- **1.13.1:** Monster verschwinden im Team-Kampf nicht mehr gleich nach dem Erscheinen. Das passierte, wenn beim Start des Kampfs niemand in der Nähe der Arena war. Die Arena bleibt jetzt während jedes Kampfs geladen.
- **1.13.0:** Team-Kämpfe in der PvP-Arena: zwei Teams mit je bis zu fünf Spielern, NPCs und Monstern in beliebiger Mischung, zusammengestellt in einem Menü. Bosse und Spezialgegner können dabei auch gegen NPCs und andere Monster kämpfen. Neu sind `/dc arena team` und der Block `team` unter `arena` in `config.yml` (wird in vorhandenen Dateien automatisch ergänzt).
- **1.12.0:** Jede Mission hat eine eigene Besonderheit, die den Kampf verändert (siehe *Besonderheiten der Missionen*). Neu sind der Abschnitt `mechanics` in `config.yml` (wird in vorhandenen Dateien automatisch ergänzt) und die Angabe `mechanic` in `missions.yml`. Behoben: Der Prismenangriff der *Splitterkönigin* und die herabfallenden Splitter beim Tod des *Sonnenwächters* brachen mit einem Fehler ab und machten keinen Schaden.
- **1.11.0:** Quests mit Belohnungen: täglich, wöchentlich, Abenteuer für jede Mission und Meilensteine. Neu sind `/dc quests`, die Händlerin *Botin Runa* (`/dc shop setzen questgeberin`, wird in vorhandener `shops.yml` ergänzt) und die Datei `quests.yml`.
- **1.10.0:** NPC-Gegner in Spielerform für die PvP-Arena. Können und Ausrüstung samt Artefakten, Tränken, Stärke und Verzauberungen stellst du in einem Menü ein. Der NPC setzt alles selbst ein. Neu sind `/dc arena npc` und der Block `npc` unter `arena` in `config.yml` (wird in vorhandenen Dateien automatisch ergänzt).
- **1.9.0:** PvP-Arena mit Score-System, erreichbar über den Kartentisch oder `/dc arena`: Duelle eins gegen eins mit Gegnersuche, Herausforderungen und Rangliste. Siege gegen Spieler mit höherem Score bringen mehr Punkte und eine bessere Belohnung, Verlierer verlieren nichts. Neu sind die Arena *Klingenrund* und der Abschnitt `arena` in `config.yml` (wird in vorhandenen Dateien automatisch ergänzt). Außerhalb der Duelle bleibt PvP im Dungeon aus.
- **1.8.0:** Bedrock-Spieler (über Geyser und Floodgate) können mitspielen: eigenes Bedrock-Pack mit allen Item-Bildern und Rüstungen, Bosse, Effekte und Geschenke-Deko als Block-Modelle, lesbare Anzeige und Menüs, Einladungen als Fenster. Dritter Trank und Zerlegen sind ohne Taste F bzw. Sondertasten erreichbar. Neu sind `/dc bedrock` und der Abschnitt `bedrock` in `config.yml`. Für Java-Spieler ändert sich nichts, außer dass Helm, Hose und Stiefel eigene Item-Bilder haben.
- **1.7.1:** Schon stehende Strukturen bekommen ihre Barriere jetzt wirklich beim nächsten Missionsstart. In 1.7.0 wurde sie nur nachgerüstet, wenn die Struktur ohnehin neu gebaut wurde; Strukturen, die schon in der Fassung von 1.6.0 standen (z. B. der Gezeitentempel), blieben offen.
  - Serverabsturz behoben, wenn man mit Dornen-Verzauberung oder Dornen-Trank einen Wächter oder Großen Wächter im Nahkampf angreift.
- **1.7.0:** Jede Missions-Struktur ist von einer unsichtbaren Barriere umschlossen: eine Wand aus Barriere-Blöcken einen Block hinter dem äußersten Teil der Struktur, vom tiefsten Punkt bis über die höchste Stelle, und eine Decke darüber. Man kann das Missionsgebiet so nicht mehr zu Fuß, springend oder über Dächer verlassen; Gegner bleiben ebenfalls drin. Unter der Bodenhöhe füllt die Wand nur Lücken (Luft, Wasser, Pflanzen), der Randstreifen bleibt sichtbar. Schon stehende Strukturen bekommen die Barriere beim nächsten Start ihrer Mission, ohne neu gebaut zu werden (vermerkt als `walled` in `structures.yml`). Abschalten mit `structures.barrier: false` in `config.yml`.
- **1.6.1:** Dungeon-Ausrüstung bleibt nicht mehr im Baumodus oder nach einem Weltwechsel (z. B. `/mvtp`) im Inventar.
  - Verträgt sich mit Plugins, die pro Welt ein eigenes Inventar führen (z. B. Multiverse-Inventories): Das Plugin räumt beim Verlassen zuerst auf und schaltet beim Betreten zuletzt um. Vorher konnten beide die Dungeon-Ausrüstung als normales Inventar speichern.
  - Der Baumodus bleibt nach Neuverbinden, Server-Neustart und Reload an, bis man ihn mit `/dc bauen` ausschaltet. Vorher ging er dabei unbemerkt aus und man bekam wieder die Dungeon-Ausrüstung. Beim Login in der Dungeon-Welt erinnert eine Nachricht daran. Wer kein Admin-Recht mehr hat, landet wieder im Dungeon-Modus.
  - Stürzte der Server kurz nach dem Umschalten ab, konnte die Dungeon-Ausrüstung als „normales“ Inventar gesichert werden und erschien danach immer wieder im Baumodus. Das normale Inventar wird jetzt sofort gespeichert.
  - Dungeon-Items, die schon im normalen Inventar gelandet sind, werden beim Login, beim Weltwechsel und beim Umschalten entfernt. Die echte Ausrüstung liegt im Profil und bleibt erhalten.
- **1.6.0:** Alle Missions-Strukturen sind größer. Der bisherige Aufbau bleibt als Kern erhalten, rundherum kommen neue Räume, Gänge und Bereiche dazu (rund 55 statt 35 Blöcke Kantenlänge), jeweils mit eigenen Spawnpunkten:
  - *Stollenhalle:* Erzkammer hinter dem verschütteten Seitenstollen, geflutete Pumpenkammer mit Schacht, Lager des Sprengmeisters, Erkundungsstollen mit Spinnweben.
  - *Pfahlwacht:* Tore in der Palisade, Räucherhütte auf Stelzen, Sumpfsee mit Bohlensteg und Insel, überwucherte Kapellenruine, Mangroven im Moor.
  - *Eishof:* Vorburg mit Außenmauer, Kaserne, offene Schmiede mit gefrorenem Teich und Eisfiguren, Thronsaal.
  - *Netzhain:* Pfade durch die Hecke, Spinnenhügel mit Höhle, Köhlerlichtung mit Meiler und Hütte, Hexensteine, dichter Wald.
  - *Gruftsaal:* Beinhaus, Katakombengang mit Grabnischen und Grabkammer, vergitterte Schatzkammer.
  - *Zahnwerkhalle:* Kesselhaus mit zwei Dampfkesseln, Förderhalle mit Schienenband und Kran, Pendelkammer mit Wanduhr.
  - *Aschekessel:* Pässe durch den Kraterrand, Obsidianbruch mit Terrassen, Lavafälle, verfallene Schmiedehalle.
  - *Windkanzel:* Bergpfade, Wetterwarte, Adlerhorst auf einem Felsvorsprung, Signalfeuer unter einem Felsbogen.
  - *Flutsaal:* Muschelgarten, versunkenes Archiv, offener Gezeitenhof mit tiefem Becken, Strand mit Säulenresten.
  - *Sonnenhof:* begehbare Grabkammer unter einer Stufenpyramide, Karawanserei mit Sonnensegeln, Oase mit Palmen, Dünen.
  - *Splitterkrater:* Kristallstollen, Lager der Kristallsucher, kleiner geschlossener Geode.
  - *Wrackhafen:* Fischerdorf, Schmugglerhöhle in der Steilküste, Leuchtturm auf einer Felsinsel.
  - *Steinring:* äußerer Ring mit Mauer, Wachhäuschen und Schreinen.
  - *Gehöft, Pilzhöhle, Zeltlager:* Obstgarten, Weide mit Stall, Windmühle; Leuchtgrotte, Wurzelkammer, unterirdischer See; Übungsplatz, Wagenburg, Zelt des Anführers.

  Schon errichtete Strukturen werden beim nächsten Start ihrer Mission an derselben Stelle in der neuen Fassung gebaut (der Kartentisch zeigt das an), außer das Lager oder eine andere Struktur liegt zu nah; abschalten mit `structures.resize-existing: false`. Wellen, Stärke und Belohnungen der bisherigen Missionen sind unverändert. Neu sind drei leichtere Missionen mit eigenen Strukturen: *Verlassener Hof* (Gehöft), *Pilzgrotte* (Pilzhöhle) und *Räuberlager* (Zeltlager). Eine vorhandene `missions.yml` bekommt sie beim Start ganz vorne ergänzt, vor der Verfallenen Mine.
- **1.5.1:** Konfigurationsdateien aufgeräumt: In `items.yml`, `artifacts.yml`, `mobs.yml`, `loot.yml`, `missions.yml` und `shops.yml` stehen alle Einträge gleicher Art unter einer Überschrift (z. B. alle zehn Bosse unter *Bosse*, Waffen und Rüstungen nach Seltenheit, Beute-Waffen als eigene Gruppe), Hinweise wie „Neu in 1.3.0“ sind weg. Missionen sind nach Stärke sortiert und erscheinen so auch am Kartentisch. Vorhandene Dateien werden beim ersten Start einmalig genauso geordnet; Werte, eigene Einträge und eigene Kommentare bleiben, die alten Dateien liegen danach in `backup-vor-aufraeumen/`. Künftige neue Einträge landen direkt in ihrer Gruppe statt am Dateiende. Schlüssel und Pfade sind unverändert.
- **1.4.0:** Jede Mission bekommt eine eigene, passende Struktur, die beim ersten Start entsteht und danach wiederverwendet wird; der Startpunkt liegt darin (siehe *Missions-Strukturen* oben). Gespeichert in `structures.yml`. Missionen sind damit ohne `/dc mission start-setzen` startbar. Wer früher einen Startpunkt gesetzt hat, bekommt trotzdem die Struktur; den alten Startpunkt nutzt man weiter mit `structure: none` in `missions.yml`.
- **1.3.1:** Im Tooltip von Artefakten, Heiltrank, Tränken, Menü-Item und Kristallen stand eine Zeile „Music Disc - 5“. Ursache: Diese Items nutzten seit 1.2.1 das Plattenbruchstück als Grund-Material, und dessen Beschreibungszeile ist im Spiel fest eingebaut und lässt sich nicht ausblenden. Sie nutzen jetzt Echo-Splitter (keine Zusatzzeile, keine Rechtsklick-Wirkung, Aussehen unverändert aus dem Resource Pack). `material: DISC_FRAGMENT_5` in einer vorhandenen `items.yml` wird automatisch umgestellt, Ausrüstung in der Hotbar wird beim Betreten des Dungeons neu erzeugt. Außerdem lassen sich Plugin-Items nicht mehr in Vanilla-Rezepten verwenden (vorher wurden z. B. 9 Kristalle zu einer Schallplatte), und lose Kristalle heißen jetzt „Kristall“.
- **1.2.1:** Behebt die Meldung „This note could not be validated. It may be forged or expired.“ beim Trinken des Heiltranks. Ursache: Heiltrank, Tränke, Artefakte, Menü-Item und Kristalle waren intern Papier-Items, und Banknoten-/Scheck-Plugins (z. B. auf Vault-Basis) halten einen Rechtsklick mit Papier für eine Banknote. Diese Items nutzen jetzt ein neutrales Grund-Material ohne eigene Rechtsklick-Wirkung (Aussehen unverändert, kommt weiter aus dem Resource Pack). `material: PAPER` in einer vorhandenen `items.yml` wird automatisch umgestellt. Zusätzlich bricht das Plugin den Rechtsklick mit eigenen Items jetzt als Erstes ab, damit andere Plugins ihn nicht mehr verarbeiten.
- **1.2.0:** Geschenkladen mit Postfach und 3 Geschenkpapieren. 7 neue Waffen und 5 neue Artefakte mit eigenen Texturen, die Artefakt-Effekte bestehen aus Block-Displays. Gegner lassen Waffen fallen (Drop-Tabellen in `loot.yml`, Bosse mit eigener Beute). Der Trankgürtel hat 3 Plätze: Slot 7, Slot 8 und die Nebenhand (Taste F). Lebensleisten über Monstern und Mitspielern. Beim Start ergänzt das Plugin in vorhandenen `items.yml`, `artifacts.yml` und `shops.yml` nur die fehlenden Einträge, eigene Werte und Kommentare bleiben. Wer bisher einen Trank ausgewählt hatte, bekommt ihn und bis zu zwei weitere gekaufte Tränke automatisch in den Gürtel.
- **1.1.3:** Die Tränke des Trank-Händlers sind wiederverwendbar: Man kauft jeden Trank einmal (Einmalpreis 100–200 Kristalle), danach hat er wie der Heiltrank eine eigene Abklingzeit statt verbraucht zu werden. Jeder der 5 Tränke hat eine eigene Textur im Resource Pack (`dungeon:trank_<id>`). Wer schon Tränke im Gürtel hatte, behält sie dauerhaft. Eine vorhandene `shops.yml` bekommt die neuen `cooldown`-Werte beim Start ergänzt, unveränderte alte Stückpreise werden auf die neuen Einmalpreise gesetzt, eigene Werte bleiben.
- **1.1.2:** Die schwere Armbrust zeigt in der Hand jetzt nach vorn (Textur war gespiegelt, dadurch sah es aus, als schieße man nach rechts). Startet jemand eine Mission, bekommen Spieler im Umkreis von 10 Blöcken eine Einladung mit [Annehmen]/[Ablehnen] statt automatisch mitgezogen zu werden. Wer eingeladen wurde, hat 20 Sekunden Zeit, so lange läuft dann auch der Countdown.
- **1.1.1:** Resource Pack kommt jetzt aus dem GitHub-Release (`resource-pack.mode: github`, Standard), der eingebaute Webserver auf Port 8163 ist nur noch optional (`mode: builtin`). Beim Start wird das externe Pack per SHA-1 geprüft. Eine eigene `url-override` hat weiterhin Vorrang.
- **1.1.0:** Neuer Trank-Händler (Villager „Kräuterbrauer Fennick“, `/dc shop setzen trankhaendler`) mit 5 kaufbaren Tränken und Trankgürtel in Slot 7. Eine vorhandene `shops.yml` bekommt Händler und Tränke beim Start automatisch ergänzt, Kommentare und eigene Werte bleiben.
- **1.0.1:** Der Schlackenkoloss ist nur noch etwa 2 Blöcke hoch (Modell auf halbe Größe, Trefferbox `scale: 1.0`). Eine vorhandene `mobs.yml` mit dem alten Standardwert `scale: 2.1` wird beim Start automatisch umgestellt, eigene Werte bleiben. Angriffe und Reichweiten sind unverändert.
