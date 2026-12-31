# Set up your computer
> From an empty PC to your own code running on the robot. You need internet for the first build only.

:::steps
### Install Android Studio

Download it from [developer.android.com/studio](https://developer.android.com/studio) and install it with the default choices. It brings the Android tools and a suitable Java, so you do not need anything else.

If you already have it, update it first. An old Android Studio refuses to open a new FTC project.

### Get the FTC project

Skip this step if your team already has a project for this season.

In Android Studio, choose **Get from VCS** on the welcome screen, or **File > New > Project from Version Control**. Paste the address of the official FTC project:

```Repository address
https://github.com/FIRST-Tech-Challenge/FtcRobotController
```

Pick a folder with a short path and no spaces or accents, such as `C:\ftc\robot`. Long paths cause strange build errors on Windows.

Android Studio then downloads the FTC SDK. The first time takes several minutes. It is ready when the bar at the bottom is empty. If it asks to update the Android Gradle plugin, say no. The FTC project chooses that version.

### Add Pursuit

Open `TeamCode/build.gradle`. It already has a `dependencies` block. Add the new line there, and the `repositories` block above it:

```TeamCode/build.gradle
repositories {
    maven { url = 'https://kodikas-pursuit-reimagined.kodikas.site/maven' }
}

dependencies {
    implementation project(':FtcRobotController')
    implementation 'org.kodikas:kodikas-pursuit-reimagined:2.3.0'
}
```

Press **Sync Project with Gradle Files**, the elephant at the top right. After that, Android Studio completes names such as `KodiPathChain` while you type.

### Put the code on the robot

1. Switch the robot on and connect the Control Hub to the PC with a USB-C cable.
2. In the bar at the top of Android Studio, choose `TeamCode` and then the Control Hub.
3. Press the green **Run** button.

The Driver Station shows your OpModes when the Robot Controller app has restarted.

### Name the motors

The code finds each motor by its name. On the Driver Station, open **Configure Robot** and use exactly the names from your code. For the lessons these are:

| Name | Device |
|---|---|
| `frontLeft`, `frontRight`, `backLeft`, `backRight` | the four drive motors |
| `pinpoint` | goBILDA Pinpoint, on an I2C port |
| `armMotor` | any motor, for the first OpMode |

Save the configuration and activate it.
:::

:::note
Pursuit 2.3.0 was built and tested with FTC SDK 12.0.0. It always uses the SDK of your own project. If a later SDK changes something the library needs, the build shows an error.
:::

:::note
You use version 1.0.0, which was called Kodi Pursuit? Take the new address and the new `implementation` line from above. Then rename `org.kodikas.ftclib.kodipursuit` to `org.kodikas.ftclib.pursuit` and `KodiPursuitFollower` to `PursuitFollower` in your code. Nothing else changed.
:::

## Prepare tests on the PC

You only need this for [tests without a robot](lesson-test). Add to `TeamCode/build.gradle`:

```TeamCode/build.gradle
android {
    testOptions {
        unitTests.returnDefaultValues = true
    }
}

dependencies {
    testImplementation 'junit:junit:4.13.2'
}
```

Then open **Terminal** at the bottom of Android Studio and run:

```PowerShell
.\gradlew.bat testDebugUnitTest
```

If it says that no Java was found, point it to the one inside Android Studio and try again:

```PowerShell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
```

## Use the source code instead

Choose this if you want to change the library, or work without internet.

:::steps
### Copy the folder

Download the code from [GitHub](https://github.com/UrsacheMihai/kodikas-kodipursuit) and copy its folder `ftc-lib` into your project, next to `TeamCode`.

### Tell Gradle about it

Add this to the end of `settings.gradle`:

```settings.gradle
include ':ftc-lib'
```

In `TeamCode/build.gradle`, use the folder instead of the downloaded library:

```TeamCode/build.gradle
dependencies {
    implementation project(':ftc-lib')
}
```

### Sync

Press **Sync Project with Gradle Files**.
:::

:::note
The library is called **Kodikas Pursuit Reimagined**. Its folder is named `ftc-lib`, and its Java packages start with `org.kodikas.ftclib`. All three are the same thing.
:::

## Next

Your PC is ready. Continue with [your first OpMode](first-opmode).
