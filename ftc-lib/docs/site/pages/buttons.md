# Buttons
> A `Trigger` turns a button, or any true/false condition, into commands.

## Try it

This button uses the same rules as the code below. Press it briefly, then hold it.

@demo button

@code trigger

Call `setState` in `onLoop`, once per loop, with the button's current state.

## All the choices

| Method | Starts the command |
|---|---|
| `Trigger.onTrue` | when the button is pressed |
| `Trigger.onFalse` | when it is released |
| `Trigger.whileTrue` | when it is pressed, and stops it on release |
| `Trigger.onTap` | on release, if the press was shorter than the limit |
| `Trigger.whileHeldAfter` | after it was held for the given time, and stops it on release |

You can use several on one trigger, for example a tap and a hold.

## Not only buttons

Anything that is true or false works: a distance sensor that sees something, a full intake or the last 20 seconds of a match. Give the condition to `setState`.

:::note
One scheduler takes up to 32 triggers. One more stops with `Exceeded MAX_TRIGGERS (32)`.
:::
