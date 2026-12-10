# Spec pronte

Elenco delle specifiche confermate e dei prompt per la sessione di implementazione. I file stanno fuori dal repository, in `C:\build\git\spec\match-misulator\`. Aggiornato il 2026-12-09.

Per avviare un'implementazione si apre una sessione nuova e si incolla il prompt indicato.

| Spec | Stato | Prompt di implementazione | SPEC | Piano |
|---|---|---|---|---|
| Partita rapida con fermate e stile prima della partita | confermata, da implementare | `C:\build\git\spec\match-misulator\partita-rapida\prompt-implementazione-partita-rapida.md` | `C:\build\git\spec\match-misulator\partita-rapida\spec-partita-rapida.md` | `C:\build\git\spec\match-misulator\partita-rapida\implementation-partita-rapida.md` |
| Infortuni visibili nei momenti salienti e nella partita intera | confermata, da implementare | `C:\build\git\spec\match-misulator\infortuni-in-partita\prompt-implementazione-infortuni-in-partita.md` | `C:\build\git\spec\match-misulator\infortuni-in-partita\spec-infortuni-in-partita.md` | `C:\build\git\spec\match-misulator\infortuni-in-partita\implementation-infortuni-in-partita.md` |
| Messa in scena del campo: un avversario sempre vicino alla palla | confermata, da implementare | `C:\build\git\spec\match-misulator\messa-in-scena-campo\prompt-implementazione-messa-in-scena-campo.md` | `C:\build\git\spec\match-misulator\messa-in-scena-campo\spec-messa-in-scena-campo.md` | `C:\build\git\spec\match-misulator\messa-in-scena-campo\implementation-messa-in-scena-campo.md` |

## Ordine consigliato

Le tre implementazioni sono sequenziali e in sessioni separate; tutti e tre i piani sono seriali.

1. Partita rapida.
2. Infortuni in partita: condivide con la rapida `messages_it.properties`; la sua Fase 1 legge lo stato reale del lavoro della rapida.
3. Messa in scena del campo: indipendente dalle altre due (solo `narration.field`).

## Prima di ogni implementazione

Le modifiche non committate di altri lavori vanno committate o comunque lasciate fuori dal lavoro: la Fase 1 di ogni piano controlla `git status` e si ferma se serve.
