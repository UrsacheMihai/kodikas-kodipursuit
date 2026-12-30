# Butoane
> Un `Trigger` transformă un buton, sau orice condiție adevărat/fals, în comenzi.

## Încearcă

Butonul acesta folosește aceleași reguli ca și codul de mai jos. Apasă-l scurt, apoi ține-l apăsat.

@demo button

@code trigger

Apelează `setState` în `onLoop`, o dată pe buclă, cu starea curentă a butonului.

## Toate variantele

| Metodă | Pornește comanda |
|---|---|
| `Trigger.onTrue` | când butonul este apăsat |
| `Trigger.onFalse` | când este eliberat |
| `Trigger.whileTrue` | când este apăsat și o oprește la eliberare |
| `Trigger.onTap` | la eliberare, dacă apăsarea a fost mai scurtă decât limita |
| `Trigger.whileHeldAfter` | după ce a fost ținut apăsat timpul dat și o oprește la eliberare |

Poți folosi mai multe pe același trigger, de exemplu o apăsare scurtă și una lungă.

## Nu doar butoane

Merge orice este adevărat sau fals: un senzor de distanță care vede ceva, un intake plin sau ultimele 20 de secunde din meci. Dă-i condiția lui `setState`.

:::note
Un scheduler primește cel mult 32 de trigger-e. Încă unul se oprește cu `Exceeded MAX_TRIGGERS (32)`.
:::
