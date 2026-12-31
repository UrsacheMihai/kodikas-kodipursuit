# Construiește trasee
> Un traseu este un lanț de linii și curbe. Tu spui unde să meargă, iar biblioteca calculează viteza.

## Încearcă

Trage de punctele rotunde ca să le muți. Trage de pătrate ca să schimbi direcția în care robotul pleacă sau ajunge. Fă dublu clic pe teren ca să adaugi un punct.

@demo path

## Codul

@code path

Fiecare apel `with…` schimbă segmentul adăugat chiar înainte. `withConstraints` se aplică și tuturor segmentelor de după.

## Segmente

| Metodă | Formă |
|---|---|
| `lineTo(end)` | o linie dreaptă |
| `hermiteQuinticTo(end, startDirection, endDirection)` | o curbă lină. Direcțiile mai lungi fac curbe mai largi. |
| `cubicTo(p1, p2, end)` | o curbă cu punctele tale de control |
| `quinticTo(p1, p2, p3, p4, end)` | la fel, cu mai multe puncte |

:::note
Ai grijă ca un segment să înceapă în direcția în care se termină cel dinainte. La un colț ascuțit robotul trebuie să încetinească aproape până la oprire.
:::

## Încotro privește robotul

Un robot mecanum poate privi în altă parte decât merge.

| Metodă | Robotul |
|---|---|
| `withHeadingTangent()` | privește de-a lungul traseului. Aceasta este varianta implicită. |
| `withBackwardsHeading()` | merge cu spatele de-a lungul traseului |
| `withConstantHeading(h)` | păstrează o singură orientare |
| `withLinearHeading(end)` | se rotește uniform de-a lungul segmentului |
| `withTargetLock(point)` | privește tot timpul spre un punct de pe teren |

Un [șasiu tank](tank) le poate face numai pe primele două.

## Viteza între segmente

Fără `withEndVelocity`, fiecare segment se termină cu o oprire. Când robotul trebuie să treacă fără oprire, dă-i segmentului o viteză de final, de exemplu `withEndVelocity(1.0)`. Dacă este prea mare pentru curba următoare, biblioteca o micșorează.

## Cealaltă alianță

`mirrorForAlliance` construiește același traseu pentru cealaltă parte. Pentru roșu întoarce traseul neschimbat. Regula potrivită depinde de cum este construit terenul din acel sezon:

@demo mirror

| Regulă | (x, y, orientare) devine, pe un teren de lungime L |
|---|---|
| `DIAGONAL_TRANSPOSE` | (y, x, 90° − orientare) |
| `LATERAL_X_MIRROR` | (x, L − y, −orientare) |
| `ROTATIONAL_180` | (L − x, L − y, orientare + 180°) |

:::warn
Dacă traseul începe la un x sau y negativ, biblioteca presupune că originea terenului este în centru și folosește 0 pentru L.
:::

## Limite

- Un traseu are cel mult 16 segmente. Încă unul se oprește cu `A path takes at most 16 segments`.
- Un segment are cel mult 8 comenzi `onProgress` și 8 comenzi `onDistanceRemaining`.
- Construiește traseele în `onInit()`, pentru că atunci se face toată matematica lentă.
