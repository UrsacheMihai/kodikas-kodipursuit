## ballistics.BallisticProfile

Arunci de la câteva distanțe cunoscute și notezi ce a funcționat. Această clasă păstrează tabelul și îți răspunde pentru orice distanță dintre ele: cât de sus să fie hood-ul, câtă putere să primească volanta și cât durează zborul.

- Desenează o curbă lină prin rândurile tale. Între două rânduri răspunsul rămâne mereu între cele două valori ale lor, așa că nu inventează niciodată un unghi ciudat pentru hood.
- Mai departe de ultimul rând folosește ultimul rând. Mai aproape de primul rând păstrează hood-ul și puterea din acel rând și scurtează proporțional timpul de zbor.
- Hood-ul nu iese niciodată din limitele lui, de la 0.05 la 0.95, decât dacă apelezi `setHoodSafetyClamps`. Asta protejează angrenajele la capete.
- Volanta se învârte încet cât timp robotul este gol (`setWarmIdlePower`) și accelerează când merge mecanismul de preluare sau când este o piesă de joc înăuntru.

`createDefault` îți dă un tabel inventat ca să încerci lucrurile. Înlocuiește-l cu al tău înainte să arunci spre ceva.

## ballistics.ShotSolution

Un formular gol pe care `SotmSolver` îl completează. Creează unul în `onInit()` și trimite-l pe același în fiecare buclă.

| Citește asta | Ca să |
|---|---|
| `turretServoNormalized`, `hoodPitchNormalized`, `flywheelPower` | miști mecanismele |
| `headingAssistOmegaRadPerSec` | ajuți turela rotind robotul |
| `isReadyToFire`, `aimErrorRad` | decizi dacă să arunci |
| `inRearBlindSpot`, `stowed` | vezi de ce turela nu țintește |
| `virtualTargetX`, `virtualTargetY` | desenezi unde țintește de fapt algoritmul |

„Ținta virtuală” este punctul de lângă ținta reală care compensează mișcarea robotului.

## ballistics.SotmSolver

O minge aruncată dintr-o mașină în mers păstrează viteza mașinii. O aruncare face la fel. Această clasă calculează unde să țintești ca aruncarea să ajungă totuși la țintă.

**Ce face în fiecare buclă**

1. Netezește viteza robotului, dacă ai pornit asta.
2. Calculează unde va fi turela în momentul în care pleacă aruncarea (`setFeederLatencySec`).
3. Mută ținta în sens opus mișcării robotului: viteză × timp de zbor. O distanță nouă înseamnă un timp de zbor nou, așa că repetă asta până când nu se mai schimbă nimic.
4. Transformă asta într-un unghi al turelei, luat înainte cu timpul de care are nevoie servoul (`setServoPhaseLagSec`).
5. Ține turela în limitele ei și îi cere robotului să se rotească atunci când turela ajunge aproape de capăt.
6. Spune dacă țintirea este destul de bună.

**Setări de potrivit la robotul tău**

| Setare | De unde vine numărul |
|---|---|
| `setTurretPivotOffset`, `setGearReduction` | modelul CAD |
| `setCenterPwm`, `setBacklashHalfAngleRad` | `TurretAimCalibrator` |
| `setServoPhaseLagSec`, `setProfile` | `DynamicSotmCalibrator` și tabelul tău de aruncări |
| `setAngularLimitsDeg` | cât de mult se poate roti turela înainte să atingă ceva |

„SOTM” vine din engleză și înseamnă aruncare din mers.

## calibration.CameraExtrinsicSolver

Pentru o cameră pusă pe un servo care o înclină. Găsește unde stă lentila pe robot și ce poziție a servoului dă fiecare înclinare.

**Ai nevoie** de un tag într-un loc cunoscut în fața robotului, de o ruletă și de un robot care nu se mișcă.

1. Mută servoul în cel puțin 3 poziții. Tag-ul trebuie să rămână în imagine.
2. În fiecare poziție, înregistrează ce raportează camera. Folosește `recordObservation` pentru distanțe sau `recordCameraSpaceObservation` pentru valorile brute ale camerei.
3. Apelează `solve` și verifică `valid`.

@code tiltcamera

Dacă nu este valid, înclinarea nu a urmat servoul într-o linie dreaptă. De obicei un șurub este slăbit sau camera nu se oprise încă din mișcare.

Dacă lentila este departe de axul servoului, folosește `KinematicArcCameraSolver`. Acesta îți spune și cu `aprilTagPitchReached` și `floorPitchReached` dacă servoul chiar poate ajunge la înclinarea cerută.

## calibration.CameraMountSolver

Pentru o cameră fixă, care nu se mișcă. Îi găsește poziția, înclinarea și unghiul lateral, și observă și când toate tag-urile sunt mutate sau când camera măsoară greșit distanțele.

**Ai nevoie** de cel puțin 6 observări ale tag-urilor din locuri diferite și de un robot care își știe poziția.

1. Pune robotul într-un loc cunoscut de unde vede tag-uri.
2. Apelează `record` o dată pentru fiecare tag din imagine.
3. Repetă din alte locuri. Privește aceleași tag-uri **din ambele părți**, altfel algoritmul nu poate deosebi o poziție greșită a camerei de niște tag-uri mutate.
4. Apelează `solve` pornind de la măsurătorile tale cu rigla și verifică `solved`.

@code fixedcamera

`rmsDirectionRad` este eroarea tipică care rămâne. Compar-o cu cât de exact trebuie să țintești.

## calibration.DeadWheelSpinCalibrator

Calea rapidă de a afla cum sunt montate roțile de odometrie. Are trei teste separate:

