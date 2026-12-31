# Fake motors and sensors
> Test your whole OpMode on a PC, also with a loose cable or a jammed lift. No robot, no hub and no battery needed.

:::warn
The fakes are simple. Their speed and weight are the numbers you type in, and nothing about them was measured. A passing test shows that your logic is right. It does not show that the lift on your robot is strong enough.
:::

Your project needs the two entries from [Prepare tests on the PC](setup#prepare-tests-on-the-pc) once.

## The OpMode to test

This is an ordinary TeleOp with a [ready-made lift](mechanisms). Nothing in it knows about the test:

@code faketeleop

## The test

@code fakeopmode

Put it in `TeamCode/src/test/java/org/firstinspires/ftc/teamcode` and press the green arrow beside the class.

- `addMotor` needs the name from your robot configuration. If the OpMode asks for another name, it gets the same error as on the robot.
- `robot.run` calls your loop every 20 ms and moves the motors in between. Two seconds of a match take only a moment on the PC.
- Time stands still outside `run`, so the test gives the same result every time.

## Break something

This is what a fake is best at. Nobody wants to pull out cables on the real robot:

@code fakefault Another test in the same class

| Fault | Call |
|---|---|
| encoder cable loose | `motor.setEncoderLoose(true)` |
| power cable out | `motor.setDead(true)` |
| power wires swapped | `motor.setPowerWiresSwapped(true)` |
| motor cannot turn | `motor.setBlocked(true)` |
| something in the way going up | `motor.setBlockedAbove(700)` |
| servo dead or stuck | `servo.setDead(true)`, `servo.setBlocked(true)` |
| distance sensor unplugged | `sensor.setUnplugged(true)` |
| slow loops | `robot.setLoopSeconds(0.05)` |

`false` repairs a fault again, so you can also test a cable that comes back. `setBlockedAbove(Double.POSITIVE_INFINITY)` clears the way up.

## The truth and what the code sees

With a loose encoder the lift goes up while the code still reads the old number. A fake motor knows both:

| Ask | Answer |
|---|---|
| `motor.getTicks()` | where it really is |
| `motor.device().getCurrentPosition()` | what your code reads |

Check the truth in your tests, because that is what would happen on the field.

## Servos and sensors

@code fakesensor

A real servo cannot say where it is. The fake one can: `claw.getPosition()` is its real place, and it needs time to get there.

The distance can also follow a motor: `front.setMeters(() -> 1.0 - motor.getTicks() / 4000)`.

## Make it behave like your mechanism

| Your mechanism | Call |
|---|---|
| lift | `setWeight(0.12)` and `setStops(bottom, top)` |
| arm | `setWeight(ticks -> 0.2 * Math.cos(ticks / 500))` for an arm that is level at 0 and has 500 ticks in one radian |
| flywheel | `setSpeedUpSeconds(0.5)` |
| wheel that only measures | no power, move it with `moveTo` |

## What it cannot do

- Two motors on one lift are two separate mechanisms here. One dead motor does not slow the other.
- `CachedMotor` and `PowerBudgeter` work, but the fake motors do not care about the battery voltage.
- The PIDF numbers that you give a motor are ignored. The fake hub has its own.
- `isOverCurrent()` needs your own limit first: `setCurrentAlert(5, CurrentUnit.AMPS)`. The current itself is only a rough guess.
- Ask for `DcMotorEx`, `Servo` and `DistanceSensor`. There is no `ServoImplEx`, touch sensor, colour sensor, IMU or camera. You can put your own fake into the map: `robot.hardwareMap().put("imu", myFake)`.
- What a fake cannot do gives an error with a clear text, never an invented value.
