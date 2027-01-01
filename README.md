# Kodikas Pursuit Reimagined

A free Java library for FTC robots, by Mihai Ursache and Kodikas Robotics, team #24032.

It follows smooth paths, runs commands, tracks the robot's position, shares out battery power and helps you calibrate. It contains nothing about a particular season.

**[Documentation in English](https://kodikas-pursuit-reimagined.kodikas.site/)** · **[Documentație în română](https://kodikas-pursuit-reimagined.kodikas.site/ro/)**

## Install

Add this to `TeamCode/build.gradle` in your FTC project and sync:

```gradle
repositories {
    maven { url = 'https://kodikas-pursuit-reimagined.kodikas.site/maven' }
}

dependencies {
    implementation 'org.kodikas:kodikas-pursuit-reimagined:2.7.0'
}
```

Version 2.7.0 was built and tested with FTC SDK 12.0.0. Your project's own SDK is used. The [setup page](https://kodikas-pursuit-reimagined.kodikas.site/pages/setup.html) starts from an empty PC.

## A first path

```java
KodiPathChain path = KodiPathChain.builder(Pose2d.of(0.30, 0.60, 0.0))
        .hermiteQuinticTo(Vec2d.of(1.50, 1.20), Vec2d.of(1.5, 0.0), Vec2d.of(1.5, 0.0))
        .withConstantHeading(0.0)
        .build();
```

The [lessons](https://kodikas-pursuit-reimagined.kodikas.site/pages/lesson-drive.html) show the rest of the robot around it. All examples there are compiled and run as tests.

## Auto builder

[Draw an Auto in the browser](https://kodikas-pursuit-reimagined.kodikas.site/auto-builder/), try it on the screen and take the code for Pursuit, Pedro Pathing or Road Runner. [How it works](https://kodikas-pursuit-reimagined.kodikas.site/pages/auto-builder.html).

## Simulator

[Drive a robot on this season's field](https://kodikas-pursuit-reimagined.kodikas.site/simulator/), shoot, practise with faults and watch the match again. [How it works](https://kodikas-pursuit-reimagined.kodikas.site/pages/tools.html).

## Log viewer

[Open the log of a run](https://kodikas-pursuit-reimagined.kodikas.site/log-viewer/) and see charts, states and the way of the robot on the field. [How it works](https://kodikas-pursuit-reimagined.kodikas.site/pages/log-viewer.html).

The Auto builder and the Simulator are POLLEN first for now. More NECTAR support is coming soon.

## What is in this repository

| Folder | Content |
|---|---|
| `ftc-lib` | the library, its tests and the source of the website |
| `auto-builder` | the Auto builder, plain HTML and JavaScript without a build |
| `simulator` | the Simulator, which also uses files from `auto-builder` |
| `log-viewer` | the Log viewer, which also uses files from `auto-builder` |
| `maven` | the finished library, which the website serves to Gradle |

Run the tests with `gradlew testDebugUnitTest`. [Change the library](https://kodikas-pursuit-reimagined.kodikas.site/pages/contribute.html) lists the rules and explains how to edit the website.

## The team

[kodikas.site](https://kodikas.site/) · [Instagram](https://www.instagram.com/team_kodikas) · [YouTube](https://www.youtube.com/@kodikasrobotics) · [Facebook](https://www.facebook.com/kodikas.robotics/)

## Licence

[MIT](LICENSE). You may use and change it freely. Keep the copyright notice when you share the code.

FIRST and FIRST Tech Challenge are trademarks of FIRST. This is not an official FIRST project.