| Test | Tu faci | Primești |
|---|---|---|
| `detectPolarity` | împingi robotul 20 cm înainte și 20 cm la stânga | dacă o roată de odometrie numără invers |
| `recordSpinSample`, `solveSpinRegression` | rotești robotul pe loc | cât de departe este fiecare roată de odometrie de punctul de rotire |
| `recordStaticImuSample`, `evaluateStaticImuAudit` | lași robotul nemișcat 10 s | dacă giroscopul are derivă sau tremură |

Apelează `setMillimeters(true)` când trimiți milimetri și `false` pentru metri.

@code spin

Ideea rotirii: o roată de odometrie aflată departe de mijloc se rostogolește mult într-o rotire, iar una aproape de mijloc abia se mișcă. Distanța parcursă ÷ unghiul rotit este offset-ul.

Dacă `regressionPassed` este false, robotul a alunecat în timp ce se rotea. Folosește `DriftCompensatedSpinSolver`.

## calibration.DriftCompensatedSpinSolver

Găsește offset-urile roților de odometrie la fel ca `DeadWheelSpinCalibrator`, dar funcționează și când robotul se deplasează puțin în timp ce se rotește. Roboții pe dale de spumă alunecă mereu puțin.

Mai întâi ține cont de o alunecare lentă, apoi compară o rotire la stânga cu o rotire la dreapta. Tot ce împinge robotul în același fel în ambele rotiri se anulează.

1. Rotește-l cel puțin 2.5 ture la stânga. Apelează `recordTick` în fiecare buclă.
2. Apelează `latchCurrentAsCcw`, apoi `reset`.
3. Rotește-l la fel la dreapta și apelează `latchCurrentAsCw`.
4. Apelează `solveBidirectional` și verifică `passed`.

@code bothspins

Rezultatul este față de punctul în jurul căruia se rotește robotul. Acela nu este exact mijlocul lui, așa că mergi mai departe cu `OriginReconciliationSolver`.

## calibration.DynamicSotmCalibrator

Află de ce ratează aruncările când robotul se mișcă, deși intră când stă pe loc. Are nevoie de aruncări, o ruletă și răbdare.

| Test | Tu faci | Afli |
|---|---|---|
| 1: `recordStrafeShot` | arunci în timp ce mergi lateral, în ambele direcții | timpul real de zbor |
| 2: `recordRadialShot` | arunci în timp ce mergi spre țintă și departe de ea | dacă hood-ul este prea lent sau aerul încetinește aruncarea |
| 3: `recordSpinShot` | arunci în timp ce te rotești, în ambele sensuri, la două viteze sau mai multe | cât întârzie turela și jocul din angrenajele ei |

@code movingshots

Testul 2 are nevoie de cel puțin 4 aruncări.

`record…` întoarce false pentru o aruncare care nu poate fi folosită, de exemplu pentru că robotul încă accelera. Repetă acea aruncare.

Fă testele în această ordine și numai după ce aruncările de pe loc ajung unde trebuie.

## calibration.ImuYawScalarCalibrator

Verifică senzorul care măsoară rotirea. Dacă numără cu 1 % prea puțin, robotul greșește cu mai mult de 3° după o rotire completă.

| Test | Tu faci | Este bine dacă |
|---|---|---|
| Pe loc | nimic, timp de 10 s sau mai mult | `staticAuditPassed` |
| Balansare | ții robotul pe loc și îl înclini înainte și înapoi cu 5° | `rockTestPassed` |
| Rotire | îl rotești cel puțin 3 ture întregi la stânga, apoi la dreapta | `scalarPassed` |

@code gyro

Folosește `combinedScalar` ca nouă scară a senzorului. Clasa ține cont de scara care era activă în timpul testului, adică primul ei număr.

Un tag poate număra turele pentru tine: `recordHeadingSample` și `recordOpticalTxSample` observă de fiecare dată când trece prin mijlocul imaginii. După fiecare sens apelează `latchOpticalAsCcw` sau `latchOpticalAsCw`, iar înainte să rotești în celălalt sens apelează `resetOpticalCrossings`. La final apelează `solveFromLatchedOptical`.

## calibration.KinematicArcCameraSolver

Pentru o cameră a cărei lentilă nu stă pe axul servoului. Când servoul se rotește, lentila se mișcă pe un arc, așa că poziția camerei se schimbă odată cu înclinarea. Această clasă găsește balamaua și calculează poziția lentilei pentru fiecare unghi.

1. Apelează `configure` cu o poziție sigură a servoului și distanța lentilei din modelul tău CAD.
2. Înregistrează același tag în 3 poziții ale servoului sau mai multe.
3. Apelează `solve` cu cele două înclinări dorite și limitele sigure ale servoului.

@code hingecamera

Dacă îi trimiți `true` lui `configure` și o înclini pe 35° sau mai mult, găsește și distanța lentilei.

`tagSizeScaleRatio` trebuie să fie aproape de 1. Dacă diferă cu mai mult de 4 %, camerei i s-a dat o mărime greșită a tag-ului.

## calibration.OdometryScaleAndSkewSolver

Află câte unități de encoder fac un milimetru **pe dalele tale**. Numărul din fișa tehnică este pentru o podea tare.

1. Împinge robotul cu mâna înainte și apoi la stânga, cel puțin 12 cm. Așa găsești roțile de odometrie care numără invers și cablurile inversate.
2. Fă robotul să alunece de-a lungul peretelui terenului cel puțin 30 cm; cu cât mai mult, cu atât mai bine. Măsoară drumul cu o ruletă.
3. Du-te dus **și** întors, înainte și lateral. Asta înseamnă patru treceri.
4. Apelează `solve` și verifică `passed`.

@code scale

