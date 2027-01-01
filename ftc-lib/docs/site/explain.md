## ballistics.BallisticProfile

You shoot from a few known distances and write down what worked. This class keeps that table and answers for every distance in between: how high the hood, how much flywheel power, how long the flight takes.

- It draws a smooth curve through your rows. Between two rows the answer always stays between their two values, so it never invents a strange hood angle.
- Farther than the last row it uses the last row. Closer than the first row it keeps that row's hood and power, and shortens the flight time in proportion.
- The hood never leaves its limits, 0.05 to 0.95 unless you call `setHoodSafetyClamps`. That protects the gears at the ends.
- The flywheel runs slowly while the robot is empty (`setWarmIdlePower`) and speeds up when the intake runs or a game piece is inside.

`createDefault` gives you an invented table to try things out. Replace it with your own before you shoot at anything.

## ballistics.ShotSolution

An empty form that `SotmSolver` fills in. Create one in `onInit()` and pass the same one every loop.

| Read this | To |
|---|---|
| `turretServoNormalized`, `hoodPitchNormalized`, `flywheelPower` | move the hardware |
| `headingAssistOmegaRadPerSec` | help the turret by turning the robot |
| `isReadyToFire`, `aimErrorRad` | decide whether to shoot |
| `inRearBlindSpot`, `stowed` | see why the turret is not aiming |
| `virtualTargetX`, `virtualTargetY` | draw where the solver really aims |

The "virtual target" is the point beside the real target that makes up for the robot's own movement.

## ballistics.SotmSolver

A ball thrown out of a moving car keeps the car's speed. A shot does the same. This class works out where to aim so that the shot still arrives.

**What it does in every loop**

1. It smooths the robot's speed, if you switched that on.
2. It works out where the turret will be when the shot leaves (`setFeederLatencySec`).
3. It moves the target against the robot's movement: speed × flight time. A new distance means a new flight time, so it repeats this until nothing changes any more.
4. It turns that into a turret angle, ahead by the time the servo needs (`setServoPhaseLagSec`).
5. It keeps the turret inside its limits and asks the robot to turn when the turret gets near the end.
6. It says whether the aim is good enough.

**Settings to match to your robot**

| Setting | Where the number comes from |
|---|---|
| `setTurretPivotOffset`, `setGearReduction` | the CAD model |
| `setCenterPwm`, `setBacklashHalfAngleRad` | `TurretAimCalibrator` |
| `setServoPhaseLagSec`, `setProfile` | `DynamicSotmCalibrator` and your shot table |
| `setAngularLimitsDeg` | how far the turret may turn before something touches |

"SOTM" means shoot on the move.

## calibration.CameraExtrinsicSolver

For a camera on a tilting servo. It finds where the lens sits on the robot and which servo position gives which tilt.

**You need** one tag at a known place in front of the robot, a tape measure, and a robot that does not move.

1. Move the servo to at least 3 positions. The tag must stay in the picture.
2. At each position, record what the camera reports. Use `recordObservation` for distances, or `recordCameraSpaceObservation` for the camera's raw values.
3. Call `solve` and check `valid`.

@code tiltcamera

If it is not valid, the tilt did not follow the servo in a straight line. Usually a screw is loose or the camera had not stopped moving yet.

If the lens is far from the servo's axle, use `KinematicArcCameraSolver`. It also tells you with `aprilTagPitchReached` and `floorPitchReached` whether the servo can really reach the tilt you asked for.

## calibration.CameraMountSolver

For a camera that does not move. It finds its place, tilt and sideways angle, and also notices when all tags are shifted or the camera measures distances wrongly.

**You need** at least 6 tag sightings from different places, and a robot that knows its position.

1. Put the robot on a known place where it sees tags.
2. Call `record` once for every tag in the picture.
3. Repeat from other places. Look at the same tags **from both sides**, or the solver cannot tell a wrong camera position from shifted tags.
4. Call `solve` with your ruler measurements as a start, and check `solved`.

@code fixedcamera

`rmsDirectionRad` is the typical error that is left. Compare it with how exactly you need to aim.

## calibration.DeadWheelSpinCalibrator

The quick way to find out how the odometry pods are mounted. It has three separate tests:

