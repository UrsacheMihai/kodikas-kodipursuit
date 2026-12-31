# Find bugs
> Everybody writes bugs. Good programmers are not luckier, they search in a better order.

## The method

:::steps
### Make it happen again
Find the shortest way to see the bug every time. A bug that you cannot repeat cannot be fixed, because you never know whether it is gone.

### Say it in one sentence
"I expected the robot to turn 20° left, but it turned 340° right." If you cannot write that sentence, look more closely first.

### Cut the problem in half
Look at a value in the middle of the way. Is it right there? Then the bug comes later. Is it wrong? Then it comes earlier. Repeat.

### Change one thing
If you change three things and it works, you do not know why, and it will come back.

### Write a test, then fix it
The test must fail first. Then you know that it really sees the bug.
:::

## Read a crash

A crash is the friendliest bug, because it tells you where it is. Open **Logcat** in Android Studio and look for a block like this:

```Crash
java.lang.IllegalArgumentException: Subsystem ID must be in [0, 15], got 16
    at org.kodikas.ftclib.command.KodiScheduler.registerSubsystem(KodiScheduler.java:81)
    at org.firstinspires.ftc.teamcode.Robot.<init>(Robot.java:24)
    at org.firstinspires.ftc.teamcode.DriveTeleOp.onInit(DriveTeleOp.java:15)
```

| Look at | It tells you |
|---|---|
| the first line | what went wrong |
| the first line with `teamcode` | where in **your** code: `Robot.java`, line 24 |
| the lines below | how the program got there |
| `Caused by:` further down | the real reason. If there is one, start with the last one. |

`NullPointerException` means that something was never created. On that line, look at everything in front of a dot.

## Cut the way to a motor in half

"The lift does not move" can have ten reasons. Show every station between the button and the motor:

@code chain Inside onLoop

| The first wrong line | The bug is in |
|---|---|
| 1 button | the gamepad: wrong button, or START + A was not pressed |
| 2 command | the trigger, or another command took the lift away |
| 3 wanted power | the lift's own calculation, or it switched itself off |
| 4 sent power | the battery limit, or `flush` is missing |
| 5 height | the cable, the port, the name, the encoder or the mechanics |

The first wrong line is the place. Everything after it is only a consequence.

## From bug to test

A robot should turn to a heading. It works in every try, until somebody starts it near 180°:

@code bugcode

It looks at 170° and should go to −170°. That is only 20° to the left. Write that down as a test before you touch the code:

@code bugtest

It fails: the code asks for 340° to the right. The angles jump from 180° to −180°, and a plain minus does not know that. Now the fix:

@code bugfix

The test passes, and it stays in the project. If somebody breaks this again in March, you know it after a few seconds and not in a match.

## Bugs without a message

These give no error. The robot just does something else:

| You see | Often it is |
|---|---|
| a command never gets to its second step | it is created again in every loop, see below |
| a subsystem does nothing | it is not registered |
| a power is always 0 | `1 / 2` is 0 in Java. Write `1.0 / 2`. |
| it turns far too much | degrees where radians belong |
| a text is never recognised | `==` compares objects. Use `equals`. |
| it works only the first time after switching on | a `static` variable kept its old value |
| it works in the pit but not in a match | battery, Wi-Fi, or another starting position |

@code restart

The command waits 0.3 s, but it starts again every 0.02 s, so the claw never opens. Create it once in `onInit()` and start it with a [button](buttons).

## Bugs that come and go

You cannot look at the screen fast enough. [Record the run](logging) and put the wanted and the measured value into one chart:

| In the chart | Look at |
|---|---|
| wanted is already wrong | your own logic |
| measured follows late | power, limits, tuning |
| measured stays flat | the sensor or its cable |
| single wild points | a loose cable, or a reading that must be rejected |
| gaps in the time | something slow in the loop |

## Ask for help

Explain the bug aloud to somebody, even if they do not program. Surprisingly often you find it in the middle of the sentence. If not, send all of this: what you did, what you expected, what happened, the whole crash message and the smallest code that shows it.

## Try it yourself

1. Take the lift from [lesson 7](lesson-lift) and turn one minus into a plus. Does a test notice?
2. Ask a teammate to hide a bug in your code. Find it only with the five values above.
3. Look at your last three bugs. Which test would have found each of them?
