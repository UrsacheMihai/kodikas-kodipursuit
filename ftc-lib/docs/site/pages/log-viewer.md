# Log viewer
> See in charts what your robot did, second by second, and where it was on the field. It runs in the browser.

[Open the Log viewer](https://kodikas-pursuit-reimagined.kodikas.site/log-viewer/)

Press **Example** to try it without a robot. The example is simulated. Your own files stay on your device, nothing is sent anywhere.

## 1. Open a run

First [record a run](logging) and copy the file to your computer. Then press **Open a log** or drag the file onto the page. You can choose several files at once and switch between them with **Run**.

Files from other programs work too, if they are CSV files with titles in the first row and a time column. A title that ends in `ms` is read as milliseconds, everything else as seconds.

## 2. Choose what you see

The page starts with values that belong together, such as a wanted and a measured speed. In **Values** you can tick others and choose their place:

| Place | Good for |
|---|---|
| Chart 1 to 4 | numbers. Put only values of about the same size into one chart. |
| Strip | states, and things that are on or off |

The page remembers your choice for the next file with the same titles.

## 3. Find the moment

- **Move the mouse** over a chart. The line, the numbers and the robot on the field all show the same moment. On a phone, tap.
- **Drag over a part** to see only that part. **Whole run** goes back. The `+` and `−` buttons work too.
- **Arrow keys** go row by row when a chart area or the time bar is selected. With Shift, the charts jump 20 rows.
- **Play** runs through the log at real speed.

## 4. See the robot on the field

**Field** finds columns such as `x_m`, `y_m` and `heading_deg` by itself. If yours have other names, choose them there, together with their units. Click the green line to jump to that moment.

:::note
You see where the robot believed it was. If its [position](position) was wrong, the picture is wrong too.
:::

## 5. Read the numbers

**Numbers** shows the smallest, largest and average value of the part you see. It also shows the longest time between two rows. If that is much longer than usual, one loop of the robot was slow.

## 6. Compare two runs

Press **Add a run** and choose a second file, or choose another open file in **Compare with**. This works best with two runs of the same Auto.

- Run A has solid lines and run B has dashed lines in the same color. In a strip, A is above and B is below.
- Next to every value you see both numbers of the same moment. A dash means that the run has no value there.
- **Field** shows both ways. Run B is orange.
- **Numbers** has one line for each run.

If the two runs did not start at the same moment, write the difference in **Move run B by**. With `0.5`, run B is drawn half a second later, with `-0.5` half a second earlier.

## Try it with the example

1. Press **Example**. The robot shoots twice, but the second time it waits before the last ball.
2. Look at `ready` near second 17. It is off.
3. Look at `shooter_rpm` at the same moment. The shooter is too slow.
4. Look at `battery_v`. The voltage dropped just before. That is the reason.
5. In **Compare with**, choose `example-good-battery.csv`. Until second 15 both runs look the same. Then only run A waits.

This is how you search in your own log: start at the moment that went wrong, then look at what changed just before it.
