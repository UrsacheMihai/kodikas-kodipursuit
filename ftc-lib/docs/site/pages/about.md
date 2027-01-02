# About Kodikas Pursuit Reimagined
> Written by Mihai Ursache for Kodikas Robotics, FTC team #24032. Free for every team.

## What you may do

Pursuit has the MIT licence. You may use it in your robot, change it and pass it on, also in competitions. There is one condition: when you share the code, keep the copyright notice in the file `LICENSE`.

There is no warranty. Test everything on your own robot, with enough space around it.

## Which version

This documentation belongs to version 2.7.2.

**New in 2.7.2.** Repairs only, found in a second search. Your code does not need changes:

- **Paths:** an event that ends its own part of a path no longer skips the next part.
- **Position:** one broken turn speed after many bad readings can no longer prove a false turn. After a pause in the readings the speed is right at once.
- **Turret:** when its centre is not in the middle of the servo, it now uses the longer side too.
- **Commands:** a race without commands ends at once, and nothing starts when the command before it cancels everything.
- **Recordings:** the log viewer opens files with `;` in a title.

**New in 2.7.1.** Repairs only, found in a large search for mistakes. Your code does not need changes:

- **Paths:** a robot that stands right beside the end of a path now drives to it, and a cancelled path starts no more of its events. A half turn goes the same way round for both alliances.
- **Position:** one broken sensor reading after a pause can no longer move the robot to a wrong place.
- **Shooting while moving:** the shot is not ready while its flight time cannot be calculated.
- **Lift and arm:** a cancelled move of a jammed lift does not start again by itself.
- **Recordings:** an old file is never overwritten.

**New in 2.7.0.** Better driving, tested in simulation only:

- **Encoders can help the drive:** all wheels stay equally fast, if you [turn it on](drives#let-the-encoders-help).
- **Tight bends:** a robot that looks along the path now brakes before a bend for which it would have to turn too fast. Such paths can take a little longer.
- **Tank drive:** when friction holds a [turn](tank#what-to-expect), the power grows until the robot moves.

Your code does not need changes.

**New in 2.6.0.** [Fake motors, servos and distance sensors](fakes), to test a whole OpMode on a PC, even with a loose cable. Your code does not need changes.

**New in 2.5.0.** Ready-made classes for a [lift and an arm](mechanisms), with their own PID, tested in simulation only. Your code does not need changes.

**New in 2.4.0.** A drive for robots with [swerve](swerve), tested in simulation only. The [Auto builder](auto-builder) and the [Simulator](tools) know it too. Your code does not need changes.

**Fixed in 2.3.1.** Many small faults after a long search for bugs. You may have to change your code in two places:

- **Subsystem numbers:** two subsystems with the same number now give an error at `INIT`. Before, the second one was silently left out.
- **Commands that run together:** the children of `Commands.parallel` and `Commands.race` may not need the same subsystem. That is an error now too.

Other changes you can notice:

- **Following a path:** a bad position or loop time stops the robot for that loop only.
- **Calibration:** wall runs need both push tests first, and the test with shots while driving towards the target needs 4 shots. For `DeadWheelSpinCalibrator`, call `setMillimeters(true)` if you use millimeters.
- **Servos and drives:** a servo always moves inside new limits, and the battery correction keeps the direction of the robot.
- **Settings:** values that are not numbers are refused.

**New lessons.** [Inside the code](lesson-inside), [arms and lifts](lesson-lift), [bigger Autos](lesson-auto) and [finding bugs](lesson-bugs).

**New in 2.3.0.** A drive and a path follower for [tank drives](tank), and every robot can now [drive a path backwards](paths#which-way-the-robot-looks). Your code does not need changes.

**Changed in the tools with 2.3.0.** When a drive takes too long, an Auto from the [Auto builder](auto-builder#4-take-the-code) now ends instead of going on from the wrong place. You can change that. Files you exported earlier still go on, so export them again. The tools also tell you when a file does not fit or the browser cannot keep your work.

**New in the tools.** The [Auto builder](auto-builder) and the [Simulator](tools) know mecanum, X, H and tank drives. The launcher in the Simulator can give the ball [topspin](spin) too. `TurnTank` from the [tank page](tank#turn-on-the-spot) now takes its limits as the last value.

**New in 2.2.0.** Ready-made drives for [mecanum, X-drive and H-drive](drives). Your code does not need changes.

**Fixed in 2.1.1.** Your code does not need changes.

- **Match clock:** `getLastElapsedSeconds()` is new. It returns the full time of a slow loop. Add this up for a clock, because `dtSeconds` never goes above 0.10 s. Give it to `DataLog.record` too.
- **Values on the Driver Station:** with more than 32 number lines, the last lines all showed the same value.
- **Shot table:** when `updateTable` refused a table with wrong distances, part of the old table was already overwritten.
- **Turning point:** `OriginReconciliationSolver` accepted a result from a single turned stop. It now needs three.

## Follow the team

- [kodikas.site](https://kodikas.site/), the team's website
- [Instagram](https://www.instagram.com/team_kodikas)
- [YouTube](https://www.youtube.com/@kodikasrobotics)
- [Facebook](https://www.facebook.com/kodikas.robotics/)

## Report a mistake

Did you find a mistake in the library or on a page? [Report it on GitHub](https://github.com/UrsacheMihai/kodikas-kodipursuit/issues). Write what you did, what you expected and what happened. For a build error, add the complete message.

## Not an official FIRST project

FIRST and FIRST Tech Challenge are trademarks of FIRST. Pursuit is made by students. FIRST did not make it, check it or approve it.
