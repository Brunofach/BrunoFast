# BrunoFast

App Android (Kotlin + Jetpack Compose) per il digiuno intermittente.

## Funzioni
- Timer di digiuno con piani 14:10, 16:8, 18:6 o personalizzato
- Piano adattivo: in base a peso attuale, peso obiettivo e data suggerisce il piano
  (fino a 0,5% del peso a settimana → 14:10, fino a 0,75% → 16:8, oltre → 18:6)
- Avvisi sulla salute (l'utente può sempre proseguire):
  - ritmo oltre max(1 kg, 1% del peso) a settimana (NHS / NICE CG189)
  - avviso forte oltre 2,5 kg a settimana (NIH, diete sotto controllo medico)
  - BMI obiettivo o attuale sotto 18,5 (OMS)
  - età sotto i 18 anni
- Acqua (obiettivo EFSA: 2,0 L uomini, 1,6 L donne), passi (sensore del telefono), peso con grafico, statistiche
- Notifiche: fine digiuno, chiusura finestra alimentare, promemoria acqua
- Dati salvati solo sul telefono

## Scaricare l'APK
Ogni push su `main` avvia GitHub Actions (`.github/workflows/build.yml`), che esegue i test
della logica e compila l'APK. L'APK si trova negli "Artifacts" dell'esecuzione, nella scheda **Actions**.

## Compilare in locale
Android Studio (JDK 17), poi `gradle :app:assembleDebug`.
