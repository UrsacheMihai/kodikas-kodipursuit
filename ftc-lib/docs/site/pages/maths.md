# Maths tools
> Points, positions, speeds and small helpers. They are plain Java, so you can use them in tests as well.

| Class | Holds |
|---|---|
| `Vec2d` | a point or a direction |
| `Pose2d` | a position and a heading |
| `ChassisSpeeds` | forward, left and turning speed |
| `Twist2d` | a small movement |

## From the robot to the field

@code math

Methods ending in `Into` write to an object you already have, so the loop creates no garbage.

## Helpers for sticks and angles

@code shaping

`MathUtil.angleDiffRad` takes the wanted angle first and the current one second. Always use it to compare headings. A plain minus goes wrong at 180°, where the robot would turn the long way around.
