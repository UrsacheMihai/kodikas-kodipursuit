# Tune the path following
> Change one value at a time, in this order. The defaults are starting points and not measured on your robot.

All values are in `PathConstraints`. Give your path its own copy with `withConstraints`.

## Before you tune

Tuning cannot repair wrong measurements. Check these first:

- Push the robot 2 m by hand. The position must be right to about 1 cm.
- Turn it by hand ten times on the spot. The heading must be right to about 1°.
- `MAX_SPEED` in your drive code matches the real top speed.
- The battery is full.

:::steps
### Speed limits first

Drive a straight line of about 2 m.

| Value | Default | Change it when |
|---|---|---|
| `maxVelMPerS` | 1.85 | Start at about half of your top speed. Raise it at the very end. |
| `maxAccelMPerS2` | 2.65 | The wheels slip at the start: lower it. |
| `maxDecelMPerS2` | 2.85 | The robot slides past the end: lower it. |

### Then curves

Drive a path with a bend.

| Value | Default | Change it when |
|---|---|---|
| `maxLateralAccelMPerS2` | 2.40 | The robot slides outward in the bend: lower it. |
| `kGvf` | 2.50 | It returns to the path too slowly: raise it. It swings from side to side: lower it. |
| `kCentripetal` | 0.28 | It always runs slightly outside the bend: raise it a little. |

### Then the heading

| Value | Default | Change it when |
|---|---|---|
| `kPHeading` | 4.20 | The heading lags behind: raise it. The robot wobbles: lower it. |
| `kDHeading` | 0.22 | It overshoots the heading: raise it a little. |
| `maxOmegaRadPerSec` | 5.2 | It turns faster than is safe, or cannot follow tight bends while it looks along the path: lower it. |

### The end of the path last

Close to the end a second controller takes over and holds the robot on the point.

| Value | Default | Change it when |
|---|---|---|
| `positionToleranceM` | 0.032 | You need it more exact: lower it. It takes too long to finish: raise it. |
| `headingToleranceRad` | 0.0384 | The same for the heading. The default is 2.2°. |
| `kPTerminalPosX`, `kPTerminalPosY` | 4.45, 4.00 | It stops short: raise them. It shakes at the end: lower them. |
| `settleDwellSec` | 0.065 | It must be still for longer before the path ends: raise it. |
:::

## See what the follower thinks

Show these on the Driver Station while you tune:

| Method | Tells you |
|---|---|
| `PursuitFollower.getLastSignedCrossTrackError` | meters beside the path, positive when the robot is left of it |
| `PursuitFollower.getLastHeadingErrorRad` | how far the heading is off, in radians |
| `PursuitFollower.getCommandedSpeedMPerS` | the speed it wants |
| `PursuitFollower.getCurrentT` | where on the current segment it is, 0 to 1 |

To understand why these values matter, read [how path following works](following).
