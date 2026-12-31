# Testează fără robot
> Cele mai multe greșeli se pot găsi pe calculator în câteva secunde. Așa robotul rămâne liber pentru ce poate arăta numai el.

Totul în afară de pachetul `hardware` este Java simplu. Și clasele pentru motoare și servouri merg fără dispozitiv: dă-le `null` în loc de motor și țin minte puterea pe care ar fi trimis-o.

## Un prim test

@code pctest

Pune-l în `TeamCode/src/test/java/org/firstinspires/ftc/teamcode`. Apasă săgeata verde de lângă clasă sau rulează toate testele:

```PowerShell
.\gradlew.bat testDebugUnitTest
```

## Parcurge un traseu întreg pe calculator

Follower-ul are nevoie doar de o poziție și o viteză. Câteva linii pot juca rolul robotului:

@code follow O simulare simplă

`driveRobot` ține locul celor câteva linii ale tale care mută `pose` cu `wanted` înmulțit cu `dt`. La final, verifică dacă `pose` este unde ar trebui să se termine traseul.

## Rulează un OpMode întreg

Un test poate apăsa singur butoanele unui OpMode. Fiecare apel este un pas din meci:

| Apel | Pe robot înseamnă |
|---|---|
| `initialize()` | INIT |
| `tickInitLoop()` | o buclă cât timp se așteaptă START |
| `startMatch()` | START |
| `tickLoop(0.02)` | o buclă de 20 ms |
| `stopMatch()` | STOP |

Motoarele și senzorii OpMode-ului pot fi falși și poți chiar să îi strici. Pagina [Motoare și senzori falși](fakes) are un test întreg de copiat.

## Ce nu poate arăta un test

:::note
Un robot simulat are roți perfecte, fără frecare și fără întârzieri. Un test dovedește că programul face ce ai vrut tu. Vitezele, toleranțele și țintirea trebuie măsurate tot pe robotul real.
:::

## Mai departe

Acum știi să conduci robotul, să urmezi un traseu și să testezi. Lecțiile următoare merg mai în adânc: [cum funcționează codul pe dinăuntru](lesson-inside), [lifturi și brațe](lesson-lift), [Auto-uri mai mari](lesson-auto) și [găsirea greșelilor](lesson-bugs).
