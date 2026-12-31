# Motoare, servouri și baterie
> Aceste clase câștigă timp în fiecare buclă și țin robotul în viață când bateria slăbește.

## Motoare

`CachedMotor` ține minte puterea pe care o vrei. `flush` o trimite apoi, dar numai dacă s-a schimbat cu cel puțin 0.002. O oprire se trimite mereu.

| Setare | Ce face |
|---|---|
| prioritatea | la ce folosește motorul. Ea decide cine păstrează puterea când bateria este slabă. |
| `maxSlewRatePerSec` | cât de repede poate crește puterea. 5.0 înseamnă de la 0 la maxim în 0.2 s. Încetinirea și oprirea nu sunt întârziate. |
| `configure(direction, runMode, zeroPower)` | configurează motorul o singură dată |

Pentru roți și brațe folosește `DcMotor.RunMode.RUN_WITHOUT_ENCODER`, dacă nu ai un motiv să alegi altceva. Encoderul se poate citi în continuare.

## Servouri

@code servo

Un servo împins într-un opritor se încinge și se strică. Găsește cele două capete cu mâna și dă-i-le lui `CachedServo` ca limite.

## Citește huburile o singură dată

`LynxHubManager` citește toate encoderele și intrările unui hub cu un singur mesaj. Metoda `clearBulkCaches` trebuie să ruleze la începutul fiecărei bucle; pentru asta există `setBulkCacheHook`.

## O baterie slabă

Trage în jos tensiunea bateriei și vezi ce rămâne pentru fiecare grup.

@demo battery

Sub 9.6 V, motoarele ajutătoare se opresc și șasiul primește 55 %. Motoarele care marchează păstrează toată puterea și primesc chiar puțin mai mult, ca să compenseze tensiunea scăzută. Cele ajutătoare pornesc din nou la 10.2 V, ca să nu tot pornească și să se oprească. De la 10.6 V, totul are din nou toată puterea.

@code battery

| Prioritate | Folosește-o pentru |
|---|---|
| `CRITICAL_BALLISTICS` | mecanismul care marchează |
| `DRIVETRAIN` | roți |
| `AUXILIARY` | tot ce poate aștepta |

## Oprire

Apelează `MotorShutdown.stopAll` în `onStop()` cu toate motoarele. Continuă cu celelalte chiar dacă unul dă eroare.

## Valori pe Driver Station

`telemetryCompact` arată liniile tale de zece ori pe secundă. Până la 32 de linii cu numere nu creează gunoi în memorie. Începe cu `beginTick`, adaugă liniile tale și termină cu `commitTick`. Ca să păstrezi valorile pentru mai târziu, [înregistrează rularea](logging).
