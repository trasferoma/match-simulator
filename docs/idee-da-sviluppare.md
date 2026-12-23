# Idee da sviluppare



**Gruppo 1: economia**
- Stipendi e contratti dei giocatori 
- Stipendio dell'allenatore.
- Budget della squadra.
- Calciomercato.
- Perché insieme: si reggono l'uno sull'altro. Ordine interno: stipendi e contratti, budget, mercato. Se la spec risulta troppo grande, dividere dopo il budget (mercato a parte).

**Gruppo 2: economia della struttura del campionato** 
- Incassi crescenti della coppa nel budget.
- Giudizio della dirigenza (soglie, verdetto) con budget e risultati, e le sue conseguenze: esonero, che oggi nel gioco sarebbe game over per l'allenatore umano (indicato dall'utente il 2026-12-08).
- Dipende dal gruppo 3 e dalla spec del gruppo 5, che prepara la coppa senza soldi.





mercato
**Gruppo: premi dei migliori (classifiche cannonieri e portieri)**
- Fatto subito (spec a parte): classifica cannonieri e classifica portieri, con bonus di gradimento della dirigenza per chi ha un giocatore in alto o vincitore.
- Da fare con il gruppo 1 (economia): premio in denaro alla squadra per i giocatori nelle posizioni alte e per il vincitore. Serve il budget.
- Da fare con il gruppo 1 (economia): il vincitore di una classifica chiede uno stipendio più alto al rinnovo. Servono contratti e stipendi.
- Da fare con il gruppo 1 (economia): il vincitore vale di più sul mercato (bonus al valore del giocatore). Serve il valore di mercato.
- Da valutare: classifiche anche per la coppa e premi di altro tipo (assist, media voto).

**Gruppo: acquisti del computer**
- Oggi un club compra per forza (il più forte che migliora il titolare più debole) e gli affari valgono solo nei reparti sotto l'obiettivo di rosa. Idea: valutare ogni reparto e scegliere per guadagno di forza rispetto al costo; considerare affare un buon prezzo che migliora un titolare, non solo un buco in rosa.
- Con questo, un tetto agli acquisti per giornata in tutta la lega (il «freno» rimasto fuori dalla spec dei lotti), senza il quale i lotti si svuoterebbero in un turno.
- Da misurare prima e dopo con il banco `FreeAgentQualityBench`; capire anche se i giocatori messi in vendita dal coach umano si vendono più o meno di prima.
- Partire dalla spec dei lotti: `C:\build\git\spec\match-misulator\mercato-lotti`.

**Gruppo: dimensione del club, motivi in più**
- Una finale di coppa (o la vittoria) fa crescere il club di un gradino, come soglia a parte accanto alla promozione inaspettata (indicato dall'utente il 2026-12-23, rimandato per chiudere la dimensione del club).
- Servono i dati della coppa nella revisione di fine stagione, un testo dell'annuncio e un nuovo giro di `ClubSizeBench`: più motivi per crescere vuol dire più club grandi, quindi le soglie del gradino medio-grande vanno riviste.
- Partire dalla spec: `C:\build\git\spec\match-misulator\dimensione-club`.
