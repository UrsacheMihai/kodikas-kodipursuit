# Calibration
> Measure the robot in this order. Every step needs the ones before it.

The classes only calculate. Your OpMode collects the measurements and passes them in, which means you can test it on a PC too.

:::steps
### The gyro

`ImuYawScalarCalibrator` checks drift and noise while the robot stands still. Then you turn it around several times in both directions, and it finds the scale.

@code gyro

### Odometry distance

`OdometryScaleAndSkewSolver` works with pushes along a wall. It finds the distance scale, a pod mounted at an angle and swapped cables.

@code scale

### Pod offsets

Turn the robot on the spot and compare how far each pod rolled.

@code spin

Use `DriftCompensatedSpinSolver` if the robot creeps sideways while it turns.

@code bothspins

### The middle of the robot

A robot does not turn exactly around its middle. `OriginReconciliationSolver` moves the offsets to the real middle.

@code middle

### The camera

| Your camera | Use |
|---|---|
| does not move | `CameraMountSolver` |
| tilts with a servo | `CameraExtrinsicSolver` |
| swings around a hinge | `KinematicArcCameraSolver` |

@code fixedcamera

### The turret

`TurretAimCalibrator` finds its centre, its scale and the play in the gears. Aim at the same mark from both sides.

@code turret

### Shots

First the [table](shooting#make-your-table) with the robot standing still, then `DynamicSotmCalibrator` for shots while driving.

@code movingshots
:::

## Is the result good?

Every solver says whether its result passed, for example `regressionPassed`. Do not use a result that failed, even when the numbers look right. Measure again.

:::note
Repeat a measurement three times. If the three results differ more than you can accept on the field, the way you measure is the problem.
:::
