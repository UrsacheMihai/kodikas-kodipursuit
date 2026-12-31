# Auto builder
> Draw an Auto on the field, try it on the screen and take the Java code with you. It runs in the browser, for robots with mecanum, X, H, tank or swerve drive.

[Open the Auto builder](https://kodikas-pursuit-reimagined.kodikas.site/auto-builder/)

:::note
POLLEN first for now. More NECTAR support is coming soon.
:::

It opens with an example. Press **Play** to watch it, then change it or press **New**. Your work stays in this browser. **Save** gives you a file for a friend or another PC. If the browser cannot keep your work, for example in some private windows, the page tells you, and you have to save the file yourself.

A file can have up to 60 steps, with 8 actions on each drive. If something in a file does not fit, **Open** first shows what would be left out, and you decide.

## 1. Describe your robot

Open **Robot and field** and enter the size, speeds and accelerations of your own robot. The numbers you find there are only examples. To measure yours, drive in a straight line at the speed you want in Auto and read it from the [position](position) of the robot. You can also open a robot file from the [Simulator](tools).

**Drive of the robot** changes how the robot moves on the page and which code you get:

| Drive | On the page |
|---|---|
| Mecanum, H-drive | moves in every direction. If you enter the speed sideways, the robot is slower there. |
| X-drive | moves in every direction with the same speed |
| Tank | only drives along its path, forward or backwards |
| Swerve | moves in every direction with the same speed, but its wheels need a moment to turn |

When you change a finished Auto to tank, each drive that looked another way now looks along its path. The page then shows where you have to add a Turn. **Undo** brings the old Auto back.

## 2. Add the steps

| Step | What it does |
|---|---|
| Drive | goes to a point, straight or in a curve |
| Turn | turns on the spot |
| Wait | stands still for some time |
| Action | does something with your mechanisms, such as shooting |

Double-click the field to drive there. A new step comes after the one you selected.

On the field you can drag:

- **a round point** to move the start or the end of a drive;
- **a white square** to bend a curve. A longer arm makes a wider bend;
- **a pink point** to choose where the robot looks.

Every point also works with the keyboard: reach it with Tab, then use the arrow keys. With Shift it moves ten times as far.

Each drive has a few choices of its own:

- **The robot looks** along the path, backwards along the path, the same way as before, evenly toward a new direction, or at a point. A tank drive has only the first two.
- **Drive through** goes on to the next drive without a stop. One of the two must be a curve.
- **Add an action on the way** starts something before the robot arrives, for example the intake 30 cm before the end.

## 3. Read the warnings

The page plays the Auto with the same follower as Pursuit. It tells you when the robot would hit a wall or a foot of the Hive, when a drive takes too long and when the Auto needs more than 30 seconds. With a tank drive it also tells you when the robot stops beside the end point.

:::warn
This is a simulation. A real robot slips, is less exact and usually takes longer. Leave a few seconds free at the end.
:::

To try the Auto with shots, balls and points, open the [Simulator](tools). It finds your Auto by itself in the same browser.

## 4. Take the code

Open **Code**, choose your library and copy the file into `TeamCode`. It is a complete OpMode. Every action is an empty method at the bottom, and you fill it with your own commands. Such a method must return at once and never wait.

| Library | What you need first | Good to know |
|---|---|---|
| Pursuit 2.4.0 | `Robot`, `FollowPath` and `WaitSeconds` from the [lessons](lesson-path) | Drives with the speeds from the page. |
| Pedro Pathing 3.0.2 | your tuned `Constants` class from the [Quickstart](https://github.com/Pedro-Pathing/Quickstart) | Takes its speeds from `Constants`, not from the page. |
| Road Runner 1.0 | your tuned `MecanumDrive` or `TankDrive` class from the [Quickstart](https://github.com/acmerobotics/road-runner-quickstart) | Chooses the length of the arms itself. The page says how far that is from your drawing and can fit the drawing to it. |

What else you need depends on the drive:

| Drive | Pursuit | Pedro Pathing | Road Runner |
|---|---|---|---|
| Mecanum | nothing more | nothing more | nothing more |
| X-drive | [`HolonomicDrive`](drives) in `Robot` | its mecanum class, tuned for your robot | `MecanumDrive`, tuned for your robot |
| H-drive | [`HolonomicDrive`](drives) in `Robot` | your own class that implements `Drivetrain` | not possible |
| Tank | [`TankDrive`, `FollowTankPath` and `TurnTank`](tank) | not possible | `TankDrive` |
| Swerve | [`SwerveDrive`](swerve) in `Robot`, tested in simulation only | its `Swerve` class, tuned for your robot | not possible |

The code for Pursuit and Pedro Pathing gives up on a drive after the time you choose, so a blocked robot does not push forever. What happens then is your choice under **Robot and field**:

- **Ends** stops the robot, and no other step starts. This is the default.
- **Goes on** starts the next step from where the robot is, so it may shoot from the wrong place.

What an earlier action switched on, for example an intake, keeps running in both cases. The code for Road Runner has no time limit.

## 5. Try it on the robot

- Put the robot exactly on the start point, looking in the start direction.
- Enter a low speed on the page for the first run. With Pedro Pathing, lower it in `Constants`.
- Clear the space around the robot and keep a finger on STOP.
- Test the drives first, with empty actions. Then add one action at a time.

## For the other alliance

**Robot and field** has two buttons that move the whole Auto to the other side. The field of 2026–2027 looks the same after half a turn, so use **Turn by 180°**. Some seasons need **Mirror left and right**. Save the first Auto before, then give the second one another name.

:::note
Positions count from the bottom left corner of the field, seen from the audience. 0° points right and 90° points up. The code for Road Runner counts from the middle of the field instead, as Road Runner does. In your robot's position code, use the same corner or middle.
:::
