# Șasiu tank
> Două rânduri de roți, sau șenile, și nicio cale de a aluneca lateral. Are propria clasă de șasiu și propriul mod de a urma un traseu.

## Creează șasiul

Dă toate motoarele din stânga și toate motoarele din dreapta:

@code tankdrive

Cele două viteze de aici sunt inventate. Măsoară-le pe ale tale cu bateria plină și la putere maximă: mergi drept, apoi rotește robotul pe loc și citește ambele viteze din odometrie. Roțile care alunecă lateral încetinesc rotirea, așa că nu calcula viteza de rotire.

În [TeleOp-ul din lecție](lesson-drive#teleop-ul) poți folosi acest șasiu fără schimbări. Maneta la stânga pur și simplu nu face nimic.

## Verifică direcțiile

Pune robotul pe suporturi. Înainte trebuie să învârtă toate roțile înainte. Rotirea la stânga trebuie să învârtă partea dreaptă înainte și partea stângă înapoi. Dacă o roată se învârte invers, schimbă-i direcția din `FORWARD` în `REVERSE`, sau invers.

## Urmează un traseu

`PursuitFollower` corectează alunecând lateral, deci nu se potrivește aici. `TankFollower` virează înapoi spre traseu, ca o mașină. Această comandă îl folosește, împreună cu odometria din [lecție](lesson-position):

@code followtank

Traseele se construiesc [la fel](paths) ca pentru orice alt robot:

@code tankpath

## Încotro privește

Un șasiu tank are doar două variante pentru fiecare segment:

| Metodă | Robotul |
|---|---|
| `withHeadingTangent()` | merge înainte de-a lungul traseului. Aceasta este varianta implicită. |
| `withBackwardsHeading()` | merge cu spatele de-a lungul traseului |

Orice altă orientare oprește OpMode-ul cu un mesaj clar. `requireDrivable` din comandă are grijă să îl vezi în INIT și nu în meci.

Când traseul trece de la mers înainte la mers cu spatele, sau are un colț mai mare de 30°, robotul se oprește întâi acolo, chiar dacă ai pus o viteză de final.

## Rotește pe loc

@code tankturn

Se rotește pe drumul mai scurt. Ultima valoare spune cât de repede se poate roti, la început `PathConstraints.DEFAULT`. Folosește comanda după un traseu, ca să țintești sau să privești spre un perete.

## La ce să te aștepți

- **Privește greșit la început:** se rotește întâi pe loc. De la 60° în sus nu merge deloc.
- **Îl împinge cineva:** virează înapoi spre traseu, dacă a mai rămas destul traseu.
- **Se oprește lângă punct:** se oprește în dreptul punctului final și privește de-a lungul traseului. Distanța laterală rămâne. `getDistanceToEndM` îți spune cât de mare este.
- **Îl ține frecarea:** patru roți de cauciuc au nevoie de multă putere până încep să se rotească. Dacă robotul stă pe loc, puterea de rotire crește până când se mișcă. În cea mai grea simulare a noastră s-a oprit la mai puțin de 3,5° de țintă.
- **Îl blochează ceva:** la finalul unui traseu sau într-o rotire renunță după 1,25 secunde. La mijlocul traseului încearcă în continuare, așa că dă-i comenzii o limită de timp cu `Commands.race`, ca în [lecția despre trasee](lesson-path).

:::note
Fă ultimii 30 până la 50 cm ai traseului drepți. Astfel robotul are loc să revină pe traseu înainte să se oprească.
:::

## Reglează-l

Folosește [lecția de reglare](lesson-tune), cu aceste valori:

| Valoare | Mărește-o când | Micșoreaz-o când |
|---|---|---|
| `kGvf` | revine prea încet pe traseu | se leagănă dintr-o parte în alta |
| `kPHeading` | reacționează prea târziu la curbe | tremură în timp ce merge |
| `maxLateralAccelMPerS2` | curbele sunt prea lente | alunecă în curbe |
| `maxOmegaRadPerSec` | curbele strânse sunt prea lente, iar robotul chiar se poate roti mai repede | nu poate urma curbele strânse |
| `minTurnStictionOmegaRadPerSec` | durează prea mult până începe o rotire mică | se rotește prea mult. 0 oprește ajutorul contra frecării. |

Șasiul trebuie să știe viteza lui reală de rotire, vezi [Creează șasiul](#creeaza-sasiul). `maxOmegaRadPerSec` nu are voie să fie mai mare decât ea.

În [ghidul pentru mecanum](drives#lasa-encoderele-sa-ajute) afli cum pot encoderele motoarelor să țină ambele părți la fel de rapide.

Valorile pentru corecții laterale, de exemplu `kPTerminalPosY`, nu fac nimic la un șasiu tank.

:::note
Acest mod de a urma traseul a fost testat cu roboți simulați: motoare care reacționează târziu, roți care alunecă și împingeri din lateral. Începe încet cu robotul tău real, cu loc liber în jur și cu un deget pe STOP.
:::
