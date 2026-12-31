# Motors, servos and battery
> These classes save time in every loop and keep the robot alive when the battery gets weak.

## Motors

`CachedMotor` remembers the power you want. `flush` then sends it, but only if it changed by at least 0.002. A stop is always sent.

| Setting | What it does |
|---|---|
| priority | what this motor is for. It decides who keeps power when the battery is low. |
| `maxSlewRatePerSec` | how fast the power may rise. 5.0 means from 0 to full in 0.2 s. Slowing down and stopping are not delayed. |
| `configure(direction, runMode, zeroPower)` | sets up the motor once |

For wheels and arms use `DcMotor.RunMode.RUN_WITHOUT_ENCODER` unless you have a reason not to. The encoder can still be read.

## Servos

@code servo

A servo that is pushed against a hard stop gets hot and breaks. Find the two ends by hand, and give them to `CachedServo` as limits.

## Reading the hubs once

`LynxHubManager` reads all encoders and inputs of a hub with one message. Its `clearBulkCaches` must run at the start of every loop, which is what `setBulkCacheHook` is for.

## A weak battery

Drag the battery voltage down and see what is left for each group.

@demo battery

Below 9.6 V the helper motors stop and the drivetrain gets 55 %. The scoring motors keep full power and even get a little more, to make up for the lower voltage. The helpers start again at 10.2 V, so they do not switch on and off all the time. From 10.6 V everything has full power again.

@code battery

| Priority | Use it for |
|---|---|
| `CRITICAL_BALLISTICS` | the mechanism that scores |
| `DRIVETRAIN` | the wheels |
| `AUXILIARY` | everything that can wait |

## Stop

Call `MotorShutdown.stopAll` in `onStop()` with every motor. It continues with the others even if one of them reports an error.

## Values on the Driver Station

`telemetryCompact` shows your lines ten times per second. Up to 32 number lines create no garbage. Start with `beginTick`, add your lines and end with `commitTick`. To keep values for later, [record the run](logging).