| `faultCode` | Ce să faci |
|---|---|
| `INSUFFICIENT_TRAVEL` | împinge mai departe |
| `SWAPPED_POD_CABLES` | schimbă cele două cabluri între ele |
| `EXCESSIVE_CROSS_AXIS_LEAKAGE` | împinge mai drept sau verifică dacă o roată de odometrie este slăbită |
| `HEADING_EXCURSION_EXCEEDED` | ține robotul lipit drept de perete |
| `PUSH_TEST_MISSING` | fă pasul 1 mai întâi, în ambele direcții |
| `INSUFFICIENT_WALL_RUNS` | lipsește o direcție |
| `BIDIRECTIONAL_ASYMMETRY_EXCEEDED` | dus și întors nu dau la fel: o roată de odometrie patinează sau arcul ei este slab |
| `EXCESSIVE_SKEW_ANGLE` | o roată de odometrie este montată strâmb. Îndreapt-o. |

## calibration.OriginReconciliationSolver

Un robot nu se rotește exact în jurul mijlocului lui, pentru că o parte este mai grea. Testele de rotire măsoară față de punctul de rotire, dar pozițiile tale de start sunt măsurate față de mijloc. Această clasă calculează diferența.

**Cu un colț (metoda A)**

1. Împinge robotul într-un colț al terenului și stabilește odometria la poziția reală a mijlocului lui. Apelează `reset` cu această primă orientare.
2. Rotește-l cu 90°, împinge-l înapoi în colț și înregistrează. Fă asta de trei ori, ca să ai și celelalte trei orientări. Cu mai puține opriri rotite rezultatul nu trece.
3. Întoarce-te la prima orientare și înregistrează cu `isClosureReturn` pus pe true. Asta verifică faptul că odometria nu a patinat între timp.

@code middle

**Cu o cameră (metoda B)**

Rotește robotul în fața tag-urilor cu 60° sau mai mult. Înregistrează cel puțin 8 probe cu `recordFiducialSpinSample` și apelează `solveFiducialCircleFit`.

Apoi dă `yFwdGeomMm` și `xStrGeomMm` odometriei.

## calibration.TurretAimCalibrator

Găsește ce poziție a servoului îndreaptă turela drept înainte, cât de mult se rotește la fiecare pas al servoului și cât joc au angrenajele.

1. Pune un semn pe perete la o distanță cunoscută.
2. Rotește robotul la o orientare cunoscută și țintește turela spre semn cu mâna, folosind un laser sau camera.
3. Înregistrează orientarea, poziția servoului și distanța. Trimite 1 dacă turela a venit din dreapta și -1 dacă a venit din stânga.
4. Repetă la alte orientări, din ambele părți.
5. Apelează `solve` și verifică `valid`.

@code turret

Cu cel puțin 6 observații și semne la distanțe diferite (la peste 20 cm distanță între ele) găsește și unde este punctul de rotire al turelei. Altfel stabilește-l din modelul CAD cu `setFixedTurretOffsetXMeters` și `setFixedTurretOffsetYMeters`. Dacă jocul este mai mare de 1.5°, rezultatul este refuzat. Strânge mai întâi angrenajele.

## command.Command

O comandă este o singură sarcină cu început, mijloc și sfârșit: „ridică brațul”, „urmează acest traseu”, „așteaptă jumătate de secundă”.

@code command

Tu scrii patru metode mici, iar `KodiScheduler` le apelează la momentul potrivit. `requirementsMask` spune de ce mecanisme are nevoie sarcina. Două sarcini care au nevoie de același mecanism nu pot rula niciodată împreună.

`end` rulează în orice caz, și atunci când altceva întrerupe comanda. Pune acolo „oprește motorul”.

## command.Commands

Piese gata făcute, ca să scrii rar o `Command` întreagă de la zero. Pune-le una în alta ca niște cutii: o secvență poate conține o cursă, care conține altă secvență.

@code groups

Toate sunt create o singură dată în `onInit()`. Rularea lor nu face alocări de memorie.

## command.KodiOpMode

Există două clase cu acest nume:

| Clasă | Folosește-o pentru |
|---|---|
| `hardware.KodiOpMode` | OpMode-uri reale pe robot |
| `command.KodiOpMode` | același ciclu de viață pe calculator, pentru teste |

Aceasta nu știe nimic despre FTC SDK. Cea pentru robot are una din acestea înăuntru și o lasă să facă treaba, așa că un test trece prin aceiași pași ca robotul: `initialize`, `startMatch`, `tickLoop` și `stopMatch`.

## command.KodiScheduler

Dirijorul. Îl apelezi o dată pe buclă și face totul în aceeași ordine de fiecare dată:

1. cere valori noi de la huburi
2. fiecare subsistem își citește senzorii
3. se verifică butoanele, rulează comenzile și fiecare subsistem face calculele
4. se verifică bateria, apoi fiecare subsistem trimite valorile la motoarele lui

Ordinea contează. Toate deciziile dintr-o buclă folosesc aceleași valori ale senzorilor, iar niciun motor nu se mișcă înainte ca toate deciziile să fie luate.

Ține cel mult 16 subsisteme, 32 de comenzi active și 32 de trigger-uri. `cancelAll` oprește toate comenzile, iar `reset` uită și subsistemele și trigger-urile.

Într-un OpMode îl obții cu `getScheduler()`.

## command.Subsystem

Un singur mecanism al robotului, de exemplu șasiul sau brațul.

@code subsystem

Regula: **numai subsistemul își atinge motoarele**. Comenzile îi spun subsistemului ce vor, iar subsistemul decide cum să facă asta. Când un motor face ceva ciudat, ai un singur loc unde să cauți.

Fiecare subsistem are propriul număr de la 0 la 15 (`subsystemId`). `requirementMask` transformă acel număr în forma pe care o folosesc comenzile.

