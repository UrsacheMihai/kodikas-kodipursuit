# Lift și braț
> Clase gata făcute care merg la o înălțime sau la un unghi, rămân acolo și se opresc când ceva le stă în cale.

:::warn
`Lift` și `Arm` au fost testate doar cu mecanisme simulate, niciodată pe un robot adevărat. La primele rulări apelează `limitPower(0.3, 0.2)` și ține un deget pe STOP. Primul număr trebuie să fie mai mare decât puterea care susține greutatea, deci ia unul mai mare dacă a ta este 0.3 sau mai mult. Un braț care trece de verticală poate avea nevoie și de un al doilea număr mai mare.
:::

Lecția [Lifturi, brațe și PID](lesson-lift) explică cum funcționează un astfel de cod pe dinăuntru. Aici doar îl folosești.

## Creează un lift

Fă asta în `onInit()`. Liftul trebuie să fie **complet jos** în acel moment:

@code readylift

Toate numerele de aici sunt inventate. Pentru robotul tău ai nevoie de:

| Număr | Cum îl afli |
|---|---|
| pași de encoder pentru un metru | ridică-l cu exact 0.50 m și împarte schimbarea encoderului la 0.50 |
| cea mai înaltă țintă | măsoar-o, apoi scade 2 cm |
| puterea care susține greutatea | vezi [Reglează-l](#regleaza-l) |

Dacă ai două motoare, scrie-le pe amândouă la final. Primesc aceeași putere, deci inversează unul cu `REVERSE` dacă este montat invers.

Apelează `lift.stop()` în `onStop()`.

## Mișcă-l din butoane

@code readybuttons

`moveTo` se termină când liftul a ajuns sau când a trecut timpul. Fără comandă, apelează `lift.goTo(0.45)` o dată pentru fiecare mișcare.

## Într-un Auto

După limita de timp, Auto-ul merge mai departe, chiar și cu liftul blocat. Întreabă `isThere()` înainte să dai drumul la ceva:

@code readyauto

## Creează un braț

Unghiurile sunt în radiani, iar `Math.toRadians` transformă gradele. 0 este orizontal, iar în sus este pozitiv:

@code readyarm

La unghiul cel mai mic, brațul trebuie să stea pe opritorul lui, pentru că acolo motoarele se odihnesc. Puterea care îl susține depinde de unghi: cea mai mare când este orizontal, zero când arată drept în sus.

## Reglează-l

Reglează cu cea mai grea încărcătură pe care o va căra.

:::steps
### Verifică direcțiile
Oprește motoarele și ridică-l cu mâna în timp ce arăți `getPosition()` pe Driver Station. Numărul trebuie să crească. Dacă scade, scrie pașii ca număr negativ. Puterea pozitivă trebuie să-l ridice. Dacă nu, schimbă direcția motorului. Asta inversează și encoderul, deci verifică numărul din nou.

### Găsește puterea care îl susține
Pune primul și al treilea număr din PID pe 0 și mărește puterea de menținere cu câte 0.01. Apelează `goTo` pentru un loc de la mijloc și ajută-l cu mâna să ajungă acolo. Cu puterea potrivită nici nu coboară, nici nu urcă. Un braț ține-l orizontal pentru asta.

### Mărește primul număr
Dublează-l până când mecanismul trece puțin de țintă. Apoi ia aproximativ două treimi din acea valoare.

### Mărește al treilea număr
Mărește-l cu pași mici până când nu mai trece de țintă. Dacă motorul bâzâie, dă înapoi.
:::

`PidController.setGains` schimbă numerele în timp ce rulează OpMode-ul.

## Când se oprește singur

Motoarele se opresc când împing tare 0.4 s și nimic nu se mișcă în direcția bună. O împingere slabă care nu ajunge la țintă are 1.5 s. Atunci `isJammed()` este true. Caută:

- ceva care îi stă în cale
- un cablu de encoder slăbit
- un encoder care numără invers
- o încărcătură prea grea

Următorul `goTo` încearcă din nou, dar motoarele se odihnesc mai întâi cel puțin o secundă.

## Când nu pornește de jos

În TeleOp, liftul poate fi încă sus după Auto. Spune-i unde este cu `setPosition`. Dacă ai un senzor de atingere jos, apelează `lift.setPosition(0.0)` de fiecare dată când senzorul este apăsat.

## Doar PID-ul

Folosește `PidController` pentru orice altceva care trebuie să ajungă la o valoare:

@code readypid

- Primul număr este puterea pentru fiecare unitate care lipsește. Celor mai multe mecanisme le ajung acesta și al treilea.
- Al doilea număr adaugă putere cât timp rămâne o eroare. Al patrulea îl limitează.
- Al treilea număr frânează. Folosește viteza măsurată, deci o țintă nouă nu smucește motorul.

Pentru orientarea robotului folosește `HeadingController`, care știe că 359° și 1° sunt vecine.
