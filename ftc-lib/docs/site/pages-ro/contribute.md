# Modifică biblioteca
> Kodi Pursuit trebuie să meargă și în sezonul următor. Regulile acestea o păstrează așa, iar testele verifică majoritatea lor.

## Reguli

- **Fără cuvinte din sezon**, nici măcar în comentarii. Jocul se schimbă, biblioteca rămâne.
- **Importuri din FTC SDK doar în** `hardware`. Tot restul trebuie să ruleze pe calculator.
- **Fără obiecte noi în codul care rulează în fiecare buclă.** Refolosește-le.
- **Fără** `java.nio.file`. Lipsește de pe unele Robot Controllere mai vechi.
- **Aceleași unități peste tot**: metri, secunde, radiani.
- **Orice schimbare are nevoie de un test** care pică fără ea.

## Ia codul

```Repository address
https://github.com/UrsacheMihai/kodikas-kodipursuit
```

Deschide folderul în Android Studio. Conține doar biblioteca și această documentație, fără cod de robot.

## Rulează testele

```PowerShell
.\gradlew.bat testDebugUnitTest --rerun-tasks
```

## Modifică această documentație

| Vrei să schimbi | Editează acest fișier din `ftc-lib` |
|---|---|
| textul unei pagini | `docs/site/pages/` și, în română, `docs/site/pages-ro/` |
| un exemplu Java | `src/test/java/org/kodikas/ftclib/DocLessonsTest.java`, `DocExamplesTest.java` sau `DocReferenceTest.java` |
| lista de pagini | `docs/site/nav.txt` și `docs/site/nav-ro.txt` |
| descrierea scurtă a unei clase | `docs/site/classes.txt` și `docs/site/classes-ro.txt` |
| un cuvânt de pe un buton sau dintr-o demonstrație, în română | `docs/site/words-ro.txt` |
| explicația simplă a unei clase | `docs/site/explain.md` |
| „How it works inside” și textul unei metode | comentariul de deasupra clasei sau metodei |
| culorile | începutul fișierului `docs/site/site.css` |

Apoi fă dublu clic pe `docs/build_docs.bat`. Construiește din nou toate paginile. Se oprește cu un mesaj clar dacă un link nu duce nicăieri, lipsește un exemplu, o pagină numește o metodă care nu există, o clasă sau o metodă nu are explicație, ori o pagină nu este la fel în ambele limbi.

:::note
Nu edita niciodată fișierele din `docs/pages`, `docs/api` sau `docs/ro`. Sunt înlocuite la fiecare construire.
:::
