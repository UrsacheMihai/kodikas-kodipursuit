# Word list
> Short explanations of the words in this documentation.

| Word | Meaning |
|---|---|
| Actuator | something that moves: a motor or a servo |
| Alliance | the red or the blue side of a match |
| Allocation | reserving memory for a new object. The library does none in the loop, written as "0 bytes per tick" in comments |
| AprilTag | a printed square code that a camera can recognise |
| Backlash | the play between gears: one moves a little before the other follows |
| Backspin, topspin | the ball turns backward or forward while it flies |
| Bulk read, bulk cache | asking a hub for all its values at once and storing them |
| Chassis | the robot's frame with its wheels |
| Coasting | going on with the last known speed for a moment |
| Command | one job for the robot |
| Curvature radius | the size of the circle that fits into a bend |
| Curvature | how sharply a curve bends |
| Dead zone | the small stick movement that is ignored |
| Deadband | a small change that is ignored on purpose |
| Default command | what a subsystem does when nothing else uses it |
| dt | the time since the last loop, in seconds |
| EMA, low-pass filter | smoothing: the new value moves only a part of the way to the measurement |
| ESD | a shock from static electricity, which can disturb the cables |
| Extrinsics | where a camera sits on the robot and which way it looks |
| Feedforward | power given in advance because you know it is needed, not because of an error |
| Field-centric | forward on the stick is away from the driver, however the robot is turned |
| Heading | the direction the robot looks in |
| Hermite curve | a curve made from two points and two directions |
| Hood | the part of a shooter that sets how high the shot goes |
| Huber | a way to fit measurements where a few bad ones do little harm |
| Hysteresis, Schmitt trigger | switching on at one value and off at another, so nothing flickers in between |
| IMU, gyro | the sensor that measures turning |
| Knot | one row of a table that a smooth curve goes through |
| Latency | the delay until something takes effect |
| Least squares, OLS | finding the line or value that fits all measurements best |
| Line of sight | the straight line from the turret to the target |
| Mecanum | wheels with slanted rollers, which let the robot drive sideways |
| Monotonic cubic, PCHIP | a smooth curve through table rows that never goes above or below its two neighbours |
| Normalized | brought to a fixed range, such as 0 to 1 |
| NWU | the directions used here: x forward, y left, z up |
| Odometry | finding the position by measuring how far small wheels rolled |
| OpMode | a program you can choose on the Driver Station |
| Path, chain | the whole route. It is made from segments. |
| Pod | one odometry wheel with its sensor |
| Pose | a position together with a heading |
| Power | how hard a motor is driven, from −1 to 1 |
| PWM | the signal that tells a servo its position. Here it is a number from 0 to 1. |
| Quantization | rounding to steps, because a sensor cannot measure finer |
| Residual | what is left over: measured minus calculated |
| RMS | the typical size of an error, whether it is plus or minus |
| Robot-centric | forward on the stick is where the robot looks |
| R² | how well a line fits the measurements. 1 is perfect. |
| Scheduler | the part that runs all commands and subsystems |
| Settle, dwell | staying quiet long enough to count as finished |
| Slew | how fast a value may change |
| Slip | wheels turning without moving the robot in the same way |
| Stiction | the friction that must be overcome before something starts to move |
| Subsystem | one mechanism of the robot |
| Tangent | the direction of a curve at one point |
| Telemetry | the text on the Driver Station |
| Tick | one run of the loop. For an encoder it is one count. |
| Time of flight | how long the shot is in the air |
| Trigger | something that starts commands, such as a button |

## Words of Java

You see these words in every example. Point at one in an example to read its line.

