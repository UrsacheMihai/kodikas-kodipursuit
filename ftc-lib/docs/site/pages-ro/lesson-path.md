# Urmează un traseu în Auto
> Tu desenezi o curbă, robotul o parcurge. Lecția aceasta transformă șasiul și odometria într-un prim Auto.

## O comandă care urmează un traseu

`KodiPursuitFollower` compară poziția cu traseul și spune cât de repede trebuie să se miște robotul. Comanda transmite asta șasiului în fiecare buclă.

@code followpath

Follower-ul primește și scheduler-ul, pentru că un traseu poate porni alte comenzi pe drum.

## Auto-ul

@code auto

Auto-ul așteaptă întâi ca odometria să fie gata. Dacă Pinpoint este deconectat, robotul rămâne pe loc.

Traseul începe la x = 0.30 m, y = 0.60 m și se termină cu 1.20 m mai în față și 0.60 m mai la stânga. Robotul privește tot timpul în aceeași direcție.

:::warn
Încearcă-l cu mult spațiu liber, cel puțin 2 m în fața robotului. Ține un deget pe STOP. Așază robotul exact cum spune `start`, pentru că el te crede pe cuvânt.
:::

## Desenează propriul traseu

Deschide [constructorul de trasee](paths#incearca), trage de puncte și copiază codul în `onInit()`.

## Pune mereu o limită de timp

Un traseu se termină doar când robotul ajunge. Dacă ceva îl blochează, robotul continuă să împingă. Un `race` cu o comandă care așteaptă îl oprește:

@code wait

@code timelimit Renunță după 4 secunde

## Fă ceva pe drum

@code events Comenzi de-a lungul traseului

`onDistanceRemaining` folosește metri. `onProgress` folosește scara proprie a curbei, de la 0 la 1, care într-o curbă nu este același lucru cu partea parcursă din distanță.

## Mai departe

Dacă robotul ajunge, dar tremură, taie curbele sau se oprește prea devreme, [reglează-l](lesson-tune).
