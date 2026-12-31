# Lifturi, brațe și PID
> Du un mecanism la o înălțime exactă, ține-l acolo și oprește-l automat când ceva îi stă în cale.

:::note
Lecția aceasta arată cum funcționează codul. Pentru robotul tău poți lua clasele gata făcute din [Lift și braț](mechanisms).
:::

## Încearcă întâi

Liftul trebuie să ajungă la linia întreruptă. Alege un caz, apoi mișcă cursoarele.

@demo lift

## Ce înseamnă literele

Eroarea este înălțimea dorită minus înălțimea reală. PID o transformă într-o putere pentru motor:

| Partea | Întreabă | Prea puțin | Prea mult |
|---|---|---|---|
| **P** | cât de departe sunt? | încet, se oprește prea devreme | se leagănă în jurul țintei |
| **I** | sunt de mult timp lângă țintă? | rămâne o eroare mică | se leagănă încet, trece peste țintă |
| **D** | cât de repede mă mișc? | trece peste țintă | tremură și bâzâie |

Pentru un lift există ceva mai bun decât I: puterea care îi susține exact greutatea. În cod este `HOLD_POWER`. Atunci P corectează doar ce a mai rămas. Cele mai multe lifturi și brațe din FTC merg bine fără I.

@code pid

Trei detalii pe care multe variante de pe internet le greșesc:

- D folosește viteza măsurată, nu schimbarea erorii. Altfel motorul smucește de fiecare dată când alegi o țintă nouă.
- `maxFromI` limitează partea I. Fără limită, ea crește cât timp liftul este blocat, iar apoi liftul țâșnește în sus.
- `dtSeconds` face parte din calcul, deci o buclă mai lentă nu schimbă la fel de mult comportamentul.

## Liftul

@code lift

- Apelează `goTo` o dată pentru fiecare mișcare, nu în fiecare buclă. Nu trece niciodată de `HIGHEST`.
- Dacă motorul împinge 0.4 s și nimic nu se mișcă, liftul se oprește singur. Încearcă din nou la următorul `goTo`. Același lucru se întâmplă când cablul encoderului este slăbit.
- Folosește `CRITICAL_BALLISTICS` pentru motorul lui. `robot.power` este protecția bateriei din `Robot`. Fără ea, prioritatea nu face nimic. Cu `AUXILIARY`, motorul se oprește când bateria slăbește, iar liftul ar coborî singur.

În `onInit()` îl creezi așa. Acolo encoderul pornește de la zero, deci liftul trebuie să fie **complet jos** înainte de INIT:

@code createlift În onInit

Apelează `lift.stop()` în `onStop()`.

## O comandă pentru el

@code liftto

Dacă altceva oprește comanda, liftul rămâne unde este. Un lift blocat nu ajunge niciodată, deci pune mereu o limită de timp: `Commands.race(new LiftTo(lift, 0.45), new WaitSeconds(2.0))`.

## Reglează-l

:::warn
Ține mâinile și părul departe de lift. Pentru primele rulări pune `MAX_UP` și `MAX_DOWN` pe 0.3 și ține un deget pe STOP. Cu atât de puțină putere, liftul nu observă încă dacă ceva îl blochează la urcare.
:::

:::steps
### Verifică direcția cu mâna
Pornește robotul, arată `lift.height()` pe Driver Station și împinge liftul în sus cu mâna. Numărul trebuie să crească. Dacă scade, schimbă direcția motorului.

### Măsoară TICKS_PER_METER
Ridică-l cu exact 0.50 m. Împarte schimbarea encoderului la 0.50.

### Găsește HOLD_POWER
Pune `kP` și `kD` pe 0 și ridică liftul cu mâna până la jumătate. Mărește `HOLD_POWER` cu câte 0.01 până când rămâne acolo și nici nu coboară, nici nu urcă.

### Mărește kP
Dublează-l până când liftul trece puțin peste țintă. Apoi ia aproximativ două treimi din acea valoare.

### Adaugă kD
Mărește-l cu pași mici până când nu mai trece peste țintă. Dacă motorul bâzâie, dă înapoi.
:::

Reglează cu cea mai grea încărcătură pe care o va căra liftul, apoi încearcă-l gol.

## Un braț este diferit

Un lift cântărește la fel la orice înălțime. Un braț care se rotește este cel mai greu de ținut când este orizontal și nu are nevoie de nimic când arată drept în sus. Exact asta face cosinusul:

@code armhold

0 trebuie să fie poziția orizontală, altfel puterea de menținere este greșită peste tot. Ca să transformi `Lift` într-un braț, folosește radiani și schimbă încă trei locuri:

- `goTo` limitează ținta la cel mai mic și cel mai mare unghi al brațului tău. Cel mai mic poate fi sub 0.
- Motorul are voie să se odihnească doar la unghiul cel mai mic, nu la 0. La 0 brațul este orizontal și are nevoie de cea mai multă putere.
- Verificarea de blocaj compară cu `levelPower * Math.cos(angle)` în loc de `HOLD_POWER`.

## Încearcă singur

1. Dă-i liftului trei înălțimi pe trei butoane, cu câte un `LiftTo` pentru fiecare.
2. Scrie un test în care ceva blochează liftul la 10 cm. Se oprește motorul?
3. Înregistrează `wantedHeight` și `height` într-un [jurnal](logging) și privește-le pe același grafic.
