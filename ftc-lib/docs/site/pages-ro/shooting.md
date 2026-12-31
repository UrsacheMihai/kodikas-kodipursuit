# Trage din mers
> `SotmSolver` îți spune unde să țintești cât timp robotul merge, astfel încât aruncarea să ajungă totuși la țintă.

O aruncare păstrează viteza robotului. Dacă mergi la stânga în timp ce tragi, și ea zboară spre stânga. Solver-ul țintește un punct de lângă țintă, ca să compenseze.

## Codul

@code shot

:::warn
Numerele din acest tabel sunt inventate. Un tabel este atât de bun cât sunt aruncările pe care le-ai măsurat cu robotul tău.
:::

## Fă-ți tabelul

1. Pune robotul la o distanță cunoscută, nemișcat, cu bateria plină.
2. Schimbă hood-ul până când intră mai multe aruncări la rând.
3. Notează distanța, poziția hood-ului, puterea volantei și timpul de zbor. Un film cu încetinitorul îți dă timpul.
4. Repetă de la cel mai apropiat până la cel mai îndepărtat loc din care tragi. Tabelul primește între 2 și 16 rânduri, cu distanțe crescătoare.

Între rânduri, `BallisticProfile` trasează o curbă lină.

Tabelul funcționează și pentru un lansator cu [topspin](spin): ce măsori include deja rotirea.

## Folosește răspunsul

| În `ShotSolution` | Ce faci cu el |
|---|---|
| `turretServoNormalized` | îl trimiți la servoul turelei |
| `hoodPitchNormalized` | îl trimiți la servoul hood-ului |
| `flywheelPower` | îl trimiți la volantă |
| `headingAssistOmegaRadPerSec` | rotești robotul cu această viteză când turela este aproape de limită |
| `isReadyToFire` | ținta este prinsă destul de bine |

Fără un unghi măsurat al turelei, `isReadyToFire` verifică unghiul pe care l-ai cerut, nu pe cel real.

## Când aruncările din mers ratează

Rezolvă întâi aruncările de pe loc. Apoi folosește `DynamicSotmCalibrator`, care deosebește un timp de zbor greșit de o turelă lentă.
