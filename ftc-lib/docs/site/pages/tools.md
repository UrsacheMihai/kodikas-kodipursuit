# Simulator
> Drive a robot on this season's field, shoot, score and watch the match again. It runs in the browser, for robots with mecanum, X, H, tank or swerve drive.

[Open the Simulator](https://kodikas-pursuit-reimagined.kodikas.site/simulator/)

Use a PC with a keyboard or a gamepad. On a phone you can play with two sticks on the screen. Nothing is installed or sent anywhere.

:::note
POLLEN first for now. NECTAR works in a simple way, and more support is coming soon.
:::

## 1. Enter your robot

Open **Robot**, choose your drive and enter the size, speeds, launcher and intake of your own robot. The numbers you find there are only examples. **Save robot** gives you a file that the [Auto builder](auto-builder) opens too. The launcher can give the ball [backspin or topspin](spin).

## 2. Choose what to play

| Choice | What happens |
|---|---|
| Whole match | 30 s Auto, 8 s pause, 2 min TeleOp |
| TeleOp | only the 2 minutes |
| Practice | no clock |

In a whole match, **Run an Auto** plays the Auto you drew in the [Auto builder](auto-builder). A robot with tank drive can only run an Auto drawn for a tank drive. Its actions work here when their names say what they do: `shoot`, `intake on`, `intake off`, `eject` or `place`.

## 3. Drive

| What | Keyboard | Gamepad |
|---|---|---|
| Drive | W A S D | left stick |
| Turn | Q E or the left and right arrows | right stick |
| Slow | Shift | LT / L2 |
| Shoot (hold) | Space | RT / R2 |
| Intake on or off | F | A / ✕ |
| Push balls out (hold) | R | RB / R1 |
| Place into a Flower | V | B / ○ |
| Bring in one NECTAR | N | X / □ |
| I am in a corner | C | Y / △ |
| Trim the aim left or right | Z X | D-pad |
| Pause | P | Start / Options |

- A tank drive cannot move sideways. A and D turn it, just like Q and E.
- The wheels of a swerve drive have to turn first, so the robot answers a little later when you change direction.
- Shoot from the side where the raised cell is open. After each TIP it is the other side.
- To empty a Flower, drive the front of the robot to it with the intake on.
- Shots can miss. Balls roll away, and those that leave the field come back after 10 seconds.
- **Last shot from the side** shows whether a shot was too low, too high or beside the opening.

## 4. Practise with faults

Open **Faults** and switch one on, for example a stopped position sensor, a weak battery or a dead motor. You can do this during a match. **One hidden fault in the next match** surprises you and tells you at the end what it was.

When the robot no longer knows where it is, push it straight into a corner and press C. When it aims a little wrong, trim the aim.

## 5. Watch the match again

After the match, press **Play** and drag the bar to any moment. The marks on it show hits, misses, TIPS and faults. **Save match** gives you a file, and **Open** plays it on any PC.

## What is real and what is assumed

The field, the clock and the points come from the BIOBUZZ manual, version TU09. The rest is a model written for the browser. It is close to the maths of Pursuit, but it does not run your robot's code.

- The manual does not say how many balls tip the Hive. Test it on a real Hive and change the two numbers in **Match**.
- The weight of the balls, the air, the bounces and the rolling are assumed.
- A ball that enters the opening stays inside.
- You are alone on the field. The POLLEN of the three missing robots lies in the Loading Zones, as the manual says.
- With a dead motor, the other motor on that side of an H-drive or tank drive still reaches 60% of the speed. This number is assumed.
- The wheels of a swerve drive turn at one and a half turns each second. With a dead motor the robot only speeds up and brakes more slowly. Both are assumed.
- Fouls are not counted.

:::warn
This is a simulation. Use it to practise and to find mistakes. Measure speeds, spread and aim on the real robot.
:::
