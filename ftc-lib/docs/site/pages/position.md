# Robot position
> `PoseEstimator` turns odometry readings into a position you can trust.

## Every loop

@code pose

The speed must be the robot's own: forward and left as seen from the robot. The Pinpoint reports it as seen from the field, so convert it first, like the [position lesson](lesson-position) does.

## Impossible readings

`updateOdometry` returns false when a reading cannot be right:

- it is not a number
- it jumped by more than 0.20 m or 0.55 rad in one update

The estimator then continues with the last good speed for up to 5 updates. After that it waits for a good reading. `PoseEstimator.getEsdGlitchCount` counts the rejected readings. If the number keeps growing, check the cable.

## Start position

`resetPose(fieldPose, rawPose)` says "the robot is here now". The second value is what the odometry reads at that moment.

## Add a camera

Odometry drifts slowly. A camera that sees AprilTags can pull the position back a little with every picture.

@code vision

A picture moves the position by at most 15 mm, so one wrong picture cannot throw the robot off. The estimator ignores pictures that are more than 0.45 m away from the odometry position, or that were taken while the robot turned fast.

:::note
Check the odometry alone first. A camera that hides an odometry mistake makes both harder to find.
:::
