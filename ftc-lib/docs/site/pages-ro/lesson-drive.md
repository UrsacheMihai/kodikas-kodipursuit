# Fă robotul să meargă
> Patru roți mecanum și un gamepad. La final, robotul merge înainte, lateral și se rotește în același timp.

## Încearcă întâi

Trage de punctul alb ca să alegi direcția și folosește glisorul ca să rotești. Numerele sunt puterile pe care le calculează codul de mai jos.

@demo drive

## Subsistemul șasiului

Rolele împing robotul în diagonală, așa că direcția depinde de cum se combină cele patru roți. `ChassisSpeeds` păstrează ce vrei: `vx` înainte, `vy` la stânga, ambele în m/s, și `omega` rotirea la stânga în rad/s.

@code drive

Când o roată ar avea nevoie de mai mult decât puterea maximă, toate patru sunt reduse împreună. Robotul merge mai încet, dar tot în direcția corectă.

## Pune robotul cap la cap

O singură clasă creează tot hardware-ul, așa că TeleOp și Auto folosesc exact același robot. Conține deja odometria din [lecția următoare](lesson-position). Adaugă și acel fișier.

@code robot

## TeleOp-ul

@code teleop

O manetă împinsă înainte dă un număr negativ, la fel și una împinsă la stânga. De aceea toate trei au un minus.

## Verifică roțile

Pune robotul pe suporturi, cu roțile în aer. Apoi împinge puțin maneta stângă înainte.

:::steps
### Toate cele patru roți se învârt înainte
Dacă una se învârte înapoi, schimbă-i direcția din `FORWARD` în `REVERSE`, sau invers, în `Robot`.

### Se învârte roata potrivită
Dacă se mișcă altă roată decât te aștepți, două motoare au numele sau portul inversat.

### Acum pe podea
Împinge maneta la stânga. Robotul trebuie să alunece la stânga fără să se rotească. Dacă se rotește sau stă pe loc, două roți sunt schimbate între ele sau rolele nu formează un X când privești de sus.
:::

## Măsoară viteza maximă

`MAX_SPEED` trebuie să se potrivească robotului tău, altfel traseele vor fi prea lente sau prea rapide. Mergi drept la putere maximă cu bateria plină, uită-te la viteza dată de odometrie și folosește acel număr.

Acest singur număr ajunge pentru început. Mai târziu, `HolonomicDrive` poate folosi și o viteză separată pentru lateral și cunoaște și [șasiul X și șasiul H](drives).

## Condu după teren

Cu această schimbare, maneta înainte înseamnă mereu departe de tine, oricum ar fi rotit robotul. `heading` este orientarea robotului pe teren, `robotSpeeds` este un al doilea `ChassisSpeeds`, iar `drive` este `robot.drive`:

@code fieldcentric În onLoop

`awayFromDriver` este direcția în care privești când stai cu fața la teren. Folosește 0° dacă aceasta este +x și 180° dacă este −x.

Pentru asta ai nevoie de orientarea corectă la început. Apelează `robot.odometry.startAt(…)` în `onStart()` cu poziția reală a robotului și condu abia după ce `isReady()` este true.
