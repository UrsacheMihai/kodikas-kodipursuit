# When something goes wrong
> Find what you see, then try the fixes from top to bottom.

## While setting up

| You see | Do this |
|---|---|
| `SDK location not found` | Open the project in Android Studio once. It writes `local.properties` with the right place. |
| `JAVA_HOME is not set` | Set it as shown in the [setup](setup#prepare-tests-on-the-pc). |
| a message that Gradle needs Java 17 or newer | `JAVA_HOME` points to an old Java. Use the one inside Android Studio. |
| `Could not find org.kodikas:kodikas-pursuit-reimagined` | The `repositories` block is missing in `TeamCode/build.gradle`, its address has a typing mistake, or the PC has no internet. |
| `Project with path ':ftc-lib' could not be found` | `include ':ftc-lib'` is missing in `settings.gradle`, or the folder is in the wrong place. |
| `package org.kodikas.ftclib… does not exist` | The `implementation` line for the library is missing in `TeamCode/build.gradle`. |
| the Control Hub is not in the device list | Use a USB cable that carries data, and check that the hub is on. |

## After INIT

| You see | Do this |
|---|---|
| `Unable to find a hardware device with name…` | The name in the code and in the robot configuration differ. Capitals matter. |
| my OpMode is not in the list | `@TeleOp` or `@Autonomous` is missing, or the class is `abstract`. |
| `Subsystem ID must be in [0, 15]` | Give the subsystem a number from 0 to 15. |
| `Two subsystems have the number …` | Give each of them its own number. |
| `Two commands of this parallel group need the same subsystem…` | Run them one after another with `Commands.sequence`. |
| `Exceeded MAX_TRIGGERS (32)` | Triggers are created in the loop. Create them in `onInit()`. |
| `Default command must require its assigned subsystem` | Pass the subsystem's `requirementMask()` to the command. |
| `Distances must be strictly increasing` | Sort the rows of the shot table from near to far, with no distance twice. |

## A mechanism does nothing

1. Did you register the subsystem? Without `registerSubsystem` it never runs.
2. Does `writeActuators` call `flush` for every motor?
3. Is the battery low? Below 9.6 V the `AUXILIARY` motors stop.
4. Does the button's trigger get `setState` in every loop?

## The robot drives strangely

| You see | Do this |
|---|---|
| it turns instead of driving forward | One side has the wrong direction. [Check the wheels](lesson-drive#check-the-wheels). |
| it drives forward instead of sideways | Two motors are swapped, or have each other's name. |
| x and y are swapped or run backward | [Check the odometry by hand](lesson-position#check-it-by-hand). |
| the position moves when it turns on the spot | The pod offsets are wrong. [Calibrate them](calibration#pod-offsets). |
| the path starts by jumping sideways | The robot does not stand where `start` says, or `startAt` is missing. |
| it shakes from side to side on a path | Lower `kGvf`. [Tuning order](lesson-tune). |
| the path never ends | It cannot get close enough. Raise `kPTerminalPosX` and `kPTerminalPosY` a little, and always add a time limit. |
| it does not turn the way you wrote | You probably used degrees. Use `Math.toRadians`. |

## The loop is slow

- `KodiOpMode.getSmoothedLoopHz` shows how many loops run per second.
- Is `setBulkCacheHook` set? Without it the encoders may show old values or cost one message each.
- Read an I2C sensor, such as a colour or distance sensor, only when you need it.
- Use `telemetryCompact` instead of sending telemetry in every loop.
