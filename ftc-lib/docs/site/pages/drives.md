# Mecanum, X and H drive
> Three kinds of drive that can move sideways, ready to use. Path following works with all of them.

In the lesson [Make the robot drive](lesson-drive) you write the drive yourself, to see how it works. `HolonomicDrive` does the same job in one line, and it also knows two other kinds of drive.

## Which one do you have?

| Drive | Wheels | Good to know |
|---|---|---|
| Mecanum | four wheels with slanted rollers | the usual choice; sideways is slower than forward |
| X-drive | four omni wheels in the corners, each turned by 45° | the same speed forward and sideways |
| H-drive | omni wheels left and right, one more across in the middle | sideways depends on one wheel alone |

A [tank drive](tank) cannot move sideways. It has its own class and its own path follower. A [swerve drive](swerve) can, and it has its own class too.

## Create it

@code drivekinds

An H-drive with two motors on each side takes five motors: front left, front right, back left, back right, middle.

All of them are a `Drive`. If you use the classes from the lessons, write `Drive` instead of `MecanumDrive` in `Robot` and in `FollowPath`, and create the one you have in `Robot`. Nothing else changes.

## Measure three speeds

The numbers in the example are invented. Measure your own with a full battery, on the real field floor and at full power:

1. **Forward:** drive straight, and read the speed from the odometry when it stops growing.
2. **Sideways:** do the same to the left. With mecanum wheels the number is lower. For an H-drive only the middle wheel works here.
3. **Turning:** turn on the spot and read the turning speed in rad/s.

Without odometry, film the robot. Meters divided by seconds is enough to start with, but do not count the part where it speeds up.

:::note
If your `Robot` limits sudden power changes, as in the lesson, the robot needs a moment to reach its top speed. Give it enough space.
:::

## The middle wheel of an H-drive

When the robot turns, a middle wheel that is not exactly at the turning point is dragged sideways. The library lets it roll along if you say where it sits: measure from the point the robot turns around to the wheel, in meters. In front is positive, behind is negative.

If the robot slides sideways while it turns, check this number and its sign first.

## Check the directions

Put the robot on blocks and give a small speed, one at a time:

| `setSpeeds` | Mecanum and X-drive | H-drive |
|---|---|---|
| forward | all four wheels turn forward | left and right turn forward, the middle stands still |
| left | front right and back left turn forward, the other two backward | only the middle wheel turns, and it would push the robot left |
| turn left | right side forward, left side backward | the same, and the middle wheel turns if it is not at the turning point |

If a wheel turns the wrong way, change its direction from `FORWARD` to `REVERSE`, or the other way around.

## More than full power

Driving fast forward, sideways and turning at once can ask for more than a motor has. Then all wheels are slowed down together. The robot is slower, but it keeps its direction.

If a speed is not a number, for example because a sensor failed, the robot stops.

## Let the encoders help

One motor is always a little weaker than the others, so the robot drifts to one side. If every drive motor has its encoder cable, the drive can correct that:

@code wheelspeeds

A wheel that is too slow gets a little more power, and one that is too fast a little less. This also works with `TankDrive` and `SwerveDrive`. It is off until you turn it on.

:::steps
### Find the encoder speed

Drive straight at full power, as you did for the top speed, and show `readTicksPerSecond()` of each `CachedMotor`. Write down the number when it stops growing. The middle wheel of an H-drive needs its own number: drive sideways for it, and then give one number for each motor.

### Check the encoders

Put the robot on blocks, turn the help on and drive slowly forward. `getWheelSpeed` must be positive for every wheel and nearly the same. Exactly 0 means that a cable is loose. Check the middle wheel of an H-drive by driving slowly to the left, because it stands still when you drive forward.

### Raise the gain slowly

Start with 0.3. If the wheels shake, lower it.
:::

- **It stays small:** the help changes a power by at most 0.25, so a wrong encoder cannot take over the robot. A wheel whose encoder shows exactly 0 gets its normal power.
- **At full speed** a strong wheel waits for the weak one. The robot is a little slower, but straighter.
- **Changing direction is gentler:** if your motors use a `PowerBudgeter`, it now knows how fast the wheels turn and limits the current.
- **Use `RUN_WITHOUT_ENCODER`.** With `RUN_USING_ENCODER` the hub corrects as well, and the two disturb each other.
- **Do you use `LynxHubManager`?** For motors on the Expansion Hub, call `ensureExpansionCacheFresh` in every loop before the scheduler runs. Otherwise the drive sees old numbers.

:::note
This help was tested with simulated motors only. It does not replace odometry: a wheel that slips still turns.
:::
