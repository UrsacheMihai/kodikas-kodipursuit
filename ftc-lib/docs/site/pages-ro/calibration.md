# Calibrare
> Măsoară robotul în această ordine. Fiecare pas are nevoie de cei dinainte.

Clasele doar calculează. OpMode-ul tău adună măsurătorile și le dă mai departe, deci le poți testa și pe calculator.

:::steps
### Giroscopul

`ImuYawScalarCalibrator` verifică deriva și zgomotul cât timp robotul stă pe loc. Apoi îl rotești de câteva ori complet, în ambele sensuri, iar clasa găsește scara.

@code gyro

### Distanța din odometrie

`OdometryScaleAndSkewSolver` lucrează cu împingeri de-a lungul unui perete. Găsește scara distanței, o roată montată strâmb și cablurile inversate.

@code scale

### Offset-urile roților

Rotește robotul pe loc și compară cât s-a învârtit fiecare roată de odometrie.

@code spin

Folosește `DriftCompensatedSpinSolver` dacă robotul alunecă lateral în timp ce se rotește.

@code bothspins

### Mijlocul robotului

Un robot nu se rotește exact în jurul mijlocului său. `OriginReconciliationSolver` mută offset-urile în mijlocul real.

@code middle

### Camera

| Camera ta | Folosește |
|---|---|
| nu se mișcă | `CameraMountSolver` |
| se înclină cu un servo | `CameraExtrinsicSolver` |
| se rotește în jurul unei balamale | `KinematicArcCameraSolver` |

@code fixedcamera

### Turela

`TurretAimCalibrator` îi găsește centrul, scara și jocul din angrenaje. Țintește același semn din ambele părți.

@code turret

### Aruncările

Întâi [tabelul](shooting#fa-ti-tabelul), cu robotul pe loc, apoi `DynamicSotmCalibrator` pentru aruncările din mers.

@code movingshots
:::

## Este bun rezultatul?

Fiecare solver spune dacă rezultatul lui este acceptat, de exemplu `regressionPassed`. Nu folosi un rezultat respins, chiar dacă numerele par corecte. Măsoară din nou.

:::note
Repetă o măsurătoare de trei ori. Dacă cele trei rezultate diferă mai mult decât poți accepta pe teren, problema este felul în care măsori.
:::
