# Test without a robot
> Most mistakes can be found on a PC in a few seconds. That leaves the robot free for things only it can show.

Everything except the `hardware` package is plain Java. The motor and servo classes work without a device too: give them `null` instead of a motor and they remember the power they would have sent.

## A first test

@code pctest

Put it in `TeamCode/src/test/java/org/firstinspires/ftc/teamcode`. Press the green arrow beside the class, or run all tests:

```PowerShell
.\gradlew.bat testDebugUnitTest
```

## Drive a whole path on the PC

The follower needs only a position and a speed. A few lines can play the robot:

@code follow A simple simulation

`driveRobot` stands for your own few lines that move `pose` by `wanted` times `dt`. Afterwards, check that `pose` is where the path should end.

## Run a whole OpMode

A test can press the buttons of an OpMode itself. Each call is one step of a match:

| Call | On the robot this is |
|---|---|
| `initialize()` | INIT |
| `tickInitLoop()` | one loop while waiting for START |
| `startMatch()` | START |
| `tickLoop(0.02)` | one loop of 20 ms |
| `stopMatch()` | STOP |

The motors and sensors of the OpMode can be fake ones, and you can even break them. The page [Fake motors and sensors](fakes) has a whole test to copy.

## What a test cannot show

:::note
A simulated robot has perfect wheels, no friction and no delay. A test proves that the code does what you meant. Speeds, tolerances and aim still have to be measured on the real robot.
:::

## Go on

You can now drive, follow a path and test. The next lessons go deeper: [how the code works inside](lesson-inside), [lifts and arms](lesson-lift), [bigger Autos](lesson-auto) and [finding bugs](lesson-bugs).