## command.Trigger

Urmărește un buton sau o condiție și pornește comenzi când aceasta se schimbă.

@code trigger

Ține minte ce a făcut butonul în bucla anterioară. Așa deosebește „tocmai apăsat” de „încă ținut apăsat” și o apăsare scurtă de una lungă. O apăsare scurtă se numără când îi dai drumul, pentru că abia atunci este clar că a fost scurtă.

## drive.Drive

Cele două lucruri pe care le poate face orice șasiu: primește viteza dorită cu `setSpeeds` și se oprește cu `stop`. Scrie-ți comenzile folosind `Drive` și vor merge pe orice robot, indiferent ce roți are.

@code drivekinds

Este și un `Subsystem`, așa că înregistrează-l în scheduler ca pe orice alt mecanism.

## drive.HolonomicDrive

Transformă o viteză dorită a robotului în puterea fiecărei roți, pentru șasiurile care pot merge lateral.

| Șasiu | Creează-l cu |
|---|---|
| roți mecanum | `mecanum` |
| patru roți omni în colțuri | `xDrive` |
| roți omni în stânga și în dreapta și una de-a curmezișul | `hDrive` |

@code drivekinds

Are nevoie de trei viteze maxime pe care le măsori tu: înainte, lateral și de rotire. Atunci mărimile roților și rapoartele de transmisie nu mai contează. Când o roată ar avea nevoie de mai mult decât puterea maximă, toate sunt încetinite împreună, ca direcția să rămână corectă.

Pagina [Șasiu mecanum, X și H](drives) arată cum să măsori vitezele și să verifici roțile. Cu `correctWheelSpeeds`, encoderele motoarelor țin toate roțile la fel de rapide.

## drive.SwerveDrive

Calculează pentru fiecare roată încotro trebuie să fie îndreptată și cât de repede trebuie să se învârtă, pornind de la o singură viteză dorită a robotului.

@code swerve

Are nevoie de locul fiecărei roți și de o viteză măsurată. Două roți sunt de ajuns, patru sunt varianta obișnuită. O roată nu se rotește niciodată cu mult mai mult de un sfert de tură, pentru că se poate învârti și înapoi. Când o roată ar avea nevoie de mai mult decât puterea maximă, toate sunt încetinite împreună.

A fost testat doar în simulare. Pagina [Șasiu swerve](swerve) arată cum să pregătești roțile una câte una înainte de prima rulare.

## drive.SwerveModule

Descrie o roată a unui `SwerveDrive`. O creezi o singură dată și i-o dai șasiului, care face restul.

@code swerve

Locul se măsoară de la punctul în jurul căruia se rotește robotul: metri în față, apoi metri la stânga. Ultimele două numere reglează orientarea: puterea pentru fiecare radian care lipsește și puțină putere în plus contra frecării.

