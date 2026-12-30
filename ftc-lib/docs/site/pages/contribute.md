# Change the library
> Kodi Pursuit must work next season as well. These rules keep it that way, and tests check most of them.

## Rules

- **No season words**, not even in comments. The game changes, the library stays.
- **FTC SDK imports only in** `hardware`. Everything else must run on a PC.
- **No new objects in code that runs every loop.** Reuse them.
- **No** `java.nio.file`. It is missing on older robot controllers.
- **Same units everywhere**: meters, seconds, radians.
- **Every change needs a test** that fails without it.

## Get the code

```Repository address
https://github.com/UrsacheMihai/kodikas-kodipursuit
```

Open the folder in Android Studio. It contains only the library and this documentation, no robot code.

## Run the tests

```PowerShell
.\gradlew.bat testDebugUnitTest --rerun-tasks
```

## Change this documentation

| You want to change | Edit this file in `ftc-lib` |
|---|---|
| the text of a page | `docs/site/pages/` and, in Romanian, `docs/site/pages-ro/` |
| a Java example | `src/test/java/org/kodikas/ftclib/DocLessonsTest.java`, `DocExamplesTest.java` or `DocReferenceTest.java` |
| the list of pages | `docs/site/nav.txt` and `docs/site/nav-ro.txt` |
| the short line about a class | `docs/site/classes.txt` and `docs/site/classes-ro.txt` |
| a word on a button or in a demo, in Romanian | `docs/site/words-ro.txt` |
| the plain explanation of a class | `docs/site/explain.md` |
| "How it works inside" and the text of a method | the comment above the class or method |
| the colours | the top of `docs/site/site.css` |

Then double-click `docs/build_docs.bat`. It builds all pages again. It also stops with a clear message if a link leads nowhere, an example is missing, a page names a method that does not exist, a class or method has no explanation, or a page is not the same in both languages.

:::note
Never edit the files in `docs/pages`, `docs/api` or `docs/ro`. They are replaced with every build.
:::
