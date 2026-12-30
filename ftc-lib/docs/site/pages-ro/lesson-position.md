# Află unde este robotul
> Două roți mici pe podea și un giroscop îi spun robotului poziția pe teren, de multe ori pe secundă.

Lecția folosește goBILDA Pinpoint, un mic calculator care citește două roți de odometrie și propriul giroscop.

## Subsistemul de odometrie

@code odometry

Ce se întâmplă în `readSensors`:

1. Pinpoint raportează poziția și viteza față de locul în care a fost resetat.
2. `fieldToRobotInto` transformă viteza în viteza robotului: cât merge înainte și cât la stânga lui.
3. `PoseEstimator` verifică citirea, respinge salturile imposibile și dă poziția pe teren.

`startAt` îi spune estimatorului unde stă robotul pe teren. Apeleaz-o în `onStart()`.

După INIT, Pinpoint își măsoară giroscopul o clipă. Ține robotul nemișcat și așteaptă cam o secundă înainte să apeși START. `isReady()` rămâne false până când termină, iar Auto-ul din lecția următoare așteaptă asta.

:::warn
Numerele din `setOffsets` sunt un exemplu. Primul arată cât de departe la stânga de mijloc este roata care măsoară înainte, al doilea cât de departe în fața mijlocului este roata care măsoară lateral, ambele în milimetri. La dreapta și în spate sunt negative.
:::

## Verifică manual

Pornește `DriveTeleOp`, lasă manetele în pace și împinge robotul. `Position` de pe Driver Station arată x și y în metri și orientarea în grade.

| Împinge robotul | Ar trebui să vezi |
|---|---|
| 1 m înainte | x crește cu aproximativ 1.0 |
| 1 m la stânga lui | y crește cu aproximativ 1.0 |
| rotește-l la stânga cu 90° | orientarea crește cu aproximativ 90 |
| rotește-l o dată complet pe loc | x și y revin aproape la aceleași numere |

Dacă un număr merge în sens greșit, schimbă acea roată din `FORWARD` în `REVERSED`. Dacă rotirea pe loc mișcă poziția în cerc, offset-urile sunt greșite. [Calibrarea](calibration) arată cum se măsoară.

## Mai departe

Robotul poate merge și știe unde este. Atât îi trebuie ca să [urmeze un traseu](lesson-path).
