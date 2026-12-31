# Găsește greșelile
> Toată lumea scrie cod cu greșeli. Programatorii buni nu sunt mai norocoși, ci caută într-o ordine mai bună.

## Metoda

:::steps
### Fă să se întâmple din nou
Găsește cel mai scurt drum prin care vezi greșeala de fiecare dată. O greșeală pe care nu o poți repeta nu poate fi reparată, pentru că nu știi niciodată dacă a dispărut.

### Spune-o într-o propoziție
„Mă așteptam ca robotul să se rotească 20° la stânga, dar s-a rotit 340° la dreapta.” Dacă nu poți scrie propoziția aceasta, privește întâi mai atent.

### Taie problema în două
Uită-te la o valoare de la mijlocul drumului. Este corectă acolo? Atunci greșeala vine mai târziu. Este greșită? Atunci vine mai devreme. Repetă.

### Schimbă un singur lucru
Dacă schimbi trei lucruri și merge, nu știi de ce, iar greșeala se va întoarce.

### Scrie un test, apoi repară
Testul trebuie întâi să pice. Atunci știi că vede cu adevărat greșeala.
:::

## Citește o eroare

O eroare care oprește programul este cea mai prietenoasă greșeală, pentru că îți spune unde este. Deschide **Logcat** în Android Studio și caută un bloc ca acesta:

```Crash
java.lang.IllegalArgumentException: Subsystem ID must be in [0, 15], got 16
    at org.kodikas.ftclib.command.KodiScheduler.registerSubsystem(KodiScheduler.java:81)
    at org.firstinspires.ftc.teamcode.Robot.<init>(Robot.java:24)
    at org.firstinspires.ftc.teamcode.DriveTeleOp.onInit(DriveTeleOp.java:15)
```

| Uită-te la | Îți spune |
|---|---|
| prima linie | ce nu a mers |
| prima linie cu `teamcode` | unde în codul **tău**: `Robot.java`, linia 24 |
| liniile de dedesubt | cum a ajuns programul acolo |
| `Caused by:` mai jos | cauza adevărată. Dacă există, începe cu ultima. |

`NullPointerException` înseamnă că ceva nu a fost creat niciodată. Pe linia aceea, uită-te la tot ce stă în fața unui punct.

## Taie în două drumul până la motor

„Liftul nu se mișcă” poate avea zece cauze. Arată fiecare stație dintre buton și motor:

@code chain În onLoop

| Prima linie greșită | Greșeala este la |
|---|---|
| 1 button | gamepad: alt buton sau nu s-a apăsat START + A |
| 2 command | trigger, sau altă comandă a luat liftul |
| 3 wanted power | calculul liftului, sau liftul s-a oprit singur |
| 4 sent power | limita bateriei, sau lipsește `flush` |
| 5 height | cablu, port, nume, encoder sau mecanică |

Prima linie greșită este locul. Tot ce urmează este doar o consecință.

## De la greșeală la test

Un robot trebuie să se rotească spre o orientare. Merge la fiecare încercare, până când cineva îl pornește aproape de 180°:

@code bugcode

Privește la 170° și trebuie să ajungă la −170°. Sunt doar 20° la stânga. Scrie asta ca test înainte să atingi codul:

@code bugtest

Pică: codul cere 340° la dreapta. Unghiurile sar de la 180° la −180°, iar o simplă scădere nu știe asta. Acum reparația:

@code bugfix

Testul trece și rămâne în proiect. Dacă în martie cineva strică iar asta, afli după câteva secunde, nu într-un meci.

## Greșeli fără mesaj

Acestea nu dau nicio eroare. Robotul pur și simplu face altceva:

| Vezi | De multe ori este |
|---|---|
| o comandă nu ajunge niciodată la al doilea pas | este creată din nou în fiecare buclă, vezi mai jos |
| un subsistem nu face nimic | nu este înregistrat |
| o putere este mereu 0 | `1 / 2` este 0 în Java. Scrie `1.0 / 2`. |
| se rotește mult prea mult | grade unde trebuie radiani |
| un text nu este recunoscut niciodată | `==` compară obiecte. Folosește `equals`. |
| merge doar prima dată după pornirea robotului | o variabilă `static` și-a păstrat valoarea veche |
| merge la standul echipei, dar nu în meci | bateria, Wi-Fi-ul sau altă poziție de pornire |

@code restart

Comanda așteaptă 0.3 s, dar pornește din nou la fiecare 0.02 s, deci gheara nu se deschide niciodată. Creeaz-o o dată în `onInit()` și pornește-o cu un [buton](buttons).

## Greșeli care vin și pleacă

Nu poți privi ecranul destul de repede. [Înregistrează rularea](logging) și pune valoarea dorită și cea măsurată pe același grafic:

| Pe grafic | Uită-te la |
|---|---|
| valoarea dorită este deja greșită | propria logică |
| cea măsurată vine târziu | putere, limite, reglaj |
| cea măsurată rămâne plată | senzor sau cablul lui |
| puncte izolate, aiurea | un cablu slăbit sau o citire care trebuie respinsă |
| goluri în timp | ceva lent în buclă |

## Cere ajutor

Explică greșeala cu voce tare cuiva, chiar dacă nu programează. Surprinzător de des o găsești la jumătatea propoziției. Dacă nu, trimite toate acestea: ce ai făcut, ce așteptai, ce s-a întâmplat, tot mesajul de eroare și cel mai mic cod care o arată.

## Încearcă singur

1. Ia liftul din [lecția 7](lesson-lift) și schimbă un minus în plus. Observă vreun test?
2. Roagă un coleg să ascundă o greșeală în codul tău. Găsește-o doar cu cele cinci valori de mai sus.
3. Gândește-te la ultimele trei greșeli ale tale. Ce test ar fi găsit-o pe fiecare?
