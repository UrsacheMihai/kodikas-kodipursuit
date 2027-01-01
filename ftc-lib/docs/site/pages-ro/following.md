# Cum este urmat un traseu
> Nu ai nevoie de această pagină ca să folosești trasee. Citește-o când le reglezi sau când vrei să-i explici robotul unui arbitru.

În fiecare buclă, `PursuitFollower` răspunde la patru întrebări.

:::steps
### Unde sunt pe traseu?

Caută punctul curbei cel mai apropiat de robot. `ArcLengthTable` știe câți metri sunt înainte și după fiecare punct, deci știe și cât mai este de mers. `GaussLegendre` măsoară aceste lungimi.

### Încotro să merg?

`GuidedVectorField` combină două direcții: de-a lungul traseului și înapoi spre traseu. Aproape de traseu, robotul merge de-a lungul lui. Departe, se îndreaptă aproape drept spre el.

Direcția este `along − k · e · side`, adusă la lungimea 1. `e` este distanța față de traseu, iar `k` este `kGvf`.

### Cât de repede am voie să merg?

`VelocityEnvelope` ia cea mai mică dintre aceste viteze:

| Limită | Viteză |
|---|---|
| maximul tău | `maxVelMPerS` |
| frânarea la timp înainte de final | √(vitezăFinală² + 2 · frânare · distanța rămasă) |
| curba chiar de aici | √(limita laterală ÷ cât de strânsă este curba) |
| aceeași curbă, dacă robotul privește de-a lungul traseului | 80% din limita vitezei de rotire ÷ cât de strânsă este curba |
| fiecare curbă din față | viteza din curbă, plus cât se mai poate frâna până la ea |

De aceea robotul încetinește înainte de curbă, nu în ea. Și accelerarea este limitată.

### Încotro să privesc?

`HeadingController` calculează viteza de rotire din eroarea de orientare și din cât de repede se schimbă însăși orientarea dorită.
:::

## Aproape de final

Pe ultimii 16 cm (`terminalCaptureRadiusM`) preia controlul alt regulator. Acesta țintește direct punctul final, nu curba. Traseul este terminat când poziția, orientarea și viteza sunt toate în toleranță timp de `settleDwellSec`.

Dacă robotul stă puțin în afara toleranței timp de 1.25 s, follower-ul acceptă, până la de 2.5 ori toleranța de poziție când stă pe loc. Mai departe de atât, continuă să încerce. De aceea un Auto are nevoie de o [limită de timp](lesson-path#pune-mereu-o-limita-de-timp).

## Curbele

| Clasă | Ce este |
|---|---|
| `BezierCurve` | ce poate face orice curbă |
| `CubicBezier` | patru puncte de control, folosită și pentru linii drepte |
| `QuinticBezier` | șase puncte de control, făcută din două puncte și două direcții |
| `KodiPathSegment` | o curbă cu orientarea, limitele și comenzile ei |
| `KodiPathChain` | toate segmentele împreună |

## Folosește părțile separat

Poți folosi fiecare parte fără follower, de exemplu ca să desenezi un traseu sau să verifici o viteză:

@code curves