| Test | You do | You get |
|---|---|---|
| `detectPolarity` | push the robot 20 cm forward and 20 cm to the left | whether a pod counts backwards |
| `recordSpinSample`, `solveSpinRegression` | turn the robot on the spot | how far each pod is from the turning point |
| `recordStaticImuSample`, `evaluateStaticImuAudit` | leave the robot alone for 10 s | whether the gyro drifts or shakes |

Say `setMillimeters(true)` when you pass millimeters, and `false` for meters.

@code spin

The idea of the spin: a pod far from the middle rolls a long way in one turn, a pod near the middle hardly rolls. Distance rolled ÷ angle turned is the offset.

If `regressionPassed` is false, the robot slid while it turned. Use `DriftCompensatedSpinSolver`.

## calibration.DriftCompensatedSpinSolver

Finds the pod offsets like `DeadWheelSpinCalibrator`, but still works when the robot wanders while it spins. Robots on foam tiles always wander a little.

It first allows for a slow drift, then compares a spin to the left with a spin to the right. Whatever pushes the robot the same way in both spins cancels out.

1. Spin at least 2.5 turns to the left. Call `recordTick` in every loop.
2. Call `latchCurrentAsCcw`, then `reset`.
3. Spin the same to the right and call `latchCurrentAsCw`.
4. Call `solveBidirectional` and check `passed`.

@code bothspins

The result belongs to the point the robot turns around. That is not exactly its middle, so continue with `OriginReconciliationSolver`.

## calibration.DynamicSotmCalibrator

Finds out why shots miss while the robot moves, although they hit when it stands still. It needs shots, a tape measure and patience.

| Test | You do | You learn |
|---|---|---|
| 1: `recordStrafeShot` | shoot while driving sideways, both ways | the real flight time |
| 2: `recordRadialShot` | shoot while driving towards the target and away from it | whether the hood is too slow or the air slows the shot |
| 3: `recordSpinShot` | shoot while turning, both ways, at two speeds or more | how late the turret is, and the play in its gears |

@code movingshots

Test 2 needs at least 4 shots.

`record…` returns false for a shot that cannot be used, for example because the robot was still speeding up. Repeat that shot.

Do the tests in this order, and only after standing shots land where they should.

## calibration.ImuYawScalarCalibrator

Checks the sensor that measures turning. If it counts 1 % too little, the robot is wrong by more than 3° after one full turn.

| Test | You do | Good if |
|---|---|---|
| Standing still | nothing, for 10 s or more | `staticAuditPassed` |
| Rocking | hold the robot in place and tip it back and forth by 5° | `rockTestPassed` |
| Turning | turn at least 3 whole turns to the left, then to the right | `scalarPassed` |

@code gyro

Use `combinedScalar` as the sensor's new scale. The class allows for the scale that was active during the test, which is its first number.

A tag can count the turns for you: `recordHeadingSample` and `recordOpticalTxSample` notice every time it passes the middle of the picture. After each direction call `latchOpticalAsCcw` or `latchOpticalAsCw`, and call `resetOpticalCrossings` before you turn the other way. At the end call `solveFromLatchedOptical`.

## calibration.KinematicArcCameraSolver

For a camera whose lens is not on the servo's axle. When the servo turns, the lens swings on an arc, so the camera's place changes with its tilt. This class finds the hinge and works out the lens position for every angle.

1. Call `configure` with a safe servo position and the lens distance from your CAD model.
2. Record the same tag at 3 servo positions or more.
3. Call `solve` with the two tilts you want and the servo's safe limits.

@code hingecamera

If you pass `true` to `configure` and tilt over 35° or more, it finds the lens distance as well.

`tagSizeScaleRatio` should be close to 1. If it is off by more than 4 %, the camera was told the wrong tag size.

## calibration.OdometryScaleAndSkewSolver

Finds out how many counts make one millimeter **on your tiles**. The number in the data sheet is for a hard floor.

1. Push the robot forward and then left by hand, at least 12 cm. This finds pods that count backwards and swapped cables.
2. Slide the robot along the field wall for at least 30 cm, longer is better. Measure the way with a tape measure.
3. Go there **and** back, forward and sideways. That makes four runs.
4. Call `solve` and check `passed`.

@code scale

