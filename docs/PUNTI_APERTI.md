# Punti aperti

Domande nate durante lo sviluppo che non bloccano il lavoro: scelte che il codice ha dovuto fare senza che la
specifica le decidesse, e limiti noti. Si raccolgono qui per deciderle tutte insieme alla fine, invece di fermare il
lavoro una volta per ognuna.

- **Domanda d'ingresso: è una scelta che il codice ha fatto senza che la specifica la decidesse, oppure un limite
  noto, che una persona dovrà confermare e che non blocca il lavoro?** Una domanda che blocca non entra: va nei
  problemi aperti del piano e ferma il lavoro. Una scelta già decisa dalla specifica non entra. Unico documento in cui,
  **nel dubbio, si entra**: perdere una domanda costa più che rileggerne una inutile.
- È l'unico documento di `docs/` con contenuto di dettaglio e temporaneo. La decisione su una voce va nella
  specifica, o in [DECISIONI.md](DECISIONI.md) se vale per ogni funzionalità.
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
