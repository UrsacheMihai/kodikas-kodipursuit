# Constructor de Auto
> Desenează un Auto pe teren, încearcă-l pe ecran și ia codul Java cu tine. Merge în browser, pentru roboți cu șasiu mecanum, X, H, tank sau swerve.

[Deschide constructorul de Auto](https://kodikas-pursuit-reimagined.kodikas.site/auto-builder/)

:::note
Deocamdată totul este gândit întâi pentru POLLEN. Mai mult suport pentru NECTAR vine în curând.
:::

Se deschide cu un exemplu. Apasă **Pornește** ca să-l vezi, apoi modifică-l sau apasă **Nou**. Munca ta rămâne în acest browser. **Salvează** îți dă un fișier pentru un coleg sau pentru alt PC. Dacă browserul nu îți poate păstra munca, de exemplu în unele ferestre private, pagina îți spune și trebuie să salvezi tu fișierul.

Un fișier poate avea până la 60 de pași, cu 8 acțiuni pe fiecare drum. Dacă ceva dintr-un fișier nu încape, **Deschide** îți arată întâi ce ar rămâne pe dinafară, iar tu hotărăști.

## 1. Descrie robotul tău

Deschide **Robot și teren** și scrie mărimea, vitezele și accelerațiile robotului tău. Numerele pe care le găsești acolo sunt doar exemple. Ca să le măsori pe ale tale, condu în linie dreaptă cu viteza dorită în Auto și citește-o din [poziția](position) robotului. Poți deschide și un fișier de robot din [simulator](tools).

**Șasiul robotului** schimbă felul în care se mișcă robotul pe pagină și codul pe care îl primești:

| Șasiu | Pe pagină |
|---|---|
| Mecanum, șasiu H | merge în orice direcție. Dacă scrii viteza laterală, robotul este mai lent acolo. |
| Șasiu X | merge în orice direcție cu aceeași viteză |
| Tank | merge doar de-a lungul traseului, cu fața sau cu spatele |
| Swerve | merge în orice direcție cu aceeași viteză, dar roțile lui au nevoie de un moment ca să se orienteze |

Când treci la tank un Auto gata făcut, fiecare drum pe care robotul privea altfel devine un drum de-a lungul traseului. Pagina îți arată apoi unde trebuie să adaugi un pas Rotește. **Anulează** aduce înapoi vechiul Auto.

## 2. Adaugă pașii

| Pas | Ce face |
|---|---|
| Condu | merge la un punct, drept sau în curbă |
| Rotește | se rotește pe loc |
| Așteaptă | stă pe loc un timp |
| Acțiune | face ceva cu mecanismele tale, de exemplu trage |

Fă dublu clic pe teren ca robotul să conducă acolo. Un pas nou vine după cel selectat.

Pe teren poți trage de:

- **un punct rotund**, ca să muți startul sau sfârșitul unui drum;
- **un pătrat alb**, ca să îndoi o curbă. Un braț mai lung face o curbă mai largă;
- **un punct roz**, ca să alegi încotro privește robotul.

Fiecare punct merge și de la tastatură: ajungi la el cu Tab, apoi folosești săgețile. Cu Shift se mută de zece ori mai departe.

Fiecare drum are și câteva alegeri ale lui:

- **Robotul privește** de-a lungul traseului, cu spatele de-a lungul traseului, la fel ca înainte, uniform spre o direcție nouă sau spre un punct. Un șasiu tank le are doar pe primele două.
- **Trece mai departe** continuă cu drumul următor fără oprire. Unul dintre cele două trebuie să fie curbă.
- **Adaugă o acțiune pe drum** pornește ceva înainte ca robotul să ajungă, de exemplu intake-ul cu 30 cm înainte de sfârșit.

## 3. Citește avertismentele

Pagina rulează Auto-ul cu același algoritm de urmărire ca Pursuit. Îți spune când robotul ar lovi un perete sau un picior al stupului (Hive), când un drum durează prea mult și când Auto-ul are nevoie de peste 30 de secunde. La un șasiu tank îți spune și când robotul se oprește lângă punctul final.

:::warn
Aceasta este o simulare. Un robot real alunecă, este mai puțin exact și de obicei durează mai mult. Lasă câteva secunde libere la sfârșit.
:::

Ca să încerci Auto-ul cu aruncări, mingi și puncte, deschide [simulatorul](tools). Îți găsește singur Auto-ul în același browser.

## 4. Ia codul

Deschide **Cod**, alege biblioteca și copiază fișierul în `TeamCode`. Este un OpMode complet. Fiecare acțiune este o metodă goală la sfârșit, iar tu scrii în ea comenzile tale. O astfel de metodă trebuie să se termine imediat și să nu aștepte niciodată.

| Biblioteca | De ce ai nevoie înainte | Bine de știut |
|---|---|---|
| Pursuit 2.4.0 | `Robot`, `FollowPath` și `WaitSeconds` din [lecții](lesson-path) | Conduce cu vitezele de pe pagină. |
| Pedro Pathing 3.0.2 | clasa ta `Constants`, deja reglată, din [Quickstart](https://github.com/Pedro-Pathing/Quickstart) | Ia vitezele din `Constants`, nu de pe pagină. |
| Road Runner 1.0 | clasa ta `MecanumDrive` sau `TankDrive`, deja reglată, din [Quickstart](https://github.com/acmerobotics/road-runner-quickstart) | Alege singur lungimea brațelor. Pagina îți spune cât diferă de desenul tău și poate potrivi desenul cu el. |

De ce mai ai nevoie depinde de șasiu:

| Șasiu | Pursuit | Pedro Pathing | Road Runner |
|---|---|---|---|
| Mecanum | nimic în plus | nimic în plus | nimic în plus |
| Șasiu X | [`HolonomicDrive`](drives) în `Robot` | clasa ei mecanum, reglată pentru robotul tău | `MecanumDrive`, reglată pentru robotul tău |
| Șasiu H | [`HolonomicDrive`](drives) în `Robot` | propria ta clasă care implementează `Drivetrain` | nu se poate |
| Tank | [`TankDrive`, `FollowTankPath` și `TurnTank`](tank) | nu se poate | `TankDrive` |
| Swerve | [`SwerveDrive`](swerve) în `Robot`, testat doar în simulare | clasa ei `Swerve`, reglată pentru robotul tău | nu se poate |

Codul pentru Pursuit și Pedro Pathing renunță la un drum după timpul ales de tine, deci un robot blocat nu împinge la nesfârșit. Ce se întâmplă apoi alegi tu la **Robot și teren**:

- **Se termină** oprește robotul și nu mai pornește niciun alt pas. Aceasta este varianta implicită.
- **Continuă** pornește pasul următor de unde este robotul, deci poate arunca din locul greșit.

Ce a pornit o acțiune de dinainte, de exemplu un intake, merge mai departe în ambele cazuri. Codul pentru Road Runner nu are limită de timp.

## 5. Încearcă-l pe robot

- Pune robotul exact pe punctul de start, privind în direcția de start.
- Pentru prima rulare, scrie pe pagină o viteză mică. La Pedro Pathing, micșoreaz-o în `Constants`.
- Eliberează spațiul din jurul robotului și ține un deget pe STOP.
- Testează întâi drumurile, cu acțiunile goale. Apoi adaugă câte o acțiune pe rând.

## Pentru cealaltă alianță

**Robot și teren** are două butoane care mută tot Auto-ul pe cealaltă parte. Terenul din 2026–2027 arată la fel după o jumătate de rotație, așa că folosește **Rotește cu 180°**. Unele sezoane au nevoie de **Oglindește stânga-dreapta**. Salvează întâi primul Auto, apoi dă-i celui de-al doilea alt nume.

:::note
Pozițiile se măsoară din colțul din stânga jos al terenului, văzut dinspre public. 0° este spre dreapta, iar 90° în sus. Codul pentru Road Runner măsoară în schimb din mijlocul terenului, așa cum face Road Runner. În codul de poziție al robotului tău, folosește același colț sau același mijloc.
:::
