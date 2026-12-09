# Decisioni di progetto

Principi che valgono per **ogni** funzionalità, presente o futura. Il comportamento di una singola funzionalità
(valori, spareggi, validazioni, criteri di accettazione) sta nella sua specifica, non qui.

- **Domanda d'ingresso: la prossima specifica, o la prossima modifica in un'altra parte del progetto, dovrà
  rispettarla?** Se no, non entra: resta nella specifica o nel codice. Nel dubbio, non entra.
- **Conflitti.** Sui principi vince questo registro: una specifica che ne contraddice uno si corregge, oppure prima si
  cambia la decisione. Sui dettagli di una funzionalità vince la specifica: qui non ci sono.
- **Ogni riga rimanda alla sua fonte** (una specifica, una revisione, il codice esistente) e non ne ricopia il
  dettaglio.
- **Cosa non si scrive qui:** valori di taratura o di configurazione, numeri di criteri di accettazione o di fasi di
  un piano, percorsi che cambiano a ogni refactoring. Cambiano spesso e renderebbero falso il registro.
- **Formato:** `- **D<n>. <decisione in una frase>.** Perché: <motivo>. Fonte: <documento e sezione, o classe>.`
  I numeri non si riusano. Il «Perché» si scrive quando aiuta a giudicare un caso nuovo; si omette per le
  convenzioni che si seguono e basta (linguaggio, librerie, nomi), se la fonte non dà un motivo.
- **Chi aggiorna e quando:** `CLAUDE.md`, sezione «Documenti».

Nelle «SPEC» è la specifica della prima versione, `C:\build\git\spec\match-misulator\spec-motore-partita-v1.md`.

## Decisioni

### Modello di simulazione

- **D1. Catena di stati sul possesso ("livello 2"), non simulazione spaziale ad agenti.** Perché: produce una
  partita raccontabile senza il costo di simulare posizioni e movimenti. Fonte: SPEC, Obiettivo; analisi §1.
- **D2. Stato dell'azione = squadra in possesso + zona + fase di gioco.** Perché: la sola zona non distingue un
  contropiede da una manovra né una palla inattiva. Fonte: SPEC, "Stato e azioni"; analisi §1.2.
- **D3. Campo a zone in fila; le regole leggono il ruolo della zona rispetto a chi ha la palla, mai l'indice.**
  Perché: cambiare il numero di zone o aggiungere corsie cambia solo la mappa zone → ruolo, non le regole. Fonte:
  SPEC, "Stato e azioni"; analisi §1.1.
- **D4. Duelli con `p = attacco / (attacco + difesa)` (Bradley-Terry), modificatori moltiplicativi.** Perché: un
  solo meccanismo per tutti i confronti, e un modificatore neutro vale 1. Fonte: analisi §2.1.
- **D5. Ogni azione ha esiti multipli; ogni esito porta lo stato successivo e una durata in secondi.** Perché: il
  tempo avanza con le azioni, e la durata serve sia al recupero sia al possesso. Fonte: analisi §2.2 e §3.
- **D6. Ogni tiro ha un xG; è gol se l'estrazione cade sotto la probabilità di gol.** Perché: lega i gol a una
  misura confrontabile con i dati reali. Fonte: analisi §2.3.
- **D7. Fallo a catena:** fallo con gravità → punizione o rigore → cartellino → espulsione. Perché: un rigore o un
  cartellino nasce sempre da un fallo che il racconto può nominare, mai da una probabilità fissa slegata dal gioco.
  Fonte: analisi §2.5.
- **D24. Il gioco sulle fasce è una probabilità legata alla tattica, non una posizione** (cross dalla trequarti,
  duello aereo). Perché: dà cross e colpi di testa senza corsie nel campo. Fonte: SPEC, "Stato e azioni"; analisi §1.1.
- **D25. Ogni attributo dei giocatori è letto da almeno una regola;** nessun attributo decorativo. Perché: un
  attributo che nessuna regola legge confonde chi scrive le squadre e non cambia la partita. Fonte: SPEC, "Ingresso e
  motore".
