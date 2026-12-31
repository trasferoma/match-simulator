# Punti aperti

Domande nate durante lo sviluppo che non bloccano il lavoro: scelte che il codice ha dovuto fare senza che la
specifica le decidesse, e limiti noti. Si raccolgono qui per deciderle tutte insieme alla fine, invece di fermare il
lavoro una volta per ognuna.

- **Domanda d'ingresso: è una scelta che il codice ha fatto senza che la specifica la decidesse, oppure un limite
  noto, che una persona dovrà confermare e che non blocca il lavoro?** Una domanda che blocca non entra: va nei
  problemi aperti del piano e ferma il lavoro. Una scelta già decisa dalla specifica non entra. Unico documento in cui,
  **nel dubbio, si entra**: perdere una domanda costa più che rileggerne una inutile.
- Il contenuto è di dettaglio e temporaneo. La decisione su una voce va nella specifica, e la voce si toglie.
- «Oggi» descrive il comportamento del codice quando la voce è scritta: può citare un valore, se serve a capire il
  problema, ma non numeri di criteri di accettazione o di fasi di un piano. I dettagli e i numeri di ogni scelta
  stanno nel registro del piano di implementazione.
- **Formato:** un gruppo `##` per specifica o funzionalità; se le voci sono molte, `## <specifica>: <tema>`. Per ogni
  voce:

  ```
  ### <la domanda, in poche parole>
  - **Oggi:** <cosa fa il codice e perché>.
  - **Alternative:** <le altre strade>.   oppure   **Da decidere:** <cosa manca per decidere>.
  - **Dal:** <data>.
  ```
- **Chi aggiorna e quando:** `CLAUDE.md`, sezione «Documenti».

Nelle intestazioni, «SPEC v1» è la specifica della prima versione, `spec-motore-partita-v1.md`.

## Reparti per zona: struttura

### Le regole del passaggio e del cross ricevono otto collaboratori nel costruttore
- **Oggi:** `CrossResolver` e `PossessionActionResolver` ricevono anche `ZonePresence` (scelta del crossatore e soglia
  degli uomini per il passaggio) e salgono a otto parametri nel costruttore; erano già a sette.
- **Alternative:** `CrossResolver` può chiedere i giocatori presenti a `PlayerPicker`, che ha già `ZonePresence`
  (scende a sette, ma con un metodo che inoltra soltanto); `PossessionActionResolver` può chiedere gli uomini nella
  zona a `Matchups`, che riceve `ZonePresence`, oppure ricevere i soli gruppi di configurazione che usa invece di
  `EngineConfig` intera; lasciare com'è.
- **Dal:** 2026-11-12.

### Una soglia del passaggio a zero può far fallire la partita con presenze non di default
- **Oggi:** la configurazione accetta una soglia degli uomini per il passaggio pari a 0. Con una tabella delle presenze
  che lascia una zona senza nessun compagno presente, il passaggio parte lo stesso e la scelta di chi riceve
  (`PlayerPicker.pickOtherThan`) fallisce con un'eccezione. Con le presenze di default non accade.
- **Alternative:** rifiutare in configurazione una soglia che non sia positiva; non tentare il passaggio quando gli
  uomini sono 0, qualunque sia la soglia; lasciare com'è, perché l'errore è esplicito e la configurazione non è di
  default.
- **Dal:** 2026-11-12.

### Il cross da calcio piazzato usa le presenze dell'area, non quelle della zona della battuta
- **Oggi:** per angolo e punizione crossata il duello del cross e la scelta del difensore usano il ruolo di zona
  dell'area avversaria, perché lo stato della palla è già in area quando parte il cross. Per il cross in gioco aperto
  usano la zona dell'azione (trequarti). La specifica dice «zona = quella dell'azione», che per un calcio piazzato non
  è univoco.
