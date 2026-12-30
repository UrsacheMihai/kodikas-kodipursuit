# Know where the robot is
> Two small wheels on the floor and a gyro tell the robot its position on the field, many times per second.

This lesson uses the goBILDA Pinpoint, a small computer that reads two odometry pods and its own gyro.

## The odometry subsystem

@code odometry

What happens in `readSensors`:

1. The Pinpoint reports position and speed as seen from where it was reset.
2. `fieldToRobotInto` turns that speed into the robot's own forward and left.
3. `PoseEstimator` checks the reading, rejects impossible jumps and gives the position on the field.

`startAt` tells the estimator where the robot stands on the field. Call it in `onStart()`.

The Pinpoint measures its gyro for a moment after INIT. Keep the robot still and wait about a second before you press START. `isReady()` stays false until it is done, and the Auto in the next lesson waits for that.

:::warn
The numbers in `setOffsets` are an example. The first one is how far left of the middle the forward pod is, the second how far in front of the middle the sideways pod is, both in millimeters. Right and behind are negative.
:::

## Check it by hand

Start `DriveTeleOp`, leave the sticks alone and push the robot. `Position` on the Driver Station shows x and y in meters and the heading in degrees.

| Push the robot | You should see |
|---|---|
| 1 m forward | x grows by about 1.0 |
| 1 m to its left | y grows by about 1.0 |
| turn it left by 90° | the heading grows by about 90 |
| turn it once around on the spot | x and y return to almost the same numbers |

If a number goes the wrong way, change that pod from `FORWARD` to `REVERSED`. If turning on the spot moves the position in a circle, the offsets are wrong. [Calibration](calibration) shows how to measure them.

## Next

The robot can drive and knows where it is. That is all it needs to [follow a path](lesson-path).
