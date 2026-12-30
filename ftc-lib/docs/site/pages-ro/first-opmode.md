# Primul tău OpMode
> Un motor, un buton. Arată cele trei părți de care are nevoie orice program de robot: un subsistem, o comandă și un OpMode.

Ai nevoie de un motor numit `armMotor` în configurația robotului. Pune toate cele trei fișiere în `TeamCode`, în folderul `org.firstinspires.ftc.teamcode`. **Copiază tot fișierul** copiază și importurile.

:::steps
### Subsistemul deține motorul

Un subsistem reprezintă un singur mecanism. Celelalte părți doar îi cer ceva. Numai el îi trimite putere motorului.

@code subsystem

Motorul este un `CachedMotor`. `setTargetPower` doar ține minte ce vrei, iar `flush` trimite puterea la momentul potrivit.

### Comanda face o singură treabă

O comandă spune ce trebuie făcut și când este gata. `requirementsMask()` numește subsistemele pe care le folosește, așa că două comenzi nu se pot bate niciodată pe același motor.

@code command

### OpMode-ul le leagă

El creează totul o singură dată și leagă comanda de un buton.

@code opmode
:::

:::warn
Înainte să-l rulezi, asigură-te că mecanismul se poate mișca liber. Prima dată ține butonul apăsat doar puțin și stai cu o mână aproape de STOP.
:::

## Rulează-l

1. Pune-l pe robot cu butonul verde **Run**.
2. Pe Driver Station, alege **ArmTeleOp** din lista TeleOp, apasă INIT și apoi START.
3. Ține apăsat **A**. Motorul merge cu jumătate din putere timp de 1.5 secunde. Dacă dai drumul mai devreme, se oprește imediat.

## La ce folosește fiecare metodă

| Metodă | Când rulează |
|---|---|
| `onInit()` | o dată, după INIT. Aici creezi totul. |
| `onInitLoop()` | din nou și din nou, până la START |
| `onStart()` | o dată, după START |
| `onLoop(dtSeconds)` | în fiecare buclă, prima. După ea se citesc senzorii și rulează comenzile. |
| `onStop()` | o dată la final, chiar și după o eroare. Aici oprești toate motoarele. |

:::note
Există două clase numite `KodiOpMode`. Pe robot, extinde-o pe cea din `hardware`. `command.KodiOpMode` este varianta fără robot, pentru teste.
:::
