# Motoare și senzori falși
> Testează tot OpMode-ul pe calculator, chiar și cu un cablu desprins sau cu un lift blocat. Nu ai nevoie de robot, hub sau baterie.

:::warn
Dispozitivele false sunt simple. Viteza și greutatea lor sunt numerele pe care le scrii tu, iar nimic din ele nu a fost măsurat. Un test trecut arată că logica ta este corectă. Nu arată că liftul de pe robotul tău este destul de puternic.
:::

Proiectul tău are nevoie, o singură dată, de cele două adăugiri din [Pregătește testele pe calculator](setup#pregateste-testele-pe-calculator).

## OpMode-ul de testat

Acesta este un TeleOp obișnuit, cu un [lift gata făcut](mechanisms). Nimic din el nu știe de test:

@code faketeleop

## Testul

@code fakeopmode

Pune-l în `TeamCode/src/test/java/org/firstinspires/ftc/teamcode` și apasă săgeata verde de lângă clasă.

- `addMotor` are nevoie de numele din configurația robotului. Dacă OpMode-ul cere alt nume, primește aceeași eroare ca pe robot.
- `robot.run` apelează bucla ta la fiecare 20 ms și mișcă motoarele între apeluri. Două secunde de meci durează doar o clipă pe calculator.
- În afara lui `run` timpul stă pe loc, așa că testul dă de fiecare dată același rezultat.

## Strică ceva

La asta sunt cele mai bune dispozitivele false. Nimeni nu vrea să scoată cabluri de pe robotul real:

@code fakefault Încă un test în aceeași clasă

| Defect | Apel |
|---|---|
| cablul encoderului desprins | `motor.setEncoderLoose(true)` |
| cablul de alimentare scos | `motor.setDead(true)` |
| firele de alimentare inversate | `motor.setPowerWiresSwapped(true)` |
| motorul nu se poate roti | `motor.setBlocked(true)` |
| ceva stă în cale la urcare | `motor.setBlockedAbove(700)` |
| servo mort sau blocat | `servo.setDead(true)`, `servo.setBlocked(true)` |
| senzor de distanță deconectat | `sensor.setUnplugged(true)` |
| bucle lente | `robot.setLoopSeconds(0.05)` |

Cu `false` repari un defect, așa că poți testa și un cablu care face din nou contact. `setBlockedAbove(Double.POSITIVE_INFINITY)` eliberează calea în sus.

## Adevărul și ce vede programul

Cu encoderul desprins, liftul urcă în timp ce programul citește tot numărul vechi. Un motor fals le știe pe amândouă:

| Întreabă | Răspuns |
|---|---|
| `motor.getTicks()` | unde este cu adevărat |
| `motor.device().getCurrentPosition()` | ce citește programul tău |

În teste verifică adevărul, pentru că asta s-ar întâmpla pe teren.

## Servouri și senzori

@code fakesensor

Un servo real nu poate spune unde este. Cel fals poate: `claw.getPosition()` este locul lui real și are nevoie de timp ca să ajungă acolo.

Distanța poate urma și un motor: `front.setMeters(() -> 1.0 - motor.getTicks() / 4000)`.

## Fă-l să se poarte ca mecanismul tău

| Mecanismul tău | Apel |
|---|---|
| lift | `setWeight(0.12)` și `setStops(bottom, top)` |
| braț | `setWeight(ticks -> 0.2 * Math.cos(ticks / 500))` pentru un braț care este orizontal la 0 și are 500 de tickuri într-un radian |
| volantă | `setSpeedUpSeconds(0.5)` |
| roată care doar măsoară | fără putere, mut-o cu `moveTo` |

## Ce nu poate face

- Două motoare pe același lift sunt aici două mecanisme separate. Un motor mort nu îl încetinește pe celălalt.
- `CachedMotor` și `PowerBudgeter` funcționează, dar motoarelor false nu le pasă de tensiunea bateriei.
- Numerele PIDF pe care le dai unui motor sunt ignorate. Hubul fals le are pe ale lui.
- `isOverCurrent()` are nevoie întâi de limita ta: `setCurrentAlert(5, CurrentUnit.AMPS)`. Curentul în sine este doar o estimare grosieră.
- Cere `DcMotorEx`, `Servo` și `DistanceSensor`. Nu există `ServoImplEx`, senzor de atingere, senzor de culoare, IMU sau cameră. Poți pune în hartă propriul dispozitiv fals: `robot.hardwareMap().put("imu", myFake)`.
- Ce nu poate face un dispozitiv fals dă o eroare cu un text clar, niciodată o valoare inventată.
