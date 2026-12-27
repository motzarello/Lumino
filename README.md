# Lumino

App Android per cambiare i LED del tablet REDMAGIC Astra 2 con profili legati a ciò che si sta facendo. Permette anche di usare rosso, rosa e arancione, colori presenti nel firmware ma assenti dalla voce Light Strip delle Impostazioni.

**Stato:** prototipo (0.1.0), non ancora provato sul tablet.

- [Piano di sviluppo](docs/PLAN.md)
- [Come funzionano i LED del tablet](docs/LIGHT-STRIP.md)

## Cosa fa la versione 0.1.0

- Applica tre profili manuali: rosso, blu e spento.
- Salva il colore originale prima della prima modifica e lo ripristina su richiesta.
- Non scrive nulla se il modello o il formato della configurazione non sono quelli previsti.

Non richiede root né lo sblocco del bootloader.

## Requisiti

- REDMAGIC Astra 2 (dispositivo `PQ85P01`) con Android 16.
- [Shizuku](https://shizuku.rikka.app/) oppure un computer con ADB, solo per concedere il permesso iniziale.

## Compilazione

**Con Android Studio:** apri la cartella e avvia la configurazione `app`.

**Da terminale:**

```
./gradlew testDebugUnitTest assembleDebug
```

L'APK si trova in `app/build/outputs/apk/debug/`.

**Con GitHub Actions:** ogni push su `main` esegue i test e produce l'APK, scaricabile dalla pagina dell'esecuzione alla voce `lumino-debug`.

Ogni esecuzione di GitHub Actions firma l'APK con una chiave di debug diversa, quindi Android non accetta di installarlo sopra il precedente. Prima di disinstallare, ripristina il colore originale: la copia salvata viene eliminata insieme all'app. Per le prove ripetute conviene Android Studio, che usa sempre la stessa chiave.

## Primo avvio

1. Installa e avvia Shizuku.
2. Apri Lumino e tocca **Autorizza con Shizuku**.
3. In alternativa, esegui da un computer:

   ```
   adb shell pm grant io.github.motzarello.lumino android.permission.WRITE_SECURE_SETTINGS
   ```

Il permesso resta valido dopo il riavvio. Shizuku può poi essere arrestato.

## Prova del prototipo

Scollega il cavo di ricarica e disattiva il raffreddamento prima di iniziare: i loro scenari hanno la precedenza sul profilo. L'elenco completo delle prove è nel [piano](docs/PLAN.md#prove-della-fase-1).

## Struttura

| Percorso | Contenuto |
|---|---|
| `led/` | Codici colore, modifica della configurazione, salvataggio e ripristino. Non dipende da Android, a parte `org.json`, ed è coperto dai test. |
| `data/` | Accesso a `Settings.Global`, copia di sicurezza, controllo del modello. |
| `shizuku/` | Concessione del permesso tramite Shizuku. |
| `ui/` | Schermata in Jetpack Compose. |

Progetto non ufficiale, non affiliato a REDMAGIC, nubia o ZTE.
