# Despre Kodikas Pursuit Reimagined
> Scrisă de Mihai Ursache pentru Kodikas Robotics, echipa FTC #24032. Gratuită pentru orice echipă.

## Ce ai voie să faci

Pursuit are licența MIT. O poți folosi pe robotul tău, o poți modifica și o poți da mai departe, inclusiv în competiții. Există o singură condiție: când distribui codul, păstrează nota de copyright din fișierul `LICENSE`.

Nu există nicio garanție. Testează totul pe robotul tău, cu destul spațiu în jur.

## Ce versiune

Această documentație este pentru versiunea 2.3.0.

**Nou în 2.3.0.** Un șasiu și un mod de a urma trasee pentru [șasiuri tank](tank), iar orice robot poate acum [să parcurgă un traseu cu spatele](paths#incotro-priveste-robotul). Nu trebuie să schimbi nimic în codul tău.

**Schimbat în unelte odată cu 2.3.0.** Când un drum durează prea mult, un Auto din [constructorul de Auto](auto-builder#4-ia-codul) se termină, în loc să continue din locul greșit. Poți schimba asta. Fișierele exportate mai demult continuă ca înainte, așa că exportă-le din nou. Uneltele îți spun acum și când un fișier nu încape sau când browserul nu îți poate păstra munca.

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