| `faultCode` | What to do |
|---|---|
| `INSUFFICIENT_TRAVEL` | push farther |
| `SWAPPED_POD_CABLES` | swap the two cables |
| `EXCESSIVE_CROSS_AXIS_LEAKAGE` | push straighter, or check whether a pod is loose |
| `HEADING_EXCURSION_EXCEEDED` | keep the robot flat against the wall |
| `PUSH_TEST_MISSING` | do step 1 first, in both directions |
| `INSUFFICIENT_WALL_RUNS` | a direction is missing |
| `BIDIRECTIONAL_ASYMMETRY_EXCEEDED` | there and back differ: a pod slips or its spring is weak |
| `EXCESSIVE_SKEW_ANGLE` | a pod is mounted crooked. Straighten it. |

## calibration.OriginReconciliationSolver

A robot does not turn exactly around its middle, because one side is heavier. The spin tests measure from the turning point, but your start positions are measured from the middle. This class works out the difference.

**With a corner (method A)**

1. Push the robot into a corner of the field and set the odometry to the true position of its middle. Call `reset` with this first heading.
2. Turn it by 90°, push it back into the corner, and record. Do this three times, so that you have all three other headings. With fewer turned stops the result does not pass.
3. Go back to the first heading and record with `isClosureReturn` set to true. This checks that the odometry did not slip meanwhile.

@code middle

**With a camera (method B)**

Turn the robot in front of tags by 60° or more. Record at least 8 samples with `recordFiducialSpinSample` and call `solveFiducialCircleFit`.

Then give `yFwdGeomMm` and `xStrGeomMm` to the odometry.

## calibration.TurretAimCalibrator

Finds which servo position points the turret straight ahead, how far it turns for each servo step, and how much play the gears have.

1. Put a mark on the wall at a known distance.
2. Turn the robot to a known heading and aim the turret at the mark by hand, using a laser or the camera.
3. Record the heading, servo position and distance. Pass 1 if the turret came from the right, and -1 if it came from the left.
4. Repeat with other headings, from both sides.
5. Call `solve` and check `valid`.

@code turret

With at least 6 observations and marks at different distances (over 20 cm apart) it also finds where the turret's turning point is. Otherwise set it from the CAD model with `setFixedTurretOffsetXMeters` and `setFixedTurretOffsetYMeters`. If the play is more than 1.5°, the result is refused. Tighten the gears first.

## command.Command

A command is one job with a beginning, a middle and an end: "raise the arm", "follow this path", "wait half a second".

@code command

You write four small methods, and `KodiScheduler` calls them at the right time. `requirementsMask` says which mechanisms the job needs. Two jobs that need the same mechanism can never run together.

`end` runs in every case, also when something else interrupts the command. Put "stop the motor" there.

## command.Commands

Ready-made pieces, so that you rarely write a whole `Command` yourself. Put them inside each other like boxes: a sequence can contain a race, which contains another sequence.

@code groups

All of them are created once in `onInit()`. Running them creates no garbage.

## command.KodiOpMode

There are two classes with this name:

| Class | Use it for |
|---|---|
| `hardware.KodiOpMode` | real OpModes on the robot |
| `command.KodiOpMode` | the same life cycle on a PC, for tests |

This one knows nothing about the FTC SDK. The one for the robot has one of these inside and lets it do the work, so a test runs through the same steps as the robot does: `initialize`, `startMatch`, `tickLoop` and `stopMatch`.

## command.KodiScheduler

The conductor. You call it once per loop, and it does everything in the same order every time:

1. ask the hubs for new values
2. every subsystem reads its sensors
3. buttons are checked, commands run, and every subsystem calculates
4. the battery is checked, then every subsystem writes to its motors

The order matters. All decisions of one loop use the same sensor values, and no motor moves before every decision is made.

It holds up to 16 subsystems, 32 active commands and 32 triggers. `cancelAll` stops all commands, and `reset` also forgets subsystems and triggers.

In an OpMode you get it with `getScheduler()`.

## command.Subsystem

One mechanism of the robot, such as the drivetrain or the arm.

@code subsystem

The rule: **only the subsystem touches its motors**. Commands tell the subsystem what they want, and the subsystem decides how to do it. When a motor does something strange, there is only one place to look.

Each subsystem has its own number from 0 to 15 (`subsystemId`). `requirementMask` turns that number into the form that commands use.