- **D56. Un giocatore si identifica sempre insieme alla sua squadra:** ogni confronto fra giocatori che possono
  appartenere a squadre diverse confronta anche la squadra. Perché: un giocatore è un valore (nome, ruolo,
  attributi), e con lo stesso file per casa e ospite due giocatori di squadre diverse risultano uguali; è successo due
  volte, con una doppietta sommata fra le due squadre e un assist cancellato dall'infortunio di un avversario
  omonimo. Fonte: SPEC, "Evento, tabellino, racconto" (doppietta) e «Assist»; revisione finale del piano
  (decisione dell'utente del 2026-11-10).
- **D57. In ogni zona partecipano tutti i reparti, ciascuno con una presenza di configurazione: quanti uomini una
  squadra ha in una zona cambia la forza nei duelli, e chi gioca il pallone si sceglie per presenza, non per
  qualità.** Perché: il modulo deve avere un effetto tattico, e un reparto corto fatto di soli giocatori forti non
  deve convenire. Fonte: `spec-reparti-per-zona.md`, Obiettivo e «Decisioni prese» (decisione dell'utente del
  2026-11-12). Le condizioni del giocatore (fuori ruolo, stanchezza) cambiano il suo attributo effettivo, non la
  probabilità di essere scelto per presenza. Fonte: `stamina-giocatori/spec-stamina-giocatori.md`, «Decisioni
  prese» 1.

### Architettura

- **D8. Motore isolato:** riceve squadre, configurazione e seme, esegue a passi, restituisce solo eventi; niente
  I/O, e non conosce file, racconto, riga di comando né taratura. Perché: il motore si prova e si tara da solo, e gli
  strati sopra cambiano senza toccarlo. Fonte: SPEC, "Ingresso e motore"; analisi §6.1-6.2.
- **D9. Gli eventi sono l'unica fonte di verità:** tabellino e statistiche si calcolano solo dalla lista degli
  eventi. Perché: due calcoli separati prima o poi divergono. Fonte: analisi §5.1.
- **D10. Il racconto non inventa nulla:** usa solo informazioni presenti nell'evento; se serve una sfumatura, la
  calcola il motore e la mette nel dettaglio dell'evento. Perché: una frase che descrive ciò che il motore non ha
  deciso (una «parata prodigiosa» senza una parata difficile) rende il racconto incoerente con la partita. Fonte:
  analisi §5.2-5.3.
- **D11. Un gesto con conseguenze diverse ha un tipo di evento diverso.** Perché: chi conta gli eventi non deve
  distinguerli dal contesto; per esempio un rigore della lotteria finale non finisce nei gol della partita. Fonte:
  analisi §5.4.
- **D12. Riproducibilità:** stesso seme, stesse squadre, stessa configurazione → stessa sequenza di eventi, anche in
  un'altra JVM. L'unica sorgente di casualità è il generatore con seme della partita, e nessun risultato dipende
  dall'ordine di iterazione di strutture a ordine non garantito. Elenco dei divieti: SPEC, Vincoli. Perché: una
  partita che si rigioca uguale si può confrontare, correggere e tarare; senza, un difetto visto una volta non si
  ritrova. Fonte: analisi §6.3.
- **D13. Tutti i numeri in un'unica configurazione** con valori di default; nessuna costante di taratura nelle
  regole. Perché: la taratura tocca un solo posto. Fonte: analisi §6.4.
- **D14. Ogni tattica ha un effetto in un solo punto e in una sola direzione; lo stile neutro moltiplica per 1;
  ogni stile ha un costo oltre al beneficio.** Perché: non si sommano effetti opposti nascosti, una squadra con lo
  stile neutro gioca come senza stile, e ogni tattica si prova da sola. Fonte: analisi §4.3.
- **D32. Moduli:** `match-engine`, il motore senza dipendenze di runtime; `match-coach`, l'allenatore, che dipende
  solo dal motore; `match-live`, ciò che ogni front-end condivide (partita in diretta, cronaca, messaggi, lettura del
  file squadra, riepilogo); `match-league`, il campionato (generazione, calendario, classifica, simulazione invisibile,
  salvataggio), che dipende da motore, allenatore e diretta; `match-app`, riga di comando e banco di taratura;
  `match-android`, l'app Android (progetto Gradle) che usa `match-live` e `match-league`. Altri moduli si aggiungono
  quando una responsabilità nuova lo richiede. Perché: l'isolamento del motore (D8) e quello dell'allenatore (D59) li
  garantisce il compilatore, e un front-end nuovo riusa le parti condivise invece di ricopiarle. Fonte: SPEC, Vincoli;
  specifica «allenatore automatico»; specifica «app Android v1»; specifiche «campionato-motore» e «campionato-app».
- **D49. Il motore vede solo le proprie costanti;** i valori dei file d'ingresso si traducono nel modulo che legge
  il file. Perché: il formato dei file delle squadre, compresi i termini in italiano, può cambiare senza toccare il
  motore (D8). Fonte: SPEC, "Riga di comando".
- **D55. La configurazione del banco di taratura è separata da quella del motore** e sta in `match-app`. Perché: il
  banco descrive l'obiettivo, non il motore. Fonte: SPEC, "Banco di taratura"; piano, "File coinvolti".
- **D58. La cronaca è un osservatore della partita in diretta:** riceve solo fatti già accaduti e decide da sé cosa
  raccontare; un front-end nuovo si collega allo stesso punto, senza toccare motore e partita. Perché: tra un passo e
  l'altro della partita c'è il posto per gli interventi futuri (sostituzioni, cambi di modulo), e la cronaca resta un
  modulo sostituibile. Fonte: specifica «cronaca in diretta»; `LiveMatch`, `MatchObserver`, `LiveHighlights`.
- **D59. Chi decide e chi esegue sono separati:** l'allenatore decide in un modulo suo, che dipende solo dal motore
  e legge solo gli eventi; il motore esegue, valida e registra ogni intervento come evento con il motivo. Perché: il
  motore resta l'unica autorità sulle regole e un decisore nuovo (un allenatore umano, un front-end) si aggiunge senza
  toccarlo. Fonte: specifica «allenatore automatico»; `Coach`, `Match.apply`.
- **D60. Le decisioni prese nello stesso momento sono simultanee:** nessun risultato dipende dall'ordine in cui si
  interrogano i decisori; le richieste si raccolgono tutte prima di eseguirle, in un ordine fisso. Perché: estende D12
  ai decisori; chi decide per secondo non deve vedere la mossa del primo. Fonte: specifica «allenatore automatico»; `MatchCoaches`,
  `LiveMatch`.
- **D61. Un front-end non seleziona, non racconta, non temporizza e non compone la panchina da sé:** riceve dal
  modulo condiviso cosa mostrare, quanto aspettare e dove sta la palla, e si limita a disegnarlo; il contenuto della
  panchina, le parole delle mosse, i moduli offerti e i rifiuti arrivano come dati e testi già pronti, e le regole del
  motore non si ricopiano. Perché: riga di comando e telefono mostrano la stessa partita con le stesse fermate e la
  stessa panchina, e una regola cambia in un solo punto. Fonte: specifica «app Android v1» e specifica «app Android:
  allenatore umano»; `LiveHighlightsMatch`, `HighlightsPace`, `HighlightBeat`, `PitchView`, `DugoutPresenter`,
  `DugoutDesk`.
- **D62. Il codice di `match-engine`, `match-coach`, `match-live` e `match-league` gira anche su Android, alla versione minima
  dell'app:** niente API del JDK assenti su Android né comportamenti che lì cambiano (sintassi delle regex, riflessione
  sui record). Perché: il telefono usa gli stessi jar della riga di comando. Fonte: specifica «app Android v1», registro
  del piano (compatibilità Android); `spec-campionato-app.md` per `match-league` (decisione dell'utente del 2026-12-07).
- **D63. Un front-end con un decisore interattivo lascia il motore nel suo thread:** l'attesa dell'utente sta
  in quel thread, che è l'unico a usare l'anteprima e le mosse pianificate; l'interfaccia manda comandi e riceve viste
  già composte, e la chiusura dell'interfaccia, anche senza il tasto indietro, deve sbloccare l'attesa. Perché:
  l'anteprima vale solo durante la decisione e su uno stato che un altro thread possiede, e la cancellazione di una
  coroutine non interrompe un'attesa bloccante: senza uno sblocco esplicito il motore resta acceso. Fonte: specifica
  «app Android: allenatore umano»; `PhoneDugout`, `MatchViewModel`.
- **D64. Le posizioni del campo visto dall'alto sono una scenografia ricavata dagli eventi in `match-live`:**
  nessuna regola del motore le legge e il motore non le produce; il front-end le disegna e le interpola, senza
  calcolarle. Perché: il motore resta una catena di stati statistica (D1); se una regola dovesse leggere le
  posizioni servirebbe una simulazione spaziale, e la scenografia si prova da sola, sugli eventi, senza il motore.
  Fonte: specifica «campo dall'alto»; `FieldChoreographer`, `PitchScene`.
- **D65. Le stelle di un giocatore hanno un significato assoluto:** una sola finestra di valori per tutto il campionato,
  ricavata dal profilo di generazione e uguale per ogni squadra e per ogni serie; la scala 1-100 resta solo per
  l'amichevole e la riga di comando. Perché: lo stesso giocatore mostra le stesse stelle in ogni schermata, e uno di serie
  bassa non appare forte come uno di serie alta; una finestra relativa alla squadra o alla serie nasconderebbe la distanza
  fra le serie. Fonte: specifica «livello giocatori»; `StarScale`, `StarScaleDeriver`, `StarRater`.
- **D66. Il nome completo di una squadra è la sua identità; ogni altra forma, come la sigla, si deriva dal nome e non si
  salva.** Perché: classifica, calendario, risultati, salvataggio e spareggi usano il nome come chiave; una forma salvata
  a parte potrebbe non coincidere più con il nome, e i salvataggi esistenti restano validi senza cambiare formato.
  Fonte: specifica «nomi delle squadre»; `TeamShortNameConverter`, `TeamNameSelector`.
- **D67. Ciò che dura da una partita all'altra (assenze, formazione ricordata) vive nel campionato ed è derivato dagli
  eventi; il motore non conosce le giornate.** Perché: il motore resta una partita sola (D8) e un nuovo stato fra le
  partite, come stanchezza o forma, si aggiunge nel campionato e si ricostruisce dagli eventi (D9) senza toccarlo.
  Fonte: `spec-formazione-lettere-disponibilita.md` (decisione dell'utente del 2026-12-08); `Season`, `Absences`.
- **D68. Una scelta dell'utente che non si può più eseguire non viene sostituita in silenzio dall'automatismo:** si
  libera solo il posto colpito e si chiede all'utente di correggerlo; finché non lo fa, l'azione non parte. Perché: una
  partita partita con modulo e atteggiamento scelti dall'allenatore automatico, senza che l'utente lo sapesse, lo ha
  privato di una decisione che era sua. Fonte: decisione dell'utente del 2026-12-08; `UserMatchPlanner`,
  `UserLineupReadiness`, `LineupDesk`.

### Tecnologia

- **D15. Java 21 con Maven per motore, allenatore, diretta e riga di comando; l'app Android in Kotlin con Jetpack
  Compose e Gradle.** Framework e librerie si usano quando servono, secondo D16. Fonte: SPEC, Vincoli; specifica «app
  Android v1»; decisione dell'utente del 2026-11-27.
- **D16. Dipendenze esterne solo se indispensabili e concordate;** il motore non ne ha a runtime. Fonte: SPEC,
  Vincoli.
- **D31. Nome:** artifactId `match-simulator` (`match-misulator` era un refuso), package radice
  `org.tasktelemetry.matchsimulator`. Le cartelle del repository e delle spec non cambiano nome. Fonte: SPEC.
- **D33. JSON letto con Jackson databind, solo in `match-live` e `match-league`.** Perché: un solo parser per tutti gli
  ingressi, e le forbici di taratura restano nei loro file; `match-league` lo usa per il salvataggio del campionato,
  che sta insieme ai tipi del campionato. Fonte: SPEC, Vincoli; `spec-campionato-motore.md`, «Decisioni prese»
  (decisione dell'utente del 2026-12-06).
- **D35. Test con JUnit 5 e AssertJ, solo nello scope test.** Fonte: SPEC, Vincoli.

### Taratura e dati

- **D19. Si tara su un campionato simulato con squadre di forza diversa,** mai su una partita ripetuta fra squadre
  uguali, contro i cinque grandi campionati. Perché: le forbici descrivono stagioni intere. Fonte: analisi §11;
  [data/calibration](../data/calibration/README.md).
- **D20. Un obiettivo senza fonte non si usa per tarare;** i parametri senza obiettivo restano valori di orientamento
  dichiarati come tali, ma mai a zero. Perché: tarare su un numero che nessuno sa giustificare trasforma un'ipotesi
  in comportamento; un parametro a zero toglie l'evento dalla partita. Fonte: SPEC, Vincoli; analisi §7.
- **D22. Il progetto resta non commerciale.** Dati StatsBomb: nel repository solo valori aggregati, mai i dati
  grezzi, attribuzione «Data: StatsBomb» nell'output che li usa. football-data.co.uk: solo aggregati finché non sono
  verificate le condizioni del sito. openfootball (CC0): anche le singole partite. Perché: sono le condizioni di
  licenza delle fonti dei dati. Fonte:
  [data/calibration](../data/calibration/README.md).
- **D23. OpenFootManager (GPLv3) e openengine (MIT): se ne riprendono le idee, mai il codice.** Perché:
  copiare codice GPLv3 obbligherebbe a rilasciare il progetto sotto GPL; il codice di openengine è troppo
  sperimentale per essere riusato. Fonte: `CLAUDE.md`; analisi, "Licenze".

## Proposte da confermare

Scelte generali non ancora approvate: non sono regole, e nessuno le applica come se lo fossero.

Nessuna.

## Spostate altrove

Decisioni che erano qui ma riguardano una sola funzionalità: il numero resta valido e rimanda alla fonte.

| Decisioni | Tema | Dove stanno ora |
|---|---|---|
| D17, D18, D52 | perimetro: dentro e fuori | SPEC, "Comportamento atteso", "Fuori scope" |
| D21, D40 | criterio di «finito» della taratura | SPEC, "Banco di taratura", tabella del criterio |
| D26, D27, D37 | stili, fattore campo, propensione al cross | SPEC, "Decisioni prese", 1 e 2 |
| D28, D38, D42, D45, D46, D47 | porta scoperta, chi esce, reparto svuotato, panchinaro di ripiego, spareggi | SPEC, "Eventi di contorno" |
| D29, D43 | fine dei tempi e recupero | SPEC, "Tempo e partita" |
| D30 | cronaca predefinita e completa | SPEC, "Evento, tabellino, racconto" |
| D34, D54 | misura e forbice del possesso | SPEC, "Banco di taratura", «Forbici» |
| D36 | valori iniziali di taratura | SPEC, "Decisioni prese", 3 |
| D39 | validità della squadra | SPEC, "Ingresso e motore" |
| D41, D50, D53 | squadre del banco: composizione, profili, forze | SPEC, "Banco di taratura" |
| D44 | rigore | SPEC, "Tiro" |
| D48 | regola dei 7 e risultato a tavolino | SPEC, "Eventi di contorno" |
| D51 | uscita in UTF-8 e numeri in formato italiano; su un terminale interattivo stdout e stderr usano la codifica della console | SPEC, "Riga di comando"; cronaca highlights, piano, registro |
