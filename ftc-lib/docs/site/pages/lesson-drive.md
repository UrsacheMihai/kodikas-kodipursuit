# Make the robot drive
> Four mecanum wheels and one gamepad. At the end the robot drives forward, sideways and turns at the same time.

## Try it first

Drag the white dot to choose the direction and use the slider to turn. The numbers are the powers that the code below calculates.

@demo drive

## The drive subsystem

All four rollers push the robot at an angle, so the direction depends on the mix of the four wheels. `ChassisSpeeds` holds the wish: `vx` forward, `vy` left, both in m/s, and `omega` turning left in rad/s.

@code drive

When one wheel would need more than full power, all four are scaled down together. The robot is then slower, but it still goes in the right direction.

## Put the robot together

One class creates all hardware, so TeleOp and Auto use exactly the same robot. It already contains the odometry from the [next lesson](lesson-position). Add that file too.

@code robot

## The TeleOp

@code teleop

A stick pushed forward gives a negative number, and so does a stick pushed left. That is why all three have a minus.

## Check the wheels

Put the robot on blocks so that the wheels are in the air. Then push the left stick forward a little.

:::steps
### All four wheels turn forward
If one turns backward, change its direction from `FORWARD` to `REVERSE`, or the other way around, in `Robot`.

### The right wheel turns
If a different wheel moves than you expect, two motors have each other's name or port.

### Now on the floor
Push the stick left. The robot must slide left without turning. If it turns or stays in place, two wheels are swapped, or the rollers do not form an X when you look from above.
:::

## Measure your top speed

`MAX_SPEED` must match your robot, or paths will be too slow or too fast. Drive straight at full power with a full battery, look at the speed from the odometry and use that number.

This one number is enough to start with. Later, `HolonomicDrive` can also use a separate speed for sideways, and it knows [X-drive and H-drive](drives) too.

## Drive as seen from the field

With this change, forward on the stick is always away from you, however the robot is turned. `heading` is the robot's heading on the field, `robotSpeeds` is a second `ChassisSpeeds` and `drive` is `robot.drive`:

@code fieldcentric Inside onLoop

`awayFromDriver` is the direction you look in when you face the field. Use 0° if that is +x, and 180° if it is −x.

This needs the right start heading. Call `robot.odometry.startAt(…)` in `onStart()` with the robot's real position, and drive only once `isReady()` is true.
