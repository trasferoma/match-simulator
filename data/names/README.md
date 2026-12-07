# Dati dei nomi delle squadre

Elenchi da cui nascono i nomi delle squadre generate («Città Suffisso», per esempio «Lilliput Dragons»). Questo documento dice da dove vengono le voci e con quali regole se ne aggiungono: chi le cambia lo aggiorna nella stessa modifica.

| File | Cosa contiene | Dove sta |
|---|---|---|
| `cities.txt` | 189 città, una o due parole | `match-league/src/main/resources/league/names/` |
| `suffixes.txt` | 185 suffissi, una parola, plurale inglese | `match-league/src/main/resources/league/names/` |

Questo documento sta fuori dalle risorse, per non finire nel jar né nell'app.

# 1. Regole delle voci

- UTF-8, una voce per riga, nessun commento nel file, nessun doppione. L'ordine delle righe entra nel contratto di riproducibilità del generatore: riordinare o inserire righe in mezzo cambia le leghe generate a parità di seme. Le voci nuove si aggiungono in fondo.
- Città: una o due parole, ogni parola con l'iniziale maiuscola seguita da minuscole, solo lettere ASCII (niente accenti, apostrofi né trattini), al massimo 13 caratteri in tutto.
- Suffissi: una parola, stessa forma, termina con «s», al massimo 10 caratteri.
- Dimensioni minime: 180 città e 120 suffissi. Le sigle diverse ottenibili (iniziali delle parole di «Città Suffisso») devono essere almeno il triplo delle squadre della lega predefinita.
- Le regole di forma e di lunghezza sono controllate da `NameCatalog`; le dimensioni e le sigle da `StandardNameListsTest`.

# 2. Diritti

- **Città.** Ogni città ha fonte in un'opera originale di pubblico dominio, di un autore morto entro il 1955. Il nome di un luogo si riscontra sul testo dell'opera, non si scrive a memoria. I nomi dei luoghi non sono protetti dalle traduzioni, ma la fonte è l'opera originale; le edizioni qui sotto sono quelle in cui il nome è stato riscontrato (a volte una traduzione inglese, con l'ortografia di quella edizione).
- **Inventati.** Una città inventata è ammessa solo se non coincide con un nome di un'opera protetta e solo fino a un terzo delle città. Si elencano nella sezione «Inventati» più sotto.
- **Suffissi.** Nomi comuni al plurale. Mai nomi di personaggi, di franchise o di marchi (per esempio Avengers, Transformers, Jedi).
- **Lista di esclusione** (nomi che non possono comparire, controllata da `StandardNameListsTest`): Minas Tirith, Mordor, Gondor, Rohan, Rivendell, Hobbiton, Narnia, Hogwarts, Gotham, Westeros, Winterfell, Tatooine, Panem.
- **Scartati per prudenza**, pur essendo di autori morti entro il 1955: i luoghi di Edgar Rice Burroughs (Barsoom, Helium, Pellucidar e simili: possibili marchi dell'erede), di J. M. Barrie (Neverland: in Gran Bretagna i diritti su Peter Pan sono garantiti a un ospedale senza scadenza) e di L. Frank Baum (Oz e Emerald City: possibili marchi legati ai film).

# 3. Opere consultate e nomi presi

Verifica: le copie dei testi di Project Gutenberg sono state lette dall'archivio di archive.org (`gutenberg.org` non era raggiungibile dall'ambiente di lavoro); ogni nome è stato cercato come parola intera, rispettando maiuscole e minuscole, nel testo dell'edizione indicata. Le voci sono nell'ordine del file. Mycenae e Caina sono la trascrizione ASCII di «Mycenæ» (Iliade) e «Caïna» (Inferno), come sono scritte nelle edizioni indicate.

