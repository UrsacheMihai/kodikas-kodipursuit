# Tank drive
> Two rows of wheels, or tracks, and no way to slide sideways. It has its own drive class and its own path follower.

## Create the drive

Give every motor of the left side and every motor of the right side:

@code tankdrive

The two speeds here are invented. Measure yours with a full battery and at full power: drive straight, then turn on the spot, and read both speeds from the odometry. Tires that slip sideways make turning slower, so do not calculate the turning speed.

In the [TeleOp of the lesson](lesson-drive#the-teleop) you can use this drive unchanged. The stick to the left simply does nothing.

## Check the directions

Put the robot on blocks. Forward must turn all wheels forward. Turning left must turn the right side forward and the left side backward. If a wheel turns the wrong way, change its direction from `FORWARD` to `REVERSE`, or the other way around.

## Follow a path

`PursuitFollower` corrects by sliding sideways, so it does not fit here. `TankFollower` steers back to the path like a car. This command uses it, together with the odometry from the [lesson](lesson-position):

@code followtank

Paths are built [the same way](paths) as for every other robot:

@code tankpath

## Which way it looks

A tank drive has only two choices for each segment:

| Method | The robot |
|---|---|
| `withHeadingTangent()` | drives forward along the path. This is the default. |
| `withBackwardsHeading()` | drives in reverse along the path |

Any other heading stops the OpMode with a clear message. `requireDrivable` in the command makes sure you see it in INIT and not in the match.

When a path changes between forward and backwards, or has a corner of more than 30°, the robot stops there first, also if you set an end speed.

## Turn on the spot

@code tankturn

It turns the short way round. The last value sets how fast it may turn, `PathConstraints.DEFAULT` for a start. Use it after a path to aim or to look at a wall.

## What to expect

- **It looks the wrong way at the start:** it turns on the spot first. From 60° on it does not drive at all.
- **Somebody pushes it:** it steers back to the path if there is enough path left.
- **It ends beside the point:** it stops level with the end point and looks along the path. The distance to the side stays. `getDistanceToEndM` tells you how far it is.
- **Friction holds it:** four rubber tires need a lot of power before they turn at all. If the robot stands still, the power for turning grows until it moves. In our hardest simulation it stopped less than 3.5° from its goal.
- **Something blocks it:** at the end of a path or in a turn it gives up after 1.25 seconds. In the middle of a path it keeps trying, so give the command a time limit with `Commands.race`, like the [path lesson](lesson-path) does.

:::note
Make the last 30 to 50 cm of a path straight. Then the robot has room to get back onto the path before it stops.
:::

## Tune it

Use the [tuning lesson](lesson-tune), with these values:

| Value | Raise it when | Lower it when |
|---|---|---|
| `kGvf` | it comes back to the path too slowly | it swings from one side to the other |
| `kPHeading` | it reacts to bends too late | it shakes while it drives |
| `maxLateralAccelMPerS2` | bends are too slow | it slips in bends |
| `maxOmegaRadPerSec` | tight bends are too slow, and the robot can really turn faster | it cannot follow tight bends |
| `minTurnStictionOmegaRadPerSec` | it takes too long until a small turn starts | it turns too far. 0 switches the help against friction off. |

The drive must know its real turning speed, see [Create the drive](#create-the-drive). `maxOmegaRadPerSec` may not be higher than that.

In the [mecanum guide](drives#let-the-encoders-help) you find out how the motor encoders can keep both sides equally fast.

The values for sideways corrections, such as `kPTerminalPosY`, do nothing on a tank drive.

:::note
This follower was tested with simulated robots: motors that react late, tires that slip and pushes from the side. Start slowly on your real robot, with free space around it and a finger on STOP.
:::
