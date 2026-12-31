# Build paths
> A path is a chain of lines and curves. You say where to go, and the library works out the speed.

## Try it

Drag the round points to move them. Drag the squares to change the direction the robot leaves or arrives in. Double-click the field to add a point.

@demo path

## The code

@code path

Every `with…` call changes the segment added just before it. `withConstraints` also applies to all later ones.

## Segments

| Method | Shape |
|---|---|
| `lineTo(end)` | a straight line |
| `hermiteQuinticTo(end, startDirection, endDirection)` | a smooth curve. Longer directions make wider bends. |
| `cubicTo(p1, p2, end)` | a curve with your own control points |
| `quinticTo(p1, p2, p3, p4, end)` | the same with more of them |

:::note
Make sure that a segment begins in the direction in which the one before it ends. At a sharp corner the robot has to slow down almost to a stop.
:::

## Which way the robot looks

A mecanum robot can look somewhere else than it drives.

| Method | The robot |
|---|---|
| `withHeadingTangent()` | looks along the path. This is the default. |
| `withBackwardsHeading()` | drives in reverse, with its back along the path |
| `withConstantHeading(h)` | keeps one heading |
| `withLinearHeading(end)` | turns evenly along the segment |
| `withTargetLock(point)` | keeps looking at a point on the field |

A [tank drive](tank) can only do the first two.

## Speed between segments

Without `withEndVelocity` every segment ends at a stop. When the robot should drive through, give the segment an end speed, such as `withEndVelocity(1.0)`. If that is too fast for the next bend, the library lowers it.

## The other alliance

`mirrorForAlliance` builds the same path for the other side. For red it returns the path unchanged. Which rule fits depends on how that season's field is built:

@demo mirror

| Rule | (x, y, heading) becomes, on a field of length L |
|---|---|
| `DIAGONAL_TRANSPOSE` | (y, x, 90° − heading) |
| `LATERAL_X_MIRROR` | (x, L − y, −heading) |
| `ROTATIONAL_180` | (L − x, L − y, heading + 180°) |

:::warn
If the path starts at a negative x or y, the library assumes that the field's origin is in its centre and uses 0 for L.
:::

## Limits

- A path has at most 16 segments. One more stops with `A path takes at most 16 segments`.
- A segment has at most 8 `onProgress` and 8 `onDistanceRemaining` commands.
- Build paths in `onInit()`, because building does all the slow maths.
