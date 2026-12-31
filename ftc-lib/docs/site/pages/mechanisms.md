# Lift and arm
> Ready-made classes that go to a height or an angle, stay there and switch off when something is in the way.

:::warn
`Lift` and `Arm` were tested with simulated mechanisms only, never on a real robot. For the first runs call `limitPower(0.3, 0.2)` and keep a finger on STOP. The first number must be above the power that carries the weight, so take a larger one if yours is 0.3 or more. An arm that goes past straight up may need a larger second number too.
:::

The lesson [Lifts, arms and PID](lesson-lift) explains how such code works inside. Here you only use it.

## Create a lift

Do this in `onInit()`. The lift must be **all the way down** then:

@code readylift

All numbers here are invented. For your robot you need:

| Number | How to find it |
|---|---|
| encoder ticks for one meter | lift it by exactly 0.50 m and divide the encoder's change by 0.50 |
| highest target | measure it, then take off 2 cm |
| power that carries the weight | see [Tune it](#tune-it) |

With two motors, write both at the end. They get the same power, so turn one round with `REVERSE` if it sits the other way.

Call `lift.stop()` in `onStop()`.

## Move it with buttons

@code readybuttons

`moveTo` ends when the lift is there or when the time is up. Without a command, call `lift.goTo(0.45)` once for each movement.

## In an Auto

After the time limit the Auto goes on, also with a jammed lift. Ask `isThere()` before you let go of something:

@code readyauto

## Create an arm

Angles are in radians, and `Math.toRadians` turns degrees into them. 0 is level and up is positive:

@code readyarm

The arm must lie on its stop at the lowest angle, because the motors rest there. The power that carries it follows the angle: the most when it is level, none when it points straight up.

## Tune it

Tune with the heaviest load that it will carry.

:::steps
### Check the directions
Turn the motors off and lift it by hand while you show `getPosition()` on the Driver Station. The number must grow. If it falls, write the ticks as a negative number. Positive power must lift it. If not, change the motor's direction. That turns the encoder round too, so check the number again.

### Find the power that carries it
Set the first and third PID number to 0 and raise the holding power in steps of 0.01. Call `goTo` for a place in the middle and help it there by hand. The right power neither lets it sink nor climb. Hold an arm level for this.

### Raise the first number
Double it until the mechanism goes a little too far. Then take about two thirds of that value.

### Raise the third number
Raise it in small steps until it no longer goes too far. If the motor hums, go back.
:::

`PidController.setGains` changes the numbers while the OpMode runs.

## When it stops by itself

The motors switch off when they push hard for 0.4 s and nothing moves the right way. A weak push that does not reach the target gets 1.5 s. `isJammed()` is then true. Look for:

- something in the way
- a loose encoder cable
- an encoder that counts the wrong way
- a load that is too heavy

The next `goTo` tries again, but the motors rest for at least one second first.

## When it does not start at the bottom

In TeleOp the lift may still be up from Auto. Tell it where it is with `setPosition`. With a touch sensor at the bottom, call `lift.setPosition(0.0)` each time the sensor gets pressed.

## Only the PID

Use `PidController` for anything else that has to reach a value:

@code readypid

- The first number is the power for each unit that is missing. Most mechanisms need only this one and the third.
- The second number adds power while an error stays. The fourth one limits it.
- The third number brakes. It uses the measured speed, so a new target gives no jerk.

For the robot's heading use `HeadingController`, which knows that 359° and 1° are neighbours.
