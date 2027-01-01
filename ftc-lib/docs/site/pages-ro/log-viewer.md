# Jurnale
> Vezi în grafice ce a făcut robotul, secundă cu secundă, și unde era pe teren. Merge direct în browser.

[Deschide pagina pentru jurnale](https://kodikas-pursuit-reimagined.kodikas.site/log-viewer/)

Apasă **Exemplu** ca să o încerci fără robot. Exemplul este simulat. Fișierele tale rămân pe dispozitivul tău, nimic nu este trimis nicăieri.

## 1. Deschide o rulare

Mai întâi [înregistrează o rulare](logging) și copiază fișierul pe calculator. Apoi apasă **Deschide un jurnal** sau trage fișierul peste pagină. Poți alege mai multe fișiere odată și treci de la unul la altul cu **Rularea**.

Merg și fișiere din alte programe, dacă sunt fișiere CSV cu titluri pe primul rând și o coloană de timp. Un titlu care se termină în `ms` este citit ca milisecunde, orice altceva ca secunde.

## 2. Alege ce vezi

Pagina începe cu valori care merg împreună, de exemplu o viteză cerută și una măsurată. În **Valori** poți bifa altele și le alegi locul:

| Loc | Bun pentru |
|---|---|
| Graficul 1 până la 4 | numere. Pune în același grafic doar valori cam la fel de mari. |
| Bandă | stări și lucruri care sunt pornite sau oprite |

Pagina ține minte alegerea pentru următorul fișier cu aceleași titluri.

## 3. Găsește momentul

- **Mișcă mouse-ul** peste un grafic. Linia, numerele și robotul de pe teren arată același moment. Pe telefon, atinge graficul.
- **Trage peste o parte** ca să vezi doar acea parte. **Toată rularea** te duce înapoi. Merg și butoanele `+` și `−`.
- **Săgețile** merg rând cu rând când este selectată zona graficelor sau bara de timp. Cu Shift, graficele sar 20 de rânduri.
- **Pornește** parcurge jurnalul la viteza reală.

## 4. Vezi robotul pe teren

**Teren** găsește singur coloane precum `x_m`, `y_m` și `heading_deg`. Dacă ale tale au alte nume, alege-le acolo, împreună cu unitățile lor. Apasă pe linia verde ca să sari la acel moment.

:::note
Vezi unde credea robotul că se află. Dacă [poziția](position) lui a fost greșită, și imaginea este greșită.
:::

## 5. Citește numerele

**Numere** arată valoarea minimă, maximă și medie din partea pe care o vezi. Arată și cel mai lung timp între două rânduri. Dacă este mult mai lung decât de obicei, o buclă a robotului a fost lentă.

## 6. Compară două rulări

Apasă **Adaugă o rulare** și alege al doilea fișier sau alege alt fișier deschis la **Compară cu**. Merge cel mai bine cu două rulări ale aceluiași Auto.

- Rularea A are linii pline, iar rularea B are linii întrerupte de aceeași culoare. Într-o bandă, A este sus și B este jos.
- Lângă fiecare valoare vezi ambele numere din același moment. O liniuță înseamnă că rularea nu are valoare acolo.
- **Teren** arată ambele drumuri. Rularea B este portocalie.
- **Numere** are câte un rând pentru fiecare rulare.

Dacă cele două rulări nu au început în același moment, scrie diferența la **Mută rularea B cu**. Cu `0.5`, rularea B este desenată cu o jumătate de secundă mai târziu, cu `-0.5` cu o jumătate de secundă mai devreme.

## Încearcă pe exemplu

1. Apasă **Exemplu**. Robotul trage de două ori, dar a doua oară așteaptă înainte de ultima minge.
2. Uită-te la `ready` pe la secunda 17. Este oprit.
3. Uită-te la `shooter_rpm` în același moment. Lansatorul se rotește prea încet.
4. Uită-te la `battery_v`. Tensiunea a scăzut chiar înainte. Acesta este motivul.
5. La **Compară cu** alege `example-good-battery.csv`. Până la secunda 15 cele două rulări arată la fel. Apoi doar rularea A așteaptă.

Așa cauți și în jurnalul tău: pornește de la momentul care a mers prost, apoi uită-te ce s-a schimbat chiar înainte.
