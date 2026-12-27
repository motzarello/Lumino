# Come funzionano i LED del tablet

Appunti sul REDMAGIC Astra 2 (modello `NP06J`, dispositivo `PQ85P01`), firmware `REDMAGICOS11.5.15MR_NP06J_EU`, Android 16. Un aggiornamento di sistema può cambiarli.

Ogni informazione indica la sua origine:

- **Provato:** osservato sul tablet.
- **Letto:** ricavato dal codice di sistema, non ancora verificato con una prova.

## Percorso di un colore

1. La voce Light Strip delle Impostazioni (pacchetto `cn.nubia.colorfullight`) salva la configurazione in `Settings.Global`. *Letto*
2. Il servizio di sistema `ColorfulLightService` osserva quelle chiavi e sceglie lo scenario da mostrare. *Letto*
3. Il driver `aw22xxx` riceve un codice e carica dal firmware un file di effetto già pronto, per esempio `aw_cfg2_1.bin`. *Provato*

Lungo questo percorso passa solo un codice, mai un valore RGB. Se il file corrispondente manca, i LED restano spenti. *Provato*

## Colori liberi

Il limite riguarda il percorso accessibile senza root, non necessariamente il driver o il chip.

**Senza root**

- L'utente `shell`, quello usato da ADB e Shizuku, non può leggere `/sys/class/leds`: SELinux lo impedisce. *Provato*
- Il servizio luci di Android rifiuta le richieste esterne sulle luci di sistema. Per questi LED, inoltre, il campo "colore" contiene il codice dell'effetto e non un valore RGB. *Letto*
- L'accesso diretto al componente `android.hardware.light` da `shell` non è stato provato.

**Con il root**

- Nei driver `aw22xxx` pubblicati per altri RedMagic, il file `reg` scrive direttamente nei registri del chip e `rgb` accetta un valore di colore. Un controllo libero è quindi plausibile anche qui.
- Il driver dell'Astra 2 è diverso: nel suo `rgb` arrivano zona, effetto e colore (*Provato*). Non è noto se `reg` esista, perché il sorgente non è stato esaminato.

## Formato del codice

`01_02002001` = zone `01` e `02`, effetto `002`, colore `001`.

| Parte | Valori |
|---|---|
| Zona | `01` logo, `02` scia del raffreddamento, `01_02` entrambe |
| Effetto | `002` fisso, `003` respiro, `004` lampeggio, `006` flusso, `007` onda, `008` eco, `009` salto, `00a` strobo, `00c` mecha |
| Colore | tabella seguente |

Una configurazione applica lo stesso effetto e lo stesso colore a tutte le zone che elenca.

| Colore | In Light Strip | Risultato con luce fissa |
|---|---|---|
| `001` rosso | no | Acceso, è il migliore tra quelli nascosti |
| `002` rosa | no | Acceso, poco luminoso e con aloni |
| `003` arancione | no | Acceso, tende al salmone |
| `004` azzurro | sì | Non provato singolarmente |
| `005` verde | sì | Acceso |
| `006` ciano | sì | Acceso |
| `007` blu | sì | Acceso |
| `008` viola | sì | Acceso |
| `009`, `00b` | no | Spento: manca il file di effetto |
| `101` multicolore | no | Acceso, a zone |
| `102`-`108` multicolore | no | Non provati |
| `201` casuale | sì | Alterna i colori da `004` a `008` |

I colori nascosti sono stati provati solo con l'effetto fisso. Per gli altri effetti va verificato che il file esista.

La scia ha una base blu anche da spenta. È la spiegazione più probabile della resa peggiore di rosso, rosa e arancione, ma non è confermata.

**Attenzione:** il servizio converte il codice in un numero senza gestire gli errori. Un codice malformato può mandare in crash `system_server` e, se è salvato nelle impostazioni, il problema può ripetersi a ogni avvio. *Letto*

## Chiavi di `Settings.Global`

| Chiave | Contenuto |
|---|---|
| `lighting_scene_config_json` | Configurazione di tutti gli scenari, versione 6 |
| `led_light_dazzling_enable` | Interruttore della Modalità di illuminazione (`COLOR`) |
| `switch_main_lamp_enable` | Interruttore generale delle luci |
| `lighting_config_game` | Codice dello scenario di gioco |
| `nubia_db_game_keys` | Interruttore dello scenario di gioco |

All'avvio il servizio prende da `lighting_config_game` il codice dello scenario di gioco, ignorando quello nel JSON. Per cambiarlo in modo stabile vanno aggiornati entrambi. *Letto*

## Priorità degli scenari

Se più scenari sono attivi, il servizio mostra quello con la priorità più alta. *Letto*

| Priorità | Scenario |
|---|---|
| 9 | `TALKING`, chiamate via Internet |
| 8 | `CALLS`, telefonate |
| 7 | `ALARM`, sveglia |
| 6 | `GAME_HIGH`, momenti salienti del gioco |
| 5 | `GAME`, gioco |
| 4 | `SOUND`, riproduzione audio e video |
| 3 | `MISS`, notifiche |
| 2 | `CHARGE`, ricarica |
| 1 | `COOL`, raffreddamento |
| 0 | `COLOR`, Modalità di illuminazione |

- Durante un gioco contano solo gli scenari con priorità 5 o superiore.
- In ricarica il sistema conserva il colore ma impone l'effetto: respiro durante la carica, fisso al 100%.
- Se è attivo il risparmio delle luci, sotto il 20% di batteria i LED si spengono.
