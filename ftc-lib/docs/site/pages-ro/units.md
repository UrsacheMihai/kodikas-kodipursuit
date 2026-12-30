# Unități și direcții
> Toată biblioteca folosește aceleași unități. Cele mai multe comportamente ciudate ale robotului încep cu una greșită.

| Ce | Unitate sau direcție |
|---|---|
| Distanță | metri |
| Timp | secunde |
| Unghi | radiani. Rotirea la stânga este pozitivă. Metodele care se termină în `Deg` primesc grade. |
| Viteză | metri pe secundă, iar pentru rotire radiani pe secundă |
| Robot | +x este înainte, +y este la stânga |
| Teren | la orientarea 0 robotul privește spre +x, iar partea lui stângă este spre +y |

:::warn
Gradele date unei metode care vrea radiani nu produc nicio eroare. Scrie `Math.toRadians(90.0)`.
:::

## Vezi în mișcare

Trage de glisor și urmărește ce înseamnă orientarea, viteza robotului și viteza pe teren.

@demo field

Aceeași împingere a manetei dă o altă mișcare pe teren când robotul este rotit. `ChassisSpeeds.robotToFieldInto` și `ChassisSpeeds.fieldToRobotInto` fac trecerea între cele două.

## Numere utile

| Distanță | Metri |
|---|---|
| 1 inch | 0.0254 |
| o placă de teren (24 inch) | 0.6096 |
| tot terenul (12 picioare) | 3.6576 |
| 18 inch, limita obișnuită de mărime | 0.4572 |

| Unghi | Radiani |
|---|---|
| 45° | 0.785 |
| 90° | 1.571 |
| 180° | 3.142 |
