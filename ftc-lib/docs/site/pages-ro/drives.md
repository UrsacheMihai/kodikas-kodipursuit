# Șasiu mecanum, X și H
> Trei tipuri de șasiu care pot merge lateral, gata de folosit. Urmărirea traseelor merge cu toate.

În lecția [Fă robotul să meargă](lesson-drive) scrii singur șasiul, ca să vezi cum funcționează. `HolonomicDrive` face același lucru într-un singur rând și cunoaște încă două tipuri de șasiu.

## Pe care îl ai?

| Șasiu | Roți | Bine de știut |
|---|---|---|
| Mecanum | patru roți cu role înclinate | alegerea obișnuită; lateral merge mai încet decât înainte |
| Șasiu X | patru roți omni în colțuri, fiecare rotită cu 45° | aceeași viteză înainte și lateral |
| Șasiu H | roți omni în stânga și în dreapta, încă una de-a curmezișul la mijloc | lateral depinde de o singură roată |

Un [șasiu tank](tank) nu poate merge lateral. Are propria clasă și propriul mod de a urma un traseu. Un [șasiu swerve](swerve) poate și are și el propria clasă.

## Creează-l

@code drivekinds

Un șasiu H cu două motoare pe fiecare parte primește cinci motoare: stânga față, dreapta față, stânga spate, dreapta spate, mijloc.

Toate sunt un `Drive`. Dacă folosești clasele din lecții, scrie `Drive` în loc de `MecanumDrive` în `Robot` și în `FollowPath`, apoi creează șasiul tău în `Robot`. Restul rămâne la fel.

## Măsoară trei viteze

Numerele din exemplu sunt inventate. Măsoară-le pe ale tale cu bateria plină, pe podeaua reală a terenului și la putere maximă:

1. **Înainte:** mergi drept și citește viteza din odometrie când nu mai crește.
2. **Lateral:** fă același lucru spre stânga. Cu roți mecanum, numărul este mai mic. La un șasiu H lucrează aici numai roata din mijloc.
3. **Rotire:** rotește robotul pe loc și citește viteza de rotire în rad/s.

Fără odometrie, filmează robotul. Metri împărțiți la secunde ajung pentru început, dar nu socoti partea în care accelerează.

:::note
Dacă `Robot` limitează salturile de putere, ca în lecție, robotul are nevoie de un moment până la viteza maximă. Lasă-i destul loc.
:::

## Roata din mijloc a șasiului H

Când robotul se rotește, o roată din mijloc care nu este exact în punctul de rotire este târâtă lateral. Biblioteca o lasă să se învârtă odată cu mișcarea, dacă îi spui unde se află: măsoară de la punctul în jurul căruia se rotește robotul până la roată, în metri. În față este pozitiv, în spate este negativ.

Dacă robotul alunecă lateral când se rotește, verifică întâi acest număr și semnul lui.

## Verifică direcțiile

Pune robotul pe suporturi și dă-i câte o viteză mică, pe rând:

| `setSpeeds` | Mecanum și șasiu X | Șasiu H |
|---|---|---|
| înainte | toate cele patru roți se învârt înainte | stânga și dreapta se învârt înainte, mijlocul stă |
| stânga | dreapta față și stânga spate se învârt înainte, celelalte două înapoi | se învârte numai roata din mijloc, care ar împinge robotul la stânga |
| rotire la stânga | partea dreaptă înainte, partea stângă înapoi | la fel, iar roata din mijloc se învârte dacă nu este în punctul de rotire |

Dacă o roată se învârte invers, schimbă-i direcția din `FORWARD` în `REVERSE`, sau invers.

## Mai mult decât puterea maximă

Dacă mergi repede înainte, lateral și te rotești în același timp, poți cere mai mult decât poate un motor. Atunci toate roțile sunt încetinite împreună. Robotul merge mai încet, dar își păstrează direcția.

Dacă o viteză nu este un număr, de exemplu pentru că un senzor s-a defectat, robotul se oprește.

## Lasă encoderele să ajute

Un motor este mereu puțin mai slab decât celelalte, așa că robotul se abate într-o parte. Dacă fiecare motor al șasiului are cablul de encoder conectat, șasiul poate corecta asta:

@code wheelspeeds

O roată prea lentă primește puțin mai multă putere, iar una prea rapidă puțin mai puțină. Funcționează și cu `TankDrive` și `SwerveDrive`. Este oprit până când îl pornești tu.

:::steps
### Găsește viteza encoderului

Mergi drept la putere maximă, ca atunci când ai măsurat viteza maximă, și afișează `readTicksPerSecond()` pentru fiecare `CachedMotor`. Notează numărul când nu mai crește. Roata din mijloc a unui șasiu H are nevoie de numărul ei: pentru ea mergi lateral, apoi dă câte un număr pentru fiecare motor.

### Verifică encoderele

Pune robotul pe suporți, pornește ajutorul și mergi încet înainte. `getWheelSpeed` trebuie să fie pozitiv pentru fiecare roată și aproape la fel. Exact 0 înseamnă că un cablu este desprins. Roata din mijloc a unui șasiu H o verifici mergând încet la stânga, pentru că stă pe loc când mergi înainte.

### Crește încet factorul

Începe cu 0.3. Dacă roțile tremură, micșorează-l.
:::

- **Rămâne mic:** ajutorul schimbă o putere cu cel mult 0,25, așa că un encoder greșit nu poate prelua controlul robotului. O roată al cărei encoder arată exact 0 primește puterea ei normală.
- **La viteză maximă** o roată puternică o așteaptă pe cea slabă. Robotul este puțin mai lent, dar merge mai drept.
- **Schimbarea direcției este mai blândă:** dacă motoarele tale folosesc un `PowerBudgeter`, acesta știe acum cât de repede se învârt roțile și limitează curentul.
- **Folosește `RUN_WITHOUT_ENCODER`.** Cu `RUN_USING_ENCODER` corectează și hubul, iar cele două se încurcă reciproc.
- **Folosești `LynxHubManager`?** Pentru motoarele de pe Expansion Hub, apelează `ensureExpansionCacheFresh` în fiecare buclă, înainte să ruleze schedulerul. Altfel șasiul vede numere vechi.

:::note
Acest ajutor a fost testat doar cu motoare simulate. Nu înlocuiește odometria: o roată care patinează se învârte în continuare.
:::
