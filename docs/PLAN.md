# Piano di sviluppo

## Obiettivo

Cambiare colore ed effetto dei LED in base all'attività in corso, senza computer e senza root, usando anche i colori che Light Strip non mostra.

**Fuori dal progetto**

- Colori RGB liberi: senza root, l'unica via trovata accetta solo codici abbinati a effetti già presenti nel firmware. Con il root potrebbero essere possibili, vedi [Colori liberi](LIGHT-STRIP.md#colori-liberi).
- Colori diversi per logo e scia nello stesso momento: il servizio di sistema applica un solo colore a tutte le zone di una configurazione.
- Altri modelli REDMAGIC: gli stessi codici corrispondono a colori diversi.

## Decisioni tecniche

| Decisione | Motivo |
|---|---|
| Scrivere in `Settings.Global` invece di chiamare il servizio dei LED | L'impostazione resta dopo il riavvio e non richiede Shizuku attivo. L'anteprima del servizio, invece, è temporanea. |
| Usare Shizuku solo per concedere `WRITE_SECURE_SETTINGS` | Shizuku avviato via ADB va riavviato a ogni accensione del tablet. Il permesso concesso, invece, resta. |
| Generare i codici solo da valori noti, mai da testo libero | Un codice malformato può mandare in crash il sistema. |
| Bloccare la scrittura se modello o versione della configurazione non corrispondono | Un aggiornamento di sistema può cambiare il formato. |
| Nome Lumino, `applicationId` `io.github.motzarello.lumino` | Dopo la prima distribuzione l'`applicationId` non va più cambiato: Android tratterebbe l'app come un'altra. |
| Kotlin, Jetpack Compose, Material 3 | Stesso stack della web radio. |

## Vincolo principale: le priorità

I profili si appoggiano allo scenario `COLOR`, l'unico sempre attivo a schermo acceso. È però quello con la **priorità più bassa**: ricarica, raffreddamento, audio, notifiche e giochi lo coprono.

Un profilo per l'emulazione, per esempio, non si vedrebbe se il sistema riconosce l'emulatore come gioco. La soluzione prevista è che ogni profilo scriva il proprio codice anche negli scenari scelti dall'utente (fase 2).

## Fasi

### Fase 1: prototipo

Inclusa in questo repository. Verifica che scrivere l'impostazione basti a cambiare i LED.

- [x] Modifica della configurazione, copia di sicurezza e ripristino, con test
- [x] Concessione del permesso con Shizuku o ADB
- [x] Tre profili manuali
- [ ] Prima compilazione riuscita
- [ ] Prove sul tablet

**Si passa alla fase 2 se** tutte le prove obbligatorie qui sotto riescono.

#### Prove della fase 1

Prima di iniziare: cavo scollegato, raffreddamento disattivato, nessun gioco o audio in corso, batteria sopra il 20%.

| # | Prova | Risultato atteso | Obbligatoria |
|---|---|---|---|
| 1 | Aprire Lumino | Legge la configurazione senza errori | sì |
| 2 | Concedere il permesso con Shizuku | Compaiono i profili | sì, anche con ADB |
| 3 | Applicare Rosso | I LED cambiano subito | sì |
| 4 | Spegnere e riaccendere lo schermo | Il rosso torna | sì |
| 5 | Riavviare il tablet con Rosso attivo | Il rosso torna, Shizuku non serve | sì |
| 6 | Aprire Light Strip con Rosso attivo | Non si blocca | sì |
| 7 | Uscire da Light Strip senza cambiare nulla | Il rosso resta | no |
| 8 | Applicare Spento | I LED si spengono | sì |
| 9 | Ripristinare | Torna il colore originale | sì |
| 10 | Collegare il caricatore | Compare il colore della ricarica | no |

**Se fallisce la prova 1** (il sistema nega la lettura): leggere e scrivere tramite il servizio Shizuku. In quel caso Shizuku dovrebbe restare attivo.

**Se fallisce la prova 3** (l'impostazione cambia ma i LED no): inviare la configurazione al servizio con `notifySceneConfig` tramite Shizuku.

### Fase 2: profili veri

- Creazione e modifica dei profili: nome, colore, effetto, zona.
- Scelta degli scenari di sistema a cui applicare il profilo, compreso quello di gioco con le sue due chiavi.
- Copia di sicurezza estesa agli scenari modificati.
- Riquadro nelle Impostazioni rapide per passare da un profilo all'altro.
- Verifica dei colori nascosti con gli altri effetti e dei multicolore `102`-`108`.

**Conclusa quando** un profilo resta visibile durante gioco, audio, ricarica e raffreddamento, se l'utente lo ha scelto.

### Fase 3: attivazione automatica

- Associazione tra app e profilo, con un profilo predefinito per tutte le altre.
- Servizio in primo piano, attivo solo a schermo acceso.
- Priorità alla scelta manuale: sospende l'automazione finché l'utente non la riattiva.
- Istruzioni per escludere Lumino dal risparmio energetico di RedMagic OS.

**Rilevamento dell'app in primo piano**

| Metodo | Vantaggi | Svantaggi |
|---|---|---|
| Accesso ai dati di utilizzo (`UsageStatsManager`) | Non legge il contenuto dello schermo | Richiede controlli periodici |
| Servizio di accessibilità | Riceve subito il cambio di app | Permesso molto più ampio, da giustificare agli utenti |

Scelta proposta: dati di utilizzo, con un controllo ogni 2 secondi. Il consumo va misurato. L'accessibilità resta l'alternativa se il ritardo o il consumo non sono accettabili.

**Conclusa quando** il profilo giusto compare entro 3 secondi dal cambio di app e il servizio resta attivo per un'intera giornata d'uso.

### Fase 4: distribuzione

- Firma con una chiave stabile, conservata nei segreti di GitHub.
- Pubblicazione dell'APK nelle Release a ogni tag, compatibile con Obtainium.
- Licenza, schermate e note di versione.

**Conclusa quando** Obtainium installa un aggiornamento sopra la versione precedente mantenendo permesso e profili.

Attivazioni per orario, ricarica o cuffie si valutano dopo la fase 4.

## Rischi

| Rischio | Contromisura |
|---|---|
| Codice non valido salvato nelle impostazioni, con crash a ogni avvio | Codici solo da valori noti, controllo del formato prima della scrittura, rilettura dopo |
| Un aggiornamento cambia il formato | Controllo della versione: l'app non scrive e lo segnala |
| Light Strip sovrascrive il profilo | Prova 7. Nella fase 3 il servizio può riapplicarlo |
| Light Strip si blocca con un colore che non elenca | Prova 6. Il ripristino da Lumino rimette il codice originale |
| RedMagic OS chiude il servizio in background | Servizio in primo piano ed esclusione dal risparmio energetico |
| Il produttore blocca la concessione del permesso con `pm grant` | Prova 2, sia con Shizuku sia con ADB |
| Disinstallazione con un profilo attivo | La copia si perde: ripristinare prima. In ogni caso basta scegliere un colore in Light Strip |

## Decisioni aperte

1. **Attività e colori:** quali distinguere. Serve per la fase 2.
2. **Licenza:** da scegliere prima di rendere pubblico il repository.