| Word | Meaning |
|---|---|
| `abstract` | unfinished on purpose: another class has to fill in the missing methods |
| `boolean` | a value that is either `true` or `false` |
| `break` | leaves the loop or the `switch` right away |
| `case` | one of the choices of a `switch` |
| `class` | a plan for objects: what they know and what they can do |
| `double` | a number with a decimal point, such as 0.35 |
| `else` | what happens when the condition of the `if` is not true |
| `extends` | this class takes over everything from another class and adds its own parts |
| `false` | no, off, not the case |
| `final` | set once and never changed again |
| `for` | repeats a part of the code, usually a counted number of times |
| `if` | does something only when the condition is true |
| `implements` | this class promises to have the methods that an interface asks for |
| `import` | tells Java where a class comes from, so you can use its short name |
| `int` | a whole number, such as 4 |
| `long` | a whole number with room for very large values, such as a time in nanoseconds |
| `new` | makes an object from a class |
| `null` | nothing: the variable has no object. Using it stops the OpMode with an error. |
| `package` | the folder in which the class lives |
| `private` | only this class can use it |
| `protected` | this class and the classes that extend it can use it |
| `public` | every other class can use it |
| `return` | ends the method and hands back a result |
| `static` | belongs to the class itself, so you need no object to use it |
| `super` | the class above this one, whose version of a method you want to call |
| `this` | the object in which the code is running |
| `true` | yes, on, the case |
| `void` | the method gives nothing back |
| `while` | repeats a part of the code as long as the condition is true |
| `@Override` | this method replaces one from the class above. Java checks that the name is right. |
| `Math` | the calculations that come with Java, such as `Math.abs` and `Math.hypot` |
| `Math.toRadians` | turns degrees into radians, the unit that the library uses for angles |
| `Math.toDegrees` | turns radians into degrees, which people read more easily |
| `Math.abs` | the size of a number without its sign: both −3 and 3 give 3 |
| `Math.max` | the larger of two numbers |
| `Math.min` | the smaller of two numbers |
| `Math.hypot` | the length of the slanted line when you know how far it goes to the side and up |
| `Math.sqrt` | the square root |
| `Math.cos`, `Math.sin` | how much of a movement at some angle goes forward and how much goes to the side |
| `String` | a piece of text |
| `List` | several objects in a row, in a fixed order |
| `ArrayList` | a list that grows when you add something |
| `Arrays` | helpers for rows of values, for example to make a list from them |
| `File` | the address of a file on the Control Hub or the computer |
| `BooleanSupplier` | a question with the answer yes or no, asked again every time it is needed |
| `DoubleSupplier` | a source of a number, read again every time it is needed |
| `IntSupplier` | a source of a whole number, read again every time it is needed |
| `NaN` | "not a number": the result of an impossible calculation or a missing reading |

## Classes of the FTC software

These come with the FTC SDK, not with Pursuit.

| Word | Meaning |
|---|---|
| `@TeleOp` | puts the class into the TeleOp list of the Driver Station |
| `@Autonomous` | puts the class into the Autonomous list of the Driver Station |
| `@Disabled` | hides the OpMode from the Driver Station |
| `@Test` | marks a method that runs as a test on the computer |
| `assertEquals` | the test fails when the two values are not equal. For decimal numbers the last value says how far apart they may be. |
| `HardwareMap` | finds a motor, servo or sensor by the name in the robot configuration |
| `HardwareMap.get` | gives you the device with this name. A wrong name stops the OpMode with an error. |
| `DcMotor` | a motor on a hub |
| `DcMotorEx` | a motor with more functions, such as its speed and current |
| `DcMotorSimple` | the simplest kind of motor: only power and direction |
| `Servo` | a servo that turns to a position from 0 to 1 |
| `CRServo` | a servo that keeps turning, like a small motor |
| `AnalogInput` | a sensor that answers with a voltage |
| `Direction` | whether positive power turns the motor forward or in reverse |
| `ZeroPowerBehavior` | what a motor does at power 0: `BRAKE` resists, `FLOAT` lets it roll |
| `setZeroPowerBehavior` | chooses what the motor does at power 0 |
| `setMode` | chooses how the hub treats the motor, or resets its encoder |
| `getCurrentPosition` | the count of the encoder since its last reset |
| `RunMode` | how a hub treats a motor: plain power, a kept speed, or a reset of the encoder |
| `VoltageSensor` | measures the voltage of the battery |
| `Gamepad` | the sticks and buttons of one driver |
| `IMU` | the sensor in the hub that measures turning |
| `GoBildaPinpointDriver` | talks to the Pinpoint, a small computer that reads two pods and a gyro |
| `EncoderDirection` | which way a pod counts up |
| `GoBildaOdometryPods` | the pod models that the Pinpoint already knows |
| `DeviceStatus` | whether the Pinpoint is ready or has a fault |
| `DistanceUnit` | the unit of a length, for example meters or inches |
| `AngleUnit` | the unit of an angle: radians or degrees |
| `UnnormalizedAngleUnit` | the unit of an angle that may go past a full turn, or of a turning speed |
