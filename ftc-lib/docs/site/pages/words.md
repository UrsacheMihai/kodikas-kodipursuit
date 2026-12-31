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