- **Alternative:** usare per i calci piazzati la zona da cui parte la battuta (trequarti per una punizione, area per
  l'angolo); lasciare com'è.
- **Dal:** 2026-11-12.

## Cronaca highlights

### Un messaggio più largo della finestra sporca il ridisegno sul posto
- **Oggi:** il terminale manda a capo la riga e la risalita di una riga cade sulla riga sbagliata, su due righe come su
  una; con la finestra a tutto schermo le frasi (fino a circa 120 caratteri) ci stanno.
- **Alternative:** troncare il messaggio alla larghezza della finestra con «…»; calcolare quante righe risalire.
- **Dal:** 2026-11-13.

### stderr rediretto su file usa la codifica della console
- **Oggi:** su un terminale interattivo stdout e stderr usano la codifica della console; con `2>file` il file non è
  UTF-8, perché il rilevamento guarda stdin e stdout.
- **Alternative:** stderr sempre in UTF-8.
- **Dal:** 2026-11-13.

### Rilevamento del terminale non provato a vista su JDK 22+ e con il terminale emulato di IntelliJ
- **Oggi:** `TerminalDetector` usa `System.console()` e, se esiste, `isTerminal()`; da Git Bash e dalla console Run di
  IntelliJ si ha il ripiego (con `--animate` una riga sola).
- **Da decidere:** provare su JDK 22+ e con «Emulate terminal in output console».
- **Dal:** 2026-11-13.

### Due eventi uguali consecutivi senza giocatore tengono la stessa frase
- **Oggi:** la variante diversa per eventi ripetuti vale solo se c'è un giocatore primario (con la squadra).
- **Alternative:** includere gli eventi senza giocatore nella regola.
- **Dal:** 2026-11-13.

### La configurazione degli highlights si legge a ogni avvio
- **Oggi:** `MatchCommandLine.standard` legge `narration/highlights.properties` anche per cronaca predefinita, `--full`
  e `--stepByStep`; un file rotto fermerebbe anche quelle.
- **Alternative:** lettura solo con `--highlights`.
- **Dal:** 2026-11-13.

### Pause di un gol raccontato in una fermata senza occasione
- **Oggi:** se il gol non è trattato come occasione (configurazione diversa dal default), prima del gol e del contesto
  c'è la pausa di riga d'evento (1000 ms), dopo il gol quella del gol; la specifica non lo decideva.
- **Alternative:** pausa d'occasione anche lì.
- **Dal:** 2026-11-13.

### Nel ripiego la riga del campo di una fermata con gol mostra il punteggio di prima
- **Oggi:** senza animazione il campo si stampa una volta prima della fermata, con il punteggio dopo il primo evento;
  il gol si legge dalla sua riga.
- **Alternative:** stampare la riga del campo anche dopo il gol.
- **Dal:** 2026-11-13.

### Il motore fa fare allo stesso giocatore due azioni uguali di fila
- **Oggi:** succedeva in molte partite (stesso passaggio o dribbling due volte); la cronaca lo maschera scegliendo
  un'altra variante della frase. Dopo un passaggio riuscito l'azione successiva la gioca ora il destinatario, diverso
  dal passatore: resta possibile dopo un dribbling o una palla fatta girare, e dopo un cambio di possesso.
- **Alternative:** impedirlo nel motore (cambia le partite simulate e richiede una nuova taratura); lasciare com'è.
- **Dal:** 2026-11-13.

## Allenatore automatico

### Gli eventi registrati all'intervallo portano zona e palla dell'ultima azione del primo tempo
- **Oggi:** gli interventi eseguiti all'intervallo (e i loro eventi) riportano `zoneRole`, `ball` e `phase` dell'ultimo
  stato del primo tempo; la cronaca non li usa per questi eventi, ma un lettore che li prendesse alla lettera
  vedrebbe la palla in una zona di gioco a partita ferma.
- **Alternative:** uno stato neutro per gli eventi a palla ferma fra i tempi; lasciare com'è.
- **Dal:** 2026-11-15.

### Un test della diretta cerca un caso raro scorrendo i semi
- **Oggi:** `LiveMatchClosingInterventionTest` cerca fra i primi 300 semi una partita chiusa da una sostituzione
  voluta; dopo la ritaratura del vantaggio del campo i primi 80 non la producevano più. Una nuova taratura può farla
  sparire di nuovo.
- **Alternative:** costruire il caso con un allenatore e una partita fissati a mano; lasciare la ricerca.
- **Dal:** 2026-11-16.

## App Android v1

### La build di rilascio non è provata
- **Oggi:** esiste solo la build di debug. La build di rilascio passa per R8, che toglie il codice che sembra inutile
  e può togliere classi e costruttori che Jackson legge per riflessione (i record di `TeamFileDocument`).
- **Alternative:** regole di R8 che tengono quelle classi, provate sul telefono; restare sulla build di debug finché
  l'app si installa solo via cavo.
- **Dal:** 2026-11-27.

### Le build Maven e Gradle non sono collegate
- **Oggi:** `match-android` prende `match-live` dal repository Maven locale: prima di `./gradlew` serve `mvn install`,
  altrimenti l'app usa una versione vecchia senza avvisare.
- **Alternative:** un task Gradle che lancia Maven; una composite build; pubblicare `match-live` con la versione nel
  nome.
- **Dal:** 2026-11-27.

### La partita in corso si perde se Android chiude l'app
- **Oggi:** lo stato della partita sopravvive alla rotazione, ma se Android chiude il processo per liberare memoria si
  riparte dalla scelta delle squadre.
- **Alternative:** rigiocare la partita dal seme fino al punto raggiunto (il motore è riproducibile); lasciare com'è.
- **Dal:** 2026-11-27.

## App Android: allenatore umano

### Con la finestra di proposta aperta il tasto indietro la scarta invece di uscire dalla partita
- **Oggi:** nella panchina del telefono, se è aperta la finestra di conferma del modulo, il tasto indietro chiude la
  finestra e scarta la proposta; non interrompe la partita. Nessuna mossa viene consegnata. Senza finestra il tasto
  indietro interrompe la partita, come nella prima versione.
- **Alternative:** far uscire il tasto indietro sempre, anche con la finestra aperta (una sola regola, come dice la
  decisione sul tasto indietro); lasciare com'è, che è il comportamento abituale di Android per le finestre.
- **Dal:** 2026-11-28.

### Uno stato salvato da una versione precedente dell'app farebbe fallire il ripristino della scelta delle squadre
- **Oggi:** `TeamChoice` ora salva cinque valori (con la squadra guidata e la modalità di vista) e li legge per
  posizione: uno stato salvato con quattro valori o meno lancerebbe un errore al ripristino.
  Succede solo se lo stato sopravvive a un aggiornamento dell'app,
  cosa che Android di norma non fa.
- **Alternative:** leggere il quarto e il quinto valore solo se ci sono, con un test; lasciare com'è.
- **Dal:** 2026-11-28.

### Un comando della panchina non valido si ignora in silenzio
- **Oggi:** sul telefono un comando che il desk rifiuta come non valido (numero fuori dalla rosa, modulo non offerto) non
  produce alcun messaggio; la schermata offre solo scelte valide, quindi non dovrebbe capitare. L'ignoramento cattura
  ogni errore di argomento del desk, anche uno inatteso.
- **Alternative:** catturare solo gli errori attesi e far fallire gli altri; mostrare un avviso all'utente.
- **Dal:** 2026-11-28.

## Campo dall'alto

### La frase del passaggio non nomina il destinatario, né quella di cross, rimesse, punizioni e calci d'inizio
- **Oggi:** il motore scrive il destinatario nel dettaglio del passaggio, ma la cronaca non lo usa («passa a X» non
  esiste); per cross, rimesse dal fondo, punizioni, calci d'inizio e rinvii il destinatario resta quello che l'evento
  successivo nomina già. Dribbling e intercetto non nominano l'avversario.
- **Alternative:** frasi nuove con il destinatario e l'avversario, dove il motore li ha; lasciare com'è.
- **Dal:** 2026-11-30.

### Quale bandierina e dove parte l'angolo
- **Oggi:** sul cross deviato in angolo la palla sta sempre sulla bandierina del lato `x = 1`, qualunque sia il lato
  dell'azione; sul calcio d'angolo la palla sta al centro dell'area, come dice la specifica, quindi non parte dalla
  bandierina.
- **Alternative:** scegliere la bandierina dal lato dell'azione, che il motore non registra; far partire l'angolo dalla
  bandierina; lasciare com'è.
- **Dal:** 2026-11-30.

### Dentro il replay la striscia si muove evento per evento
- **Oggi:** le righe del replay si disegnano dalla posizione del proprio evento (la specifica dice che la striscia
  passa da un evento all'altro); l'apertura del campo non ha la riga d'apertura se non ci sono righe prima della
  finestra. Fuori dal replay valgono le viste di prima.
- **Alternative:** tenere la posizione della fermata come prima; far comparire sempre la riga d'apertura.
- **Dal:** 2026-11-30.

### Un tipo di evento nuovo si anima in silenzio nel replay
- **Oggi:** il replay distingue gli eventi istantanei (cartellini, cambi, stati) elencandoli; tutto il resto, anche un
  tipo di evento aggiunto in futuro, si anima. Il coreografo invece non compila senza il caso per ogni tipo.
- **Alternative:** elencare anche i tipi animati, così il compilatore ferma chi aggiunge un evento; lasciare com'è.
- **Dal:** 2026-11-30.

### Codice da estrarre dopo il campo dall'alto
- **Oggi:** la fusione dei segmenti per il replay sta dentro `HighlightsSelector` (circa 130 righe senza campi
  condivisi) e la riga del campo (`drawFieldLine`, tre righe) è copiata in `HighlightsNarrator` e `FullMatchView`.
  I pacchetti `narration.field` e `narration.highlights` si importano a vicenda, come previsto dal piano.
- **Alternative:** una classe `ReplayFusion` e un metodo `PitchDrawing.fieldLineOf`; spostare `HighlightBeat` o la
  partita intera per togliere il ciclo; lasciare com'è.
- **Dal:** 2026-11-30.

### Il costo della partita intera sul telefono non è misurato
- **Oggi:** a ogni consegna di eventi le scene e il contesto si ricalcolano sull'intera lista (costo quadratico);
  sul PC una partita costa circa 1,5 secondi, sul telefono è una stima.
- **Alternative:** calcolo incrementale delle scene (cambia il contratto del coreografo); misurare sul telefono e
  lasciare com'è se regge.
- **Dal:** 2026-11-30.

## Campionato motore: modello

### Il campionato non controlla che ogni squadra giochi una volta per giornata
- **Oggi:** `League` verifica che ogni calendario nomini esattamente le squadre del proprio girone, non che in ogni giornata ogni squadra giochi una sola volta; lo garantisce `CalendarBuilder`.
- **Provato dalla revisione finale (2026-12-06):** un salvataggio manomesso con una squadra che gioca due volte nella stessa giornata (e un'altra assente) viene accettato; due gironi con la stessa sigla serie-indice vengono accettati; un girone senza squadre e senza calendario viene accettato e dà una stagione già finita con zero squadre; una partita duplicata nella stessa giornata renderebbe quella giornata impossibile da chiudere.
- **Alternative:** controllarlo nel modello e nella lettura (squadre pari e almeno 2, una partita per squadra per giornata, nessuna partita duplicata, gironi unici), per proteggere i salvataggi manomessi; lasciarlo a `SeasonReader`; dichiarare che il modulo si fida del file.
- **Dal:** 2026-12-06.

### Il risultato esterno accetta gol negativi
- **Oggi:** `ExternalMatchResult` controlla solo i `null`; il rifiuto dei gol negativi sta in `LeagueSimulator.playRound`, mentre `MatchResult` li rifiuta già nel costruttore.
- **Alternative:** spostare l'invariante nel record; lasciarlo nel simulatore.
- **Dal:** 2026-12-06.

### `MatchResult` non rifiuta nomi di squadra vuoti o uguali
- **Oggi:** lo fa `Fixture`, e `Season` converte il risultato in `Fixture`, quindi il rifiuto avviene comunque ma con il messaggio del fixture.
- **Alternative:** uniformare le guardie di `MatchResult` a quelle di `Fixture`; lasciare com'è.
- **Dal:** 2026-12-06.

### Il tetto della forza generabile è 80
- **Oggi:** la guardia del generatore tiene conto di scarto di ruolo, scarto individuale, talenti e compensazione, ma non dello scarto d'età: il generatore taglia ogni attributo a 1-100, e un talento giovane in portiere vicino al tetto può perdere un po' della compensazione. La forza massima generabile è 80 (portiere a 100 con il suo scarto di ruolo e quello individuale). Se la curva della Serie A ne chiedesse di più, il tetto è già punto aperto della SPEC.
- **Da decidere:** se la taratura lo richiede, come si alza il tetto.
- **Dal:** 2026-12-06.

### `StandingsRow` non controlla la coerenza interna
- **Oggi:** non verifica che le partite siano V+N+P né che i punti siano 3V+N; la classifica nasce solo dal calcolatore, che costruisce le righe con una posizione provvisoria poi riscritta.
- **Alternative:** guardia nel tipo; tipo di conteggio separato dalla riga ordinata; lasciare com'è.
- **Dal:** 2026-12-06.

### Profilo del campionato e profili di ruolo della factory
- **Oggi:** `LeagueProfile` controlla le forze con `RoleProfiles.defaults()`, mentre `LeagueFactory` riceve i profili di ruolo nel costruttore; con profili diversi un profilo valido in costruzione potrebbe fallire in generazione con un messaggio senza la serie. `standard()` usa i default, quindi oggi non succede.
- **Alternative:** spostare il controllo delle forze nella factory; lasciare com'è.
- **Dal:** 2026-12-06.

### Le guardie di `TierBand` non nominano la serie
- **Oggi:** conteggio e ordine degli estremi nominano la fascia ma non la serie, perché la fascia non conosce la sua serie; sulle forze fuori scala il messaggio nomina serie, fascia e valore.
- **Alternative:** far avvolgere l'eccezione a `DivisionProfile` aggiungendo la serie; lasciare com'è.
- **Dal:** 2026-12-06.

### Squadre per girone uguali in tutte le serie
- **Oggi:** `LeagueProfile` rifiuta serie con un numero di squadre per girone diverso, perché `League` richiede lo stesso numero in tutti i gironi.
- **Alternative:** togliere il vincolo da `League`; lasciarlo (serie tutte da 20).
- **Dal:** 2026-12-06.

### La derivazione dei semi interni fa parte del contratto di riproducibilità?
- **Oggi:** nomi, rose e calendari usano flussi derivati dal seme con etichette fisse; cambiarle cambia il campionato «nuovo» e i valori fissati nei test.
- **Alternative:** dichiararle stabili (vanno nella specifica); lasciarle modificabili finché non c'è un salvataggio in circolazione.
- **Dal:** 2026-12-06.

## Campionato motore: salvataggio

### Il salvataggio con campi in più viene accettato
- **Oggi:** il lettore del salvataggio ignora i campi sconosciuti; il lettore delle squadre li rifiuta. Un file di versione 1 con campi extra passa.
- **Alternative:** rifiutarli (serve una costante nuova in `SaveFileProblem`, cioè un cambio del contratto); lasciare com'è.
- **Dal:** 2026-12-06.

### Il messaggio di contenuto incoerente porta il dettaglio tecnico in inglese
- **Oggi:** `INCONSISTENT_CONTENT` dice in italiano dove (per esempio `closedRounds[1].round`) e riporta in inglese il motivo preso dalle guardie di `League`, `Season` e `MatchResult`.
- **Provato dalla revisione finale:** con una squadra utente inesistente esce «il contenuto del file di salvataggio è incoerente nel punto league: user team is not in the league: …». Il seme scritto come stringa (`"seed":"123"`) viene accettato per coercione dei tipi scalari di Jackson.
- **Alternative:** una frase italiana per ogni regola violata, con più costanti nell'enum; rifiutare i tipi scalari coerciti; lasciare com'è.
- **Dal:** 2026-12-06.

### Le squadre non valide nel salvataggio si chiamano «file squadra»
- **Oggi:** un errore su una squadra dentro il salvataggio compare come «file squadra groups[0].teams[2].squad»: la dicitura è del lettore delle squadre e vale anche per una lettura da testo.
- **Alternative:** una cornice diversa per le letture da testo (cambia i messaggi del lettore esistente); lasciare com'è.
- **Dal:** 2026-12-06.

## Campionato motore: taratura

### La curva della Serie A ha poco margine su due posizioni
- **Oggi:** con il seme base fisso la curva simulata esce dalla sola forbice reale alla posizione 9 (+1,38 punti) e alla 13 (+0,50), restando dentro la tolleranza di 3 punti; con un altro seme e 16 stagioni esce solo la posizione 9 (+0,75). I conteggi per fascia e le forze di orientamento non sono stati ritoccati.
- **Alternative:** registrare lo scarto massimo su altri semi una volta per tutte; lasciare il solo seme fisso.
- **Dal:** 2026-12-06.

### Il lettore della curva reale non controlla che ogni stagione abbia 380 partite
- **Oggi:** lo garantisce il file congelato; il lettore rifiuta solo un numero di squadre diverso fra stagioni.
- **Alternative:** una guardia nel lettore; lasciare com'è.
- **Dal:** 2026-12-06.

### Duplicazioni minori nel banco della curva
- **Oggi:** i tre test di `calibration.league` ricopiano la lettura di `calibration.dir` perché `CalibrationDirectory` è package-private; la tolleranza di 3 punti è scritta nel test e nel banco; il seme base della taratura è dichiarato solo nel piano.
- **Alternative:** rendere pubblico `CalibrationDirectory` o creare un helper di test condiviso; esporre la tolleranza in un punto solo; scrivere il seme in `data/calibration/README.md`.
- **Dal:** 2026-12-06.

## Campionato motore: misura del tempo

### Il banco dei tempi: riscaldamento, etichette e allarme
- **Oggi:** sei giornate di riscaldamento e tre misure ripetute, senza tetto nel build; il banco non scrive che il tempo sul telefono non è misurato (sta nel registro del piano); alcune etichette di stampa sono inline.
- **Alternative:** verificare che il riscaldamento basti guardando le tre ripetizioni; stampare la dicitura sul telefono nel banco; un confine di allarme (oggi escluso dalla specifica).
- **Dal:** 2026-12-06.

## Campionato app

### La costruzione del ViewModel del campionato e la lettura dei messaggi avvengono nel thread dell'interfaccia
- **Oggi:** `LeagueViewModel` e `LeaguePresenter.italian()` leggono risorse (circa 3,5 KB) quando si costruiscono, nel thread dell'interfaccia; sul telefono non è misurato. Il lavoro pesante (giornata, salvataggio, caricamento) gira già nel thread di lavoro.
- **Alternative:** spostare la lettura nel thread di lavoro; misurarla sul telefono e lasciarla se è trascurabile.
- **Dal:** 2026-12-07.

### Le schermate d'errore del campionato non hanno un pulsante per uscire
- **Oggi:** `LeagueErrorScreen` e le schermate d'errore si lasciano solo con il tasto indietro del sistema; non c'è un pulsante «Torna all'avvio».
- **Alternative:** un pulsante che porta all'avvio, come l'indietro; lasciare l'indietro come unica uscita.
- **Dal:** 2026-12-07.

### Le viste della squadra e della classifica non hanno guardie sui casi limite
- **Oggi:** `SquadView` accetta un massimo di stelle inferiore a 1 senza giocatori; `StandingsBoardView` rifiuta sempre una lista di tabelle vuota.
- **Da decidere:** quali casi limite sono ammessi e quali devono fallire con un messaggio che nomina la regola.
- **Dal:** 2026-12-07.

### Il simbolo delle stelle è scritto due volte
- **Oggi:** la resa ★/☆ è duplicata fra `SquadScreen` e `DugoutScreen`.
- **Alternative:** un solo componente condiviso nel tema; lasciare la duplicazione finché le due schermate restano uguali.
- **Dal:** 2026-12-07.

### In orizzontale il campo «Rivediamo l'azione» diventa una striscia minuscola
- **Oggi:** con il telefono ruotato il campo occupa poca altezza e non si legge; il limite c'era già prima del campionato e la rotazione non fa perdere la partita.
- **Alternative:** altezza minima del campo in orizzontale; bloccare la partita in verticale.
- **Dal:** 2026-12-07.

## Nomi delle squadre «Città Suffisso»

### Il test sulla media delle rose con le età è rosso già prima dei nomi
- **Oggi:** `SquadGeneratorAgeTest.theMeanOfEveryRosterStaysWithinHalfAPointOfTheSameRosterWithoutPenalties` fallisce con il seme 20261206 e la rosa da 16 (media 0,5617 contro la soglia 0,5), identico su una copia pulita dell'ultimo commit; il generatore delle rose non usa i nomi. Non è stato toccato.
- **Da decidere:** se alzare la soglia, cambiare il seme del test o correggere il generatore delle rose.
- **Dal:** 2026-12-07.

### Le guardie di forma di `NameCatalog` nominano la voce ma non il file
- **Oggi:** un elenco con una voce fuori forma o troppo lunga lancia un errore che cita la voce; il file (`cities.txt` o `suffixes.txt`) non compare perché il catalogo non lo conosce. Il lettore cita il file solo per elenco vuoto e doppioni.
- **Alternative:** far avvolgere l'errore a `NameCatalogReader`, che conosce il file; lasciare com'è.
- **Dal:** 2026-12-07.

### I titoli e la frase della prossima partita tengono i puntini oltre la seconda riga
- **Oggi:** `TitleBox` e `InfoBar` ammettono due righe e conservano i puntini se il testo ne supera due; la classifica non li ha più. Con il nome più lungo generabile (24 caratteri) nessuna schermata provata sull'emulatore ha mostrato puntini.
- **Alternative:** togliere i puntini come in classifica (il testo oltre la seconda riga verrebbe tagliato in silenzio); lasciarli come rete di sicurezza.
- **Dal:** 2026-12-07.

### Alcuni suffissi sono nomi comuni ma anche marchi o soprannomi di squadre reali
- **Oggi:** «Ironsides», «Zeppelins», «Wolverines» e «Titans» sono nomi comuni, ma suonano come marchi o soprannomi sportivi esistenti («Titans» è richiesto dalla specifica); «Griffins» e «Gryphons» sono lo stesso animale scritto in due modi. Nessuna regola dei suffissi è violata. Il progetto è non commerciale.
- **Alternative:** togliere i suffissi più esposti (cambia l'ordine del file e quindi tutte le leghe generate); lasciarli.
- **Dal:** 2026-12-07.

## Formazione con lettere e disponibilità

### Frequenza di infortuni, squalifiche e Primavera non tarata
- **Oggi:** i valori di infortuni, durata delle assenze, squalifiche e presenza dei Primavera sono di orientamento, senza un obiettivo reale da cui tararli (D20).
- **Da decidere:** se trovare una fonte per tarare la frequenza delle assenze, o lasciare i valori dichiarati di orientamento.
- **Dal:** 2026-12-08.

### Un cambio pianificato non parte all'intervallo se l'ultimo passo contiene un gol
- **Oggi:** con i semi 33, 61, 152 e 287 di `PendingInterventionTest` la sostituzione già accettata non viene eseguita all'intervallo quando l'ultimo passo del primo tempo contiene un gol.
- **Da decidere:** se è un difetto del motore da correggere o una conseguenza accettata di come si ferma il tempo.
- **Dal:** 2026-12-08.

### Il resoconto di fine partita è raggruppato per squadra e non in ordine cronologico
- **Oggi:** gol, ammoniti, espulsi, infortunati e sostituzioni sono per squadra (prima casa, poi ospite), cronologici dentro ogni squadra; con molte sostituzioni il resoconto è lungo e scorre.
- **Alternative:** un'unica sequenza cronologica; un riepilogo più corto; lasciarlo così (l'utente lo valuta dopo averlo visto).
- **Dal:** 2026-12-08.

### Il controllo «giocatori senza posto» è scritto in due punti
- **Oggi:** `LineupDesk.withoutLettersOfPlayersWithoutAPlace` ripete a parole identiche `UserLineupReadiness.playersWithoutAPlace`, e `FixtureSidesAssembler.selectionOf` calcola due volte la bozza giocabile.
- **Alternative:** un unico metodo sulla bozza usato da tutti e tre; lasciare le due definizioni (se divergono, la scheda mostrerebbe una formazione diversa da quella che abilita «Gioca»).
- **Dal:** 2026-12-08.

### `MatchIncident` e `TimedOccurrence` sono due modelli quasi sovrapposti
- **Oggi:** il calcolatore del riepilogo produce entrambi dagli stessi eventi; `MatchIncident` non ha il minuto e serve ad `AbsenceRecorder` e `IncidentAttributor`.
- **Alternative:** unificarli (tocca i due consumatori e i loro test); lasciarli separati.
- **Dal:** 2026-12-08.

### `LeaguePresenter.home` riassembla la rosa della partita tre volte
- **Oggi:** ogni schermata della home ricostruisce `MatchSquad` per la riga della formazione, per il tasto «Gioca» e per la prossima partita.
- **Alternative:** assemblarla una volta e passarla; lasciare com'è (solo costo di calcolo).
- **Dal:** 2026-12-08.

### Duplicazioni minori nella UI del campionato
- **Oggi:** `OUT_OF_POSITION_MARK` è scritta in `DugoutScreen` e `LineupScreen`; `GroupTabs` e `TableTabs` sono quasi uguali; `SquadCellsRow` è al terzo uso; `confirmTeam` del ViewModel vale solo con la finestra aperta; `MatchViewModel.start` ha 8 parametri.
- **Alternative:** estrarre componenti e un `MatchRequest` condiviso; lasciare le duplicazioni finché non crescono.
- **Dal:** 2026-12-08.

### Amichevole: la formazione resta confermata fra partite consecutive? C'è un indicatore sul tasto?
- **Oggi:** la scheda dell'amichevole non ricorda la formazione oltre la partita e il tasto «Gioca» non dice se la formazione è confermata.
- **Da decidere:** se la formazione dell'amichevole resta fra una partita e la successiva e se serve un indicatore sul tasto.
- **Dal:** 2026-12-08.

### La pillola «Panchina» della schermata partita è ancora in stile standard
- **Oggi:** il restyle retro ha coperto la schermata della panchina e i dialoghi del campionato, non la pillola «Panchina» della schermata partita.
- **Alternative:** portarla a `RetroTile`; lasciarla.
- **Dal:** 2026-12-08.

### Un cambio programmato mostra subito chi esce come «sostituito»
- **Oggi:** la panchina mostra la formazione proiettata con le mosse accettate: chi esce passa subito fra i non più disponibili, prima che il cambio avvenga; «Annulla» lo ripristina.
- **Alternative:** mostrare la formazione reale e segnare le mosse a parte; lasciare la proiezione.
- **Dal:** 2026-12-08.

### Amichevole con una rosa da file di 11 giocatori non si può confermare
- **Oggi:** le riserve richieste sono min(4, selezionabili − 11) con minimo 1, perché `LineupDraft` rifiuta valori sotto 1; con 11 selezionabili e nessun Primavera la formazione non è confermabile. Con 12-14 giocatori le riserve richieste sono 1-3. I file di esempio hanno 18 giocatori.
- **Alternative:** ammettere 0 riserve in `LineupDraft`; imporre un minimo di 12 giocatori nel file squadra; lasciare il limite.
- **Dal:** 2026-12-08.

### Due Primavera di squadre diverse nella stessa partita possono avere lo stesso nome
- **Oggi:** i nomi dei Primavera sono unici solo nella rosa della propria squadra; la cronaca e il tabellino mostrerebbero due «Primavera 9.1» se le due squadre ne hanno uno.
- **Alternative:** rendere i nomi unici per partita; lasciare (la `Player` ha attributi diversi, e D56 identifica il giocatore insieme alla squadra).
- **Dal:** 2026-12-08.

### Le squadre automatiche con meno di 15 disponibili ricevono Primavera
- **Oggi:** con la soglia di 15 (11 titolari più 4 riserve) anche le squadre non guidate dall'utente ricevono Primavera in panchina quando le assenze lasciano meno di 15 disponibili; i risultati delle stagioni simulate cambiano. `CalibrationAcceptanceTest` e `LeagueShapeAcceptanceTest` sono verdi dopo il cambio; la frequenza reale dei Primavera non è misurata.
- **Alternative:** limitare i Primavera alla squadra dell'utente (un parametro in `MatchSquadAssembler`); misurare la frequenza e lasciare.
- **Dal:** 2026-12-08.

### In serie C c'è poca differenza visibile fra squadre medie e deboli
- **Oggi:** le fasce di forza della prima serie sono forti 71-80, medie 62-70, deboli 55-61 e le serie inferiori applicano solo uno spostamento di livello; le stelle (D65) hanno una scala assoluta per tutto il campionato, quindi pochi punti di forza fanno spesso meno di una stella di differenza. La causa non è misurata.
- **Alternative:** allargare le fasce (tocca la taratura); rendere le stelle più sensibili con una scala più fine (D65); lasciare.
- **Dal:** 2026-12-08.

## Struttura del campionato: coppa e passaggio di stagione

### Che valori hanno turno e superstiti nel riepilogo della coppa quando la squadra non ha partecipato o ha vinto
- **Oggi:** `CupSummary` accetta qualunque valore non negativo per `NOT_IN_CUP` e `WINNER`; solo `ELIMINATED` richiede turno almeno 1 e superstiti almeno 2. Le fasi che lo compongono (riepilogo) scelgono 0 e 0 per `NOT_IN_CUP`.
- **Alternative:** per `WINNER` il turno della finale e 2 superstiti; vincolare i valori nel costruttore.
- **Dal:** 2026-12-09.

### Una serie sconosciuta in NewGroupsPlan.groupOf è un'eccezione, non un Optional
- **Oggi:** `groupOf(divisione)` lancia `IllegalArgumentException` se la serie non esiste nel piano: il chiamante chiede sempre una serie della lega.
- **Alternative:** restituire un `Optional`.
- **Dal:** 2026-12-09.

### Quanto vale la probabilità di segnare un rigore nella serie e come si dividono gli errori
- **Oggi:** `KnockoutConfig.defaults()` ha una probabilità base, un minimo, un massimo e una quota di errori fuori dallo specchio, valori di orientamento non tarati su dati reali; tiratore e portiere la spostano entro i limiti.
- **Alternative:** tarare sui rigori reali (il banco di misura della partita a eliminazione dà le quote); lasciare.
- **Dal:** 2026-12-09.

### I rigori della serie non entrano nelle statistiche di tiro e i supplementari non recuperano energie
- **Oggi:** la serie produce eventi propri e non conta come possesso, tiri né xG; nei supplementari la fatica non recupera nelle pause e il recupero è fisso (un minuto per tempo).
- **Alternative:** contare i rigori nelle statistiche di tiro; recupero parziale nelle pause dei supplementari; recupero variabile come nei tempi regolari.
- **Dal:** 2026-12-09.

### Chi tira per primo nei rigori a parità di valore nel tiro
- **Oggi:** a parità di valore resta l'ordine dei giocatori in campo a fine supplementari, non l'ordine della rosa.
- **Alternative:** ordine della rosa.
- **Dal:** 2026-12-09.

### Chi sale dalla serie C alla B resta «debole» come prima
- **Oggi:** la fascia di chi sale è «debole»: una squadra che sale dalla C alla B, già «debole», non cambia fascia; il passaggio non distingue chi sale da chi c'era.
- **Alternative:** fascia dipendente dalla serie di arrivo o di partenza; lasciare.
- **Dal:** 2026-12-09.

### La stagione non controlla che il sorteggio di un turno segua la regola dei turni preliminari
- **Oggi:** `Season` verifica solo che i partecipanti di un turno siano esattamente i superstiti; il numero di partite e di squadre che passano lo garantisce `CupDrawer`.
- **Alternative:** ripetere il controllo in `Season`.
- **Dal:** 2026-12-09.

### Il tempo giocato dall'allenatore non conta il recupero del secondo tempo
- **Oggi:** `PlayedTime` dà 45 minuti più i secondi del secondo tempo, senza tetto, e 90 minuti più i secondi dei supplementari: con recupero la lettura dell'allenatore riparte indietro di pochi secondi al primo supplementare (per esempio una pausa dopo una sostituzione nel recupero dura qualche secondo di più).
- **Alternative:** far entrare il recupero reale (dall'evento di recupero annunciato) nel tempo giocato; lasciare, l'effetto è di pochi secondi.
- **Dal:** 2026-12-09.

### Il seme del sorteggio di coppa non dipende dalle squadre
- **Oggi:** `cupSeedOf` dipende da seme di lega, turno e indice della partita nel sorteggio; se cambia l'ordine del sorteggio cambia il seme di una partita. Il testo del piano parlava di squadre, il contratto dice indice.
- **Alternative:** derivare il seme dalle due squadre (come `seedOf` per il campionato).
- **Dal:** 2026-12-09.

### LeagueSimulator e UserMatchPlanner costruiscono da sé sorteggio e lettura della coppa
- **Oggi:** `CupDrawer` e `CupTieReader` si creano dentro `LeagueSimulator` e `UserMatchPlanner` (non sostituibili nei test) e la logica «sorteggio del turno in attesa e indice della partita dell'utente» sta in entrambi; `LeagueSimulator` è cresciuto a circa 360 righe.
- **Alternative:** iniettare i due componenti nei costruttori ed estrarre la logica comune in una classe (per esempio un simulatore dei turni di coppa); lasciare.
- **Dal:** 2026-12-09.

### Un test a livello di simulatore su assenti e partita sospesa in coppa
- **Oggi:** che un assente alla prossima giornata non sia schierato in coppa è provato solo nel pianificatore; la partita sospesa in coppa è provata nel lettore, non nel simulatore.
- **Alternative:** aggiungere i due test (servono un modo indiretto di verificare lo schieramento e un modo di forzare la sospensione).
- **Dal:** 2026-12-09.

### Il prefisso dei calendari e il seme dei flussi sono scritti due volte
- **Oggi:** `LeagueFactory` e `NextSeasonStarter` hanno ciascuno la stringa «calendar» e lo stesso calcolo del seme di flusso: se divergono, i calendari della stagione nuova non seguono più lo schema della generazione.
- **Alternative:** un punto unico accanto a `SeedMixer` quando nasce un terzo consumatore; lasciare.
- **Dal:** 2026-12-09.

### Il riepilogo dice «vincitrice» anche con una coppa incompleta
- **Oggi:** `SeasonReviewer` dà `WINNER` a chi non è stato eliminato; con le sole vie normali una stagione finita ha sempre la coppa completa, quindi non succede.
- **Alternative:** confrontare con il vincitore della coppa (`cup.winner()`); lasciare.
- **Dal:** 2026-12-09.

### Home e formazione di coppa non passano da UserMatchPlanner.nextUserMatch
- **Oggi:** `nextUserMatch` è vuoto finché la formazione dell'utente non è confermata (filtro preesistente), quindi la home e la schermata della formazione usano `UserCupMatchFinder`, che ripete sorteggio e seme senza il filtro; `UserMatchPlanner.cupMatchOfTheUser` ne ha una copia. `LeaguePresenter` ha 7 parametri e riceve `SeasonProgressPresenter`.
- **Alternative:** far delegare il pianificatore al `UserCupMatchFinder` (e togliere `CupDrawer` dal pianificatore); aggregare i parametri di `LeaguePresenter` che servono al dettaglio giocatore; centralizzare il calcolo dell'esito della coppa fra home e riepilogo e la costante dei 2 superstiti minimi.
- **Dal:** 2026-12-09.

### Il nome del turno da 64 superstiti in su è «Turno 64»
- **Oggi:** con meno di 64 superstiti i nomi sono quelli noti; da 64 in su resta «Turno N» con N i superstiti, ambiguo. Non scatta con le 60 squadre previste.
- **Alternative:** «Turno dei 64»; un altro nome.
- **Dal:** 2026-12-09.

### Il salvataggio scrive sempre il campo coppa, anche senza coppa
- **Oggi:** la v3 scrive `cup` con calendario vuoto per una stagione senza coppa; «senza coppa» resta il caso dei salvataggi vecchi e dei test.
- **Alternative:** non scrivere il campo senza coppa.
- **Dal:** 2026-12-09.

### Il passaggio alla stagione nuova che fallisce lascia solo l'uscita verso l'avvio
- **Oggi:** se `NextSeasonStarter` lancia, la stagione finita resta in memoria, il salvataggio non cambia e l'unica uscita è «indietro» verso l'avvio. Un riepilogo illeggibile in chiusura giornata ora dà «giornata non chiusa» (si può ritentare) e non più il fallimento della lega.
- **Alternative:** offrire «riprova» anche al passaggio di stagione.
- **Dal:** 2026-12-09.

### La partita di coppa sospesa non è provata dal ViewModel
- **Oggi:** il motore la gestisce e il riepilogo porta l'esito a eliminazione, ma nell'app la copre solo il test del motore.
- **Alternative:** un test di ViewModel con una partita sospesa in coppa; lasciare.
- **Dal:** 2026-12-09.

### Misure dei banchi di coppa e di struttura da valutare
- **Oggi:** con squadre equilibrate il 26,9% delle partite a eliminazione arriva ai supplementari e il 13,0% ai rigori; i tiri segnati nella serie sono il 74,8% (serie da 10,98 tiri). Il tempo di una stagione con coppa supera la base del 11,6% (15448 ms contro 17233 ms): una partita di coppa costa circa 30 ms contro 13,5 ms. In 30 stagioni la serie A si rafforza (15 delle 20 rose più forti alla prima stagione, 16-19 poi) e la coppa la vince sempre una squadra di serie A. Il banco delle stagioni dura circa 13 minuti con i default.
- **Alternative:** ritoccare `KnockoutConfig` (probabilità dei rigori); accettare il tempo; più imprevedibilità nei movimenti; meno stagioni o semi di default.
- **Dal:** 2026-12-09.

## Partita rapida e stile iniziale

### Una partita rapida senza alcuna fermata finisce in errore
- **Oggi:** se la partita si chiude con una sospensione prima della fine del primo tempo e senza gol, infortuni o espulsioni dell'utente, non c'è nessuna fermata: `HighlightsPlayer.showResult` parte da `Starting`, che non ha un tabellone, e la schermata va in `Failed` senza chiudere la giornata. Praticamente irraggiungibile.
- **Alternative:** `QuickMatchView.matchFinished()` manda sempre un ultimo aggiornamento con il tabellone finale e il telefono lo accetta da `Starting` (cambia il contratto delle fermate in `match-live`); lasciare com'è.
- **Dal:** 2026-12-09.

### Durante l'attesa della panchina la cronaca raccoglie solo gli eventi che avrebbero fermato
- **Oggi:** con la panchina richiesta a palla viva, `QuickMatchView` tiene da parte solo le consegne con un evento che avrebbe fermato la partita; le altre (una parata, un angolo) non entrano nelle righe pubblicate all'apertura, anche se il punteggio le conta tutte. Due test fissano la scelta.
- **Alternative:** tenere da parte ogni consegna ricevuta mentre la richiesta è alzata, così la panchina si apre con tutte le righe.
- **Dal:** 2026-12-09.

### Un doppio tocco su «Continua» può chiudere una fermata mai vista
- **Oggi:** `HighlightsPlayer.leaveStop` controlla solo che lo stato sia `AtStop`: se il secondo tocco arriva dopo che il motore ha già emesso la fermata successiva, la chiude senza che l'utente l'abbia vista. Servono due tocchi ravvicinati e fermate consecutive in pochi millisecondi; non riprodotto.
- **Alternative:** un identificativo della fermata nella risposta, oppure ignorare i tocchi arrivati prima che la nuova fermata sia disegnata; lasciare.
- **Dal:** 2026-12-09.

### Le righe di una fermata sono quelle della cronaca standard, non tutte
- **Oggi:** la fermata racconta gli eventi della consegna che la cronaca standard racconta da soli (gol con la riga di contesto, infortunio, sostituzione, cartellini, fine del tempo), non ogni evento.
- **Alternative:** raccontare tutti gli eventi della consegna con la cronaca completa.
- **Dal:** 2026-12-09.

### Le tre modalità nell'amichevole su uno schermo stretto
- **Oggi:** `TeamSelectionScreen` mette «Solo azioni importanti», «Partita intera» e «Partita rapida» in una riga con spaziatura uniforme; su uno schermo stretto potrebbero andare a capo. Il rendering non è stato provato.
- **Alternative:** disporle in colonna come nella schermata della prossima partita.
- **Dal:** 2026-12-09.

## Coppa: tabellone

### Tabellone solo a ottavi chiusi, e coppe piccole sempre in tabella
- **Oggi:** la modalità tabellone scatta quando è chiuso un turno con esattamente 16 partecipanti e nessun riposo; prima, e per le coppe che non arrivano mai a 16 squadre, resta la tabella dei turni. Gli ottavi non ancora giocati non mostrano lo scheletro vuoto.
- **Alternative:** mostrare l'albero già a sorteggio fatto, con gli ottavi vuoti; oppure dai quarti per le coppe con meno di 16 squadre.
- **Dal:** 2026-12-10.

### L'ordine degli incontri nel tabellone cambia quando si chiude un turno
- **Oggi:** il sorteggio è rifatto a ogni turno, quindi l'albero si ricostruisce a ritroso dal turno più avanzato; gli ottavi possono risultare riordinati dopo il sorteggio dei quarti.
- **Alternative:** un tabellone fisso deciso all'inizio (cambia `CupDrawer` e i salvataggi esistenti); lasciare.
- **Dal:** 2026-12-10.

### Supplementari senza riga dedicata, vincitore della coppa non evidenziato
- **Oggi:** un incontro deciso ai supplementari mostra solo il risultato, senza «dopo i supplementari»; la finale non evidenzia il vincitore della coppa. Non verificato se il motore produce `CupDecision.EXTRA_TIME`.
- **Alternative:** aggiungere l'etichetta ed evidenziare il vincitore.
- **Dal:** 2026-12-10.

### Bottone Coppa su una riga propria, misure dell'albero a occhio
- **Oggi:** «Coppa» sta a tutta larghezza sopra «Esci» perché tre celle in riga stringerebbero le etichette; le caselle dell'albero (150x88 dp) e il rendering col font a pixel non sono stati provati sul telefono.
- **Da decidere:** vedere la schermata sul telefono; poi misure, posizione del bottone e se gli slot devono mostrare anche il turno.
- **Dal:** 2026-12-10.

### Etichetta «Turni» e collocazione dei file «Cup»
- **Oggi:** `CUP_TURNS_TITLE` serve solo al selettore Tabellone/Turni; le otto classi `Cup*` della vista stanno in `league.presentation` piatto, come Squad e Standings, senza sottopackage.
- **Alternative:** sottopackage `presentation.cup` (circa 10 file e import da spostare, `CupRoundName` compreso).
- **Dal:** 2026-12-10.

## Partita rapida: rigori

### Panchina durante la serie dei rigori
- **Oggi:** durante la messa in scena dei rigori il pulsante «Panchina» resta disponibile e, se richiesta, la panchina può aprirsi a metà serie, perché il motore interpella ancora i coach dopo ogni calcio finché la partita non finisce; il pulsante diventa «Partita finita» solo quando il motore termina.
- **Alternative:** nascondere o disabilitare «Panchina» da `SHOOTOUT_START`; oppure lasciarla (in una serie decisa a rigori la panchina non cambia nulla di utile).
- **Dal:** 2026-12-11.

### Salto di layout del tabellone all'inizio dei rigori
- **Oggi:** la riga «Rigori X - Y» compare al primo calcio e alza la testata di circa 16 dp, una volta sola, solo nelle partite di coppa; non provato sul telefono.
- **Alternative:** riservare lo spazio fin dall'inizio per le partite a eliminazione (serve sapere dalla richiesta che la partita lo è); oppure mettere la serie sulla riga del minuto («45' · Rigori 3 - 2»), senza cambio di altezza.
- **Dal:** 2026-12-11.

## Riepilogo di fine campionato: evoluzione della rosa

### Colori di guadagno e perdita scelti a occhio
- **Oggi:** ▲ di chi guadagna una stella è verde (`positiveText`, nuovo in `MatchColors`) e ▼ di chi la perde è rosso (`errorText`, già esistente), scelti sullo sfondo nero retro senza vedere la schermata sul telefono.
- **Da decidere:** vedere la schermata sul telefono; poi contrasto e tinte, anche per chi non distingue verde e rosso (oggi lo segnalano anche freccia e titolo di sezione).
- **Dal:** 2026-12-11.

### Ordine dentro i gruppi a parità di salto
- **Oggi:** i gruppi «guadagnato» e «perso» una stella sono ordinati per salto di stelle, poi per variazione di media; a parità di entrambi resta l'ordine di rosa. Il gruppo «solo media» è ordinato per variazione di media. Un salto di due o più stelle sta nello stesso gruppo del salto di una, senza un segno in più (per esempio ▲▲).
- **Alternative:** altro criterio a parità (ruolo, età, stelle di arrivo); un segnale distinto per i salti multipli.
- **Dal:** 2026-12-11.

### Stelle senza descrizione parlata
- **Oggi:** le stelle ★/☆ del riepilogo sono disegnate con `starsOf` e non hanno una descrizione per TalkBack; lo stesso vale per rosa, dettaglio giocatore e panchina.
- **Alternative:** una descrizione semantica comune («da 3 a 4 stelle su 5») con una stringa parametrica e un `semantics` in ogni punto che usa `starsOf`, da fare come lavoro a parte.
- **Dal:** 2026-12-11.

## Ambizione mostrata nella scelta squadra

### Con quattro squadre la classe «alta classifica» è vuota
- **Oggi:** le soglie sono quote del girone (10%, 30%, 70%); in un girone da 4 il 30% arrotonda a una sola posizione, che è già il titolo, quindi il testo «punta all'alta classifica» non compare mai.
- **Alternative:** una soglia minima di una posizione per ogni classe; lasciare, perché i gironi reali sono da 20.
- **Dal:** 2026-12-11.

### L'ambizione mostrata segue la rosa di oggi, non l'obiettivo fissato a inizio stagione
- **Oggi:** l'etichetta si calcola sulla forza delle rose al momento della visualizzazione; a stagione avviata, con rose cambiate, può discostarsi dall'obiettivo di stagione.
- **Alternative:** congelare l'ambizione a inizio stagione insieme all'obiettivo; lasciare.
- **Dal:** 2026-12-11.

### Etichetta d'ambizione e obiettivo di stagione usano regole diverse sulla stessa posizione attesa
- **Oggi:** l'obiettivo è «posizione attesa più il margine», l'etichetta è una fascia percentuale: possono sembrare in contrasto (per esempio «metà classifica» con obiettivo «primi 3»).
- **Alternative:** derivare l'etichetta dall'obiettivo; mostrare anche l'obiettivo nella scelta squadra; lasciare.
- **Dal:** 2026-12-11.

## Mercato dei giocatori

### Il controllo d'acquisto dei club del computer guarda il saldo, non gli incassi dell'anno
- **Oggi:** un club compra se il saldo, tolti prezzo e stipendio annuo, resta sopra la riserva (20% del monte stipendi). Gli incassi attesi non entrano nel conto. Nel banco del mercato con i valori di partenza, a stagione 10 il monte stipendi sulle entrate è circa 106% in serie 3 (senza mercato circa 51%) e 80-83% in alcuni gruppi di serie 2; nessun club va in rosso perché la riserva ferma gli acquisti e fa mettere in vendita.
- **Alternative:** far entrare l'incasso di serie nel controllo, come fa già la politica dei rinnovi; abbassare la riserva o lo stipendio stimato del sostituto delle serie basse; lasciare com'è.
- **Dal:** 2026-12-15.

### I club poveri spendono ogni euro sopra la riserva
- **Oggi:** con il mercato i club poveri restano a circa 2,6 milioni di saldo (la riserva) per tutte le stagioni, contro i 35 milioni a stagione 10 senza mercato; in cambio la loro rosa vale 0,37 invece di 0,24. Non c'è un freno che li spinga ad accumulare.
- **Alternative:** una quota del saldo da non spendere; limitare gli acquisti d'affare dei club sotto una soglia di saldo; lasciare, perché è il comportamento voluto di un club che investe.
- **Dal:** 2026-12-15.

### I club ricchi accumulano soldi che non hanno dove spendere
- **Oggi:** nel banco del mercato (un seme, 10 stagioni) il quarto più ricco dei club arriva a circa 130-175 milioni di saldo a stagione 10, cioè diversi anni di entrate, con prezzi di cartellino a 1 o a 4 volte il valore. Il prezzo non li frena e non c'è un uso dei soldi oltre agli acquisti.
- **Alternative:** spese che crescono con la dimensione del club; acquisti dei ricchi più frequenti o più ambiziosi; un tetto o una quota del saldo che torna alla dirigenza; lasciare.
- **Dal:** 2026-12-17.

### Ogni svincolato è un affare
- **Oggi:** lo svincolato costa il 50% del prezzo pieno e l'affare è un prezzo sotto il 70%, quindi ogni svincolato è un affare: nel banco circa il 70% degli acquisti del computer è un «affare», quasi tutti svincolati, mentre le inserzioni sotto prezzo sono rarissime.
- **Alternative:** escludere gli svincolati dagli affari; abbassare la soglia dell'affare sotto il prezzo degli svincolati; lasciare.
- **Dal:** 2026-12-17.

### Le fasce di prezzo sopra il milione si leggono in migliaia
- **Oggi:** con i prezzi a 4 volte il valore le fasce del mercato si mostrano come «Da 1.600K a 3.200K», perché gli importi dei giocatori si formattano sempre in K.
- **Alternative:** mostrare i milioni sopra 1.000K (per esempio «1,6M»); lasciare.
- **Dal:** 2026-12-17.

### Le inserzioni non scadono e il bacino degli svincolati cresce
- **Oggi:** un'inserzione resta finché qualcuno non compra o il venditore non la ritira (nel banco la più vecchia arriva a circa 300 giornate). Gli svincolati passano da 120 a oltre 400 in dieci stagioni, perché ne escono dalle rose più di quanti ne comprino i club. Con i lotti e le uscite a 150 il bacino cresce ancora: nel banco dei lotti, in media circa 360 svincolati a inizio stagione dopo il giro di apertura, contro circa 225 senza lotti.
- **Alternative:** scadenza dell'inserzione; più uscite dal mercato per stagione, o lotti più piccoli; lasciare.
- **Dal:** 2026-12-15.

### Una rosa su due ha un reparto sotto l'obiettivo, in serie 2
- **Oggi:** nel banco tra il 20% e il 55% delle rilevazioni ha un reparto di difensori, centrocampisti o attaccanti sotto l'obiettivo; sotto il minimo non scende mai. Il numero di acquisti da svincolato per ROSTER_MINIMUM è basso (circa 8 a stagione).
- **Alternative:** alzare la priorità degli acquisti per reparto sotto l'obiettivo; lasciare.
- **Dal:** 2026-12-15.

### Il filtro del mercato nell'app traduce le etichette in ruolo e fascia
- **Oggi:** la schermata del mercato legge le convenzioni «etichetta 0 = tutte» e «le etichette dei reparti seguono l'ordine dei ruoli» per costruire il filtro; è al limite del criterio che il front-end non compone. Se cambia l'ordine delle etichette il filtro sbaglia in silenzio (un test lo protegge). Il campo della risposta di vendita e di ritiro si chiama ancora della trattativa di rinnovo.
- **Alternative:** un metodo sulla vista del mercato che dia il filtro dagli indici; rinominare il campo della risposta; lasciare.
- **Dal:** 2026-12-15.

### Il catalogo delle formazioni contiene una formazione che le rose generate non possono schierare
- **Oggi:** un test del banco di taratura (generazione della lega) è rosso da prima del mercato: il catalogo ha la formazione con cinque attaccanti e le rose generate ne hanno quattro.
- **Alternative:** togliere la formazione dal catalogo; portare a cinque gli attaccanti della rosa generata; rilassare il test.
- **Dal:** 2026-12-15.

## Mercato: lotti di nuovi giocatori

### I valori dei lotti e delle uscite sono di orientamento
- **Oggi:** mercato iniziale di 100 svincolati per serie, lotto di inizio stagione di 30, lotto intermedio di 5 ogni 6 giornate, uscite a stagione 150. Non hanno una fonte reale: sono stati scelti per far salire il livello del miglior svincolato a metà stagione (nel banco, da circa 0,44-0,65 a circa 0,70-0,80 a seconda del reparto).
- **Alternative:** tarare sul banco con altri valori; lasciare.
- **Dal:** 2026-12-21.

### Nessun segnale dell'arrivo di un lotto
- **Oggi:** i giocatori di un lotto compaiono nella lista del mercato senza nessun avviso: l'utente li scopre solo guardando la lista. Per decisione dell'utente, perché un segnale costerebbe stato nuovo nel mercato e un cambio di formato del salvataggio.
- **Alternative:** un messaggio a fine giornata; un'etichetta «nuovo» sui giocatori del lotto; lasciare.
- **Dal:** 2026-12-21.

### Il computer compra per forza e gli affari valgono solo nei reparti sotto l'obiettivo
- **Oggi:** un club prima cerca il giocatore più forte, nel reparto del suo titolare più debole, che lo migliora; il prezzo conta solo come disponibilità di cassa. Solo se non trova nulla passa agli affari, e solo nei reparti sotto l'obiettivo di rosa. Un buon prezzo su un giocatore che migliora un reparto diverso da quello del titolare più debole non è un motivo di acquisto. Non misurato: con un mercato molto più ricco di svincolati i giocatori messi in vendita dal coach umano potrebbero vendersi con più difficoltà.
- **Alternative:** valutare ogni reparto e scegliere per guadagno rispetto al costo, con un tetto agli acquisti per giornata (vedi `docs/idee-da-sviluppare.md`); lasciare.
- **Dal:** 2026-12-21.

### Il banco del miglior svincolato assegna lo svincolato alla serie con una stima
- **Oggi:** lo svincolato non ricorda la serie per cui è stato generato, e il banco lo attribuisce alla serie il cui livello medio di rosa gli è più vicino. Le righe per serie sono approssimate (una serie può sembrare vuota); le righe «in assoluto» sono esatte. Il bacino a inizio stagione mescola, per questo, serie di livello e non di generazione.
- **Alternative:** ricordare la serie di generazione nel giocatore svincolato (cambia il modello e il salvataggio); misurare solo «in assoluto»; lasciare.
- **Dal:** 2026-12-21.

### Il simulatore di campionato ha otto parametri nel costruttore e il mercato ha tre copie di lettura della lega
- **Oggi:** `LeagueSimulator` riceve anche il generatore dei lotti e sale a otto parametri nel costruttore completo; il numero di serie e i nomi già in uso si calcolano in tre classi del mercato (primo mercato, cambio di stagione, lotti); il cablaggio dei costi si ripete fra il giro del computer e il lotto.
- **Alternative:** un collaboratore unico per il mercato di chiusura (giro del computer e lotto); estrarre il calcolo su `League`; lasciare.
- **Dal:** 2026-12-21.

### Un test Android sulla vendita di un giocatore dell'utente è rosso da prima
- **Oggi:** `MarketProgressionTest` (vendita di un giocatore dell'utente messo in inserzione al 60%, 20 giornate) è rosso anche sul codice precedente ai lotti, con lo stesso giocatore e con qualunque prezzo provato (anche 90%). La causa non è stata trovata.
- **Alternative:** indagare perché nessun club compra quel giocatore; cambiare il giocatore o lo scenario del test.
- **Dal:** 2026-12-21.

## Messaggio della dirigenza

### Le soglie del messaggio non sono tarate su dati reali e la frequenza supera l'orientamento della specifica
- **Oggi:** il messaggio scatta con il totale delle variazioni dovute al risultato oltre 8 punti, e con la regola sulle posizioni a 10 di distanza dopo 5 giornate; momenti-svolta e capolista come prima. Misurato con `ManagementMessageBench`: circa 3 messaggi a stagione per ogni squadra, contro un orientamento della specifica fra 0,5 e 1,5. Il grosso viene dalla regola sulle posizioni. L'utente ha accettato la frequenza. Le soglie non hanno una fonte reale: sono scelte sul banco.
- **Alternative:** alzare la distanza della regola sulle posizioni; soglie separate per la coppa; lasciare.
- **Dal:** 2026-12-18, rivista il 2026-12-21.

### Il messaggio della dirigenza non si salva
- **Oggi:** se l'app viene chiusa fra la chiusura della partita e «Continua», alla ripresa si riparte dalla home senza messaggio; il picco resta visibile in «Dirigenza».
- **Alternative:** salvare il messaggio da mostrare (cambia il formato del salvataggio); lasciare.
- **Dal:** 2026-12-18.

### La finale di coppa persa non dà messaggio
- **Oggi:** la finale persa non registra picchi di gradimento e, per scelta, non dà messaggio nemmeno con il totale delle variazioni oltre soglia.
- **Alternative:** far registrare un picco alla finale persa (tocca le regole del gradimento) o ammetterla nel messaggio del totale; lasciare.
- **Dal:** 2026-12-18, rivista il 2026-12-21.

### Lo smistamento coppa del messaggio non ha un test nel ViewModel dell'app
- **Oggi:** il ViewModel sceglie tra il messaggio dopo la giornata e dopo il turno di coppa secondo la competizione della partita; il ramo campionato è provato, quello coppa no (il selettore è provato a parte). Se i due rami fossero scambiati nessun test lo vedrebbe.
- **Alternative:** un test con un incontro di coppa dell'utente e un picco di coppa registrato; lasciare.
- **Dal:** 2026-12-18.

### Dalla schermata Pagelle o Analisi, il ritorno può saltare il messaggio
- **Oggi:** `showRatings` e `showAnalysis` salvano il risultato con la chiusura del turno ancora in corso se aperte subito; il ritorno salterebbe messaggio e pagina delle assenze, come già avveniva per le assenze. Non verificato sul telefono.
- **Da decidere:** se va impedito aprirle prima della fine della chiusura.
- **Dal:** 2026-12-18.

### L'origine del +6 di un pareggio segnalato è ignota
- **Oggi:** l'utente ha segnalato un pareggio che avrebbe dato +6, ma le righe di «Ultime variazioni» non ci sono. Con i soli motivi del risultato un pareggio arriva al più a +4,3.
- **Da decidere:** ritrovare le righe alla prossima occorrenza e capire da quali motivi viene il +6.
- **Dal:** 2026-12-21.

### Nel messaggio di coppa il punteggio non conta i rigori
- **Oggi:** gli argomenti del testo sono i gol dei tempi regolamentari e supplementari: un 1-1 deciso ai rigori si legge «1-1».
- **Alternative:** aggiungere l'esito dei rigori al testo; lasciare.
- **Dal:** 2026-12-21.

### Il messaggio racconta il risultato anche quando nello stesso turno il gradimento scende
- **Oggi:** il testo parla della partita (gioia o disappunto) anche se, con gli altri motivi del turno, il gradimento si muove nell'altro senso: «Ultime variazioni» può mostrare un segno opposto a quello del messaggio.
- **Da decidere:** se il tono deve seguire il totale netto della chiusura invece del solo risultato.
- **Dal:** 2026-12-21.

### Le tre regole del messaggio copiano gli aiutanti su risultato e turno di coppa
- **Oggi:** `LeaderBeatenRule`, `PositionUpsetRule` e `ApprovalSwingRule` ripetono gli aiutanti che ricavano avversario e gol dalla partita o dal turno.
- **Alternative:** estrarli in una classe comune; lasciare finché le regole restano tre.
- **Dal:** 2026-12-21.

### Il banco ignora in silenzio le opzioni sconosciute
- **Oggi:** `ManagementMessageBench` non segnala un'opzione che non conosce: un vecchio `--surprise=` lascia il valore di default senza avvisare.
- **Alternative:** terminare con un messaggio su un'opzione sconosciuta; lasciare.
- **Dal:** 2026-12-21.

## Lettura del momento in panchina

### Una riga critica a favore si disegna in rosso come un allarme
- **Oggi:** il presentatore segna come critica ogni riga di livello critico, anche a favore («Domini il centrocampo…»), e la schermata della panchina la colora con il colore d'errore.
- **Alternative:** il flag vale solo per il critico a sfavore e il critico a favore usa il colore normale; lasciare.
- **Dal:** 2026-12-21.

### La pulsazione del bottone può ripartire per lo stesso segnale
- **Oggi:** la pulsazione parte una volta per ogni identificativo di segnale, ma è legata alla composizione del bottone: se il bottone esce e rientra con lo stesso segnale (per esempio con una rotazione dello schermo) può pulsare di nuovo. Non provato sul telefono.
- **Da decidere:** provarlo sul telefono; se si conferma, tenere l'ultimo identificativo già animato fuori dalla composizione.
- **Dal:** 2026-12-21.

### Il difetto dell'articolo davanti alle percentuali resta nella cronaca di fine partita
- **Oggi:** nella lettura in panchina si dice «l'86%»; i testi di `MatchAnalysisPresenter` scrivono ancora «il 86%» quando la percentuale è 8, 11 o 80-89.
- **Alternative:** riusare la stessa regola del presentatore della lettura; lasciare.
- **Dal:** 2026-12-21.

### Il costruttore di PhoneDugout ha otto parametri
- **Oggi:** con la lettura del momento `PhoneDugout` riceve anche le due configurazioni e il presentatore, e sale a otto parametri.
- **Alternative:** una piccola classe che costruisce l'osservatore e dà l'etichetta del segnale (scende di tre); lasciare.
- **Dal:** 2026-12-21.

### Guardie doppie su selettore e cancello
- **Oggi:** `MomentFindingSelector` e `BenchSignalGate` rivalidano argomenti già validati dal lettore che li chiama; sono pubblici e hanno test sui costruttori.
- **Alternative:** togliere le guardie dei salti interni e aggiornare i test; lasciare.
- **Dal:** 2026-12-21.

### Il banco rifà il conteggio dei secondi giocati del lettore
- **Oggi:** `PlayedMatchEvents` replica il conteggio dei secondi giocati e dei minuti di `MomentReader` (package privato in `match-live`); oggi coincidono, ma se il lettore cambia la modalità delle distribuzioni diverge in silenzio.
- **Alternative:** rendere pubblici i due metodi del lettore e usarli nel banco; lasciare.
- **Dal:** 2026-12-21.

### Il consiglio della lettura ha un testo diverso da quello dell'esempio della specifica
- **Oggi:** la riga di leva riusa i testi dei consigli dell'analisi («Consiglio: rinforza il reparto con un uomo in più a centrocampo.», «Consiglio: prova il gioco di possesso.»), non la formulazione dell'esempio della specifica.
- **Alternative:** testi propri della lettura; lasciare.
- **Dal:** 2026-12-21.

### Soglie critiche di attacco e difesa quasi irraggiungibili negli ultimi minuti
- **Oggi:** al percentile 99 la soglia critica di attacco e difesa nella finestra mobile vale 0,976 su un valore che arriva al più a 1: scatta solo con dominio quasi totale. Attese per tipo, finestra, cadenza, minimo di minuti e priorità non vengono dal banco e restano i valori di partenza (costanti con il prefisso `PROVISIONAL_` in `MomentReadingConfig`).
- **Da decidere:** se vanno bene dopo l'uso sul telefono, o se si tara un tipo per volta.
- **Dal:** 2026-12-21.

### Il segnale in modalità rapida compare alla sosta successiva
- **Oggi:** in modalità rapida il segnale appare alla prima sosta dopo il momento in cui nasce; accettato dalla specifica.
- **Da decidere:** se all'uso risulta troppo tardi.
- **Dal:** 2026-12-21.

## Generatore dei campionati

### Un test del generatore dei campionati è rosso
- **Oggi:** `LeagueGeneratorTest.everyFormationOfTheCatalogIsFeasibleWithEverySquad` fallisce in modo ripetibile con il seme 7: per almeno una squadra non tutte le formazioni del catalogo risultano praticabili. Emerso alla suite finale della lettura del momento, che non tocca generatore né formazioni; non verificato sul commit precedente.
- **Da decidere:** se il rosso viene dal lavoro sulla realizzazione della formazione o dal catalogo, e se va corretto il test o il generatore.
- **Dal:** 2026-12-21.

## Morale della squadra

### Le squadre oltre il 30% delle giornate nelle fasce estreme superano la soglia del 10%
- **Oggi:** il banco `MoraleBench` misura il 20,0% di squadre-stagione con più del 30% delle giornate nelle fasce 1-2 e 14-15 con il morale attivo, e il 17,8% anche senza (il morale muove i duelli, ma i delta che lo spostano sono quelli del gradimento: la saturazione viene da lì). Nessun ritorno verso il neutro: serie lunghe di vittorie o sconfitte portano la squadra agli estremi e ce la lasciano.
- **Alternative:** lasciare com'è (scelta provvisoria dell'utente, 2026-12-22, con la tabella invariata); un ritorno verso il neutro a ogni giornata (calcolo nuovo, da decidere nella specifica); ridurre i delta del morale rispetto a quelli del gradimento.
- **Dal:** 2026-12-22.

### Le 14 frasi del morale (non quella della fascia più bassa) sono una bozza
- **Oggi:** la schermata dell'allenatore mostra la frase della fascia di morale; la fascia 1 è «Morale a terra.» (chiusa), le altre 14 sono la bozza della specifica.
- **Da decidere:** il testo definitivo delle altre 14, da ritoccare in `presentation_it.properties`.
- **Dal:** 2026-12-22.

### Il costo del calcolo del morale per tutte le squadre non è misurato da solo
- **Oggi:** a ogni giornata e turno di coppa le regole di classifica ricalcolano la classifica del girone per ogni squadra che gioca. Il banco confronta stagioni con e senza fattore, ma anche con `withoutMorale()` l'aggiornamento gira, quindi il costo dell'aggiornamento non è isolato.
- **Da decidere:** se serve misurarlo contro una base senza aggiornamento, e se va riusata la classifica per girone.
- **Dal:** 2026-12-22.

### Un test di mercato è stato adeguato su un'ipotesi, non su una prova
- **Oggi:** `MarketProgressionTest` (vendita al 60%) è andato rosso con il morale attivo: ora sceglie il giocatore di stelle mediane invece del più forte, ed è verde. Il package del mercato non nomina il morale; l'ipotesi è che i bilanci dei club cambino a seme fisso perché le partite hanno esiti diversi. Non è dimostrata (i ricavi di `economy` non sono stati letti).
- **Da decidere:** se verificare davvero la dipendenza dei bilanci dai risultati.
- **Dal:** 2026-12-22.

### La lettura degli argomenti dei banchi è copiata in tre banchi
- **Oggi:** `MoraleBench` ripete quasi alla lettera la lettura di argomenti e semi di `AcademyBench` e `ManagementMessageBench`.
- **Alternative:** estrarre una classe comune e adeguare i tre banchi, in un lavoro a parte; lasciare com'è.
- **Dal:** 2026-12-22.

## Riposo e Allenamento Extra

### I testi dei due bottoni e delle conferme sono una bozza
- **Oggi:** etichette, note nel tono del racconto, frasi «attivo per la prossima partita», «Disponibile fra N partite» e testi di conferma sono quelli della specifica, in `presentation_it.properties`; i testi di conferma dicono che la scelta non si annulla, senza cifre.
- **Da decidere:** il testo definitivo, da ritoccare in `presentation_it.properties` (e nei letterali di `CoachPresenterTest` che li ripetono).
- **Dal:** 2026-12-22.

### Il banco non misura il caso in cui la coppa consuma la scelta
- **Oggi:** `TrainingChoiceBench` gioca con `simulateRound`, che chiude i turni di coppa prima e dopo la giornata: la scelta è sempre consumata dalla partita di campionato e i turni di coppa dell'utente contano solo per la pausa. Nel gioco reale, se la prossima partita dell'utente è di coppa, è lei a consumare la scelta. La guardia del banco sul turno di coppa in attesa non scatta mai nel banco (la prova solo un test).
- **Alternative:** lasciare il limite dichiarato nel rapporto; far giocare al banco le partite dell'utente una alla volta come nel gioco reale (più lento e più complesso).
- **Dal:** 2026-12-22.

### `TrainingStatus` usa un `Optional` come componente del record
- **Oggi:** la scelta in attesa è `Optional<TrainingChoice>` nel record, come prescritto dal contratto del piano; la regola di `clean-code` sconsiglia `Optional` come campo e come parametro di costruttore.
- **Alternative:** un valore `NONE` nell'enum; un campo nullo con accessor che restituisce `Optional`; lasciare com'è (tocca costruttore, mapper di salvataggio e test).
- **Dal:** 2026-12-22.

### Il riuso dei conteggi del banco non controlla la taratura
- **Oggi:** `TrainingChoiceBench` con `--save=` e `--reuse=` confronta solo stagioni per catena e semi: se cambia un valore di taratura del motore o del morale fra il giro salvato e quello di riuso, nessun controllo lo segnala e il rapporto mescola numeri di tarature diverse.
- **Alternative:** aggiungere all'impronta una versione manuale da alzare a ogni cambio di taratura; includere nell'impronta un riassunto dei profili usati; lasciare com'è e dirlo nella riga dei comandi.
- **Dal:** 2026-12-22.

### La schermata dell'allenatore non scorre
- **Oggi:** con i voti per settore, la frase del morale, le due righe del calendario e i due bottoni con le note, la schermata non ha scorrimento: su telefoni con lo schermo basso il contenuto potrebbe non starci. Non provata sul telefono.
- **Da decidere:** dopo la prova sul telefono, se serve lo scorrimento o un layout più compatto.
- **Dal:** 2026-12-22.

### Il Riposo a morale già al massimo dà solo il malus di forza
- **Oggi:** il morale è tagliato a 1000 e la scelta resta consentita: a morale massimo il Riposo toglie il 2% di forza alla prossima partita senza dare morale. Stesso discorso per l'Allenamento Extra a morale zero (solo il bonus).
- **Alternative:** lasciare com'è (scelta dichiarata nel piano); nascondere o bloccare il bottone quando il morale è all'estremo.
- **Dal:** 2026-12-22.

### La lettura degli argomenti dei banchi è copiata anche nel banco delle scelte di allenamento
- **Oggi:** `TrainingChoiceOptions` ha la sua lettura di argomenti, semi e opzioni, simile a quella di `MoraleBench`, `AcademyBench` e `ManagementMessageBench` (voce precedente).
- **Alternative:** come nella voce precedente: classe comune e adeguamento dei banchi, in un lavoro a parte.
- **Dal:** 2026-12-22.

### Il «subito» della riga di coppa dell'allenatore vale anche quando l'utente riposa
- **Oggi:** la riga di coppa conta le partite di campionato fino al prossimo turno di coppa e dice «subito» quando il turno è in attesa. Non guarda il sorteggio: se nel primo turno l'utente riposa (le squadre in coppa non sono una potenza di due) il turno conta lo stesso, e il testo lo segnala con «(o riposo)».
- **Alternative:** lasciare com'è (scelta dichiarata dall'utente); calcolare il sorteggio del primo turno in anticipo, che è deterministico, e contare fino al turno in cui l'utente gioca davvero.
- **Dal:** 2026-12-22.

### Il conteggio della coppa dell'allenatore non ha un limite sul calendario
- **Oggi:** con la coppa programmata e nessun turno ancora giocato, il conteggio è valido anche se il turno cadesse dopo l'ultima giornata di campionato. Con il calendario di `CupSchedule.spreadOver` non può succedere.
- **Alternative:** lasciare com'è; rifiutare in `CupSchedule` un turno oltre l'ultima giornata.
- **Dal:** 2026-12-22.

## Squadre tracciate

### Dove compare l'informativa sulle squadre tracciate
- **Oggi:** una schermata dedicata nella catena dopo la partita di campionato, non una riga dentro il messaggio della dirigenza né in fondo al risultato: il messaggio è facoltativo e parla del risultato dell'utente, mentre questa informativa è un elenco con una sua lunghezza.
- **Alternative:** righe in fondo alla schermata del risultato; righe dentro il messaggio della dirigenza.
- **Dal:** 2026-12-22.

### L'ordine della schermata delle squadre tracciate nella catena dopo la partita
- **Oggi:** vendite, messaggio della dirigenza, squadre tracciate, assenze o home: le informazioni sulla propria squadra vengono prima di quelle sulle altre.
- **Alternative:** metterla subito dopo il risultato, prima delle vendite; metterla per ultima, dopo assenze.
- **Dal:** 2026-12-22.

### Dove vive l'elenco delle squadre tracciate
- **Oggi:** nel salvataggio della stagione (campo facoltativo, come morale e allenamento), non in una preferenza dell'app: si azzera a ogni nuova stagione e segue il salvataggio.
- **Alternative:** una preferenza dell'app che sopravvive alle stagioni, con lo storico delle squadre seguite; da decidere se l'utente vuole ritrovare le stesse squadre a ogni stagione (con promozioni e retrocessioni cambiano i gironi).
- **Dal:** 2026-12-22.

### Le squadre tracciate e la coppa
- **Oggi:** dopo una partita di coppa dell'utente non compare nessuna informativa: la giornata di campionato non si chiude e le tracciate non hanno un risultato di campionato nuovo. I risultati di coppa delle tracciate non si mostrano.
- **Alternative:** aggiungere righe «ha vinto» o «ha perso in coppa» dai turni chiusi, anche dopo la partita di coppa.
- **Dal:** 2026-12-22.

### Il pareggio nelle squadre tracciate
- **Oggi:** esiste una riga propria («ha pareggiato»); la richiesta parlava solo di vinto o perso, ma i pareggi sono frequenti.
- **Alternative:** riportare il pareggio come «non ha vinto», o solo con il risultato senza esito a parole.
- **Dal:** 2026-12-22.

### Quali squadre si possono tracciare
- **Oggi:** qualunque squadra della lega, anche di una serie diversa da quella dell'utente (chi sale o scende può venire da fuori), tranne la propria; massimo cinque, scritto in `TrackingProfile`.
- **Alternative:** solo le squadre della propria serie; un massimo diverso da cinque, da decidere dopo averla usata per qualche stagione.
- **Dal:** 2026-12-22.

## Cautela

### Dentro Cautela si possono ancora cambiare modulo e fare sostituzioni
- **Oggi:** con Cautela in corso restano ammessi cambi di modulo, spostamenti di reparto e sostituzioni, sia per l'allenatore automatico sia per l'utente.
- **Alternative:** bloccare i cambi di modulo finché dura Cautela; lasciare com'è, perché sostituzioni e spostamenti servono anche a proteggere il vantaggio.
- **Dal:** 2026-12-23.

### Cautela misurata solo sulla partita intera
- **Oggi:** malus e rischi di Cautela (0,80 e 0,40) sono tarati con `TacticsBench`, cioè con Cautela per 90 minuti: costa circa 0,7 punti a partita contro Equilibrato. L'utente può usarla in qualunque momento; l'allenatore automatico solo con 3 gol di vantaggio dopo il 60', e `CalibrationBench` non vede differenze oltre il rumore.
- **Da decidere:** se il malus va misurato anche sugli spezzoni reali (quante rimonte da 3 gol subisce chi entra in Cautela), dopo aver giocato qualche stagione.
- **Dal:** 2026-12-23.

### Uscita dell'allenatore da Cautela e frase della cronaca
- **Oggi:** sotto i 2 gol di vantaggio l'allenatore esce verso Difensivo con il motivo `PROTECT_LEAD`, senza frase nuova. Così la cronaca può dire «vuole difendere il vantaggio» anche sul 3-3 (tre gol subiti durante la pausa di 10 minuti fra un cambio e l'altro), e la variante «tira i remi in barca» descrive come più prudente un passaggio che invece è verso uno stile più offensivo.
- **Alternative:** un motivo e una frase propri per l'uscita da Cautela; uscita verso uno stile che dipende dal punteggio (Equilibrato a punteggio pari); uscita anche durante la pausa quando il vantaggio è sparito.
- **Dal:** 2026-12-23.

### Nessuna uscita automatica da Cautela per l'allenatore umano
- **Oggi:** l'utente può scegliere Cautela con qualunque punteggio e ci resta finché non cambia stile lui.
- **Alternative:** un avviso in panchina quando la squadra è in Cautela senza vantaggio; lasciare com'è.
- **Dal:** 2026-12-23.

## Dimensione del club

### Le soglie della dimensione non hanno una fonte esterna
- **Oggi:** le soglie di `ClubSizeProfile` (piccolo-medio 4/3, medio-grande 11/3, margine 3, due stagioni sotto, tre nella serie più bassa) sono scelte sul banco `ClubSizeBench` contro criteri chiesti dall'utente; con questi valori i club grandi passano da 12 a circa 16 in 30 stagioni (criterio 9-15) e alcuni club scendono due volte in tre stagioni (criterio: nessuno).
- **Da decidere:** se i criteri di orientamento vanno bene così o servono soglie più dure; dettagli in `data/calibration/README.md`.
- **Dal:** 2026-12-23.

### Posizione prevista fissa contro mercato in stagione
- **Oggi:** la posizione prevista si fissa a inizio stagione (`ExpectedPositions`) e non segue il mercato a lotti; chi si rinforza in stagione tende a finire sopra le attese. Il banco non misura quanto questo pesi sulla crescita dei club ricchi.
- **Alternative:** misurare lo scarto medio per dimensione nel banco; ricalcolare le attese dopo il lotto grande; lasciare com'è.
- **Dal:** 2026-12-23.

### La posizione prevista non è l'obiettivo di stagione del menu
- **Oggi:** la dimensione si giudica contro la posizione prevista dal `ExpectedPositionRanker`, mentre l'utente vede l'obiettivo di stagione; le due misure possono divergere.
- **Alternative:** usare l'obiettivo di stagione; mostrare la posizione prevista; lasciare com'è.
- **Dal:** 2026-12-23.

### In serie B il passo di dimensione vale poco
- **Oggi:** con i moltiplicatori attuali di `EconomyProfile`, un gradino in serie B vale circa 0,7-1,4 milioni a stagione, molto meno che in A: crescere o scendere in B si sente poco nei conti.
- **Alternative:** moltiplicatori della serie B più distanziati; lasciare com'è.
- **Dal:** 2026-12-23.

### La dimensione si vede solo nell'annuncio di inizio stagione
- **Oggi:** la dimensione del club compare solo quando cambia, nella schermata di inizio stagione; altrove non è mostrata.
- **Alternative:** mostrarla nella scheda della squadra o nei conti; lasciare com'è.
- **Dal:** 2026-12-23.

### Due scelte di struttura nel salvataggio e nell'avvio della prima stagione
- **Oggi:** `EconomyDocumentMapper.toEconomy` riceve un flag booleano per sapere se il salvataggio porta i contatori della dimensione; `FirstSeasonStarter` costruisce da sé il `ExpectedPositionRanker` invece di riceverlo.
- **Alternative:** due metodi distinti al posto del flag; ranker iniettato nel costruttore; lasciare com'è.
- **Dal:** 2026-12-23.

## Passato simulato

### I podi di marcatori e portieri perdono righe quando il salvataggio si rilegge
- **Oggi:** la lettura tiene le righe di un podio solo fino al primo giocatore che non è più in nessuna rosa e scarta anche quelle che seguono. Succedeva già prima del passato simulato; con le stagioni giocate all'inizio si vede subito. Il podio dell'ultima stagione entra nei prezzi di mercato e di rinnovo, che dopo la rilettura possono quindi cambiare.
- **Alternative:** conservare le righe dei giocatori ritirati; saltare solo la riga non risolta; lasciare com'è.
- **Dal:** 2026-12-27.

### Il divario fra le serie cresce nelle stagioni passate
- **Oggi:** misurato con cinque stagioni passate (oggi sono due), la forza media in serie A è salita di 1-2 punti, in B e in C di circa 1 punto o meno; il divario fra A e B passa da circa 10 a 10,3-11,7 punti (`PastSeasonsBench`).
- **Alternative:** tarare evoluzione o mercato; lasciare com'è.
- **Dal:** 2026-12-27.

### Con il tetto alla cassa alcuni club iniziano la stagione in rosso
- **Oggi:** gli stipendi si pagano tutti a inizio stagione e con stipendi sopra la quota di serie la cassa riportata vale al massimo il 25% degli stipendi; chi retrocede con contratti della serie superiore può finire sotto zero. Nel passato simulato capita a pochi club per serie e stagione.
- **Alternative:** tetto più alto; ridurre i contratti a chi retrocede; lasciare com'è.
- **Dal:** 2026-12-27.

### A inizio stagione il computer può spendere molto meno dell'utente
- **Oggi:** il computer si tiene una riserva del 20% degli stipendi. Dal 2026-12-31 la cassa riportata arriva al maggiore fra il 25% degli stipendi e la quota di serie meno gli stipendi: chi ha stipendi alti rispetto alla quota spende ancora al massimo il 5%, chi li ha bassi può spendere di più. L'effetto su casse e mercato di apertura non è stato misurato con i banchi. `NextSeasonMarketTest.theEvolutionOfTheUserRosterIsAlreadyTheFinalRosterWithoutTheSoldPlayers`, che era rosso, è tornato verde.
- **Alternative:** abbassare la riserva del computer al 10%; alzare il tetto; lasciare com'è e adeguare il test.
- **Dal:** 2026-12-27.
