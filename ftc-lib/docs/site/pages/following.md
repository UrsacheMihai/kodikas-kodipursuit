# How path following works
> You do not need this page to use paths. Read it when you tune them, or when you want to explain your robot to a judge.

In every loop, `PursuitFollower` answers four questions.

:::steps
### Where on the path am I?

It looks for the point of the curve that is closest to the robot. `ArcLengthTable` knows how many meters lie before and after every point, so it also knows how far there is left to drive. `GaussLegendre` measures these lengths.

### Which way should I drive?

`GuidedVectorField` mixes two directions: along the path and back to the path. Close to the path the robot drives along it. Far away it heads almost straight back.

The direction is `along − k · e · side`, made one unit long. `e` is the distance beside the path and `k` is `kGvf`.

### How fast may I go?

`VelocityEnvelope` takes the lowest of these speeds:

| Limit | Speed |
|---|---|
| your maximum | `maxVelMPerS` |
| braking in time for the end | √(endSpeed² + 2 · braking · distance left) |
| the bend right here | √(sideways limit ÷ how sharp the bend is) |
| the same bend, if the robot looks along the path | 80% of the turning speed limit ÷ how sharp the bend is |
| every bend ahead | the bend's speed, plus what can still be braked off before it |

That is why the robot slows down before a bend and not in it. Speeding up is limited as well.

### Which way should I look?

`HeadingController` works out the turning speed from the heading error and from how fast the wanted heading itself is changing.
:::

## Close to the end

In the last 16 cm (`terminalCaptureRadiusM`) another controller takes over. It aims at the end point itself and no longer at the curve. The path is finished when position, heading and speed are all within their tolerances for `settleDwellSec`.

If the robot holds a little outside the tolerance for 1.25 s, the follower accepts it, up to 2.5 times the position tolerance when it is standing still. Farther away it keeps trying. That is why an Auto needs a [time limit](lesson-path#always-add-a-time-limit).

## The curves

| Class | What it is |
|---|---|
| `BezierCurve` | what every curve can do |
| `CubicBezier` | four control points, also used for straight lines |
| `QuinticBezier` | six control points, made from two points and two directions |
| `KodiPathSegment` | one curve with its heading, limits and commands |
| `KodiPathChain` | all segments together |

## Use the parts alone

You can use each part without the follower, for example to draw a path or to check a speed:

@code curves
