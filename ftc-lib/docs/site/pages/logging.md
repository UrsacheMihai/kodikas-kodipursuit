# Record a run
> Why did the robot turn too late? Telemetry is gone after the match. A log lets you look again, row by row.

## Add a log to your OpMode

Choose what you want to know in `onInit()`, record in every loop and save in `onStop()`:

@code datalog

| Method | For | In the file |
|---|---|---|
| `addNumber` | position, speed, power, battery | a number with up to 4 digits after the point |
| `addFlag` | buttons, "ready to shoot" | 1 for true, 0 for false |
| `addText` | the name of a state | the text |

The first column is always `time_s`, the seconds since the recording started. Put the unit into your column titles, such as `speed_mps`. You will be glad about it in a month.

:::note
Add all columns before the first `record`. A repeated title or a column that comes too late stops the OpMode with a clear message, so try your OpMode once before the match.
:::

## What happens during the match

`DataLog` records 20 rows per second and keeps the last 4 minutes. It only writes to memory, so it does not slow your loop down with files. For other values use the long constructor: name, seconds per row, number of rows.

If a value cannot be read, for example because a sensor is `null`, that cell stays empty and the robot goes on.

## What happens after STOP

`save` writes the file in the background. Stop the motors first, then save. Wait a few seconds before you switch the robot off, or the file may be missing.

Every run gets its own file: `teleop_1.csv`, `teleop_2.csv` and so on. **The highest number is the newest.** The newest 20 files with the same name stay, older ones are deleted. Use one name for Auto and another one for TeleOp.

## Get the files

1. Connect the computer to the robot, by cable or over its Wi-Fi.
2. In Android Studio open **View > Tool Windows > Device Explorer**.
3. Go to `/sdcard/FIRST/pursuit-logs`, right-click a file and choose **Save As**.

Or copy the whole folder in the Android Studio terminal:

```PowerShell
adb pull /sdcard/FIRST/pursuit-logs
```

## Look at a run

The [Log viewer](log-viewer) opens the file in the browser. It shows charts, states and the way of the robot on the field, all on one time line.

A spreadsheet works too: open the file in Google Sheets or Excel, select `time_s` and the columns you want, and insert a chart. A wanted value and a measured value in the same chart show quickly how well the robot does what you ask.

If Excel puts everything into one column, use **Data > From Text/CSV** and choose the comma as the separator and English as the language of the numbers.

## No file?

| Check | Why |
|---|---|
| Did the OpMode run after START? | Without a single `record` there is nothing to save. |
| Is `save` in `onStop()`? | Nothing is written before that. |
| Was the robot switched off at once? | The file was not finished. |
| What does `getSaveProblem` say? | It names the problem, or gives `null` if there was none. |
