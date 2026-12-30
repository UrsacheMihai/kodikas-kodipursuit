# How Kodi Pursuit works
> Five ideas. With these, the rest of the documentation is easy to follow.

## One loop, always in the same order

The robot does everything in a loop, many times per second. `KodiScheduler` runs the same six steps every time. Step through them:

@demo loop

Because the order never changes, every command sees fresh sensor readings, and every motor gets its new power after all decisions are made.

## Subsystems own the hardware

A `Subsystem` is one mechanism. It has three moments in every loop:

| Method | Do this | Do not do this |
|---|---|---|
| `readSensors` | read sensors into variables | decide anything |
| `compute` | decide what the motors should do | write to a motor |
| `writeActuators` | send it to the motors | read a sensor |

Each subsystem needs its own number from 0 to 15, returned by `subsystemId()`.

:::warn
Two subsystems with the same number give no error. The scheduler ignores the second one, and that mechanism simply does nothing.
:::

## Commands say what should happen

A `Command` is one job, such as "raise the arm" or "follow this path". When a new command needs a subsystem that is in use, the old command is stopped and gets `end(true)`. That is why `end` must always leave the mechanism safe.

## Set first, send later

`setTargetPower` does not touch the motor. It stores the wish. `flush` compares it with the last power sent and skips the message if almost nothing changed. Messages to the hubs take most of the time in a loop, so this keeps the loop fast.

## Nothing new inside the loop

Creating objects in every loop fills the memory, and the robot pauses now and then to clean up. The library avoids it completely, and that is why many methods end in `Into`:

@code math

You create `cameraOnField` once and it is filled again every loop. Create commands, paths and vectors in `onInit()` and reuse them.
