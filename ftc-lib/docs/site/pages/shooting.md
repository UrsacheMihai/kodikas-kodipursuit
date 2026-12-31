# Shoot while moving
> `SotmSolver` tells you where to aim while the robot drives, so that the shot still arrives.

A shot keeps the speed of the robot. If you drive to the left while you shoot, it flies to the left as well. The solver aims at a point beside the target to cancel this.

## The code

@code shot

:::warn
The numbers in this table are invented. A table is only as good as the shots you measured with your own robot.
:::

## Make your table

1. Put the robot at a known distance, standing still, with a full battery.
2. Change the hood until several shots in a row go in.
3. Write down the distance, the hood position, the flywheel power and the flight time. A slow-motion video gives you the time.
4. Repeat this from the closest to the farthest place you shoot from. The table takes 2 to 16 rows, with growing distances.

Between the rows `BallisticProfile` draws a smooth curve.

The table also works for a shooter with [topspin](spin): what you measure already includes the spin.

## Use the answer

| In `ShotSolution` | What to do with it |
|---|---|
| `turretServoNormalized` | send it to the turret servo |
| `hoodPitchNormalized` | send it to the hood servo |
| `flywheelPower` | send it to the flywheel |
| `headingAssistOmegaRadPerSec` | turn the robot this fast when the turret is near its limit |
| `isReadyToFire` | the aim is good enough |

Without a measured turret angle, `isReadyToFire` checks the angle you asked for and not the real one.

## When moving shots miss

Get standing shots right first. Then use `DynamicSotmCalibrator`, which separates a wrong flight time from a slow turret.
