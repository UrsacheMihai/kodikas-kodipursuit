# Auto-uri mai mari și stări
> Două cicluri, un ceas și un plan pentru când ceva merge prost. Robotul decide în timp ce rulează.

## Un mecanism cu stări

Un intake face mereu exact unul din patru lucruri. Dă-i fiecăruia un nume:

| Stare | Motorul | Trece mai departe când |
|---|---|---|
| `OFF` | stă pe loc | cineva apelează `collect()` |
| `COLLECTING` | trage înăuntru | senzorul vede o piesă |
| `HOLDING` | ține ușor | cineva apelează `release()` |
| `RELEASING` | împinge afară | au trecut 0.5 s |

@code intake

Butoanele doar cer, iar starea decide. `collect()` nu face nimic cât timp intake-ul este plin, deci un pilot nu poate strica nimic dacă apasă în momentul nepotrivit. Fără stări ai nevoie de multe variabile adevărat/fals, precum `isFull` și `isReleasing`, iar mai devreme sau mai târziu două dintre ele se contrazic.

Desenează stările ca cercuri și schimbările ca săgeți înainte să scrii cod. Dacă lipsește o săgeată pe hârtie, lipsește și în cod.

## Stare sau comandă?

| Folosește | Pentru |
|---|---|
| stări într-un subsistem | ce face un singur mecanism chiar acum |
| comenzi | ordinea lucrurilor, de multe ori cu mai multe mecanisme |

## Decide în timpul rulării

O secvență (`sequence`) este fixată când o construiești în `onInit()`. Comanda aceasta pune o întrebare în momentul în care pornește, apoi rulează una din alte două:

@code choose

Are nevoie de mecanismele ambelor comenzi, pentru că nimeni nu știe răspunsul dinainte.

## Tot Auto-ul

Duce prima piesă, face cel mult două cicluri și parchează. Folosește `Robot`, `FollowPath` și `WaitSeconds` din [lecțiile anterioare](lesson-path) și `Lift` din [ultima](lesson-lift).

@code cycles

Citește-l de la mijloc: `wholeAuto` este planul, în șase linii. Tot ce urmează doar explică cuvintele folosite acolo.

## Patru reguli care salvează un Auto

- **Fiecare mișcare are o limită de timp.** Un robot blocat renunță după 4 s, iar un lift după 2 s.
- **Un traseu pornește doar de unde începe.** După o ciocnire, robotul este în altă parte. Atunci `onlyAt` sare peste drum, ca robotul să nu taie terenul de-a curmezișul.
- **Întreabă de timp înainte de un ciclu, nu în timpul lui.** O jumătate de ciclu nu aduce puncte și lasă robotul departe. Măsoară cât durează un ciclu cu parcare și adaugă o secundă.
- **O limită în jurul tuturor.** `race`, cel din exterior, oprește totul la 29.5 s, orice s-ar întâmpla.

## Ambele alianțe

Scrie Auto-ul pentru o alianță și [oglindește punctele](paths#cealalta-alianta) pentru cealaltă. Nu copia fișierul, altfel vei repara fiecare greșeală de două ori.

## Testează-l înainte să-l rulezi

Rulează-l [pe calculator](lesson-test#ruleaza-un-opmode-intreg) în trei situații diferite: totul merge, ceva blochează drumul și este deja târziu. Exact asta face testul acestei lecții. Pe teren începe cu un singur ciclu, la jumătate din viteză.

## Încearcă singur

1. Pune un `Intake` în ciclu: `collect()` înainte de drum, apoi așteaptă până este `HOLDING` sau a trecut 1 s.
2. Dacă după asta intake-ul este gol, sari peste drumul înapoi la țintă. De ce comandă ai nevoie?
3. Arată numele pasului curent pe Driver Station cu un `Commands.runOnce` înaintea fiecăruia.
