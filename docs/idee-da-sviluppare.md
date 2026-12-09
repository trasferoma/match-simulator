# Idee da sviluppare

Elenco delle idee future indicate dall'utente, raggruppate per sviluppo congiunto. Nessun gruppo è un impegno: quando uno diventa il prossimo lavoro si parte dalla spec. Le decisioni già prese sono scritte accanto a ogni idea. Aggiornato il 2026-12-07.

Idee indicate dall'utente il 2026-12-07, nessuna ha ancora una spec. Le proposte aggiuntive dell'assistente sono state scartate: l'elenco è solo dell'utente.

Ogni gruppo è pensato per diventare una spec sola. L'ordine è quello consigliato, perché ogni gruppo si appoggia sul precedente.

**Gruppo 1: disponibilità dei giocatori e rosa** — PROSSIMO DA SVILUPPARE (deciso dall'utente il 2026-12-07). Stato al 2026-12-07 sera: spec e piano scritti in C:\build\git\spec\match-misulator\formazione_lettere (piano NOT_STARTED, nessuna fase di implementazione partita; il dettaglio squadra è la Fase 10, la scheda sul telefono la Fase 11, l'amichevole la Fase 12)
- Dettaglio squadra con T (titolare) e R (riserva).
- Infortuni.
- Le espulsioni fanno saltare la prossima partita.
- Perché insieme: infortunio ed espulsione sono lo stesso meccanismo (giocatore non disponibile per la prossima partita); T/R è dove l'utente lo vede e lo gestisce.
- Dettaglio dell'assegnazione di titolari e riserve (indicato dall'utente il 2026-12-07; sostituisce la prima versione con la lettera T, tolta).
  - Si sceglie prima il modulo, poi si distribuiscono le lettere: P portiere, D difensore, C centrocampista, A attaccante, R riserva. La P è obbligatoria.
  - Il modulo decide quanti bottoni compaiono. Esempio 4-4-2: 1 bottone P, 4 bottoni D, 4 bottoni C, 2 bottoni A, 3 bottoni R (massimo 3 riserve per partita).
  - Per assegnare un ruolo si clicca il bottone (es. D) e poi il giocatore; il bottone usato si disabilita.
  - Cliccando su un giocatore che ha già una lettera, la lettera viene tolta e il bottone corrispondente si riattiva.
  - Il dettaglio squadra mostra i giocatori raggruppati per ruolo: portieri, difensori, centrocampisti, attaccanti.
  - I giocatori infortunati o sospesi per espulsione sono segnalati e non possono avere nessuna lettera.
  - Giocatore fuori ruolo (decisione dell'utente, 2026-12-07): la lettera si può mettere comunque; se non coincide con il ruolo naturale compare un "!" accanto alla lettera.
  - Si conferma solo con tutte le 11 lettere assegnate (P, D, C, A), più le riserve fino a 3.
  - Giocatore che si infortuna o viene espulso: durante la partita la sua lettera resta disabilitata; nella preparazione della partita successiva la lettera è di nuovo disponibile, ma il giocatore non può riceverla.
  - Cambio di modulo: le lettere già assegnate non si azzerano; i giocatori fuori ruolo ottengono il "!".
  - Manager umano e automatico: l'umano sceglie liberamente; l'automatico cerca la formazione migliore possibile (come già fa oggi). Nessun conflitto da risolvere: sono due modi di riempire la stessa formazione.
  - Falli, infortuni, espulsioni (risposte dell'utente, 2026-12-07): al fallo si calcola la gravità e le conseguenze; chi commette o subisce il fallo può dipendere dalle statistiche del giocatore (aggressività, resistenza, altro); la squalifica per espulsione è di 2 giornate.
  - Stato del motore verificato il 2026-12-07 (lettura di FoulResolver, FoulSeverity, InjuryResolver, InjuryConfig, PlayerAttributes): i falli hanno già una gravità (LIGHT, HARD, RECKLESS) con probabilità di giallo e rosso per gravità; gli infortuni esistono ma solo dentro la partita (probabilità fissa per azione, giocatore estratto a caso fra quelli in campo, durata in secondi, sostituzione); fra gli attributi non c'è l'aggressività (ci sono tackling e stamina); non esiste nessuna indisponibilità fra una partita e l'altra. Da verificare in spec: quanto la probabilità di fallo dipende già dagli attributi (letta solo in parte).
  - Durata degli infortuni (deciso dall'utente il 2026-12-07): l'infortunio ha una gravità (lieve, medio, grave) e la durata in giornate dipende dalla gravità, sul modello dei falli. Valori da stabilire in spec.
  - Il "!" è solo un avviso nella fase di costruzione della formazione: la perdita di rendimento di un giocatore fuori ruolo esiste già nel motore.
  - Cambio modulo, lettere in eccesso (es. da 4-4-2 a 3-5-2 restano 4 D per 3 posti e 4 C per 5 posti). Deciso dall'utente il 2026-12-07: le lettere restano tutte; i bottoni mostrano il conteggio (D 4/3 in eccesso, C 4/5 con un posto libero); la formazione non si conferma finché i conteggi non sono esatti; l'utente toglie l'eccesso con il clic già previsto.

**Gruppo 2: evoluzione dei giocatori**
- Pagelle dopo la partita.
- Miglioramento e peggioramento per età e per risultati in campo.
- Perché insieme: le pagelle sono il dato "risultati in campo" che alimenta il miglioramento; si ricavano dagli eventi.
- Da verificare: l'età conta solo se il campionato ha un passaggio da una stagione alla successiva; controllare cosa c'è oggi prima della spec.

**Gruppo 3: economia**
- Stipendi e contratti dei giocatori (la voce era scritta due volte nell'elenco originale).
- Stipendio dell'allenatore.
- Budget della squadra.
- Calciomercato.
- Perché insieme: si reggono l'uno sull'altro. Ordine interno: stipendi e contratti, budget, mercato. Se la spec risulta troppo grande, dividere dopo il budget (mercato a parte).

**Gruppo 4: economia della struttura del campionato** (dopo il gruppo 3; diviso dal vecchio gruppo 4 il 2026-12-08; il giudizio intero spostato qui dall'utente il 2026-12-08)
- Incassi crescenti della coppa nel budget.
- Giudizio della dirigenza (soglie, verdetto) con budget e risultati, e le sue conseguenze: esonero, che oggi nel gioco sarebbe game over per l'allenatore umano (indicato dall'utente il 2026-12-08).
- Dipende dal gruppo 3 e dalla spec del gruppo 5, che prepara la coppa senza soldi.

**Gruppo 5: struttura del campionato** — DA SVILUPPARE ADESSO (deciso dall'utente il 2026-12-08; spec in C:\build\git\spec\match-misulator\struttura_campionato)
- Promozione e retrocessione.
- Partita di coppa (a eliminazione, senza incassi).
- Il giudizio della dirigenza e l'esonero NON sono qui: stanno nel gruppo 4 (deciso dall'utente il 2026-12-08).
- Perché insieme: sono gli eventi di fine stagione. Non dipende dal gruppo 3.
- Da verificare in spec: oggi sembra non esserci né più divisioni né passaggio di stagione.

**Gruppo 6: nomi delle squadre** (idea dell'utente, 2026-12-07; indipendente dagli altri gruppi, piccola, si può fare in qualunque momento). Stato al 2026-12-07 sera: spec e piano scritti in C:\build\git\spec\match-misulator\nomi_squadre (piano IN_PROGRESS, solo la Fase 1 chiusa; liste di città e suffissi, convertitore della forma breve e adattamento delle schermate ancora da fare)
- I nomi attuali sono ritenuti strani. Nuove fonti: mitologia (es. Atalanta), proverbi o parole latine o greche famose, capoluoghi di provincia agganciati a uno sponsor (es. «Messaggero Roma», dove il Messaggero è un quotidiano).
- Dove vive oggi: i nomi squadra stanno in un catalogo (NameCatalog, NameCatalogReader, risorse in match-league/src/main/resources/league) e li estrae NameSelector con il generatore col seme; il cambio riguarda soprattutto i dati del catalogo.
- Decisioni dell'utente (2026-12-07): nomi inventati; nomi corti. Il nome è «città + suffisso inglese»: la città viene da una lista di città della letteratura (es. Minas Tirith), il suffisso è un plurale inglese (Dolphins, Dragons, Titans, Guardians, ecc.). Ogni città e ogni suffisso, una volta assegnati a una squadra, non si riusano nella stessa lega.
- Conseguenza da tenere presente: le squadre possibili sono al massimo quante sono le città e quanti i suffissi (il più piccolo dei due); le due liste devono essere almeno grandi quanto il numero di squadre della lega.
- Diritti e liste (deciso dall'utente il 2026-12-07): nomi liberi da diritti, cioè luoghi di opere di pubblico dominio (Omero, Dante, Swift, Verne, Moro, ecc.) o inventati nello stesso spirito; niente luoghi di opere protette (Minas Tirith resta fuori). Le due liste (città e suffissi) sono sovradimensionate rispetto al numero di squadre della lega, così il seme sceglie e le leghe non si somigliano. Da decidere in spec: l'ordine di grandezza delle liste e se «città + suffisso» sta nelle schermate piccole del telefono; forma breve: deciso dall'utente il 2026-12-07, sono le iniziali delle parole del nome completo (es. «Minas Tirith Dragons» → MTD); dove si usa: nella classifica il nome completo, altrove la forma breve (deciso dall'utente il 2026-12-07); stesse iniziali fra due squadre: deciso, il generatore scarta l'abbinamento città-suffisso se le iniziali sono già usate nella lega, così non servono regole di ripiego; serve comunque perché la forma breve compare nelle altre schermate). Cronaca (testo raccontato): nome completo, deciso dall'utente il 2026-12-07. Le iniziali restano per tabelle e liste dove lo spazio è poco; l'elenco preciso delle schermate lo fa la spec e il formato ammesso per le città di una sola parola (es. «Utopia Titans» → UT).

**Combinazioni possibili in una sola spec:** 1 e 2 (stessa area: il giocatore e la sua partita); 3 e 4 solo se si accetta una spec molto grande, meglio no.