`getAngleRad` îți spune încotro a fost îndreptată roata în ultima buclă. Afișeaz-o pe Driver Station cât timp [pregătești roțile](swerve#pregateste-rotile).

## drive.SwerveSteering

Cele două lucruri pe care trebuie să le facă o orientare pentru `SwerveDrive`: să spună încotro este îndreptată roata și să o rotească. Pentru un servo continuu cu un senzor analogic, `ServoSteering` este gata de folosit. Pentru un motor, scrie o clasă mică:

@code steeringmotor

Stânga este întotdeauna pozitivă, atât pentru unghi, cât și pentru putere. Dacă cele două nu sunt de acord, roata se rotește fără oprire.

## drive.TankDrive

Conduce un robot cu roți sau șenile în stânga și în dreapta. Toate motoarele de pe o parte fac mereu același lucru.

@code tankdrive

Are nevoie de două viteze pe care le măsori tu: înainte și de rotire. Cererea de a merge lateral este ignorată. Când o parte ar avea nevoie de mai mult decât puterea maximă, ambele sunt încetinite împreună, ca robotul să rămână pe aceeași curbă.

Pagina [Șasiu tank](tank) arată cum să verifici roțile și să urmezi un traseu.

## hardware.CachedMotor

Trimiterea unei puteri la un motor durează, chiar și când este aceeași putere ca înainte. Această clasă o trimite doar când s-a schimbat ceva.

Stă între codul tău și motor:

1. `setTargetPower` doar ține minte ce vrei.
2. `flush` aplică limita de baterie de la `PowerBudgeter` și limitarea salturilor de putere, apoi trimite puterea dacă s-a schimbat cu 0.002 sau mai mult.

Oprirea nu este întârziată niciodată: o schimbare la zero se trimite imediat. Dacă hubul raportează o eroare, următorul `flush` încearcă din nou.

@code subsystem

Pentru un motor de șasiu, apelează și `setMeasuredWheelSpeedMPerS`. Asta lasă biblioteca să limiteze curentul când robotul își schimbă direcția la viteză maximă. Șasiurile gata făcute fac asta pentru tine după `correctWheelSpeeds`.

## hardware.CachedServo

Un servo cu limite de siguranță.

@code servo

| Nevoie | Folosește |
|---|---|
| nu trebuie să împingă în capăt | cele două limite sau `setEndpointLimits` |
| se rotește în sens greșit | `setReversed` |
| este montat puțin strâmb | `setNeutralTrimOffsetPwm` |
| „pe jumătate deschis”, indiferent de limite | `setScaledPosition(0.5)` |
| nu trebuie să sară la început | `beginSoftStart` cu poziția în care se află probabil |

Un servo obișnuit nu poate spune unde se află. Prima mișcare este lentă doar dacă îi spui lui `beginSoftStart` poziția corectă de pornire.

`getTimeSinceLastMoveSeconds` îți spune cu cât timp în urmă a fost trimisă ultima comandă, ceea ce te ajută să știi dacă servoul a ajuns.

## hardware.KodiOpMode

Baza tuturor OpMode-urilor tale. Tu completezi părțile de care ai nevoie:

| Metodă | Când rulează |
|---|---|
| `onInit()` | o dată, după INIT. Creează totul aici. |
| `onInitLoop()` | iar și iar, până la START |
| `onStart()` | o dată, după START |
| `onLoop(dtSeconds)` | în fiecare buclă, înainte de scheduler |
| `onStop()` | o dată, la final, și după o eroare |

@code opmode

Este un `LinearOpMode` obișnuit din FTC SDK, așa că `gamepad1`, `gamepad2`, `hardwareMap` și `telemetry` sunt acolo ca de obicei.

Nu scrii tu însuți o buclă. `dtSeconds` este timpul de la ultima buclă și stă mereu între 0.0001 și 0.10 s, ca o singură buclă lentă să nu facă robotul să sară.

Pentru un cronometru de meci, adună în schimb `getLastElapsedSeconds()`. Întoarce timpul real al buclei, și atunci când a fost mai lung de 0.10 s.

`getTelemetryCompact()` scrie pe Driver Station fără să încetinească bucla.

## hardware.LynxHubManager

Să ceri unui hub un singur encoder durează cam la fel de mult ca să le ceri pe toate. Această clasă cere o dată pe buclă și păstrează răspunsurile.

@code opmode

Control Hub este citit în fiecare buclă. Expansion Hub stă pe un cablu mai lent, așa că este citit doar când ai nevoie de el: apelează `ensureExpansionCacheFresh` înainte să citești un senzor de pe el și folosește senzorul doar dacă întoarce true. `setAlwaysClearExpansionHub(true)` este mai simplu și puțin mai lent.

Măsoară și bateria la fiecare 20 ms. `getLatestBatteryVoltage` este netezită, iar `isVoltageHealthy` este false când ultima măsurătoare a eșuat.

Pentru teste, `setSimulatedBatteryVoltage` simulează orice baterie vrei.

## hardware.MotorShutdown

O singură linie pentru `onStop()`. Dacă un motor dă o eroare când se oprește, o listă obișnuită de `setPower(0)` s-ar opri acolo și ar lăsa restul motoarelor să meargă. Această metodă încearcă fiecare motor, apoi le mai încearcă o dată pe cele eșuate și abia după aceea raportează eroarea.

@code subsystem

Trimite-i **fiecare** motor al robotului.

## hardware.PowerBudgeter

Când multe motoare trag deodată, tensiunea bateriei scade. Dacă scade prea mult, hubul repornește în mijlocul meciului. Această clasă scade acest risc luând putere mai întâi de la motoarele cel mai puțin importante.

@code battery

| Baterie | Ce se întâmplă |
|---|---|
| peste 10.6 V | totul primește cât cere |
| de la 10.6 V în jos până la 9.6 V | șasiul și motoarele ajutătoare primesc tot mai puțin |
| sub 9.6 V | motoarele ajutătoare se opresc până când bateria ajunge înapoi la 10.2 V |

Motoarele de punctare primesc **mai multă** putere pe măsură ce tensiunea scade, astfel încât aruncările să rămână la fel.

`setThresholds` schimbă cele trei tensiuni. `setDrivetrainVoltageNormalizationEnabled(true)` face robotul să meargă la fel cu o baterie plină și cu una descărcată.

## hardware.TelemetryCompact

Scrierea de text pe Driver Station este surprinzător de lentă și creează multe obiecte inutile în memorie. Această clasă trimite doar de zece ori pe secundă și își refolosește memoria.

@code telemetry

O poți apela în fiecare buclă. Dacă nu este încă timpul să trimită, sare peste treabă. Are loc pentru 32 de rânduri cu numere. Merg și mai multe rânduri, dar fiecare creează obiecte inutile în memorie.

Folosește `addDouble`, `addInt`, `addBoolean` și `addPose2d`. `addNumber` primește un format, de exemplu `%.2f`. `addData` primește orice, dar transformarea numerelor în obiecte creează obiecte inutile în memorie.

## hardware.ServoSteering

Orientarea pentru o roată a unui șasiu swerve: un servo continuu o rotește, iar un senzor analogic știe încotro este îndreptată.

@code swerve

Senzorul trebuie să facă exact o rotație când roata face o rotație. Îi spui clasei două lucruri pe care le afli pe robotul tău: dacă senzorul numără invers și ce arată când roata este îndreptată înainte.

Schimbările mici ale puterii nu sunt trimise, dar o oprire este trimisă mereu. Pagina [Șasiu swerve](swerve#pregateste-rotile) te trece prin pregătire pas cu pas.

## hardware.FakeRobot

Începutul oricărui test cu dispozitive false. Ține harta hardware și ceasul.

@code fakeopmode

`run` rulează bucla ta, iar `step` lasă timpul să treacă fără programul tău. Pagina [Motoare și senzori falși](fakes) explică totul.

## hardware.FakeMotor

Un motor cu encoder care există doar într-un test. `device()` este ce vede programul tău, iar tot restul este adevărul.

@code fakefault

| Ai nevoie de | Apel |
|---|---|
| un lift sau un braț | `setWeight`, `setStops` |
| o volantă | `setSpeedUpSeconds` |
| un defect | `setEncoderLoose`, `setDead`, `setPowerWiresSwapped`, `setBlocked`, `setBlockedAbove` |
| să îl rotești cu mâna | `moveTo` |
| ce s-a întâmplat cu adevărat | `getTicks`, `getSpeed`, `getPower` |

Toate pozițiile sunt în tickuri de encoder. Pagina [Motoare și senzori falși](fakes) arată un test întreg.

## hardware.FakeServo

Un servo care există doar într-un test. Se mișcă atât de repede cât spui tu, iar `getPosition` este locul unde se află cu adevărat. Programul de pe robot nu ar putea ști asta niciodată.

@code fakesensor

## hardware.FakeDistanceSensor

Un senzor de distanță care există doar într-un test. `setMeters` pune ceva în fața lui, iar `setUnplugged` îi scoate cablul.

@code fakesensor

## logging.DataLog

Telemetria dispare când se termină meciul. Această clasă păstrează valorile alese de tine, de 20 de ori pe secundă, și le scrie într-un tabel pe care îl poate deschide orice program de calcul tabelar.

@code datalog

Totul rămâne în memorie cât timp rulează robotul, ca bucla să nu fie încetinită de fișiere. `save` scrie fișierul în fundal după STOP. Dacă dosarul nu poate fi folosit, robotul nu observă, iar `getSaveProblem` spune de ce.

Pagina [Înregistrează o rulare](logging) arată cum să iei fișierele de pe robot.

## pursuit.ArcLengthTable

O curbă se calculează cu un număr `t` de la 0 la 1. Dar `t = 0.5` nu este jumătate din drum în metri. Acest tabel face legătura între cele două.

@code curves

| Întrebare | Metodă |
|---|---|
| Cât de lungă este curba? | `totalLength` |
| Câți metri au fost parcurși la `t`? | `sAtT` |
| Care `t` corespunde acestui număr de metri? | `tAtS` |
| Cât de strânsă este curba acolo? | `curvatureAtS` |
| Care punct de pe curbă este cel mai aproape de mine? | `project`, sau `projectGlobal` dacă nu știi de unde să începi |

`project` pornește de la ultimul răspuns și este rapid. `projectGlobal` verifică toată curba și este sigur după un salt.

## pursuit.BezierCurve

La ce poate răspunde orice curbă: unde se află un punct, în ce direcție merge curba acolo și cât de strâns se îndoaie. Curba este descrisă prin puncte de control: începe la primul, se termină la ultimul și este trasă spre cele din mijloc.

@code cubic

`evalInto`, `deriv1Into` și `deriv2Into` dau punctul, prima lui derivată (direcția și viteza de-a lungul lui `t`) și a doua lui derivată (cum se schimbă acestea). `unitTangentInto` este direcția cu lungimea 1, iar `unitNormalLeftInto` arată la stânga ei.

De obicei construiești trasee cu `KodiPathChain` și nu atingi niciodată o curbă direct.

## pursuit.CubicBezier

O curbă cu patru puncte de control: începutul, două care o trag, sfârșitul. Pleacă spre al doilea punct și ajunge dinspre al treilea.

@code cubic

`fromLine` face o linie dreaptă. Într-un traseu, folosește `lineTo` și `cubicTo`.

Dacă două curbe se întâlnesc, preferă `QuinticBezier`. Poate potrivi și îndoirea în locul unde se unesc, ca robotul să nu smucească.

## pursuit.GuidedVectorField

Decide încotro să meargă robotul când nu este exact pe traseu. Gândește-te la săgeți desenate pe tot terenul: aproape de traseu arată de-a lungul lui, departe arată înapoi spre el.

@code curves

Cât de tare se întorc săgețile înapoi este stabilit de `PathConstraints.kGvf`. Dacă este prea mic, robotul revine leneș; dacă este prea mare, se leagănă dintr-o parte în alta.

După `computeInto`, `getLastSignedCrossTrackError` spune cât de departe pe lângă traseu este robotul. Plus înseamnă la stânga lui.

## pursuit.HeadingController

Calculează cât de repede să se rotească robotul ca să privească unde trebuie. Adună două părți: rotirea de care are nevoie traseul însuși și o corecție pentru eroarea rămasă.

| Mod | Robotul privește |
|---|---|
| `TANGENT` | de-a lungul traseului |
| `BACKWARDS` | invers față de traseu, așa că robotul merge cu spatele |
| `CONSTANT` | mereu în aceeași direcție |
| `INTERPOLATED` | de la o orientare la alta, uniform pe parcursul traseului |
| `TARGET_LOCK` | spre un punct de pe teren |

@code heading

Urmăritorul îl apelează pentru tine. Cele două numere de reglat sunt `PathConstraints.kPHeading` și `PathConstraints.kDHeading`.

## pursuit.KodiPathChain

Un traseu întreg. Îl construiești o singură dată, în `onInit()`, din linii și curbe.

@code path

`build` face toată matematica lentă, cum ar fi măsurarea lungimilor și calculul locului unde trebuie să frâneze. Urmărirea traseului după aceea este rapidă.

`mirrorForAlliance` îți dă același traseu pentru cealaltă parte a terenului.

## pursuit.KodiPathSegment

O linie sau o curbă dintr-un traseu, împreună cu tot ce ține de ea: încotro privește robotul, limitele, viteza de la final și comenzile care pornesc pe drum.

@code segments

În mod normal le stabilești cu metodele `with…` și `on…` ale constructorului de traseu. `resetTriggers` lasă evenimentele să ruleze din nou, iar urmăritorul o apelează când pornește un traseu.

## pursuit.PursuitFollower

Conduce robotul pe un traseu. Dă-i poziția și viteza în fiecare buclă, iar el răspunde cu viteza cu care trebuie să meargă robotul.

@code follow

1. `start(path)` o singură dată.
2. `update` în fiecare buclă. Trimite răspunsul la roți.
3. Când `isFinished` este true, oprește roțile.

Se uită unde **este** robotul, nu la un ceas. Dacă cineva împinge robotul, el continuă de acolo și nu încearcă să prindă din urmă un plan.

La un segment cu viteză de final trece mai departe când ajunge la cel mult `setFlyByRadiusMeters` de capăt. La orice alt segment se oprește, corectează și așteaptă până se liniștește totul.

Dacă termină prea târziu, citește [cum funcționează finalul](following#aproape-de-final).

## pursuit.PathConstraints

Toate numerele care decid cum este parcurs un traseu. Valorile pe care le găsești aici sunt un punct de pornire, nu un adevăr fix. Schimbă-le cu ajutorul [lecției de reglaj](lesson-tune).

| Grup | Valori |
|---|---|
| Cât de repede | `maxVelMPerS`, `maxAccelMPerS2`, `maxDecelMPerS2`, `maxLateralAccelMPerS2`, `maxOmegaRadPerSec` |
| Cât de tare rămâne pe traseu | `kGvf`, `kCentripetal` |
| Cât de tare se rotește | `kPHeading`, `kDHeading` |
| Cum corectează la final | `terminalCaptureRadiusM` și toate numele cu `Terminal` |
| Când a terminat | `positionToleranceM`, `headingToleranceRad`, `settleVelocityMPerS`, `settleDwellSec` |
| Învingerea frecării | `minTranslationalSpeedMPerS`, `minTurnStictionOmegaRadPerSec`, `turnStictionBreakawayOmegaRadPerSec` |

În nume, `kP` reacționează la eroare, `kI` la o eroare care persistă, iar `kD` încetinește corecția ca să nu treacă dincolo de țintă.

Nu schimba `DEFAULT`. Copiază-l mai întâi: `new PathConstraints(PathConstraints.DEFAULT)`.

## pursuit.QuinticBezier

O curbă cu șase puncte de control. Cele două puncte în plus îi permit să potrivească direcția **și** îndoirea la ambele capete, așa că curbele se unesc fără smucituri.

@code curves

Rar pui șase puncte de mână. `fromWaypointsAutoC2` are nevoie doar de două puncte și două direcții. `fromHermite` te lasă să stabilești și îndoirea la capete.

Într-un traseu, folosește `hermiteQuinticTo`.

## pursuit.TankFollower

Face treaba lui `PursuitFollower` pentru un robot care nu poate merge lateral. Când este pe lângă traseu, virează înapoi ca o mașină. Când privește în direcția greșită, se rotește mai întâi pe loc. Când îl ține frecarea, puterea de rotire crește până când se mișcă.

@code followtank

| Vrei să | Apelează o dată |
|---|---|
| urmezi un traseu | `start` |
| te rotești pe loc | `startTurn` |

Apoi apelează `update` în fiecare buclă până când `isFinished` este true.

La final se oprește în dreptul punctului final. O distanță în lateral rămâne, iar `getDistanceToEndM` îți spune cât de mare este. `requireDrivable` găsește, înainte de meci, un traseu pe care un șasiu tank nu îl poate urma.

## pursuit.VelocityEnvelope

Calculează cât de repede are voie să meargă robotul în acest punct al traseului. Privește înainte ca un șofer: urmează o curbă peste o jumătate de metru, așa că începe să frânezi acum.

@code curves

Un robot care privește de-a lungul traseului trebuie să se și rotească atât de repede cât cere curba. Spune asta cu ultima valoare din varianta mai lungă a lui `computeTargetSpeed`. Clasele care urmează trasee o fac pentru tine.

Alege cea mai mică valoare dintre viteza ta maximă, viteza pentru această curbă, viteza din care încă poate frâna pentru orice curbă următoare și viteza din care încă se poate opri la final.

`enforceCrossSegmentBraking` face același lucru între segmente când se construiește un traseu. `computeCentripetalFeedforwardInto` dă o mică împingere spre interiorul curbei, pentru că roțile mecanum patinează spre exterior.

## localization.PoseEstimator

Răspunde la „unde sunt?”. Adună citirile odometriei și le respinge pe cele care nu pot fi adevărate.

@code pose

**În fiecare buclă** apelează `updateOdometry`. Dacă întoarce false, citirea a fost imposibilă și s-a folosit pentru o clipă ultima viteză bună.

**Protecție împotriva citirilor greșite**

| Problemă | Protecție |
|---|---|
| șoc electrostatic sau cablu slăbit | salturile mai mari decât `setMaxStepMetersPerTick` sau `setMaxHeadingStepRadPerTick` sunt respinse |
| o roată de odometrie sare peste marginea unei dale | schimbările de viteză peste `setMaxPodAccelMPerS2` sunt tăiate |
| o roată de odometrie este montată strâmb | `setPodSkewAnglesRad` o corectează |
| giroscopul derivă încet | `setGyroBiasRadPerSec` scade deriva |
| o ciocnire | `isImpactShockDetected` te anunță, ca să ai mai puțină încredere în poziție |

**Cu o cameră** `fuseVision` mută puțin poziția spre ce a văzut camera. `setVisionParameters` stabilește cât de mult. O diferență mare este respinsă, dacă nu permiți un salt cu `setVisionSnapParameters`.

După ce orientarea a fost pierdută, `isHeadingReanchorNeeded` este true până când o imagine de aproape cu două sau mai multe tag-uri o repară.

## localization.VisionMeasurement

Un răspuns de la cameră: o poziție, cât de veche este și cât de bună este probabil.

@code vision

Vechimea contează. Cât timp camera calcula, robotul a continuat să se miște. `PoseEstimator` ține minte ultimele sale poziții și compară imaginea cu locul unde era robotul **atunci**.

`tagCount` și `tagDistanceMeters` spun câtă încredere să ai în ea: două tag-uri aproape sunt mult mai bune decât unul departe. `mt1HeadingRad` este orientarea doar din imagine. Las-o deoparte dacă camera ta nu raportează una.

## math.ChassisSpeeds

Cum se mișcă robotul acum, sau cum ar trebui să se miște: `vx` înainte, `vy` la stânga, în metri pe secundă, și `omega` rotire spre stânga, în radiani pe secundă.

@code follow

Aceeași mișcare arată diferit văzută de pe robot și văzută de pe teren. `fieldToRobotInto` și `robotToFieldInto` fac trecerea între ele. Dacă robotul merge într-o direcție greșită imediat ce s-a rotit, lipsește una dintre acestea.

## math.GaussLegendre

Măsoară cât de lungă este o curbă. Nu există o formulă simplă pentru asta, așa că ia probe ale vitezei în câteva puncte alese cu grijă și le adună cu ponderi fixe. Cinci sau opt puncte dau un rezultat mult mai exact decât are nevoie un robot.

@code cubic

`integrateSpeed8` este ce folosește `ArcLengthTable`, iar `integrateSpeed5` este puțin mai rapidă și mai puțin exactă. `NODES` și `WEIGHTS` sunt numerele fixe ale acestei metode și nu trebuie schimbate.

## math.MathUtil

Ajutoare mici de care are nevoie fiecare program de robot.

| Nevoie | Metodă |
|---|---|
| să compari două orientări | `angleDiffRad` |
| să aduci un unghi înapoi între −180° și 180° | `wrapAngleRad` |
| să păstrezi o valoare între două limite | `clamp`, `clampInt` |
| să ignori o mișcare mică a manetei | `deadband` |
| control fin aproape de mijlocul manetei | `cubicCurve` |
| pornit/oprit fără pâlpâire | `schmittTrigger` |
| o curbă lină prin valorile unui tabel | `computeMonotonicCubicTangents`, apoi `interpolateMonotonicCubic` |
| o linie dreaptă prin măsurători | `olsLinearInto`, sau `olsSlopeThroughOrigin` dacă trebuie să treacă prin zero |
| cât de bine se potrivește acea linie | `olsR2ThroughOrigin` |
| trei ecuații cu trei necunoscute | `solve3x3Into` |

@code shaping

@code linefit

## math.Pose2d

Unde este robotul și încotro privește: `x` și `y` în metri, `heading` în radiani, plus este la stânga.

@code math

`transformLocalToFieldInto` răspunde la „unde pe teren este un punct aflat la 30 cm în fața mea?”, iar `transformFieldToLocalInto` răspunde invers. `headingErrorTo` dă cea mai scurtă rotire spre o orientare.

## math.Twist2d

O mișcare mică așa cum o simte robotul: atât înainte, atât la stânga, rotit cu atât.

@code twist

Dacă robotul se rotește în timp ce merge, el se mișcă pe un arc, nu pe o linie dreaptă. `expInto` adună mișcarea de-a lungul acelui arc. În fiecare buclă diferența este minusculă, dar pe parcursul unui meci se adună.

## math.Vec2d

Un punct pe teren, sau o săgeată cu o direcție și o lungime.

@code math

| Nevoie | Metodă |
|---|---|
| lungimea săgeții | `norm` |
| distanța dintre două puncte | `distanceTo` |
| direcția ca unghi | `angleRad` |
| aceeași direcție, lungime 1 | `normalizeInto` |
| rotită cu un unghi, sau cu 90° la stânga | `rotateInto`, `perpLeftInto` |
| să aduni, să scazi, să lungești | `addInto`, `subInto`, `scaleInto` |
| cât de mult arată două săgeți în aceeași direcție | `dot` |
| dacă cealaltă săgeată este la stânga (plus) sau la dreapta | `cross` |


## mechanism.Arm

Un braț care se rotește la un unghi și rămâne acolo. Știe că un braț este cel mai greu când este orizontal.

@code readyarm

Când îl creezi, trebuie să stea pe opritorul lui, la unghiul cel mai mic, și tot acolo se odihnește mai târziu. Tot ce poți face cu el, de exemplu `goTo` și `moveTo`, este explicat la `PositionMechanism`. Pagina [Lift și braț](mechanisms) arată cum afli numerele.

## mechanism.Lift

Un lift care merge la o înălțime și rămâne acolo.

@code readylift

Când îl creezi, trebuie să fie complet jos. Tot ce poți face cu el, de exemplu `goTo` și `moveTo`, este explicat la `PositionMechanism`. Pagina [Lift și braț](mechanisms) arată cum afli numerele.

## mechanism.PidController

Îi spune unui motor cât de tare să împingă, în funcție de distanța rămasă. Îl folosesc `Lift` și `Arm`, iar tu îl poți folosi pentru orice altceva care trebuie să ajungă la o valoare.

@code readypid

Dă-i fiecărui mecanism unul propriu, pentru că ține minte ultima valoare. Dacă nu l-ai apelat o vreme, apelează întâi `reset()`. Rezultatul poate fi mai mare decât 1, iar `CachedMotor` îl limitează.

## mechanism.PositionMechanism

Pe aceasta nu o creezi niciodată singur. Conține tot ce fac la fel `Lift` și `Arm`:

| Apelează | Ca să |
|---|---|
| `goTo` | meargă la o poziție și să rămână acolo |
| `moveTo` | obții același lucru ca o comandă cu limită de timp |
| `isThere`, `isJammed` | afli cum a mers |
| `limitPower`, `setTolerance` | îi schimbi limitele |
| `setPosition` | îi spui unde este de fapt |
| `stop` | oprești motoarele |

Un lift numără în metri, iar un braț în radiani.

@code readybuttons
