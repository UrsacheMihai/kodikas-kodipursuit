# Bigger Autos and states
> Two cycles, a clock and a plan for when something goes wrong. The robot decides while it is running.

## A mechanism with states

An intake is always doing exactly one of four things. Give each of them a name:

| State | The motor | Goes on when |
|---|---|---|
| `OFF` | stands still | somebody calls `collect()` |
| `COLLECTING` | pulls in | the sensor sees a piece |
| `HOLDING` | holds gently | somebody calls `release()` |
| `RELEASING` | pushes out | 0.5 s have passed |

@code intake

The buttons only ask, and the state decides. `collect()` does nothing while the intake is full, so a driver cannot break anything by pressing at the wrong moment. Without states you need many true/false variables such as `isFull` and `isReleasing`, and sooner or later two of them disagree.

Draw the states as circles and the changes as arrows before you write code. If an arrow is missing on paper, it is missing in the code too.

## State or command?

| Use | For |
|---|---|
| states inside a subsystem | what one mechanism is doing right now |
| commands | the order of things, often with several mechanisms |

## Decide while running

A `sequence` is fixed when you build it in `onInit()`. This command asks a question at the moment it starts, and then runs one of two others:

@code choose

It needs the mechanisms of both, because nobody knows the answer beforehand.

## The whole Auto

It brings the first piece, does up to two cycles and parks. It uses `Robot`, `FollowPath` and `WaitSeconds` from the [earlier lessons](lesson-path) and `Lift` from the [last one](lesson-lift).

@code cycles

Read it from the middle: `wholeAuto` is the plan in six lines. Everything below only explains the words used there.

## Four rules that save an Auto

- **Every movement has a time limit.** A blocked robot gives up after 4 s, and a lift after 2 s.
- **A path only starts where it begins.** After a crash the robot is somewhere else. `onlyAt` then skips the drive, so it does not cut across the field.
- **Ask for the time before a cycle, not during it.** Half a cycle scores nothing and leaves the robot far away. Measure how long a cycle with parking takes and add a second.
- **One limit around everything.** The outer `race` stops all of it at 29.5 s, whatever happens.

## Both alliances

Write the Auto for one alliance and [mirror the points](paths#the-other-alliance) for the other. Do not copy the file, or you will fix every mistake twice.

## Test it before you drive it

Run it [on the PC](lesson-test#run-a-whole-opmode) with three different days: everything works, something blocks the way, and it is already late. The test of this lesson does exactly that. On the field start with one cycle, at half speed.

## Try it yourself

1. Put the `Intake` into the cycle: `collect()` before the drive, and wait until it is `HOLDING` or 1 s has passed.
2. If the intake is empty after that, skip the way back to the goal. Which command do you need?
3. Show the name of the current step on the Driver Station with a `Commands.runOnce` before each one.
