# Despre Kodikas Pursuit Reimagined
> Scrisă de Mihai Ursache pentru Kodikas Robotics, echipa FTC #24032. Gratuită pentru orice echipă.

## Ce ai voie să faci

Pursuit are licența MIT. O poți folosi pe robotul tău, o poți modifica și o poți da mai departe, inclusiv în competiții. Există o singură condiție: când distribui codul, păstrează nota de copyright din fișierul `LICENSE`.

Nu există nicio garanție. Testează totul pe robotul tău, cu destul spațiu în jur.

## Ce versiune

Această documentație este pentru versiunea 2.7.2.

**Nou în 2.7.2.** Doar reparații, găsite într-o a doua căutare. Nu trebuie să schimbi nimic în codul tău:

- **Trasee:** un eveniment care își încheie propria parte de traseu nu mai sare peste partea următoare.
- **Poziție:** o singură viteză de rotire greșită, după multe citiri greșite, nu mai poate dovedi o rotire falsă. După o pauză în citiri, viteza este imediat corectă.
- **Turelă:** când centrul ei nu este la mijlocul servoului, folosește acum și partea mai lungă.
- **Comenzi:** o cursă fără comenzi se termină imediat, iar nimic nu mai pornește când comanda dinainte anulează totul.
- **Înregistrări:** programul de vizualizare deschide și fișiere cu `;` în titlu.

**Nou în 2.7.1.** Doar reparații, găsite într-o căutare mare de greșeli. Nu trebuie să schimbi nimic în codul tău:

- **Trasee:** un robot care stă chiar lângă capătul traseului merge acum până la el, iar un traseu anulat nu mai pornește alte evenimente. O jumătate de rotire se face în același sens pentru ambele alianțe.
- **Poziție:** o singură citire greșită după o pauză nu mai poate muta robotul într-un loc greșit.
- **Tras din mers:** tragerea nu este gata cât timp durata zborului nu poate fi calculată.
- **Lift și braț:** o mișcare anulată a unui lift blocat nu mai pornește singură.
- **Înregistrări:** un fișier vechi nu este suprascris niciodată.

**Nou în 2.7.0.** Robotul merge mai bine, testat doar în simulare:

- **Encoderele pot ajuta șasiul:** toate roțile rămân la fel de rapide, dacă [pornești asta](drives#lasa-encoderele-sa-ajute).
- **Curbe strânse:** un robot care privește de-a lungul traseului frânează acum înaintea unei curbe pentru care ar trebui să se rotească prea repede. Astfel de trasee pot dura puțin mai mult.
- **Șasiu tank:** când frecarea ține pe loc o [rotire](tank#la-ce-sa-te-astepti), puterea crește până când robotul se mișcă.

Nu trebuie să schimbi nimic în codul tău.

**Nou în 2.6.0.** [Motoare, servouri și senzori de distanță falși](fakes), ca să testezi un OpMode întreg pe calculator, chiar și cu un cablu desprins. Nu trebuie să schimbi nimic în codul tău.

**Nou în 2.5.0.** Clase gata făcute pentru un [lift și un braț](mechanisms), cu propriul lor PID, testate doar în simulare. Nu trebuie să schimbi nimic în codul tău.

**Nou în 2.4.0.** Un șasiu pentru roboți cu [swerve](swerve), testat doar în simulare. Îl cunosc și [constructorul de Auto](auto-builder) și [simulatorul](tools). Nu trebuie să schimbi nimic în codul tău.

**Reparat în 2.3.1.** Multe greșeli mici, după o căutare lungă de bug-uri. S-ar putea să trebuiască să schimbi codul tău în două locuri:

- **Numerele subsistemelor:** două subsisteme cu același număr dau acum o eroare la `INIT`. Înainte, al doilea era ignorat fără niciun mesaj.
- **Comenzi care rulează împreună:** copiii din `Commands.parallel` și `Commands.race` nu pot avea nevoie de același subsistem. Și asta este acum o eroare.

Alte schimbări pe care le poți observa:

- **Urmarea unui traseu:** o poziție sau o durată de buclă greșită oprește robotul doar în bucla aceea.
- **Calibrare:** măsurătorile la perete au nevoie mai întâi de ambele teste de împingere, iar testul cu aruncări în timp ce mergi spre țintă are nevoie de 4 aruncări. La `DeadWheelSpinCalibrator`, apelează `setMillimeters(true)` dacă folosești milimetri.
- **Servo-uri și șasie:** un servo intră mereu în noile limite, iar corecția pentru baterie păstrează direcția robotului.
- **Setări:** valorile care nu sunt numere sunt refuzate.

**Lecții noi.** [În interiorul codului](lesson-inside), [brațe și lifturi](lesson-lift), [Auto mai mari](lesson-auto) și [găsirea bug-urilor](lesson-bugs).

**Nou în 2.3.0.** Un șasiu și un mod de a urma trasee pentru [șasiuri tank](tank), iar orice robot poate acum [să parcurgă un traseu cu spatele](paths#incotro-priveste-robotul). Nu trebuie să schimbi nimic în codul tău.

**Schimbat în unelte odată cu 2.3.0.** Când un drum durează prea mult, un Auto din [constructorul de Auto](auto-builder#4-ia-codul) se termină, în loc să continue din locul greșit. Poți schimba asta. Fișierele exportate mai demult continuă ca înainte, așa că exportă-le din nou. Uneltele îți spun acum și când un fișier nu încape sau când browserul nu îți poate păstra munca.

**Nou în unelte.** [Constructorul de Auto](auto-builder) și [simulatorul](tools) cunosc șasiurile mecanum, X, H și tank. Lansatorul din simulator poate da mingii și [topspin](spin). `TurnTank` din [pagina tank](tank#roteste-pe-loc) primește acum limitele ca ultimă valoare.

**Nou în 2.2.0.** Șasiuri gata făcute pentru [mecanum, X și H](drives). Nu trebuie să schimbi nimic în codul tău.

**Reparat în 2.1.1.** Nu trebuie să schimbi nimic în codul tău.

- **Ceasul meciului:** `getLastElapsedSeconds()` este nou. Returnează durata întreagă a unei bucle lente. Pentru un ceas, adună această valoare, pentru că `dtSeconds` nu trece niciodată de 0,10 s. Folosește-o și la `DataLog.record`.
- **Valorile de pe Driver Station:** la mai mult de 32 de linii cu numere, ultimele linii arătau toate aceeași valoare.
- **Tabelul de aruncări:** când `updateTable` refuza un tabel cu distanțe greșite, o parte din tabelul vechi era deja suprascrisă.
- **Punctul de rotire:** `OriginReconciliationSolver` accepta un rezultat dintr-o singură oprire rotită. Acum are nevoie de trei.

## Urmărește echipa

- [kodikas.site](https://kodikas.site/), site-ul echipei
- [Instagram](https://www.instagram.com/team_kodikas)
- [YouTube](https://www.youtube.com/@kodikasrobotics)
- [Facebook](https://www.facebook.com/kodikas.robotics/)

## Raportează o greșeală

Ai găsit o greșeală în bibliotecă sau pe o pagină? [Raporteaz-o pe GitHub](https://github.com/UrsacheMihai/kodikas-kodipursuit/issues). Scrie ce ai făcut, ce te așteptai să se întâmple și ce s-a întâmplat. Pentru o eroare la construire, adaugă mesajul complet.

## Nu este un proiect oficial FIRST

FIRST și FIRST Tech Challenge sunt mărci ale FIRST. Pursuit este făcută de elevi. FIRST nu a făcut-o, nu a verificat-o și nu a aprobat-o.
