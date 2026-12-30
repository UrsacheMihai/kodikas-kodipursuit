# Cum funcționează Kodi Pursuit
> Cinci idei. Cu ele, restul documentației este ușor de urmărit.

## O singură buclă, mereu în aceeași ordine

Robotul face totul într-o buclă, de multe ori pe secundă. `KodiScheduler` rulează de fiecare dată aceiași șase pași. Parcurge-i:

@demo loop

Pentru că ordinea nu se schimbă niciodată, fiecare comandă vede citiri proaspete de la senzori, iar fiecare motor își primește puterea după ce s-au luat toate deciziile.

## Subsistemele dețin hardware-ul

Un `Subsystem` este un singur mecanism. Are trei momente în fiecare buclă:

| Metodă | Fă asta | Aici nu ai voie |
|---|---|---|
| `readSensors` | citește senzorii în variabile | să decizi ceva |
| `compute` | decide ce trebuie să facă motoarele | să trimiți ceva unui motor |
| `writeActuators` | trimite deciziile la motoare | să citești un senzor |

Fiecare subsistem are nevoie de propriul număr de la 0 la 15, returnat de `subsystemId()`.

:::warn
Două subsisteme cu același număr nu dau nicio eroare. Scheduler-ul îl ignoră pe al doilea, iar acel mecanism pur și simplu nu face nimic.
:::

## Comenzile spun ce trebuie să se întâmple

O `Command` este o singură sarcină, de exemplu „ridică brațul” sau „urmează acest traseu”. Când o comandă nouă are nevoie de un subsistem ocupat, comanda veche este oprită și primește `end(true)`. De aceea `end` trebuie să lase mereu mecanismul în siguranță.

## Întâi setezi, apoi se trimite

`setTargetPower` nu atinge motorul. Doar păstrează cererea. `flush` o compară cu ultima putere trimisă și sare peste mesaj dacă aproape nimic nu s-a schimbat. Mesajele către huburi ocupă cea mai mare parte din timpul unei bucle, așa că bucla rămâne rapidă.

## Nimic nou în buclă

Dacă creezi obiecte în fiecare buclă, memoria se umple și robotul se oprește din când în când ca să facă ordine. Biblioteca evită complet acest lucru, de aceea multe metode se termină în `Into`:

@code math

Creezi `cameraOnField` o singură dată, iar el este umplut din nou în fiecare buclă. Creează comenzile, traseele și vectorii în `onInit()` și refolosește-i.
