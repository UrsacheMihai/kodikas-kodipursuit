# Simulator
> Condu un robot pe terenul acestui sezon, trage, marchează și revezi meciul. Merge în browser, pentru roboți cu șasiu mecanum, X, H, tank sau swerve.

[Deschide simulatorul](https://kodikas-pursuit-reimagined.kodikas.site/simulator/)

Folosește un PC cu tastatură sau gamepad. Pe telefon poți juca cu două manete pe ecran. Nu se instalează și nu se trimite nimic.

:::note
Deocamdată totul este gândit întâi pentru POLLEN. NECTAR-ul merge într-un mod simplu, iar mai mult suport vine în curând.
:::

## 1. Descrie robotul tău

Deschide **Robot**, alege șasiul și scrie dimensiunile, vitezele, lansatorul și intake-ul robotului tău. Numerele pe care le găsești acolo sunt doar exemple. **Salvează robotul** îți dă un fișier pe care îl deschide și [constructorul de Auto](auto-builder). Lansatorul poate da mingii [backspin sau topspin](spin).

## 2. Alege ce joci

| Alegere | Ce se întâmplă |
|---|---|
| Meci întreg | 30 s Auto, 8 s pauză, 2 min TeleOp |
| TeleOp | doar cele 2 minute |
| Antrenament | fără cronometru |

Într-un meci întreg, **Rulează un Auto** pornește Auto-ul desenat în [constructorul de Auto](auto-builder). Un robot cu șasiu tank poate rula doar un Auto desenat pentru tank. Acțiunile lui merg aici dacă numele spune ce fac: `shoot`, `intake on`, `intake off`, `eject` sau `place`.

## 3. Condu

| Ce | Tastatură | Gamepad |
|---|---|---|
| Condu | W A S D | maneta stângă |
| Rotește | Q E sau săgețile stânga și dreapta | maneta dreaptă |
| Încet | Shift | LT / L2 |
| Trage (ține apăsat) | Spațiu | RT / R2 |
| Pornește sau oprește intake-ul | F | A / ✕ |
| Scoate mingi (ține apăsat) | R | RB / R1 |
| Pune într-o floare | V | B / ○ |
| Adu un NECTAR | N | X / □ |
| Sunt într-un colț | C | Y / △ |
| Reglează ținta la stânga sau la dreapta | Z X | D-pad |
| Pauză | P | Start / Options |

- Un șasiu tank nu poate merge lateral. A și D îl rotesc, la fel ca Q și E.
- Roțile unui șasiu swerve trebuie întâi să se orienteze, așa că robotul răspunde puțin mai târziu când schimbi direcția.
- Trage din partea în care este deschisă celula ridicată. După fiecare înclinare este partea cealaltă.
- Ca să golești o floare, du partea din față a robotului la ea cu intake-ul pornit.
- Aruncările pot rata. Mingile se rostogolesc, iar cele care ies din teren revin după 10 secunde.
- **Ultima aruncare, din lateral** arată dacă a fost prea jos, prea sus sau pe lângă deschidere.

## 4. Exersează cu defecte

Deschide **Defecte** și pornește unul, de exemplu un senzor de poziție oprit, o baterie slabă sau un motor mort. Poți face asta și în timpul meciului. **Un defect ascuns în meciul următor** te surprinde și îți spune la final care a fost.

Când robotul nu mai știe unde este, împinge-l drept într-un colț și apasă C. Când țintește puțin greșit, reglează ținta.

## 5. Revezi meciul

După meci, apasă **Redă** și trage bara la orice moment. Semnele de pe ea arată reușitele, ratările, înclinările și defectele. **Salvează meciul** îți dă un fișier, iar **Deschide** îl redă pe orice PC.

## Ce este real și ce este presupus

Terenul, cronometrul și punctele vin din manualul BIOBUZZ, versiunea TU09. Restul este un model scris pentru browser. Este aproape de matematica din Pursuit, dar nu rulează codul robotului tău.

- Manualul nu spune câte mingi înclină stupul. Încearcă pe un stup real și schimbă cele două numere din **Meci**.
- Greutatea mingilor, aerul, săriturile și rostogolirea sunt presupuse.
- O minge care intră în deschidere rămâne înăuntru.
- Ești singur pe teren. POLLEN-ul celor trei roboți lipsă se află în zonele de încărcare, cum spune manualul.
- Cu un motor mort, celălalt motor de pe acea parte a unui șasiu H sau tank ajunge tot la 60% din viteză. Numărul acesta este presupus.
- Roțile unui șasiu swerve se orientează cu o rotație și jumătate pe secundă. Cu un motor mort, robotul doar accelerează și frânează mai încet. Ambele sunt presupuse.
- Greșelile de joc nu se punctează.

:::warn
Aceasta este o simulare. Folosește-o ca să exersezi și să găsești greșeli. Vitezele, împrăștierea și țintirea se măsoară pe robotul real.
:::
