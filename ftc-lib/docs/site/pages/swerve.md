# Swerve drive
> Every wheel is turned into the direction it has to roll. Fast in every direction, but with twice as many motors and servos to look after.

:::warn
`SwerveDrive` was tested with simulated robots only, never on a real one. Do the checks on this page with the robot on blocks before it touches the floor.
:::

## What you need

For each wheel:

- a motor that rolls it
- a servo or motor that turns it round and round without an end
- a sensor that knows where the wheel points

`ServoSteering` fits a continuous servo with an analog sensor. The sensor must turn exactly once when the wheel turns once, and still know its angle after you switch the robot off and on.

A normal servo that only reaches part of a turn does not work here.

## Create the drive

@code swerve

All numbers here are invented. For your robot you need:

| Number | How to find it |
|---|---|
| top speed, here 1.6 m/s | drive straight at full power with a full battery and read the speed from the odometry |
| place of each wheel | measure from the point the robot turns around: meters to the front, then meters to the left |
| forward angle of each wheel | see below |

In `Robot` and `FollowPath` from the lessons, write `Drive` instead of `MecanumDrive`. The TeleOp and the [path lesson](lesson-path) then work with this drive too.

## Set up the wheels

Put the robot on blocks. Do this for one wheel at a time:

1. **Servo direction.** Give the servo a small positive power. Seen from above, the wheel must turn left, against the clock. If it turns right, call `setDirection(DcMotorSimple.Direction.REVERSE)` on the servo.
2. **Sensor direction.** Turn the wheel left by hand and show `readAngleRad()` on the Driver Station. The number must grow. It jumps once from 3.14 to −3.14, and that is fine. If it gets smaller, write `true` instead of `false` in `ServoSteering`.
3. **Forward angle.** Write 0 as the forward angle. Point the wheel straight forward, so that positive motor power would push the robot forward. Read `readAngleRad()` and write that number into your code.
4. **Check.** Start again. A wheel that points forward must now show 0.

:::warn
If the servo and the sensor disagree about left and right, the wheel spins without end as soon as you drive. Press STOP and do steps 1 and 2 again.
:::

## Tune the steering

The last two numbers of `SwerveModule` decide how a wheel turns:

| Number | Raise it when | Lower it when |
|---|---|---|
| steering gain, start with 0.5 | the wheel turns slowly | it swings around its goal |
| friction power, start with 0 | it stops a little before its goal | it shakes while it stands |

To find the friction power, raise the power of one servo slowly from 0. Take a little less than the power at which the wheel starts to turn.

## What the drive does for you

- **Short turns:** a wheel turns at most about a quarter turn. To drive the other way it rolls backwards.
- **Less push while turning:** a wheel that points the wrong way gets less power, so it does not push the robot aside.
- **One direction for all:** when one wheel would need more than full power, all of them are slowed down together.
- **Quiet when it stands:** without a wanted speed the wheels stay where they point.
- **Equal wheels:** the motor encoders can keep all wheels equally fast, if you [turn that on](drives#let-the-encoders-help).
- **A lost sensor:** if a sensor gives no number, only that wheel is switched off. A cable that falls out usually reads 0 V, and the drive cannot notice that.

## Follow a path

Use `PursuitFollower`, the same one as for mecanum. [Build paths](paths) shows every way the robot can look while it drives.

At the start the wheels may point anywhere. They turn first, so the robot starts a moment later than a mecanum robot. In our simulation the robot stopped at most 2 cm beside the end point.

## Turn the wheels with a motor

Write a small class with the two methods of `SwerveSteering`:

@code steeringmotor

This one counts from where the wheel points at `INIT`, so point every wheel forward by hand before you press INIT. The motor must turn the wheel left with positive power, and its encoder must count up then.

## Not supported

Modules where two motors together roll and turn one wheel (differential swerve) need other maths.
