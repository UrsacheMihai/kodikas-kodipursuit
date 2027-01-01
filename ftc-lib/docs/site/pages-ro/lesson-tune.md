# Reglează urmărirea traseului
> Schimbă câte o valoare pe rând, în această ordine. Valorile implicite sunt un punct de plecare și nu au fost măsurate pe robotul tău.

Toate valorile sunt în `PathConstraints`. Dă-i traseului propria copie cu `withConstraints`.

## Înainte să reglezi

Reglajul nu poate repara măsurători greșite. Verifică întâi acestea:

- Împinge robotul 2 m cu mâna. Poziția trebuie să fie corectă la aproximativ 1 cm.
- Rotește-l de zece ori pe loc cu mâna. Orientarea trebuie să fie corectă la aproximativ 1°.
- `MAX_SPEED` din codul șasiului se potrivește cu viteza maximă reală.
- Bateria este plină.

:::steps
### Întâi limitele de viteză

Mergi în linie dreaptă aproximativ 2 m.

| Valoare | Implicit | Schimb-o când |
|---|---|---|
| `maxVelMPerS` | 1.85 | Începe cu aproximativ jumătate din viteza maximă. Crește-o abia la final. |
| `maxAccelMPerS2` | 2.65 | Roțile patinează la pornire: micșoreaz-o. |
| `maxDecelMPerS2` | 2.85 | Robotul alunecă dincolo de final: micșoreaz-o. |

### Apoi curbele

Parcurge un traseu cu o curbă.

| Valoare | Implicit | Schimb-o când |
|---|---|---|
| `maxLateralAccelMPerS2` | 2.40 | Robotul alunecă spre exterior în curbă: micșoreaz-o. |
| `kGvf` | 2.50 | Revine prea încet pe traseu: mărește-o. Se leagănă dintr-o parte în alta: micșoreaz-o. |
| `kCentripetal` | 0.28 | Merge mereu puțin în exteriorul curbei: mărește-o puțin. |

### Apoi orientarea

| Valoare | Implicit | Schimb-o când |
|---|---|---|
| `kPHeading` | 4.20 | Orientarea rămâne în urmă: mărește-o. Robotul oscilează: micșoreaz-o. |
| `kDHeading` | 0.22 | Trece peste orientarea dorită: mărește-o puțin. |
| `maxOmegaRadPerSec` | 5.2 | Se rotește mai repede decât este sigur sau nu poate urma curbele strânse când privește de-a lungul traseului: micșoreaz-o. |

### La urmă, sfârșitul traseului

Aproape de final, un al doilea regulator preia controlul și ține robotul pe punct.

| Valoare | Implicit | Schimb-o când |
|---|---|---|
| `positionToleranceM` | 0.032 | Ai nevoie de mai multă precizie: micșoreaz-o. Durează prea mult până termină: mărește-o. |
| `headingToleranceRad` | 0.0384 | La fel, pentru orientare. Valoarea implicită înseamnă 2.2°. |
| `kPTerminalPosX`, `kPTerminalPosY` | 4.45, 4.00 | Se oprește prea devreme: mărește-le. Tremură la final: micșorează-le. |
| `settleDwellSec` | 0.065 | Trebuie să stea nemișcat mai mult înainte ca traseul să se termine: mărește-o. |
:::

## Vezi ce crede follower-ul

Arată aceste valori pe Driver Station cât timp reglezi:

| Metodă | Îți spune |
|---|---|
| `PursuitFollower.getLastSignedCrossTrackError` | câți metri este lângă traseu, pozitiv când robotul este la stânga lui |
| `PursuitFollower.getLastHeadingErrorRad` | cât de mare este eroarea de orientare, în radiani |
| `PursuitFollower.getCommandedSpeedMPerS` | viteza pe care o vrea |
| `PursuitFollower.getCurrentT` | unde se află pe segmentul curent, de la 0 la 1 |

Ca să înțelegi de ce contează aceste valori, citește [cum este urmat un traseu](following).