## command.Trigger

Watches one button or one condition and starts commands when it changes.

@code trigger

It remembers what the button did in the last loop. That is how it can tell "just pressed" from "still held", and a tap from a long press. A tap counts when you let go, because only then is it clear that it was short.

## drive.Drive

The two things every drive can do: take a wanted speed with `setSpeeds` and stop with `stop`. Write your commands against `Drive`, and they work with every robot, whatever wheels it has.

@code drivekinds

It is also a `Subsystem`, so register it with the scheduler like every other mechanism.

## drive.HolonomicDrive

Turns one wanted robot speed into the power of every wheel, for drives that can move sideways.

| Drive | Create it with |
|---|---|
| mecanum wheels | `mecanum` |
| four omni wheels in the corners | `xDrive` |
| omni wheels left and right and one across | `hDrive` |

@code drivekinds

It needs three top speeds that you measure: forward, sideways and turning. Then wheel sizes and gear ratios do not matter. When one wheel would need more than full power, all of them are slowed down together, so the direction stays right.

The page [Mecanum, X and H drive](drives) shows how to measure the speeds and check the wheels. With `correctWheelSpeeds` the motor encoders keep all wheels equally fast.

## drive.SwerveDrive

Works out for every wheel where it has to point and how fast it has to roll, from one wanted robot speed.

@code swerve

It needs the place of every wheel and one measured speed. Two wheels are enough, four are usual. A wheel never turns much further than a quarter turn, because it can also roll backwards. When one wheel would need more than full power, all of them are slowed down together.

It was tested in simulation only. The page [Swerve drive](swerve) shows how to set up the wheels one by one before the first drive.

## drive.SwerveModule

Describes one wheel of a `SwerveDrive`. You create it once and hand it to the drive, which does the rest.

@code swerve

The place is measured from the point the robot turns around: meters to the front, then meters to the left. The last two numbers tune the steering: power for each radian that is missing, and a little extra power against friction.

