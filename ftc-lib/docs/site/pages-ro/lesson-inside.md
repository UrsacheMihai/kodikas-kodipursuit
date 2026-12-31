# Cum funcționează codul pe dinăuntru
> Ai folosit biblioteca. Acum privește înăuntru: ce se întâmplă într-o buclă și cum rămâne un robot pe o linie.

## O buclă, notată pas cu pas

Testul acesta îi dă scheduler-ului un subsistem și o comandă care doar notează când sunt apelate:

@code looporder O buclă, ca test

Ultima linie este tot secretul. În fiecare buclă robotul întâi privește, apoi gândește și la urmă se mișcă. [Cum funcționează Pursuit](ideas) arată aceiași pași, pe care îi poți parcurge cu clicuri.

## Urmărește o apăsare de buton

Pilotul apasă A ca să ridice liftul. Toate acestea se întâmplă într-o singură buclă, în aproximativ 20 ms:

| Pas | Ce se întâmplă |
|---|---|
| 1. `onLoop`, codul tău | `setState(gamepad1.a)` îi spune trigger-ului (`Trigger`) că butonul este apăsat |
| 2. golire și citire | hubul este întrebat o singură dată pentru toate valorile, iar liftul își citește înălțimea |
| 3. butoane | trigger-ul vede că A era liber și acum este apăsat, deci pornește comanda |
| 4. comenzi | `init` din comandă setează noua țintă, apoi rulează `execute` |
| 5. calcul | liftul compară ținta cu înălțimea și calculează o putere |
| 6. baterie și motoare | `flush` trimite puterea, ceva mai mică pentru unele motoare dacă bateria este slabă |

Nimeni nu așteaptă. O linie ca `sleep(500)` ar opri toți cei șase pași pentru o jumătate de secundă, iar robotul ar merge mai departe cu ultima putere. De aceea o comandă care durează doar ține minte de cât timp rulează.

## Cine are voie să folosească un mecanism

Două comenzi nu trebuie să miște același motor. Fiecare subsistem deține un bit dintr-un număr, iar o comandă spune de ce biți are nevoie:

@code masks

Scheduler-ul compară două numere cu `&` în loc să caute prin liste. Asta nu ia aproape deloc timp și nu creează obiecte. Tot de aceea două subsisteme nu pot avea același număr. Scheduler-ul are loc pentru 16, deci numerele merg de la 0 la 15.

## Scrie propriul follower

`PursuitFollower` pare complicat, dar ideea lui încape pe un ecran. Acesta urmează o linie dreaptă:

@code linefollower

Citește-l cu creionul în mână: desenează o linie, un robot lângă ea și aceste trei valori: `done`, `beside` și `metersLeft`.

- **`beside`** spune cât de departe de linie este robotul. Cu cât este mai departe, cu atât direcția arată mai mult înapoi spre linie.
- **`Math.sqrt(2.0 * BRAKING * metersLeft)`** este viteza de la care încă te poți opri la timp. Cu 1.5 m/s² și 30 cm rămași înseamnă aproximativ 0.95 m/s.
- **`fieldToRobotInto`** este necesar pentru că robotul poate privi în altă parte decât merge.

## Ce are în plus cel adevărat

| Cel mic | `PursuitFollower` |
|---|---|
| o linie dreaptă | orice curbă, deci trebuie să caute punctul cel mai apropiat |
| frânează pentru final | frânează și pentru curbe, înainte ca robotul să ajungă la ele |
| pornește cu viteza maximă | accelerează treptat, ca roțile să nu patineze |
| nu se rotește | rotește robotul pe drum |
| se termină când trece de punctul final | ține punctul până când poziția, orientarea și viteza sunt bune |
| nimic pe drum | pornește comenzile tale de-a lungul traseului |

[Cum este urmat un traseu](following) explică fiecare parte.

## Încearcă singur

1. Pune `BACK_TO_LINE` pe 0 într-un test și pornește robotul la 15 cm lângă linie. Unde ajunge?
2. Adaugă un `kP` pentru orientare: `omega = 4.0 * MathUtil.angleDiffRad(wantedHeading, robot.heading)`.
3. Limitează cât poate crește `speed` într-o buclă, ca robotul să pornească lin.
