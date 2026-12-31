# Comenzi
> Sarcini mici pe care le combini în unele mai mari. Un Auto este o comandă mare făcută din unele mici.

## Viața unei comenzi

| Metodă | Când rulează |
|---|---|
| `init()` | o dată, când pornește comanda |
| `execute(dtSeconds)` | în fiecare buclă |
| `isFinished()` | după fiecare `execute`. Returnează true ca să termini. |
| `end(interrupted)` | o dată, la final. `interrupted` este true dacă altceva a oprit-o. |

O comandă numește subsistemele pe care le folosește în `requirementsMask()`. Combină mai multe cu `|`.

## Una după alta

@code compose

## Împreună, sau până termină prima

@code groups

## Blocuri de construcție

| Metodă | Ce face |
|---|---|
| `Commands.sequence` | rulează comenzile una după alta |
| `Commands.parallel` | le rulează împreună și se termină când s-au terminat toate |
| `Commands.race` | le rulează împreună și se termină când se termină prima |
| `Commands.waitUntil` | așteaptă până când o condiție este adevărată |
| `Commands.runOnce` | face ceva o singură dată |
| `Commands.run` | face ceva în fiecare buclă până este înlocuită |
| `Commands.idle` | nu face nimic și nu se termină niciodată |

## Când nu rulează altceva

O comandă implicită rulează ori de câte ori nicio altă comandă nu folosește subsistemul. Condusul din manete este exemplul obișnuit.

@code default

O comandă implicită trebuie să ceară propriul subsistem, altfel primești imediat o eroare.

## Reguli bune de știut

- O comandă nouă oprește orice comandă activă care are nevoie de același subsistem. Cea veche primește `end(true)`.
- Dacă pornești o comandă care rulează deja, nu se întâmplă nimic. O secvență sau un grup paralel încă rulează cât timp se încheie ultimul copil, deci acel copil nu poate porni grupul din nou.
- Creează comenzile în `onInit()` și refolosește-le. Nu le crea în buclă.
- Nu porni altă comandă din interiorul lui `end()`. Folosește o secvență.
- Comenzile care rulează împreună în `parallel` sau `race` nu au voie să ceară același subsistem. Primești o eroare când creezi grupul.

:::warn
Cel mult 32 de comenzi pot fi active în același timp. Scheduler-ul o ignoră pe următoarea fără nicio eroare. `KodiScheduler.isScheduled` îți spune dacă o comandă chiar a pornit.
:::
