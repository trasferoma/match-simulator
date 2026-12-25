# Dati di taratura

Statistiche reali dei cinque grandi campionati europei, usate come obiettivi per tarare il motore di simulazione. Il motore è tarato quando le medie di un campionato simulato cadono dentro le forbici.

Tre fonti, ognuna con il suo file:

| File | Cosa contiene | Fonte |
|---|---|---|
| `big5-targets.json` | risultati: gol, esiti, porte inviolate, distribuzione dei punteggi | openfootball, 40 stagioni di campionato |
| `big5-match-stats-targets.json` | tiri, tiri in porta, falli, angoli, cartellini | football-data.co.uk, le stesse 40 stagioni di campionato |
| `statsbomb-1516-targets.json` | possesso, azioni, passaggi, xG | StatsBomb Open Data, stagione 2015-16, quattro campionati |

# 1. Risultati (openfootball)

## Fonte

- **Dataset:** [openfootball/football.json](https://github.com/openfootball/football.json), licenza CC0 (pubblico dominio).
- **Commit:** `e6744429ee395bc86f247348c6184bb08d4eb361` del 2026-09-22.
- **Campionati:** Premier League, Liga, Bundesliga, Serie A, Ligue 1.
- **Stagioni:** 2014-15 → 2018-19 e 2021-22 → 2023-24. In totale 40 stagioni di campionato e 14.534 partite.

Stagioni escluse:

| Stagioni | Motivo |
|---|---|
| 2010-11 → 2013-14 | non tutti e cinque i campionati sono presenti nel dataset |
| 2019-20 | porte chiuse; Ligue 1 interrotta a 279 partite su 380 |
| 2020-21 | in gran parte a porte chiuse |
| 2024-25 | incompleta nel dataset: Liga e Serie A hanno 370 risultati su 380 |
| 2025-26 | incompleta nel dataset in tutti e cinque i campionati |

Regola: una stagione entra solo se è completa in tutti e cinque i campionati, così ogni campionato pesa allo stesso modo.

## File

- **`big5-targets.json`**: gli obiettivi di taratura.
  - `metrics`: una voce per metrica. `low` e `high` sono la forbice da rispettare, cioè il 10° e il 90° percentile dei valori delle 40 stagioni. `observed` riporta minimo, mediana, massimo e il valore calcolato su tutte le partite insieme (`pooled`). `per_league` riporta mediana, minimo e massimo di ogni campionato.
  - `distributions_pct`: distribuzioni calcolate su tutte le partite. Contiene i gol della squadra di casa, quelli della squadra ospite, il totale per partita e i 15 risultati più frequenti.
- **`big5-matches.csv`**: le 14.534 partite (campionato, stagione, data, squadre, risultato del primo tempo e finale). Serve per ricalcolare metriche nuove senza scaricare di nuovo il dataset.

## Valori principali

| Metrica | Forbice | Mediana |
|---|---|---|
| Gol a partita | 2,55 – 3,12 | 2,71 |
| Gol della squadra di casa | 1,44 – 1,76 | 1,53 |
| Gol della squadra ospite | 1,09 – 1,36 | 1,20 |
| Vittorie in casa | 41,8% – 48,4% | 45,2% |
| Pareggi | 22,1% – 28,9% | 24,8% |
| Vittorie in trasferta | 27,3% – 33,7% | 29,2% |
| Entrambe le squadre segnano | 48,3% – 59,2% | 51,4% |
| Porta inviolata in casa | 27,2% – 35,8% | 32,2% |
| Porta inviolata in trasferta | 18,3% – 25,0% | 23,3% |
| Pareggi 0-0 | 5,2% – 8,9% | 7,2% |
| Partite con almeno 3 gol | 46,0% – 58,7% | 51,8% |
| Quota di gol segnati nel primo tempo | 41,5% – 46,3% | 44,5% |

Risultati più frequenti: 1-1 (11,8%), 1-0 (9,6%), 2-1 (8,7%), 2-0 (7,5%), 0-1 (7,3%), 0-0 (7,1%).

## Avvertenze

- **Il confronto va fatto su un campionato simulato.** Le forbici descrivono stagioni intere, con squadre forti e deboli mescolate. Una sola partita ripetuta fra due squadre uguali non è confrontabile: produce per esempio più pareggi.
- **Primo tempo:** il risultato all'intervallo manca in 1.034 partite (circa il 7%), distribuite in modo uniforme fra campionati e stagioni. La quota di gol del primo tempo è calcolata solo sulle partite che lo hanno.
- **Solo risultati.** Il dataset non contiene tiri, possesso, passaggi, falli né cartellini: stanno nelle sezioni 2 e 3.
- **Controllo incrociato:** le forbici dei gol a partita e delle porte inviolate coincidono con quelle calcolate in modo indipendente da OpenFootManager sullo stesso insieme di stagioni.

# 2. Tiri, falli, angoli, cartellini (football-data.co.uk)

## Fonte

- **Dataset:** statistiche di [football-data.co.uk](https://www.football-data.co.uk/), lette dal mirror [datasets/football-datasets](https://github.com/datasets/football-datasets) di DataHub.
- **Commit del mirror:** `436a51f15258e7d0c6042c231227202b70a5a0ae` del 2026-06-23.
- **Licenza:** il mirror dichiara la licenza PDDL (pubblico dominio). Le condizioni del sito originale non sono state verificate. Per prudenza nel repository c'è **solo il file aggregato**, non le partite.
- **Popolazione:** le stesse 40 stagioni di campionato della sezione 1. Sono 14.532 partite: 2 sono state scartate perché prive di statistiche.

## File

`big5-match-stats-targets.json` ha la stessa struttura di `big5-targets.json`: `metrics` con forbice (10°–90° percentile delle stagioni), valori osservati e dettaglio per campionato.

## Valori principali

| Metrica | Forbice | Mediana |
|---|---|---|
| Tiri a partita (due squadre) | 23,7 – 26,4 | 25,3 |
| Tiri della squadra di casa | 13,0 – 14,6 | 13,9 |
| Tiri della squadra ospite | 10,4 – 11,9 | 11,3 |
| Tiri in porta a partita | 8,3 – 9,6 | 8,7 |
| Tiri in porta / tiri | 32,8% – 37,0% | 35,1% |
| Gol / tiri | 10,2% – 11,9% | 11,0% |
| Gol / tiri in porta | 29,9% – 32,9% | 31,5% |
| Falli a partita | 21,5 – 28,7 | 25,9 |
| Calci d'angolo a partita | 9,4 – 10,7 | 9,7 |
| Gialli a partita | 3,35 – 5,03 | 3,92 |
| Rossi a partita | 0,11 – 0,29 | 0,21 |
| Partite con almeno un rosso | 11,0% – 25,1% | 18,2% |
| Gialli / falli | 13,1% – 18,9% | 16,0% |

## Avvertenze

- **Definizioni del fornitore.** "Tiro in porta" include i gol. I tiri murati contano come tiri ma non come tiri in porta. Le definizioni di StatsBomb (sezione 3) sono simili ma non identiche: i valori delle due fonti non vanno mescolati nella stessa metrica.
- **I falli variano molto fra campionati** (la forbice è larga): dipendono dallo stile arbitrale più che dal gioco.
- **Controllo incrociato:** i gialli (3,35–5,03) e i rossi (0,11–0,29) sono coerenti con il CIES Football Observatory, che sulle stesse leghe riporta 3,39–5,27 gialli e 0,12–0,27 rossi.

# 3. Possesso, azioni, passaggi, xG (StatsBomb Open Data)

## Fonte

- **Dataset:** [StatsBomb Open Data](https://github.com/statsbomb/open-data), dati evento (ogni passaggio, tiro, contrasto, con tempi e sequenze di possesso).
- **Commit:** `4b73468fc5b0f1950f9f66fada70ad3a4f9327cb`.
- **Popolazione:** stagione 2015-16. Premier League, Liga e Serie A complete (380 partite ciascuna), Ligue 1 377 su 380. In totale 1.517 partite.
- **Esclusa la Bundesliga:** nei dati aperti ci sono solo le 34 partite di una squadra.
- **Attribuzione obbligatoria: Data: StatsBomb.**

## Licenza: vincoli da rispettare

Il contratto d'uso (*StatsBomb Public Data User Agreement*, versione dell'8 settembre 2023) stabilisce che:
- i dati **non si possono ridistribuire**: per questo nel repository c'è solo il file aggregato, e i dati evento non vanno mai salvati qui;
- né i dati **né le analisi derivate** si possono sfruttare commercialmente: se il progetto diventasse commerciale, queste forbici andrebbero sostituite;
- ogni pubblicazione di analisi basate sui dati deve citare StatsBomb con il suo logo;
- StatsBomb chiede di registrarsi su [statsbomb.com/resource-centre](https://www.statsbomb.com/resource-centre) prima di usare i dati.

## File

`statsbomb-1516-targets.json`. Con una sola stagione non ha senso una forbice fra stagioni: i valori sono **distribuzioni sulle singole partite** (10°, 25°, 50°, 75° e 90° percentile), sia su tutti e quattro i campionati (`all_leagues`) sia per campionato (`per_league`). Le definizioni sono nel campo `definitions`.

## Valori principali

**Possesso** (quota di passaggi, la convenzione delle statistiche televisive):

| Metrica | Valore |
|---|---|
| Possesso di una squadra in una partita, dal 10° al 90° percentile | 36% – 64% |
| Possesso medio della squadra di casa | 51,4% |
| Squadre con almeno il 60% di possesso | 18,0% delle partite di squadra |
| Squadre con almeno il 65% | 8,0% |
| Squadre con almeno il 70% | 1,9% |
| La squadra con più possesso vince / pareggia / perde | 38% / 27% / 35% |

**Azioni** (una "azione" è una sequenza di possesso StatsBomb):

| Metrica | Valore |
|---|---|
| Azioni per squadra in una partita | mediana 98 (85 – 112) |
| Durata di un'azione | mediana 11,5 s; 10° percentile 1,9 s, 90° percentile 40 s |
| Azioni che finiscono con un tiro | 11,6% |
| Azioni che finiscono con un gol | 1,3% |

**Passaggi e tiri:**

| Metrica | Valore |
|---|---|
| Passaggi per squadra in una partita | mediana 478 (348 – 637) |
| Passaggi riusciti | 76,7% |
| xG a partita (due squadre) | 2,47 |
| xG di un tiro | mediana 0,05; 90° percentile 0,23 |
| Tiri con xG ≥ 0,3 ("grandi occasioni") | 7,2% |
| xG di una squadra in una partita | mediana 1,09 (0,42 – 2,21) |

## Forbici dei passaggi nel banco di taratura

`CalibrationBench` confronta il campionato simulato con due forbici sui passaggi. Sono un vincolo solo con `--engine=agents`; con il motore attuale sono un orientamento.

| Metrica | Forbice | Da dove viene |
|---|---|---|
| Passaggi riusciti | 70% – 83% | scelta del progetto (specifica del motore ad agenti, D5) attorno al dato reale 76,7%; sta in `project_bands.pass_completion_pct` del file e non è un valore StatsBomb |
| Passaggi tentati per squadra, mediana | 348 – 637 | 10° e 90° percentile di `all_leagues.passing.passes_per_team_match` |

Riusciti e tentati si contano dagli eventi (`PassTally`). Il file StatsBomb non dice che cosa conta come passaggio: il confronto è il più vicino che gli eventi permettono. Data: StatsBomb.

## Avvertenze

- **Il possesso non serve come media**, che è sempre 50%. Si tarano la **dispersione** (quanto spesso una squadra domina il pallone) e il **legame con il risultato**: avere più palla dà un vantaggio piccolo (38% di vittorie contro 35% di sconfitte).
- **Durata delle azioni:** si usano i percentili, non la media. Dentro un'azione StatsBomb restano anche le interruzioni (falli, rimesse) se la palla resta alla stessa squadra, e questo gonfia la coda. Da ogni partita è stata esclusa un'azione a cavallo dell'intervallo, che è un artefatto del calcolo.
- **Falli:** StatsBomb registra circa 30 falli a partita, football-data circa 26, perché le definizioni sono diverse. Per i falli e i cartellini fa fede la sezione 2.
- **Controllo incrociato con la sezione 2:** tiri a partita 25,0 (football-data 25,3); gialli 4,40 (forbice football-data 3,35–5,03). Gol nelle stesse partite: 2,63 a partita, contro 2,47 di xG.
- **Una sola stagione,** e ormai datata: il calcio di oggi ha in media più passaggi e più possesso consolidato. È il limite dei dati aperti disponibili.

# 4. Soglie e tabella degli stili dell'analisi della partita (distribuzioni del simulatore)

## Fonte

Nessuna fonte esterna: i valori sono misurati sul simulatore stesso con `AnalysisBench` (modulo `match-app`) e scritti nei valori di default di `AnalysisConfig` (modulo `match-live`). Non ci sono dati di terzi e nessun vincolo di licenza.

## Metodo

**Prima passata, la tabella degli stili e il margine di rumore.** Per ogni coppia di stili (A, B) si gioca A contro B e B contro A sulle stesse squadre, con lo stesso seme e lo stesso campo; si prende metà della differenza fra le due differenze reti, così la qualità delle squadre si elide. Squadre di pari forza, allenatori fermi, formazione scelta dall'allenatore automatico. Quindici coppie misurate (sei stili, Cautela compresa): la diagonale vale 0 e la tabella è antisimmetrica per costruzione. Il margine di rumore è 2 volte l'errore standard massimo.

- Comando: `java -cp match-app/target/match-app-1.0-SNAPSHOT.jar org.tasktelemetry.matchsimulator.calibration.analysis.AnalysisBench matrix [campioni] [seme]`
- Parametri: 2000 campioni appaiati per coppia, forza 68, seme 42. Durata circa 2,5 minuti con 2 thread (misura del 2026-12-23).

**Seconda passata, le soglie di gravità.** Si simula un campionato per stagione (10 stagioni, 3800 partite, 7600 analisi, una per lato), con la tabella degli stili già nei default. Per ogni divario (`IndicatorGap`) si prende il valore assoluto di un campione per lato; per i divari `EFFECT_*` un campione per evento misurato, di entrambi i lati. Le tre soglie (moderata, forte, estrema) sono i **percentili 90, 95 e 99** della distribuzione, per rango più vicino, arrotondati a 4 decimali. Una distribuzione "a gradino" (soglie non strettamente crescenti) non dà soglie valide e la soglia si decide sul valore reale.

- Comando: `java -cp match-app/target/match-app-1.0-SNAPSHOT.jar org.tasktelemetry.matchsimulator.calibration.analysis.AnalysisBench distributions [stagioni] [seme]`
- Parametri: 10 stagioni, seme 42. Durata circa 90 secondi.
- I divari non dipendono dalle soglie: rilanciando la passata con le soglie nei default, le soglie proposte restano identiche. Dipende invece dalle soglie la frequenza delle cause scelte.

## Valori

**Tabella degli stili** (differenza reti media per partita, riga contro colonna, positivo = vince la riga):

| | BALANCED | ATTACKING | DEFENSIVE | POSSESSION | COUNTER_ATTACK | PRECAUTION |
|---|---|---|---|---|---|---|
| BALANCED | 0 | 0,008 | 0,009 | -0,071 | 0,044 | 1,169 |
| ATTACKING | -0,008 | 0 | -0,003 | -0,094 | 0,030 | 1,204 |
| DEFENSIVE | -0,009 | 0,003 | 0 | -0,068 | 0,045 | 1,080 |
| POSSESSION | 0,071 | 0,094 | 0,068 | 0 | 0,186 | 1,236 |
| COUNTER_ATTACK | -0,044 | -0,030 | -0,045 | -0,186 | 0 | 1,078 |
| PRECAUTION | -1,169 | -1,204 | -1,080 | -1,236 | -1,078 | 0 |

Errore standard della differenza reti media: da 0,010 a 0,023 fra gli stili ordinari, da 0,025 a 0,027 nelle coppie con Cautela. Margine di rumore (`styleAdvantageNoiseMargin`): 0,047, misurato sui soli stili ordinari e lasciato invariato quando si è aggiunta Cautela (con Cautela il banco propone 0,054, ma le celle di Cautela valgono più di 1 e il margine serve a distinguere gli stili ordinari fra loro). Un vantaggio di stile entro il margine non è una causa.

Riga e colonna di Cautela misurate il 2026-12-23 con i valori di `PlayStyleModifiers` (malus 0,80 su attacco, centrocampo e difesa; rischi 0,40), sulla partita intera: se cambiano quei valori, vanno rimisurate. Le dieci celle degli stili ordinari sono uscite identiche alla misura precedente (stesso seme).

**Soglie** (moderata / forte / estrema, valore assoluto del divario; percentili 90 / 95 / 99):

| Divario | Moderata | Forte | Estrema |
|---|---|---|---|
| MEN_DEFENCE, MEN_ATTACK | 0,2702 | 0,4997 | 0,8251 |
| MEN_MIDFIELD | 0,1373 | 0,246 | 0,5474 |
| QUALITY_DEFENCE, QUALITY_ATTACK | 18,2485 | 20,7944 | 24,4551 |
| QUALITY_MIDFIELD | 18,0476 | 20,6527 | 24,1905 |
| DUELS_DEFENCE, DUELS_ATTACK | 0,381 | 0,4359 | 0,5417 |
| DUELS_MIDFIELD | 0,2982 | 0,3585 | 0,45 |
| POSSESSION_DEFENCE, POSSESSION_ATTACK | 0,2951 | 0,3273 | 0,3916 |
| POSSESSION_MIDFIELD | 0,1461 | 0,1711 | 0,2236 |
| XG_TOTAL | 2,2234 | 2,6987 | 3,5435 |
| XG_COUNTER_ATTACK | 0,1364 | 0,1437 | 0,265 |
| XG_SET_PIECE | 0,9354 | 1,058 | 1,7668 |
| XG_HEADER_FROM_PLAY | 0,2501 | 0,2813 | 0,3814 |
| LUCK | 2,5016 | 2,997 | 4,0417 |
| EFFECT_DISMISSAL | 0,5027 | 0,6294 | 0,9234 |
| EFFECT_INJURY | 0,4938 | 0,6179 | 0,9036 |
| EFFECT_STYLE_CHANGE | 0,5275 | 0,6722 | 0,9315 |
| STYLE_ADVANTAGE | 0,06 | 0,09 | 0,18 |

## Avvertenze

- **STYLE_ADVANTAGE è a gradino:** i valori possibili sono solo quelli della tabella, quindi i percentili 90, 95 e 99 coincidono tutti con 0,186 (le celle di Cautela, oltre 1, superano comunque la soglia estrema). Le soglie sono scelte a mano, appena sotto i valori misurati: 0,06 (sopra il margine di rumore) isola il possesso contro difensivo ed equilibrato (0,068 e 0,071), 0,09 il possesso contro attaccante (0,094), 0,18 il possesso contro contropiede (0,186).
- **Uomini rispetto al riferimento:** `MEN_*` si misura sul 4-4-2 di riferimento (`referenceMen` in `AnalysisConfig`: difensori 4, centrocampisti 4, attaccanti 2, lo stesso valore della formazione di riferimento del motore per la superiorità numerica): è l'eccesso di uomini di un lato sul riferimento nel suo reparto, meno l'eccesso dell'altro lato nel reparto che gli sta di fronte. Un 4-4-2 contro un 4-4-2 dà 0 in ogni reparto. Senza il centramento i divari `MEN_DEFENCE` e `MEN_ATTACK` valevano in media 2,0 (mai 0) già fra due 4-4-2, perché confrontavano difensori con attaccanti: la causa riconosceva un verso solo, con soglie 2,1421 / 2,4589 / 2,8111. Con il centramento: 25,2% dei campioni a 0, media 0,108, soglie 0,2702 / 0,4997 / 0,8251 (distribuzione continua, nessun gradino). `MEN_MIDFIELD` non cambia.
- **Minimo di 10 minuti per misurare l'effetto di un evento:** un'espulsione, un infortunio o un cambio di stile si misura solo se prima e dopo ci sono almeno 10 minuti di gioco (`effectMinimumMinutes`, prima 5; la finestra resta di 15). Deciso dopo l'esame a occhio di 16 partite. Con 10 minuti gli eventi misurati sono 1014 espulsioni, 2151 infortuni e 12629 cambi di stile (prima 1128, 2445 e 16897) e le soglie `EFFECT_*` scendono un poco (tabella sopra). Le altre soglie non cambiano.
- **Fortuna solo contro il bilancio di xG:** `LUCK` è una causa solo se il verdetto va contro il bilancio di xG del lato in esame: vittoria con meno xG dell'avversario, sconfitta con più xG, pareggio con xG diversi (beneficiario il lato con meno xG). Una vittoria larga nella direzione del gioco, per esempio 7-0 con 2,91 xG contro 0,32, non è fortuna anche se il divario fra reti e xG supera la soglia.
- **Cause d'azione solo con gol:** `COUNTER_ATTACKS`, `SET_PIECES` e `HEADERS_FROM_PLAY` scattano solo se il beneficiario ha segnato da quell'azione almeno `minimumGoalsForActionCause` gol (default 1). Un vantaggio di xG senza gol non è una causa del risultato.
- **Frequenza delle cause** con questi valori, su 7600 analisi: nessuna causa 70,6%; una 22,0%; due 5,3%; tre 1,6%; quattro 0,6%. Per tipo: SECTOR_NUMBERS 4,1%; SECTOR_QUALITY 4,9%; OPPONENT_STYLE 0,7%; COUNTER_ATTACKS 1,2%; SET_PIECES 8,5%; HEADERS_FROM_PLAY 2,5%; DISMISSAL 1,4%; INJURY 2,9%; STYLE_CHANGE 5,5%; LUCK 5,1%. Prima dei due vincoli e del minimo di 10 minuti: nessuna causa 58,0%; una 28,1%; due 9,3%; tre 3,1%; quattro 1,6%; COUNTER_ATTACKS 8,2%; SET_PIECES 9,4%; HEADERS_FROM_PLAY 8,6%; DISMISSAL 1,6%; INJURY 3,4%; STYLE_CHANGE 7,4%; LUCK 9,8%.
- Con le soglie provvisorie precedenti le analisi senza causa erano lo 0% e SECTOR_NUMBERS compariva nel 99,5%: i percentili di un indicatore con divario strutturale vanno riletti a occhio, non applicati alla cieca.
- Cambiando il motore, le formazioni o gli allenatori le due passate vanno rifatte.

# 5. Soglie del messaggio della dirigenza (distribuzioni del simulatore)

## Fonte

Nessuna fonte esterna: l'obiettivo di frequenza è di orientamento e nasce dalla SPEC del messaggio della dirigenza, non da dati reali. Le soglie si misurano sul simulatore con `ManagementMessageBench`.

## Metodo

`ManagementMessageBench` (match-app, package `calibration.league`) simula catene di stagioni con l'utente nelle tre squadre del banco del gradimento (la più forte, una media, la più debole del primo girone) e, dopo ogni giornata o turno di coppa, chiede il messaggio al selettore vero. Default: 10 stagioni di fila per catena su 3 semi (20261206, 20261208, 20261210), cioè 30 stagioni per squadra; un giro dura circa 20-30 minuti. In un solo giro di simulazione il banco prova più soglie del totale della chiusura (`--swing=` in punti, separate da virgola): i selettori leggono la stagione senza modificarla, quindi la simulazione è una sola. Le altre soglie si cambiano da riga di comando con `--cup-surprise`, `--league-milestone`, `--cup-milestone`, `--position-gap` e `--position-rounds`, uguali per tutte le soglie del totale. Il rapporto dà, per soglia e per squadra, media, massimo e quota di stagioni senza messaggi, i messaggi dopo un turno di coppa e il conteggio per motivo e per tono.

Obiettivo di orientamento della SPEC: media fra 0,5 e 1,5 messaggi a stagione per squadra, massimo 4 in una stagione, almeno il 20% delle stagioni senza messaggi; nessuna soglia di arresto. **Con il messaggio dal totale della chiusura l'utente ha accettato una frequenza più alta** (circa 3 messaggi a stagione, decisione del 2026-12-21): l'obiettivo resta scritto come riferimento, non come vincolo.

## Valori

Soglie in `ManagementMessageProfile.defaults()`: sorpresa di un turno di coppa (`cupTieMinSurprise`) 0,75, momenti-svolta di campionato (promozione, retrocessione) 0,90, momenti-svolta di coppa (finale raggiunta, coppa vinta) 1,3, capolista battuta con almeno 10 posizioni di distanza dopo almeno 5 giornate. Totale della chiusura (`ClosingSwingProfile`): **8,0 punti**, fasce del tono raggruppate da tiepido (media) e da soddisfatto (alta). Regola sulle posizioni (`PositionUpsetProfile`): almeno 10 posizioni di distanza dopo almeno 5 giornate.

Misura del 2026-12-21 (`ManagementMessageBench 10 --swing=5,6,7,8,10`, distanza 10 e 5 giornate, altre soglie di default, circa 20 minuti). Messaggi a stagione, più forte / media / più debole, con il massimo in una stagione e la quota di stagioni senza messaggi:

| Soglia del totale | Più forte | Media | Più debole |
|---|---|---|---|
| 5,0 punti | 8,03 (max 12; 0%) | 11,37 (max 19; 0%) | 10,93 (max 17; 0%) |
| 6,0 punti | 5,20 (max 9; 0%) | 6,60 (max 12; 0%) | 6,53 (max 13; 0%) |
| 7,0 punti | 3,90 (max 8; 0%) | 4,47 (max 10; 3%) | 3,97 (max 8; 0%) |
| **8,0 punti** | **2,90 (max 7; 7%)** | **3,43 (max 7; 3%)** | **2,90 (max 6; 7%)** |
| 10,0 punti | 2,23 (max 6; 17%) | 3,03 (max 7; 10%) | 2,57 (max 6; 7%) |

Composizione a 8,0 punti (messaggi a stagione, più forte / media / più debole): regola sulle posizioni 1,43 / 2,60 / 2,27 (uguale a ogni soglia del totale); messaggio generale dal totale 0,67 / 0,47 / 0,43; momenti-svolta, capolista e sorpresa di coppa 0,80 / 0,37 / 0,20 (compresi CUP_UPSET_LOSS 0,13 / 0,07 / 0).

Misure precedenti, con la sola sorpresa di partita al posto del totale e senza regola sulle posizioni (soglie partita / campionato / coppa): 0,80 / 1,0 / 1,3 → 0,90 / 0,33 / 0,20; 0,70 / 0,90 / 1,3 → 2,50 / 0,80 / 0,47; 0,65 / 0,80 / 1,3 → 3,57 / 1,53 / 1,20.

## Avvertenze

- **La regola sulle posizioni pesa più del totale:** con distanza 10 dà da sola fra 1,4 e 2,6 messaggi a stagione, perché per una squadra di metà o fondo classifica non perdere con una delle prime è frequente, e per la più forte perdere con una delle ultime lo è altrettanto (`LOST_TO_LOWER_*` 1,40 a stagione). Senza di lei, a 8,0 punti, la frequenza sarebbe circa 1,5 / 0,8 / 0,6, cioè dentro l'obiettivo di orientamento. Per ridurre i messaggi la leva è `--position-gap`, non la soglia del totale.
- **Soglia sopra 6,0 punti:** il totale sostituisce la vecchia sorpresa di partita di campionato (picco di almeno 6,0 punti). A 8,0 punti una vittoria o una sconfitta sorprendente senza margine né serie può non dare più messaggio, salvo che scatti la regola sulle posizioni: scelta dell'utente.
- **A 10,0 punti il messaggio generale quasi sparisce** (al più 0,10 a stagione): la soglia del totale ha senso fra 6 e 8 punti.
- **Coppa con la stessa soglia del campionato:** dopo un turno di coppa la squadra più forte riceve 1,07 messaggi a stagione a 8,0 punti (la coppa pesa 10,0 contro 8,0 del campionato); soglie separate cambierebbero la forma del profilo: non fatto.
- **Il totale racconta il risultato, non il movimento del gradimento:** conti, bonus e motivi di fine stagione non entrano; «Dirigenza / Ultime variazioni» può mostrare un totale diverso.
- **Il +6 segnalato dall'utente** (pareggio con la prima) non ha righe di «Ultime variazioni» registrate: con i motivi del risultato un pareggio arriva al più a +4,3, quindi la voce in più veniva da altrove. Il caso è coperto dalla regola sulle posizioni.
- **Sottostima:** se nella stessa chiamata di `simulateRound` si chiudono una giornata e un turno di coppa dell'utente, il banco valuta solo il messaggio di coppa; nell'app le due chiusure sono separate, quindi la misura sottostima di poco.
- **La quota di stagioni senza messaggi** è calcolata per catena di una squadra, non per campionato.
- Cambiando i pesi o le basi del gradimento, il motore o la taratura delle squadre, la misura va rifatta.

# 6. Vivaio di inizio stagione (distribuzioni del simulatore)

## Fonte

Nessuna fonte esterna: la frequenza obiettivo è una richiesta dell'utente (almeno un ingresso dal vivaio circa ogni 3 o 4 stagioni per squadra), misurata sul simulatore. Il comportamento è in `AcademyProfile.defaults()` (`match-league`, package `academy`).

## Metodo

Banco `AcademyBench` (`match-app`, package `calibration.league`): ogni seme è una catena di stagioni di un campionato simulato; a ogni inizio stagione legge, per tutte le squadre, i giocatori entrati dal vivaio. Conta le stagioni-squadra con almeno un ingresso, per serie e per numero di ingressi. Il pool di thread ha dimensione fissa (default metà dei core, da 1 a 4) per non saturare CPU e RAM.

```
java -Xmx1g -cp match-app/target/match-app-1.0-SNAPSHOT.jar org.tasktelemetry.matchsimulator.calibration.league.AcademyBench [stagioni [semi...]] [--threads=2] [--tolerance=5] [--spread=6] [--talent=1]
```

Obiettivo: quota di stagioni-squadra con almeno un ingresso fra 25% e 33%; tolleranza statistica 22%-36% confermata dall'utente. Fuori dal 25%-33% la quota va mostrata all'utente anche se dentro il 22%-36%.

## Valori

Candidati 5, ammessi al massimo 2, età 16-17, contratto di 2 anni a stipendio minimo fisso (letto da `EconomyProfile.value().minimumThousands()`). Livello bersaglio del candidato: livello medio della serie − 14 + due estrazioni uniformi in [−6, +6]; entra chi arriva ad almeno livello medio − 5 (fascia di ammissione), senza tetto verso l'alto; con probabilità 1% il candidato è un talento e il bersaglio sale di 22.

Misura con i valori di partenza, mai ritoccati (10 stagioni per catena, semi 20261206, 20261208, 20261210, 1800 stagioni-squadra, 2 thread, circa 6,5 minuti):

| Serie | Stagioni-squadra con almeno un ingresso |
|---|---|
| Tutte | 26,5% |
| A | 26,7% |
| B | 27,5% |
| C | 25,3% |

Ingressi 0 / 1 / 2: 73,5% / 23,1% / 3,4%. Talenti fra gli entrati (livello almeno 5 sopra la media della serie): 12,3%. Rose piene che hanno impedito un ingresso: 0. Stipendio dei giovani: 50 mila, circa 0,3% del monte stipendi delle rose con ingressi.

## Avvertenze

- **Tre semi soltanto:** il margine statistico è quello confermato dall'utente (22%-36%). La serie C è vicina al limite basso dell'obiettivo (25,3%).
- **Livello della serie nel rapporto:** il banco ricostruisce il livello dopo l'inizio stagione, escludendo gli entrati dal vivaio ma includendo i giovani del riempimento al minimo; la quota di talenti è lievemente sovrastimata, la frequenza degli ingressi no.
- **Rosa piena:** dedotta dallo stato finale della squadra, non da un conteggio del selettore.
- Cambiando le rose iniziali, la generazione dei giocatori o le regole di mercato che spostano la forza media delle serie, la misura va rifatta.

# 7. Soglie della lettura del momento in panchina (distribuzioni del simulatore)

## Fonte

Nessuna fonte esterna: le soglie sono percentili delle distribuzioni del simulatore stesso, misurate dal banco `MomentBench` (`match-app`, package `calibration.moment`). I valori stanno in `MomentReadingConfig.defaults()`.

## Metodo

- Campionato simulato come per l'analisi della partita: 10 stagioni, seme 42, 3800 partite, un campione per lato.
- Per ogni tipo di rilievo (centrocampo, attacco, difesa, occasioni) si misura il valore assoluto del tipo: `FIRST_HALF` una lettura per lato al termine del primo tempo; `RECENT` una lettura per lato a ogni controllo dell'osservatore, con finestra di 15 minuti. Percentili per rango più vicino, letture a zero comprese.
- Soglia `NOTICE` al percentile 90, soglia `CRITICAL` al percentile 99 (la raccomandazione della SPEC; con il 97 i segnali erano troppi). Sono valori di orientamento, da rivedere se cambia il motore.
- Frequenza dei segnali: l'osservatore vero (`MomentWatcher`) con i valori dei default, sugli stessi eventi, senza mai aprire la panchina.
- Comandi (da `match-app`, JDK 21, `-Xmx1g` e due thread): `MomentBench distributions 10 42 90 99` e `MomentBench signals`.

## Valori

| Tipo | Primo tempo NOTICE / CRITICAL | Ultimi minuti NOTICE / CRITICAL |
|---|---|---|
| Centrocampo | 0,118 / 0,231 | 0,250 / 0,584 |
| Attacco | 0,270 / 0,425 | 0,365 / 0,976 |
| Difesa | 0,270 / 0,425 | 0,365 / 0,976 |
| Occasioni (xG) | 1,385 / 2,292 | 0,582 / 1,158 |

Frequenza dei segnali con questi valori (7600 partite-squadra): 0,262 segnali per partita-squadra; 77,3% senza segnali, 19,4% con uno, 3,1% con due. Per tipo: centrocampo 0,076, attacco 0,091, difesa 0,044, occasioni 0,051 a partita-squadra; minuto medio fra 51 e 60. Obiettivo della SPEC: almeno il 70% senza segnali e non più di 0,5 in media.

## Avvertenze

- Le letture `RECENT` di una stessa partita sono sovrapposte (finestra di 15 minuti, controllo ogni 5): i campioni non sono indipendenti, i percentili restano un orientamento.
- La soglia critica di attacco e difesa negli ultimi minuti (0,976) è quasi al massimo possibile del valore (1,0): in pratica scatta solo con dominio quasi totale.
- Le attese per tipo e la tabella delle leve non vengono dal banco: restano le scelte della SPEC, da confermare sui campioni.

# 8. Dimensione del club (distribuzioni del simulatore)

## Fonte

Nessuna fonte esterna: i valori nascono da una richiesta dell'utente (più facile crescere che scendere; il passaggio da piccolo a medio frequente, quello da medio a grande raro, e le stesse proporzioni in discesa) e sono misurati sul simulatore con `ClubSizeBench` (`match-app`, package `calibration.league`). Stanno in `ClubSizeProfile.defaults()` (`match-league`, package `economy.clubsize`).

## Metodo

Catene di 30 stagioni su 3 semi (20261206, 20261208, 20261210), con il mercato aperto. Il banco conta, a ogni stagione, quanti club cambiano dimensione per serie, quanti club sono grandi alla fine e quanti sono scesi due volte entro tre stagioni. Le soglie si provano da riga di comando.

```
java -Xmx1g -cp match-app/target/match-app-1.0-SNAPSHOT.jar org.tasktelemetry.matchsimulator.calibration.league.ClubSizeBench [stagioni [semi...]] [--up-small=] [--down-small=] [--up-large=] [--down-large=] [--margin=] [--below-seasons=] [--lowest-seasons=] [--threads=]
```

Regola, in due righe: un club cresce di un gradino dopo una sola stagione in cui supera l'attesa di almeno le posizioni del gradino; scende dopo due stagioni consecutive sotto le attese di almeno le posizioni del gradino. Le soglie sono per gradino: piccolo-medio (sali 4, scendi 3) e medio-grande (sali 11, scendi 3).

Criteri di orientamento: dopo 30 stagioni i club grandi fra 9 e 15; da 1 a 3 cambi di dimensione per serie a stagione; nessuna discesa doppia in tre stagioni.

## Valori

Soglie piccolo-medio 4 / 3, medio-grande 11 / 3, margine di promozione inattesa 3, due stagioni sotto le attese, tre stagioni nella serie più bassa per la discesa da grande. I moltiplicatori della serie B in `EconomyProfile` non cambiano.

Misura con i valori scelti: club grandi da 12 a 16,3 in media dopo 30 stagioni (per seme 15, 15, 19); grandi in A / B / C 7,7 / 7,3 / 1,3; cambi di dimensione a stagione A 1,66, B 2,19, C 2,77; club scesi due volte entro tre stagioni 15 su 161; discesa per rendimento impossibile per il 10,6% dei club-stagione.

Giri confrontati (soglie medio-grande sali / scendi, grandi dopo 30 stagioni; piccolo-medio sempre 4 / 3):

| Sali / scendi | Grandi |
|---|---|
| 7 / 5 | 35,3 |
| 9 / 4 | 25,7 |
| 10 / 3 | 20,3 |
| **11 / 3** | **16,3** |
| 12 / 2 | 9,3 |

Il giro 12 / 2 (semi 6, 14, 8; 4 grandi in A) è stato scartato per varianza.

## Avvertenze

- **Scostamento dichiarato:** 16,3 è appena sopra il criterio (9-15), accettato per stabilità.
- **Discese doppie:** 15 club su 161 con almeno una discesa sono scesi due volte entro tre stagioni, contro il criterio «nessuna»: scostamento accettato, da rivedere con le soglie.
- **Tre semi soltanto.**
- Cambiando le attese di classifica, il mercato o la forza delle serie, la misura va rifatta.
