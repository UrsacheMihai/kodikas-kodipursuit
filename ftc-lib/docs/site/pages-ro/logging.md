# Înregistrează o rulare
> De ce s-a întors robotul prea târziu? Telemetria dispare după meci. Cu un jurnal te poți uita din nou, rând cu rând.

## Adaugă un jurnal în OpMode

Alege în `onInit()` ce vrei să afli, înregistrează în fiecare buclă și salvează în `onStop()`:

@code datalog

| Metodă | Pentru | În fișier |
|---|---|---|
| `addNumber` | poziție, viteză, putere, baterie | un număr cu cel mult 4 cifre după punct |
| `addFlag` | butoane, „gata de tras” | 1 pentru adevărat, 0 pentru fals |
| `addText` | numele unei stări | textul |

Prima coloană este mereu `time_s`, secundele de la începutul înregistrării. Pune unitatea de măsură în titlul coloanei, de exemplu `speed_mps`. Peste o lună o să te bucuri că ai făcut-o.

:::note
Adaugă toate coloanele înainte de primul `record`. Un titlu repetat sau o coloană adăugată prea târziu oprește OpMode-ul cu un mesaj clar, așa că încearcă OpMode-ul o dată înainte de meci.
:::

## Ce se întâmplă în timpul meciului

`DataLog` înregistrează 20 de rânduri pe secundă și păstrează ultimele 4 minute. Scrie doar în memorie, deci nu îți încetinește bucla cu fișiere. Pentru alte valori folosește constructorul lung: nume, secunde pe rând, număr de rânduri.

Dacă o valoare nu poate fi citită, de exemplu pentru că un senzor este `null`, celula rămâne goală și robotul merge mai departe.

## Ce se întâmplă după STOP

`save` scrie fișierul în fundal. Oprește întâi motoarele, apoi salvează. Așteaptă câteva secunde înainte să oprești robotul, altfel fișierul poate lipsi.

Fiecare rulare are fișierul ei: `teleop_1.csv`, `teleop_2.csv` și așa mai departe. **Numărul cel mai mare este cel mai nou.** Rămân cele mai noi 20 de fișiere cu același nume, iar cele mai vechi se șterg. Folosește un nume pentru Auto și altul pentru TeleOp.

## Ia fișierele

1. Conectează calculatorul la robot, prin cablu sau prin Wi-Fi-ul lui.
2. În Android Studio deschide **View > Tool Windows > Device Explorer**.
3. Mergi la `/sdcard/FIRST/pursuit-logs`, dă clic dreapta pe un fișier și alege **Save As**.

Sau copiază tot folderul din terminalul Android Studio:

```PowerShell
adb pull /sdcard/FIRST/pursuit-logs
```

## Uită-te la o rulare

Pagina [Jurnale](log-viewer) deschide fișierul în browser. Arată grafice, stări și drumul robotului pe teren, toate pe aceeași linie de timp.

Merge și un tabel: deschide fișierul în Google Sheets sau Excel, selectează `time_s` și coloanele dorite și inserează un grafic. O valoare cerută și una măsurată în același grafic arată repede cât de bine face robotul ce îi ceri.

Dacă Excel pune totul într-o singură coloană, folosește **Data > From Text/CSV** și alege virgula ca separator și engleza ca limbă a numerelor.

## Nu există fișierul?

| Verifică | De ce |
|---|---|
| A rulat OpMode-ul după START? | Fără niciun `record` nu este nimic de salvat. |
| Este `save` în `onStop()`? | Înainte de asta nu se scrie nimic. |
| A fost oprit robotul imediat? | Fișierul nu a fost terminat. |
| Ce spune `getSaveProblem`? | Numește problema sau dă `null` dacă nu a fost niciuna. |
