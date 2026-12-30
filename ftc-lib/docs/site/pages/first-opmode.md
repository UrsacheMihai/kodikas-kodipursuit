# Your first OpMode
> One motor, one button. It shows the three parts every robot program has: a subsystem, a command and an OpMode.

You need one motor called `armMotor` in the robot configuration. Put all three files in `TeamCode`, in the folder `org.firstinspires.ftc.teamcode`. **Copy whole file** also copies the imports.

:::steps
### The subsystem owns the motor

A subsystem stands for one mechanism. Others only ask it for something. It alone writes to its motor.

@code subsystem

The motor is a `CachedMotor`. `setTargetPower` only remembers what you want, and `flush` sends it at the right moment.

### The command does one job

A command says what to do and when it is finished. `requirementsMask()` names the subsystems it uses, so two commands can never fight over one motor.

@code command

### The OpMode connects them

It creates everything once and binds the command to a button.

@code opmode
:::

:::warn
Before you run it, make sure the mechanism can move freely. Hold the button only briefly the first time, and keep one hand near STOP.
:::

## Run it

1. Put it on the robot with the green **Run** button.
2. On the Driver Station, choose **ArmTeleOp** in the TeleOp list, press INIT and then START.
3. Hold **A**. The motor runs at half power for 1.5 seconds. If you let go earlier, it stops at once.

## What each method is for

| Method | When it runs |
|---|---|
| `onInit()` | once, after INIT. Create everything here. |
| `onInitLoop()` | again and again until START |
| `onStart()` | once, after START |
| `onLoop(dtSeconds)` | every loop, first of all. After it the sensors are read and the commands run. |
| `onStop()` | once at the end, also after an error. Stop every motor here. |

:::note
There are two classes called `KodiOpMode`. On the robot, extend the one in `hardware`. `command.KodiOpMode` is the version without a robot, for tests.
:::