| Opera | Autore (morto nel) | Edizione consultata | Nomi presi |
|---|---|---|---|
| Gulliver's Travels (1726) | Jonathan Swift (1745) | [Project Gutenberg eBook #829](https://www.gutenberg.org/ebooks/829) | Lilliput, Blefuscu, Brobdingnag, Laputa, Lagado, Balnibarbi, Luggnagg, Glubbdubdrib, Maldonada, Lorbrulgrud, Mildendo, Tribnia, Nangasac, Clumegnig |
| Utopia (1516) | Thomas More (1535) | [Project Gutenberg eBook #2130](https://www.gutenberg.org/ebooks/2130) | Utopia, Amaurot |
| Candide (1759) | Voltaire (1778) | [Project Gutenberg eBook #19942](https://www.gutenberg.org/ebooks/19942) | Westphalia, Paraguay, Cayenne, Surinam, Cadiz, Buenos Ayres |
| Don Quixote (1605-1615), traduzione Ormsby | Miguel de Cervantes (1616) | [Project Gutenberg eBook #996](https://www.gutenberg.org/ebooks/996) | Barataria, Toboso, Montesinos, Micomicon, Argamasilla, Trapobana, La Mancha, Sierra Morena, Cordova, Toledo |
| The Pilgrim's Progress (1678) | John Bunyan (1688) | [Project Gutenberg eBook #131](https://www.gutenberg.org/ebooks/131) | Beulah, Zion |
| The Holy War (1682) | John Bunyan (1688) | [Project Gutenberg eBook #395](https://www.gutenberg.org/ebooks/395) | Mansoul |
| Odissea, traduzione Butcher e Lang | Omero (VIII sec. a.C. circa) | [Project Gutenberg eBook #1728](https://www.gutenberg.org/ebooks/1728) | Ithaca, Ogygia, Scheria, Pylos, Phaeacia, Lacedaemon, Ismarus, Thrinacia, Dulichium, Zacynthus, Telepylus, Cythera, Pharos, Samos, Delos |
| Iliade, traduzione Derby | Omero (VIII sec. a.C. circa) | [Project Gutenberg eBook #6150](https://www.gutenberg.org/ebooks/6150) | Sparta, Troy, Argos, Mycenae, Lemnos, Sidon, Lesbos, Ilium, Phthia, Calydon, Lycia, Aulis, Dardania, Abydos, Lyrnessus, Tenedos, Orchomenus |
| Inferno (Divina Commedia), traduzione Sibbald | Dante Alighieri (1321) | [Project Gutenberg eBook #41537](https://www.gutenberg.org/ebooks/41537) | Malebolge, Cocytus, Phlegethon, Caina, Antenora, Judecca, Pistoia, Gaeta |
| Twenty Thousand Leagues under the Sea (1870) | Jules Verne (1905) | [Project Gutenberg eBook #2488](https://www.gutenberg.org/ebooks/2488) | Vigo |
| A Journey to the Centre of the Earth (1864) | Jules Verne (1905) | [Project Gutenberg eBook #18857](https://www.gutenberg.org/ebooks/18857) | Reykjavik, Stromboli, Altona |
| The Mysterious Island (1875) | Jules Verne (1905) | [Project Gutenberg eBook #1268](https://www.gutenberg.org/ebooks/1268) | Granite House |
| Five Weeks in a Balloon (1863) | Jules Verne (1905) | [Project Gutenberg eBook #3526](https://www.gutenberg.org/ebooks/3526) | Kazeh |
| From the Earth to the Moon (1865) | Jules Verne (1905) | [Project Gutenberg eBook #83](https://www.gutenberg.org/ebooks/83) | Tampa |
| Opere complete | William Shakespeare (1616) | [Project Gutenberg eBook #100](https://www.gutenberg.org/ebooks/100) | Elsinore, Illyria, Arden, Messina, Ephesus, Syracuse, Belmont, Rousillon, Dunsinane, Inverness, Cawdor, Forres, Bohemia, Sicilia, Agincourt, Harfleur, Bosworth, Antium, Corioli, Philippi, Milford Haven, Navarre, Padua |
| Alice's Adventures in Wonderland (1865) | Lewis Carroll (1898) | [Project Gutenberg eBook #11](https://www.gutenberg.org/ebooks/11) | Wonderland |
| Erewhon (1872) | Samuel Butler (1902) | [Project Gutenberg eBook #1906](https://www.gutenberg.org/ebooks/1906) | Erewhon |
| Flatland (1884) | Edwin Abbott Abbott (1926) | [Project Gutenberg eBook #201](https://www.gutenberg.org/ebooks/201) | Flatland, Spaceland, Lineland, Pointland |
| Le Morte Darthur (1485), edizione Strachey | Thomas Malory (1471) | [Project Gutenberg eBook #46853](https://www.gutenberg.org/ebooks/46853) | Camelot, Tintagel, Astolat, Joyous Gard, Carbonek, Benwick, Cameliard, Logres, Lonazep, Orkney, Surluse, Sarras, Bedegraine |
| Idylls of the King (1859-1885) | Alfred Tennyson (1892) | [Project Gutenberg eBook #610](https://www.gutenberg.org/ebooks/610) | Lyonnesse, Caerleon |
| Paradise Lost (1667), edizione Raben | John Milton (1674) | [Project Gutenberg eBook #26](https://www.gutenberg.org/ebooks/26) | Pandemonium, Cambalu, Tartarus, Ophir |
| Gargantua and Pantagruel (1532-1564), traduzione Urquhart e Motteux | Francois Rabelais (1553) | [Project Gutenberg eBook #1200](https://www.gutenberg.org/ebooks/1200) | Theleme, Ennasin, Lanternland, Entelechy, Chinon |
| The Return of the Native (1878) | Thomas Hardy (1928) | [Project Gutenberg eBook #122](https://www.gutenberg.org/ebooks/122) | Egdon, Budmouth |
| The Mayor of Casterbridge (1886) | Thomas Hardy (1928) | [Project Gutenberg eBook #143](https://www.gutenberg.org/ebooks/143) | Casterbridge, Weatherbury, Overcombe |
| Jude the Obscure (1895) | Thomas Hardy (1928) | [Project Gutenberg eBook #153](https://www.gutenberg.org/ebooks/153) | Wessex, Christminster, Melchester, Wintoncester, Shaston |
| Tess of the d'Urbervilles (1891) | Thomas Hardy (1928) | [Project Gutenberg eBook #110](https://www.gutenberg.org/ebooks/110) | Sandbourne, Marlott, Emminster, Flintcomb, Kingsbere, Wellbridge, Talbothays, Trantridge, Chaseborough, Anglebury, Mellstock |
| King Solomon's Mines (1885) | H. Rider Haggard (1925) | [Project Gutenberg eBook #2166](https://www.gutenberg.org/ebooks/2166) | Kukuanaland |
| Allan Quatermain (1887) | H. Rider Haggard (1925) | [Project Gutenberg eBook #711](https://www.gutenberg.org/ebooks/711) | Milosis |
| The Man That Corrupted Hadleyburg (1900) | Mark Twain (1910) | [Project Gutenberg eBook #1213](https://www.gutenberg.org/ebooks/1213) | Hadleyburg |
| The Mysterious Stranger (1916, postumo) | Mark Twain (1910) | [Project Gutenberg eBook #3186](https://www.gutenberg.org/ebooks/3186) | Eseldorf |
| News from Nowhere (1890) | William Morris (1896) | [Project Gutenberg eBook #3261](https://www.gutenberg.org/ebooks/3261) | Runnymede, Hammersmith |
| The Jungle Book (1894) | Rudyard Kipling (1936) | [Project Gutenberg eBook #236](https://www.gutenberg.org/ebooks/236) | Seeonee, Oodeypore, Khanhiwara, Cold Lairs |
| Timeo, traduzione Jowett | Platone (348 a.C.) | [Project Gutenberg eBook #1572](https://www.gutenberg.org/ebooks/1572) | Atlantis, Sais |
| Crizia, traduzione Jowett | Platone (348 a.C.) | [Project Gutenberg eBook #1571](https://www.gutenberg.org/ebooks/1571) | Attica, Tyrrhenia |
| Complete Poetical Works | Edgar Allan Poe (1849) | [Project Gutenberg eBook #10031](https://www.gutenberg.org/ebooks/10031) | Eldorado, Aidenn |
| Kubla Khan, in Ancient Mariner and Select Poems (1816) | Samuel Taylor Coleridge (1834) | [Project Gutenberg eBook #11101](https://www.gutenberg.org/ebooks/11101) | Xanadu, Abora |
| Kalevala, traduzione Crawford | Elias Lonnrot (raccolta), John Martin Crawford (traduzione) (1884 (Lonnrot); 1916 (Crawford)) | [Project Gutenberg eBook #5186](https://www.gutenberg.org/ebooks/5186) | Kalevala, Wainola, Sariola, Tuonela |
| Eneide, traduzione inglese in versi | Virgilio (19 a.C.) | [Project Gutenberg eBook #228](https://www.gutenberg.org/ebooks/228) | Latium, Lavinium, Cumae, Hesperia, Alba Longa, Laurentum, Praeneste, Ardea, Carthage |
| The Arabian Nights, a cura di Lang | Anonimo (Le mille e una notte); Andrew Lang (raccolta inglese) (1912 (Lang)) | [Project Gutenberg eBook #128](https://www.gutenberg.org/ebooks/128) | Bagdad, Balsora |

# 4. Inventati

Nessuno: tutte le 189 città hanno una fonte nelle opere della sezione 3.

# 5. Come aggiungere una voce

1. Città: scegli un luogo di un'opera originale di pubblico dominio (autore morto entro il 1955), verifica il nome sul testo (per esempio su Project Gutenberg) e controlla forma e lunghezza (sezione 1).
2. Aggiungi la riga in fondo a `cities.txt` (o a `suffixes.txt`), senza toccare l'ordine delle altre.
3. Aggiungi il nome alla riga della sua opera nella sezione 3 (o una riga nuova con autore, anno di morte, edizione con collegamento); se è inventato, alla sezione 4.
4. Un nome di un luogo di un'opera protetta o di un marchio non entra, anche se noto per altri usi; i suffissi non sono mai personaggi, franchise o marchi.
5. Lancia `StandardNameListsTest` e `LeagueTeamNamesTest`: cambiano le leghe generate, quindi i valori fissati della lega inclusa vanno riscritti.
