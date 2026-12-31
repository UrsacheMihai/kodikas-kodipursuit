<section class=hero><div class=herotext><h1 aria-label="Kodikas Pursuit Reimagined">@wordmark</h1><p>The robot library of Kodikas Robotics, team #24032. It drives smooth paths, runs your commands, knows where the robot is and protects the battery, in every FTC season. It is free for every team.</p><p class=go><a class=main href="pages/setup.html">Set up your computer</a><a href="pages/first-opmode.html">Write your first OpMode</a></p></div><div class=demo data-demo=hero></div></section>

## Start with what you need

@cards
New to the library | setup | Install the tools, add the library and put your code on the robot.
I want the robot to drive | lesson-drive | Nine lessons, from the first wheel turning to an Auto with several cycles.
I want to plan an Auto | auto-builder | Draw it on the field, try it in the browser and take the code.
I want to practise driving | tools | Play a match in the browser, with shots, faults and a replay.
I want to see what the robot did | log-viewer | Open the log of a run and find the moment that went wrong.
I want to draw a path | paths#try-it | Drag points on a field and copy the Java code.
Something does not work | problems | Look up what you see and how to fix it.

:::note
The tools for this season are POLLEN first for now. More NECTAR support is coming soon.
:::

## What the library does for you

| You write | The library takes care of |
|---|---|
| "Follow this path" | curves, braking in time, steering back when pushed, facing the right way |
| "While A is pressed, run the arm" | short and long presses, two commands wanting the same motor |
| "Set this motor to 0.8" | skipping useless writes, sudden jumps in power, a weak battery |
| "Where am I?" | adding up odometry, throwing away impossible readings |
| "Aim at that point" | leading the target while the robot moves, turret limits |

## Every example here really runs

Every Java example in the lessons and guides is copied from a test that runs together with the library's own tests. If a change to the library breaks an example, the tests fail. Hover over any class name, like `KodiPathChain`, to see what it is for.
