# Lifts, arms and PID
> Move a mechanism to an exact height, hold it there, and stop by yourself when something is in the way.

:::note
This lesson shows how the code works. For your robot you can take the finished classes from [Lift and arm](mechanisms).
:::

## Try it first

The lift should go to the dashed line. Choose a case, then move the sliders.

@demo lift

## What the letters mean

The error is the wanted height minus the real height. PID turns it into a motor power:

| Part | Asks | Too little | Too much |
|---|---|---|---|
| **P** | how far away am I? | slow, stops early | swings around the target |
| **I** | have I been off for a long time? | a small error stays | swings slowly, overshoots |
| **D** | how fast am I moving? | overshoots | shakes and hums |

For a lift there is something better than I: the power that just carries its weight. In the code it is `HOLD_POWER`. Then P only has to correct what is left. Most FTC lifts and arms work well without I.

@code pid

Three details that many versions on the internet get wrong:

- D uses the measured speed and not the change of the error. Otherwise the motor jerks each time you set a new target.
- `maxFromI` limits the I part. Without a limit it grows while the lift is blocked, and then the lift shoots up.
- `dtSeconds` is part of the calculation, so a slower loop does not change the behaviour as much.

## The lift

@code lift

- Call `goTo` once for each movement, not in every loop. It never goes above `HIGHEST`.
- If the motor pushes for 0.4 s and nothing moves, the lift switches itself off. It tries again with the next `goTo`. The same happens when the encoder cable is loose.
- Use `CRITICAL_BALLISTICS` for its motor. `robot.power` is the battery protection from `Robot`. Without it the priority does nothing. With `AUXILIARY` the motor stops when the battery gets weak, and the lift would sink.

In `onInit()` you create it like this. The encoder starts at zero there, so the lift must be **all the way down** before INIT:

@code createlift Inside onInit

Call `lift.stop()` in `onStop()`.

## A command for it

@code liftto

If something else stops the command, the lift stays where it is. A jammed lift never arrives, so always add a time limit: `Commands.race(new LiftTo(lift, 0.45), new WaitSeconds(2.0))`.

## Tune it

:::warn
Keep hands and hair away from the lift. For the first runs set `MAX_UP` and `MAX_DOWN` to 0.3 and keep a finger on STOP. With so little power the lift does not notice yet when something blocks it on the way up.
:::

:::steps
### Check the direction by hand
Switch the robot on, show `lift.height()` on the Driver Station and push the lift up by hand. The number must grow. If it falls, change the motor's direction.

### Measure TICKS_PER_METER
Lift it by exactly 0.50 m. Divide the encoder's change by 0.50.

### Find HOLD_POWER
Set `kP` and `kD` to 0 and lift it halfway by hand. Raise `HOLD_POWER` in steps of 0.01 until it stays there and neither sinks nor climbs.

### Raise kP
Double it until the lift overshoots a little. Then take about two thirds of that value.

### Add kD
Raise it in small steps until the overshoot is gone. If the motor hums, go back.
:::

Tune with the heaviest load that the lift will carry, then try it empty.

## An arm is different

A lift weighs the same at every height. An arm that turns is hardest to hold when it is level, and needs nothing when it points straight up. The cosine does exactly that:

@code armhold

0 must be the level position, or the holding power is wrong everywhere. To turn `Lift` into an arm, use radians and change three more places:

- `goTo` limits the target to the lowest and highest angle of your arm. The lowest one can be below 0.
- The motor may only rest at the lowest angle, not at 0. At 0 the arm is level and needs the most power.
- The jam check compares with `levelPower * Math.cos(angle)` instead of `HOLD_POWER`.

## Try it yourself

1. Give the lift three heights on three buttons, with one `LiftTo` each.
2. Write a test in which something blocks the lift at 10 cm. Does the motor stop?
3. Record `wantedHeight` and `height` with a [log](logging) and look at both in one chart.
