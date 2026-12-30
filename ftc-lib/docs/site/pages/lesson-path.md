# Follow a path in Auto
> You draw a curve, the robot drives it. This lesson turns the drive and the odometry into a first Auto.

## A command that follows a path

`KodiPursuitFollower` compares the position with the path and says how fast the robot should move. This command passes that on to the drive in every loop.

@code followpath

The follower also gets the scheduler, because a path can start other commands on the way.

## The Auto

@code auto

The Auto first waits until the odometry is ready. If the Pinpoint is unplugged, the robot stays where it is.

The path starts at x = 0.30 m, y = 0.60 m and ends 1.20 m further forward and 0.60 m further left. The robot looks in the same direction all the time.

:::warn
Try it with a lot of free space, at least 2 m in front of the robot. Keep a finger on STOP. Place the robot exactly as `start` says, because it believes you.
:::

## Draw your own path

Open the [path builder](paths#try-it), drag the points and copy the code into `onInit()`.

## Always add a time limit

A path only ends when the robot arrives. If something blocks the robot, it keeps pushing. A `race` with a waiting command stops it:

@code wait

@code timelimit Give up after 4 seconds

## Do something on the way

@code events Commands along the path

`onDistanceRemaining` uses meters. `onProgress` uses the curve's own scale from 0 to 1, which on a bend is not the same as the share of the distance.

## Next

If the robot arrives, but shakes, cuts corners or stops too early, [tune it](lesson-tune).
