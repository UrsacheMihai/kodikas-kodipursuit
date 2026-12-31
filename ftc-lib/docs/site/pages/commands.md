# Commands
> Small jobs that you combine into bigger ones. An Auto is one large command made from small ones.

## The life of a command

| Method | When it runs |
|---|---|
| `init()` | once, when the command starts |
| `execute(dtSeconds)` | every loop |
| `isFinished()` | after every `execute`. Return true to end. |
| `end(interrupted)` | once at the end. `interrupted` is true if something else stopped it. |

A command names the subsystems it uses in `requirementsMask()`. Combine several with `|`.

## One after another

@code compose

## Together, or whichever ends first

@code groups

## Building blocks

| Method | What it does |
|---|---|
| `Commands.sequence` | runs commands one after another |
| `Commands.parallel` | runs them together and ends when all have ended |
| `Commands.race` | runs them together and ends when the first one ends |
| `Commands.waitUntil` | waits until a condition is true |
| `Commands.runOnce` | does something once |
| `Commands.run` | does something every loop until it is replaced |
| `Commands.idle` | does nothing and never ends |

## When nothing else is running

A default command runs whenever no other command uses the subsystem. Driving with the sticks is the usual example.

@code default

A default command must require its own subsystem, otherwise you get an error at once.

## Rules worth knowing

- A new command stops any active command that needs the same subsystem. The old one gets `end(true)`.
- Starting a command that is already running does nothing. A sequence or a parallel group still runs while its last child ends, so that child cannot start the group again.
- Create commands in `onInit()` and reuse them. Do not create them in the loop.
- Do not start another command from inside `end()`. Use a sequence.
- Commands that run together in `parallel` or `race` must not need the same subsystem. You get an error when you create the group.

:::warn
At most 32 commands can be active at once. The scheduler ignores one more without an error. `KodiScheduler.isScheduled` tells you whether a command really started.
:::
