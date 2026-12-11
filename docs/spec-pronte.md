# Spec pronte

Elenco delle specifiche confermate e dei prompt per la sessione di implementazione. I file stanno fuori dal repository, in `C:\build\git\spec\match-misulator\`. Aggiornato il 2026-12-11.

Per avviare un'implementazione si apre una sessione nuova e si incolla il prompt indicato.

| Spec | Stato | Prompt di implementazione | SPEC | Piano |
|---|---|---|---|---|
| Conti e contratti (economia, spec A) | confermata il 2026-12-11, 14 fasi sequenziali | `C:\build\git\spec\match-misulator\economia\prompt-implementazione-conti-e-contratti.md` | `C:\build\git\spec\match-misulator\economia\spec-conti-e-contratti.md` | `C:\build\git\spec\match-misulator\economia\implementation-conti-e-contratti.md` |
| Trattativa di rinnovo (economia, spec B) | confermata il 2026-12-11, 12 fasi sequenziali; da implementare DOPO la spec A | `C:\build\git\spec\match-misulator\economia\prompt-implementazione-trattativa-rinnovo.md` | `C:\build\git\spec\match-misulator\economia\spec-trattativa-rinnovo.md` | `C:\build\git\spec\match-misulator\economia\implementation-trattativa-rinnovo.md` |


## Ordine consigliato

Le tre implementazioni sono sequenziali e in sessioni separate; tutti e tre i piani sono seriali.

1. Partita rapida.
2. Infortuni in partita: condivide con la rapida `messages_it.properties`; la sua Fase 1 legge lo stato reale del lavoro della rapida.
3. Messa in scena del campo: indipendente dalle altre due (solo `narration.field`).

**Conti e contratti** è indipendente dalle tre sopra: presuppone solo il codice già committato di gradimento, obiettivo di stagione, classifiche e storico. **Trattativa di rinnovo** (spec B) estende la A e va implementata dopo di lei: la sua Fase 1 si ferma se il piano di A non è chiuso o il codice di A diverge dai contratti. Il game over (giudizio della dirigenza) non è ancora scritto.

## Prima di ogni implementazione

Le modifiche non committate di altri lavori vanno committate o comunque lasciate fuori dal lavoro: la Fase 1 di ogni piano controlla `git status` e si ferma se serve.
