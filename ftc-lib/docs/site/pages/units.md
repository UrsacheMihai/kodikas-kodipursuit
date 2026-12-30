# Units and directions
> The whole library uses the same units. Most strange robot behaviour starts with a wrong one.

| What | Unit or direction |
|---|---|
| Distance | meters |
| Time | seconds |
| Angle | radians. Turning left is positive. Methods ending in `Deg` take degrees. |
| Speed | meters per second, and radians per second for turning |
| Robot | +x is forward, +y is left |
| Field | at heading 0 the robot faces +x, and its left side points to +y |

:::warn
Degrees passed to a method that wants radians give no error. Write `Math.toRadians(90.0)`.
:::

## See it move

Drag the slider and watch what heading, robot speed and field speed mean.

@demo field

The same push of the stick gives a different movement on the field when the robot is turned. `ChassisSpeeds.robotToFieldInto` and `ChassisSpeeds.fieldToRobotInto` convert between the two.

## Useful numbers

| Distance | Meters |
|---|---|
| 1 inch | 0.0254 |
| one field tile (24 inches) | 0.6096 |
| the whole field (12 feet) | 3.6576 |
| 18 inches, the usual size limit | 0.4572 |

| Angle | Radians |
|---|---|
| 45° | 0.785 |
| 90° | 1.571 |
| 180° | 3.142 |
