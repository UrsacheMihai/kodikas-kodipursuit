# Șasiu swerve
> Fiecare roată se orientează în direcția în care trebuie să se învârtă. Rapid în orice direcție, dar cu de două ori mai multe motoare și servouri de îngrijit.

:::warn
`SwerveDrive` a fost testat doar cu roboți simulați, niciodată pe unul real. Fă verificările de pe această pagină cu robotul pe suporturi, înainte să atingă podeaua.
:::

## De ce ai nevoie

Pentru fiecare roată:

- un motor care o învârte
- un servo sau un motor care o orientează și se poate roti fără capăt
- un senzor care știe încotro este îndreptată roata

`ServoSteering` se potrivește cu un servo continuu și un senzor analogic. Senzorul trebuie să facă exact o rotație când roata face o rotație și să își știe unghiul și după ce oprești și pornești robotul.

Un servo obișnuit, care ajunge doar la o parte dintr-o rotație, nu merge aici.

## Creează șasiul

@code swerve

Toate numerele de aici sunt inventate. Pentru robotul tău ai nevoie de:

| Număr | Cum îl afli |
|---|---|
| viteza maximă, aici 1,6 m/s | mergi drept la putere maximă, cu bateria plină, și citește viteza din odometrie |
| locul fiecărei roți | măsoară de la punctul în jurul căruia se rotește robotul: metri în față, apoi metri la stânga |
| unghiul pentru înainte al fiecărei roți | vezi mai jos |

În `Robot` și `FollowPath` din lecții, scrie `Drive` în loc de `MecanumDrive`. TeleOp-ul și [lecția despre trasee](lesson-path) merg atunci și cu acest șasiu.

## Pregătește roțile

Pune robotul pe suporturi. Fă asta pentru câte o roată, pe rând:

1. **Direcția servoului.** Dă-i servoului o putere pozitivă mică. Văzută de sus, roata trebuie să se rotească la stânga, invers acelor de ceasornic. Dacă se rotește la dreapta, apelează `setDirection(DcMotorSimple.Direction.REVERSE)` pe servo.
2. **Direcția senzorului.** Rotește roata cu mâna la stânga și afișează `readAngleRad()` pe Driver Station. Numărul trebuie să crească. Sare o dată de la 3,14 la −3,14, iar asta este în regulă. Dacă scade, scrie `true` în loc de `false` în `ServoSteering`.
3. **Unghiul pentru înainte.** Scrie 0 ca unghi pentru înainte. Îndreaptă roata drept în față, astfel încât o putere pozitivă a motorului să împingă robotul înainte. Citește `readAngleRad()` și scrie numărul în codul tău.
4. **Verifică.** Pornește din nou. O roată îndreptată înainte trebuie să arate acum 0.

:::warn
Dacă servoul și senzorul nu sunt de acord unde este stânga și unde este dreapta, roata se rotește fără oprire imediat ce pleci. Apasă STOP și repetă pașii 1 și 2.
:::

## Reglează orientarea

Ultimele două numere din `SwerveModule` decid cum se orientează o roată:

| Număr | Mărește-l când | Micșorează-l când |
|---|---|---|
| factorul de orientare, începe cu 0,5 | roata se orientează încet | oscilează în jurul țintei |
| puterea contra frecării, începe cu 0 | se oprește puțin înainte de țintă | tremură când stă |

Ca să găsești puterea contra frecării, crește încet de la 0 puterea unui servo. Ia puțin mai puțin decât puterea la care roata începe să se rotească.

## Ce face șasiul pentru tine

- **Rotiri scurte:** o roată se rotește cel mult cam un sfert de tură. Ca să meargă în sens opus, se învârte înapoi.
- **Mai puțină forță în timpul orientării:** o roată îndreptată greșit primește mai puțină putere, ca să nu împingă robotul într-o parte.
- **O singură direcție pentru toate:** când o roată ar avea nevoie de mai mult decât puterea maximă, toate sunt încetinite împreună.
- **Liniște când stă:** fără o viteză dorită, roțile rămân cum sunt îndreptate.
- **Roți la fel de rapide:** encoderele motoarelor pot ține toate roțile la fel de rapide, dacă [pornești asta](drives#lasa-encoderele-sa-ajute).
- **Un senzor pierdut:** dacă un senzor nu dă un număr, se oprește doar roata lui. Un cablu care iese dă de obicei 0 V, iar șasiul nu poate observa asta.

## Urmează un traseu

Folosește `PursuitFollower`, același ca pentru mecanum. [Construiește trasee](paths) arată toate felurile în care poate privi robotul în timp ce merge.

La început roțile pot fi îndreptate oriunde. Ele se orientează întâi, așa că robotul pleacă puțin mai târziu decât unul mecanum. În simularea noastră, robotul s-a oprit la cel mult 2 cm de punctul final.

## Orientează roțile cu un motor

Scrie o clasă mică, cu cele două metode din `SwerveSteering`:

@code steeringmotor

Aceasta numără de unde este îndreptată roata la `INIT`, așa că îndreaptă toate roțile înainte cu mâna înainte să apeși INIT. Motorul trebuie să rotească roata la stânga cu putere pozitivă, iar encoderul lui trebuie să numere atunci în sus.

## Ce nu este inclus

Modulele la care două motoare învârt și orientează împreună o roată (swerve diferențial) au nevoie de alte calcule.
