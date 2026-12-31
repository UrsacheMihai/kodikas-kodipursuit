# How the code works inside
> You have used the library. Now look inside: what happens in one loop, and how a robot stays on a line.

## One loop, written down

This test gives the scheduler one subsystem and one command that only write down when they are called:

@code looporder One loop as a test

The last line is the whole secret. In every loop the robot first looks, then thinks, and moves last. [How Pursuit works](ideas) shows the same steps to click through.

## Follow one press of a button

The driver presses A to raise the lift. All of this happens in a single loop, in about 20 ms:

| Step | What happens |
|---|---|
| 1. your `onLoop` | `setState(gamepad1.a)` tells the `Trigger` that the button is down |
| 2. clear and read | the hub is asked once for all values, and the lift reads its height |
| 3. buttons | the trigger sees that A was up before and is down now, so it starts the command |
| 4. commands | `init` of the command sets the new target, then `execute` runs |
| 5. compute | the lift compares target and height, and works out a power |
| 6. battery and motors | `flush` sends the power, a little less for some motors if the battery is weak |

Nobody waits. A line like `sleep(500)` would stop all six steps for half a second, and the robot would keep driving with the last power. That is why a command that takes time only remembers how long it has been running.

## Who may use which mechanism

Two commands must not move the same motor. Every subsystem owns one bit of a number, and a command says which bits it needs:

@code masks

The scheduler compares two numbers with `&` instead of searching through lists. That takes almost no time and creates no objects. It is also why two subsystems cannot share a number. The scheduler has room for 16, so the numbers go from 0 to 15.

## Write your own path follower

`PursuitFollower` looks complicated, but its idea fits on one screen. This one follows a straight line:

@code linefollower

Read it with a pencil and draw a line, a robot beside it and these three values: `done`, `beside` and `metersLeft`.

- **`beside`** says how far off the robot is. The farther away, the more the direction points back to the line.
- **`Math.sqrt(2.0 * BRAKING * metersLeft)`** is the speed from which you can still stop in time. With 1.5 m/s² and 30 cm left that is about 0.95 m/s.
- **`fieldToRobotInto`** is needed because the robot may look somewhere else than it drives.

## What the real one adds

| The small one | `PursuitFollower` |
|---|---|
| a straight line | any curve, so it has to search for the closest point |
| brakes for the end | brakes for bends too, before the robot reaches them |
| starts at full speed | speeds up slowly, so the wheels do not slip |
| never turns | turns the robot along the way |
| ends when it passes the end point | holds the point until position, heading and speed are right |
| nothing on the way | starts your commands along the path |

[How path following works](following) explains each part.

## Try it yourself

1. Set `BACK_TO_LINE` to 0 in a test and start the robot 15 cm beside the line. Where does it end?
2. Add a `kP` for the heading: `omega = 4.0 * MathUtil.angleDiffRad(wantedHeading, robot.heading)`.
3. Limit how much `speed` may rise per loop, so that the robot starts gently.