`getAngleRad` tells you where the wheel pointed in the last loop. Show it on the Driver Station while you [set up the wheels](swerve#set-up-the-wheels).

## drive.SwerveSteering

The two things a steering must do for `SwerveDrive`: tell where the wheel points and turn it. For a continuous servo with an analog sensor, `ServoSteering` is ready to use. For a motor, write a small class:

@code steeringmotor

Left is always positive, for the angle and for the power. If the two disagree, the wheel spins without end.

## drive.TankDrive

Drives a robot with wheels or tracks on the left and on the right. All motors of one side always do the same.

@code tankdrive

It needs two speeds that you measure: forward and turning. A wish to move sideways is ignored. When one side would need more than full power, both are slowed down together, so the robot stays on the same curve.

The page [Tank drive](tank) shows how to check the wheels and follow a path.

## hardware.CachedMotor

Sending a power to a motor takes time, even when it is the same power as before. This class sends it only when something changed.

It sits between your code and the motor:

1. `setTargetPower` only remembers what you want.
2. `flush` applies the battery limit from `PowerBudgeter` and the ramp, then sends the power if it changed by 0.002 or more.

Stopping is never delayed: a change to zero is sent at once. If the hub reports an error, the next `flush` tries again.

@code subsystem

For a drive motor, also call `setMeasuredWheelSpeedMPerS`. It lets the library limit the current when the robot changes direction at full speed. The ready-made drives do that for you after `correctWheelSpeeds`.

## hardware.CachedServo

A servo with safety limits.

@code servo

| Need | Use |
|---|---|
| it must not push against the end | the two limits, or `setEndpointLimits` |
| it turns the wrong way | `setReversed` |
| it is mounted a little crooked | `setNeutralTrimOffsetPwm` |
| "half open", whatever the limits are | `setScaledPosition(0.5)` |
| it should not jump at the start | `beginSoftStart` with the position it is probably in |

A normal servo cannot say where it is. The first move is slow only if you tell `beginSoftStart` the right starting position.

`getTimeSinceLastMoveSeconds` tells you how long ago the last command was sent, which helps to know whether the servo has arrived.

## hardware.KodiOpMode

The base of all your OpModes. You fill in the parts you need:

| Method | Runs |
|---|---|
| `onInit()` | once after INIT. Create everything here. |
| `onInitLoop()` | again and again until START |
| `onStart()` | once after START |
| `onLoop(dtSeconds)` | in every loop, before the scheduler |
| `onStop()` | once at the end, also after an error |

@code opmode

It is an ordinary `LinearOpMode` of the FTC SDK, so `gamepad1`, `gamepad2`, `hardwareMap` and `telemetry` are there as usual.

You do not write a loop yourself. `dtSeconds` is the time since the last loop and always lies between 0.0001 and 0.10 s, so one slow loop cannot make the robot jump.

For a match clock, add up `getLastElapsedSeconds()` instead. It returns the real time of the loop, also when that was longer than 0.10 s.

`getTelemetryCompact()` writes to the Driver Station without slowing the loop.

## hardware.LynxHubManager

Asking a hub for one encoder takes about as long as asking for all of them. This class asks once per loop and stores the answers.

@code opmode

The Control Hub is read in every loop. The Expansion Hub hangs on a slower cable, so it is only read when you need it: call `ensureExpansionCacheFresh` before you read a sensor on it, and use the sensor only if it returns true. `setAlwaysClearExpansionHub(true)` is simpler and a little slower.

It also measures the battery every 20 ms. `getLatestBatteryVoltage` is smoothed, and `isVoltageHealthy` is false when the last measurement failed.

For tests, `setSimulatedBatteryVoltage` pretends any battery you like.

## hardware.MotorShutdown

One line for `onStop()`. If a motor reports an error while stopping, an ordinary list of `setPower(0)` would end there and leave the rest running. This method tries every motor, then tries the failed ones a second time, and only then reports the error.

@code subsystem

Pass **every** motor of the robot.

## hardware.PowerBudgeter

When many motors pull at once, the battery voltage falls. If it falls too far, the hub restarts in the middle of the match. This class lowers that risk by taking power away from the least important motors first.

@code battery

| Battery | What happens |
|---|---|
| above 10.6 V | everything gets what it wants |
| 10.6 V down to 9.6 V | the drivetrain and the helper motors get less and less |
| below 9.6 V | helper motors stop until the battery is back at 10.2 V |

Scoring motors get **more** power as the voltage falls, so that shots stay the same.

`setThresholds` changes the three voltages. `setDrivetrainVoltageNormalizationEnabled(true)` makes the robot drive the same with a full and a used battery.

## hardware.TelemetryCompact

Writing text to the Driver Station is surprisingly slow and creates a lot of garbage. This class sends only ten times per second and reuses its memory.

@code telemetry

You may call it in every loop. If it is not time to send yet, it skips the work. It has room for 32 number lines. More lines work too, but each one creates garbage.

Use `addDouble`, `addInt`, `addBoolean` and `addPose2d`. `addNumber` takes a format such as `%.2f`. `addData` takes anything, but turning numbers into objects creates garbage.

## hardware.ServoSteering

Steering for one wheel of a swerve drive: a continuous servo turns it, and an analog sensor knows where it points.

@code swerve

The sensor must turn exactly once when the wheel turns once. You tell the class two things that you find on your robot: whether the sensor counts the wrong way round, and what it shows when the wheel points forward.

Small changes of the power are not sent, but a stop always is. The page [Swerve drive](swerve#set-up-the-wheels) goes through the setup step by step.

## hardware.FakeRobot

The start of every test with fake devices. It holds the hardware map and the clock.

@code fakeopmode

`run` plays your loop, and `step` lets time pass without your code. The page [Fake motors and sensors](fakes) explains all of it.

## hardware.FakeMotor

A motor with an encoder that exists only in a test. `device()` is what your code sees, and everything else is the truth.

@code fakefault

| Need | Call |
|---|---|
| a lift or an arm | `setWeight`, `setStops` |
| a flywheel | `setSpeedUpSeconds` |
| a fault | `setEncoderLoose`, `setDead`, `setPowerWiresSwapped`, `setBlocked`, `setBlockedAbove` |
| to turn it by hand | `moveTo` |
| what really happened | `getTicks`, `getSpeed`, `getPower` |

All positions are encoder ticks. The page [Fake motors and sensors](fakes) shows a whole test.

## hardware.FakeServo

A servo that exists only in a test. It moves as fast as you say, and `getPosition` is where it really is. The code on the robot could never know that.

@code fakesensor

## hardware.FakeDistanceSensor

A distance sensor that exists only in a test. `setMeters` puts something in front of it, and `setUnplugged` pulls out its cable.

@code fakesensor

## logging.DataLog

Telemetry is gone when the match is over. This class keeps the values you choose, 20 times per second, and writes them to a table that any spreadsheet can open.

@code datalog

Everything stays in memory while the robot runs, so the loop is not slowed down by files. `save` writes the file in the background after STOP. If the folder cannot be used, the robot does not notice, and `getSaveProblem` says why.

The page [Record a run](logging) shows how to get the files from the robot.

## pursuit.ArcLengthTable

A curve is calculated with a number `t` from 0 to 1. But `t = 0.5` is not half of the way in meters. This table translates between the two.

@code curves

| Question | Method |
|---|---|
| How long is the curve? | `totalLength` |
| How many meters are done at `t`? | `sAtT` |
| Which `t` belongs to this many meters? | `tAtS` |
| How sharp is the bend there? | `curvatureAtS` |
| Which point of the curve is closest to me? | `project`, or `projectGlobal` if you do not know where to begin |

`project` starts from the last answer and is fast. `projectGlobal` checks the whole curve and is safe after a jump.

## pursuit.BezierCurve

What every curve can answer: where a point is, which way the curve runs there and how sharply it bends. The curve is described by control points: it starts at the first, ends at the last, and is pulled towards those in between.

@code cubic

`evalInto`, `deriv1Into` and `deriv2Into` give the point, its first derivative (direction and speed along `t`) and its second derivative (how that changes). `unitTangentInto` is the direction with length 1, and `unitNormalLeftInto` points to the left of it.

You usually build paths with `KodiPathChain` and never touch a curve directly.

## pursuit.CubicBezier

A curve with four control points: start, two that pull, end. It leaves towards the second point and arrives from the third.

@code cubic

`fromLine` makes a straight line. In a path, use `lineTo` and `cubicTo`.

If two curves meet, prefer `QuinticBezier`. It can also match the bend where they join, so that the robot does not jerk.

## pursuit.GuidedVectorField

Decides which way to drive when the robot is not exactly on the path. Think of arrows drawn all over the field: near the path they point along it, far away they point back to it.

@code curves

How strongly the arrows bend back is `PathConstraints.kGvf`. Too small and the robot returns lazily, too large and it swings from side to side.

After `computeInto`, `getLastSignedCrossTrackError` says how far beside the path the robot is. Plus means left of it.

## pursuit.HeadingController

Works out how fast to turn so that the robot looks the right way. It adds two parts: the turning the path itself needs, and a correction for the error that is left.

| Mode | The robot looks |
|---|---|
| `TANGENT` | along the path |
| `BACKWARDS` | against the path, so the robot drives in reverse |
| `CONSTANT` | always the same way |
| `INTERPOLATED` | from one heading to another, evenly over the path |
| `TARGET_LOCK` | at one point on the field |

@code heading

The follower calls it for you. The two numbers to tune are `PathConstraints.kPHeading` and `PathConstraints.kDHeading`.

## pursuit.KodiPathChain

A whole route. You build it once, in `onInit()`, from lines and curves.

@code path

`build` does all the slow maths, such as measuring lengths and working out where to brake. Following the path afterwards is fast.

`mirrorForAlliance` gives you the same path for the other side of the field.

## pursuit.KodiPathSegment

One line or curve of a path, together with everything that belongs to it: where the robot looks, the limits, the speed at the end and commands that start on the way.

@code segments

You normally set these with the `with…` and `on…` methods of the path builder. `resetTriggers` lets the events run again, and the follower calls it when a path starts.

## pursuit.PursuitFollower

Drives a path. Give it the position and the speed in every loop, and it answers with the speed the robot should drive at.

@code follow

1. `start(path)` once.
2. `update` in every loop. Send the answer to the wheels.
3. When `isFinished` is true, stop the wheels.

It looks at where the robot **is**, not at a clock. If someone pushes the robot, it continues from there and does not try to catch up with a plan.

At a segment with an end speed it moves on within `setFlyByRadiusMeters` of the end. At every other segment it stops, corrects and waits until everything is quiet.

If it finishes too late, read [how the end works](following#close-to-the-end).

## pursuit.PathConstraints

All numbers that decide how a path is driven. The values you find here are a start, not a truth. Change them with the [tuning lesson](lesson-tune).

| Group | Values |
|---|---|
| How fast | `maxVelMPerS`, `maxAccelMPerS2`, `maxDecelMPerS2`, `maxLateralAccelMPerS2`, `maxOmegaRadPerSec` |
| How strongly it stays on the path | `kGvf`, `kCentripetal` |
| How strongly it turns | `kPHeading`, `kDHeading` |
| How it corrects at the end | `terminalCaptureRadiusM` and all names with `Terminal` |
| When it is finished | `positionToleranceM`, `headingToleranceRad`, `settleVelocityMPerS`, `settleDwellSec` |
| Overcoming friction | `minTranslationalSpeedMPerS`, `minTurnStictionOmegaRadPerSec`, `turnStictionBreakawayOmegaRadPerSec` |

In the names, `kP` reacts to the error, `kI` to an error that stays, and `kD` slows the correction down so that it does not overshoot.

Do not change `DEFAULT`. Copy it first: `new PathConstraints(PathConstraints.DEFAULT)`.

## pursuit.QuinticBezier

A curve with six control points. The two extra points let it match direction **and** bend at both ends, so curves join without a jerk.

@code curves

You rarely place six points by hand. `fromWaypointsAutoC2` needs only two points and two directions. `fromHermite` lets you set the bend at the ends too.

In a path, use `hermiteQuinticTo`.

## pursuit.TankFollower

Does the work of `PursuitFollower` for a robot that cannot move sideways. When it is beside the path, it steers back like a car. When it looks the wrong way, it turns on the spot first. When friction holds it, the power for turning grows until it moves.

@code followtank

| You want to | Call once |
|---|---|
| follow a path | `start` |
| turn on the spot | `startTurn` |

Then call `update` in every loop until `isFinished` is true.

At the end it stops level with the end point. A distance to the side stays, and `getDistanceToEndM` tells you how large it is. `requireDrivable` finds a path that a tank drive cannot follow, before the match.

## pursuit.VelocityEnvelope

Works out how fast the robot may be at this point of the path. It looks ahead like a driver: there is a bend in half a meter, so start braking now.

@code curves

A robot that looks along the path must also turn as fast as the bend asks for. Say so with the last value of the longer `computeTargetSpeed`. The path followers do that for you.

It takes the lowest of your top speed, the speed for this bend, the speed from which it can still brake for every later bend, and the speed from which it can still stop at the end.

`enforceCrossSegmentBraking` does the same across segments when a path is built. `computeCentripetalFeedforwardInto` gives a small push to the inside of the bend, because mecanum wheels slip outwards.

## localization.PoseEstimator

Answers "where am I?". It adds up the odometry readings and refuses the ones that cannot be true.

@code pose

**Every loop** call `updateOdometry`. If it returns false, the reading was impossible and the last good speed was used for a moment.

**Protection against bad readings**

| Problem | Protection |
|---|---|
| electrostatic shock or loose cable | jumps larger than `setMaxStepMetersPerTick` or `setMaxHeadingStepRadPerTick` are refused |
| a pod bounces over a tile edge | speed changes above `setMaxPodAccelMPerS2` are cut |
| a pod is mounted crooked | `setPodSkewAnglesRad` corrects it |
| the gyro drifts slowly | `setGyroBiasRadPerSec` subtracts it |
| a collision | `isImpactShockDetected` tells you, so you can trust the position less |

**With a camera** `fuseVision` moves the position a little towards what the camera saw. `setVisionParameters` sets how much. A big difference is refused, unless you allow a jump with `setVisionSnapParameters`.

After the heading was lost, `isHeadingReanchorNeeded` is true until a close picture with two or more tags repairs it.

## localization.VisionMeasurement

One answer from the camera: a position, how old it is and how good it probably is.

@code vision

The age matters. While the camera was calculating, the robot kept moving. `PoseEstimator` remembers its last positions and compares the picture with where the robot was **then**.

`tagCount` and `tagDistanceMeters` say how far to trust it: two tags close by are much better than one far away. `mt1HeadingRad` is the heading from the picture alone. Leave it out if your camera does not report one.

## math.ChassisSpeeds

How the robot moves right now, or how it should move: `vx` forward, `vy` left, in meters per second, and `omega` turning to the left, in radians per second.

@code follow

The same movement looks different from the robot and from the field. `fieldToRobotInto` and `robotToFieldInto` translate. If the robot drives in the wrong direction as soon as it has turned, one of these is missing.

## math.GaussLegendre

Measures how long a curve is. There is no simple formula for that, so it samples the speed at a few carefully chosen points and adds them up with fixed weights. Five or eight points give a result far more exact than a robot needs.

@code cubic

`integrateSpeed8` is what `ArcLengthTable` uses, and `integrateSpeed5` is a little faster and less exact. The `NODES` and `WEIGHTS` are the fixed numbers of this method and must not be changed.

## math.MathUtil

Small helpers that every robot program needs.

| Need | Method |
|---|---|
| compare two headings | `angleDiffRad` |
| bring an angle back to −180° to 180° | `wrapAngleRad` |
| keep a value between two limits | `clamp`, `clampInt` |
| ignore a tiny stick movement | `deadband` |
| fine control near the middle of the stick | `cubicCurve` |
| on/off without flickering | `schmittTrigger` |
| a smooth curve through table values | `computeMonotonicCubicTangents`, then `interpolateMonotonicCubic` |
| a straight line through measurements | `olsLinearInto`, or `olsSlopeThroughOrigin` if it must pass through zero |
| how well that line fits | `olsR2ThroughOrigin` |
| three equations with three unknowns | `solve3x3Into` |

@code shaping

@code linefit

## math.Pose2d

Where the robot is and which way it looks: `x` and `y` in meters, `heading` in radians, plus is left.

@code math

`transformLocalToFieldInto` answers "where on the field is a point that is 30 cm in front of me?", and `transformFieldToLocalInto` answers the opposite. `headingErrorTo` gives the shortest turn to a heading.

## math.Twist2d

A small movement as the robot feels it: so much forward, so much left, turned by so much.

@code twist

If the robot turns while it drives, it moves on an arc and not on a straight line. `expInto` adds the movement along that arc. In every loop the difference is tiny, but over a match it adds up.

## math.Vec2d

A point on the field, or an arrow with a direction and a length.

@code math

| Need | Method |
|---|---|
| length of the arrow | `norm` |
| distance between two points | `distanceTo` |
| direction as an angle | `angleRad` |
| same direction, length 1 | `normalizeInto` |
| turned by an angle, or by 90° to the left | `rotateInto`, `perpLeftInto` |
| add, subtract, make longer | `addInto`, `subInto`, `scaleInto` |
| how much two arrows point the same way | `dot` |
| whether the other arrow is to the left (plus) or right | `cross` |

## mechanism.Arm

An arm that turns to an angle and stays there. It knows that an arm is heaviest when it is level.

@code readyarm

It must lie on its stop at the lowest angle when you create it, and it rests there again. Everything you can do with it, such as `goTo` and `moveTo`, is explained at `PositionMechanism`. The page [Lift and arm](mechanisms) shows how to find the numbers.

## mechanism.Lift

A lift that goes to a height and stays there.

@code readylift

It must be all the way down when you create it. Everything you can do with it, such as `goTo` and `moveTo`, is explained at `PositionMechanism`. The page [Lift and arm](mechanisms) shows how to find the numbers.

## mechanism.PidController

Tells a motor how hard to push, from the distance that is left. `Lift` and `Arm` use it, and you can use it for anything else that has to reach a value.

@code readypid

Give every mechanism its own one, because it remembers the last value. If you have not called it for a while, call `reset()` first. The result can be larger than 1, and `CachedMotor` limits it.

## mechanism.PositionMechanism

You never create this one yourself. It holds everything that `Lift` and `Arm` do in the same way:

| Call this | To |
|---|---|
| `goTo` | go to a position and stay there |
| `moveTo` | get the same as a command with a time limit |
| `isThere`, `isJammed` | ask how it went |
| `limitPower`, `setTolerance` | change its limits |
| `setPosition` | tell it where it really is |
| `stop` | switch the motors off |

A lift counts in meters and an arm in radians.

@code readybuttons
