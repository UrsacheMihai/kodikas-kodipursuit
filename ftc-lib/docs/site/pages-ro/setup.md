# Pregătește calculatorul
> De la un calculator gol la codul tău care rulează pe robot. Ai nevoie de internet doar la prima construire a proiectului.

:::steps
### Instalează Android Studio

Descarcă-l de la [developer.android.com/studio](https://developer.android.com/studio) și instalează-l cu opțiunile implicite. Aduce uneltele Android și o versiune potrivită de Java, așa că nu mai ai nevoie de nimic altceva.

Dacă îl ai deja, actualizează-l întâi. Un Android Studio vechi refuză să deschidă un proiect FTC nou.

### Ia proiectul FTC

Sari peste acest pas dacă echipa ta are deja un proiect pentru acest sezon.

În Android Studio, alege **Get from VCS** pe ecranul de început, sau **File > New > Project from Version Control**. Lipește adresa proiectului oficial FTC:

```Repository address
https://github.com/FIRST-Tech-Challenge/FtcRobotController
```

Alege un folder cu o cale scurtă, fără spații sau diacritice, de exemplu `C:\ftc\robot`. Căile lungi dau erori ciudate pe Windows.

Android Studio descarcă apoi SDK-ul FTC. Prima dată durează câteva minute. Este gata când bara de jos este goală. Dacă te întreabă dacă vrei să actualizezi Android Gradle plugin, spune nu. Proiectul FTC alege acea versiune.

### Adaugă Pursuit

Deschide `TeamCode/build.gradle`. Are deja un bloc `dependencies`. Adaugă acolo linia nouă, iar deasupra lui blocul `repositories`:

```TeamCode/build.gradle
repositories {
    maven { url = 'https://kodikas-pursuit-reimagined.kodikas.site/maven' }
}

dependencies {
    implementation project(':FtcRobotController')
    implementation 'org.kodikas:kodikas-pursuit-reimagined:2.7.1'
}
```

Apasă **Sync Project with Gradle Files**, elefantul din dreapta sus. După aceea, Android Studio completează nume precum `KodiPathChain` în timp ce scrii.

### Pune codul pe robot

1. Pornește robotul și conectează Control Hub-ul la calculator cu un cablu USB-C.
2. În bara de sus din Android Studio, alege `TeamCode` și apoi Control Hub-ul.
3. Apasă butonul verde **Run**.

Driver Station îți arată OpMode-urile după ce aplicația Robot Controller a repornit.

### Dă nume motoarelor

Codul găsește fiecare motor după nume. Pe Driver Station, deschide **Configure Robot** și folosește exact numele din codul tău. Pentru lecții, acestea sunt:

| Nume | Dispozitiv |
|---|---|
| `frontLeft`, `frontRight`, `backLeft`, `backRight` | cele patru motoare ale șasiului |
| `pinpoint` | goBILDA Pinpoint, pe un port I2C |
| `armMotor` | orice motor, pentru primul OpMode |

Salvează configurația și activeaz-o.
:::

:::note
Pursuit 2.7.1 a fost construită și testată cu FTC SDK 12.0.0. Folosește mereu SDK-ul din proiectul tău. Dacă un SDK mai nou schimbă ceva de care biblioteca are nevoie, vei vedea o eroare la construire.
:::

:::note
Folosești versiunea 1.0.0, care se numea Kodi Pursuit? Ia de mai sus noua adresă și noua linie `implementation`. Apoi redenumește în codul tău `org.kodikas.ftclib.kodipursuit` în `org.kodikas.ftclib.pursuit` și `KodiPursuitFollower` în `PursuitFollower`. Altceva nu s-a schimbat.
:::

## Pregătește testele pe calculator

Ai nevoie de asta doar pentru [teste fără robot](lesson-test). Adaugă în `TeamCode/build.gradle`:

```TeamCode/build.gradle
android {
    testOptions {
        unitTests.returnDefaultValues = true
    }
}

dependencies {
    testImplementation 'junit:junit:4.13.2'
}
```

Apoi deschide **Terminal** în partea de jos din Android Studio și rulează:

```PowerShell
.\gradlew.bat testDebugUnitTest
```

Dacă spune că nu a găsit Java, arată-i versiunea din Android Studio și încearcă din nou:

```PowerShell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
```

## Folosește direct codul sursă

Alege varianta aceasta dacă vrei să modifici biblioteca sau să lucrezi fără internet.

:::steps
### Copiază folderul

Descarcă codul de pe [GitHub](https://github.com/UrsacheMihai/kodikas-kodipursuit) și copiază folderul `ftc-lib` în proiectul tău, lângă `TeamCode`.

### Spune-i lui Gradle despre el

Adaugă la sfârșitul fișierului `settings.gradle`:

```settings.gradle
include ':ftc-lib'
```

În `TeamCode/build.gradle`, folosește folderul în locul bibliotecii descărcate:

```TeamCode/build.gradle
dependencies {
    implementation project(':ftc-lib')
}
```

### Sincronizează

Apasă **Sync Project with Gradle Files**.
:::

:::note
Biblioteca se numește **Kodikas Pursuit Reimagined**. Folderul ei se numește `ftc-lib`, iar pachetele Java încep cu `org.kodikas.ftclib`. Toate trei înseamnă același lucru.
:::

## Mai departe

Calculatorul este gata. Continuă cu [primul tău OpMode](first-opmode).
