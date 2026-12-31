# Când ceva nu merge
> Găsește ce vezi, apoi încearcă soluțiile de sus în jos.

## La pregătire

| Vezi | Fă asta |
|---|---|
| `SDK location not found` | Deschide proiectul o dată în Android Studio. El scrie `local.properties` cu locul corect. |
| `JAVA_HOME is not set` | Setează-l cum arată pagina de [pregătire](setup#pregateste-testele-pe-calculator). |
| un mesaj că Gradle are nevoie de Java 17 sau mai nou | `JAVA_HOME` duce la o versiune veche de Java. Folosește-o pe cea din Android Studio. |
| `Could not find org.kodikas:kodikas-pursuit-reimagined` | Lipsește blocul `repositories` din `TeamCode/build.gradle`, adresa lui este scrisă greșit sau calculatorul nu are internet. |
| `Project with path ':ftc-lib' could not be found` | Lipsește `include ':ftc-lib'` din `settings.gradle` sau folderul nu este la locul lui. |
| `package org.kodikas.ftclib… does not exist` | Lipsește linia `implementation` pentru bibliotecă din `TeamCode/build.gradle`. |
| Control Hub-ul nu este în lista de dispozitive | Folosește un cablu USB care transmite date și verifică dacă hubul este pornit. |

## După INIT

| Vezi | Fă asta |
|---|---|
| `Unable to find a hardware device with name…` | Numele din cod și cel din configurația robotului diferă. Contează literele mari. |
| OpMode-ul meu nu este în listă | Lipsește `@TeleOp` sau `@Autonomous`, ori clasa este `abstract`. |
| `Subsystem ID must be in [0, 15]` | Dă-i subsistemului un număr de la 0 la 15. |
| `Two subsystems have the number …` | Dă-i fiecăruia propriul număr. |
| `Two commands of this parallel group need the same subsystem…` | Rulează-le una după alta cu `Commands.sequence`. |
| `Exceeded MAX_TRIGGERS (32)` | Trigger-ele sunt create în buclă. Creează-le în `onInit()`. |
| `Default command must require its assigned subsystem` | Dă-i comenzii `requirementMask()` de la subsistem. |
| `Distances must be strictly increasing` | Sortează rândurile tabelului de aruncări de la aproape la departe, fără distanțe repetate. |

## Un mecanism nu face nimic

1. Ai înregistrat subsistemul? Fără `registerSubsystem` nu rulează niciodată.
2. Apelează `writeActuators` metoda `flush` pentru fiecare motor?
3. Este bateria slabă? Sub 9.6 V, motoarele `AUXILIARY` se opresc.
4. Primește trigger-ul butonului `setState` în fiecare buclă?

## Robotul merge ciudat

| Vezi | Fă asta |
|---|---|
| se rotește în loc să meargă înainte | O parte are direcția greșită. [Verifică roțile](lesson-drive#verifica-rotile). |
| merge înainte în loc de lateral | Două motoare sunt schimbate între ele sau au numele inversate. |
| x și y sunt inversate sau merg invers | [Verifică odometria manual](lesson-position#verifica-manual). |
| poziția se mișcă atunci când se rotește pe loc | Offset-urile roților de odometrie sunt greșite. [Calibrează-le](calibration#offset-urile-rotilor). |
| traseul începe cu un salt lateral | Robotul nu stă unde spune `start` sau lipsește `startAt`. |
| tremură dintr-o parte în alta pe traseu | Micșorează `kGvf`. [Ordinea reglajelor](lesson-tune). |
| traseul nu se termină niciodată | Nu poate ajunge destul de aproape. Mărește puțin `kPTerminalPosX` și `kPTerminalPosY` și pune mereu o limită de timp. |
| nu se rotește cum ai scris | Probabil ai folosit grade. Folosește `Math.toRadians`. |

## Bucla este lentă

- `KodiOpMode.getSmoothedLoopHz` arată câte bucle rulează pe secundă.
- Este setat `setBulkCacheHook`? Fără el, encoderele pot arăta valori vechi sau costă câte un mesaj fiecare.
- Citește un senzor I2C, de exemplu unul de culoare sau de distanță, doar când ai nevoie de el.
- Folosește `telemetryCompact` în loc să trimiți telemetrie în fiecare buclă.
