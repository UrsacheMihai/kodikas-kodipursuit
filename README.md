# Kodi Pursuit

A free Java library for FTC robots, by Mihai Ursache and Kodikas Robotics, team #24032.

It follows smooth paths, runs commands, tracks the robot's position, shares out battery power and helps you calibrate. It contains nothing about a particular season.

**[Documentation in English](https://ursachemihai.github.io/kodikas-kodipursuit/)** · **[Documentație în română](https://ursachemihai.github.io/kodikas-kodipursuit/ro/)**

## Install

Add this to `TeamCode/build.gradle` in your FTC project and sync:

```gradle
repositories {
    maven { url = 'https://ursachemihai.github.io/kodikas-kodipursuit/maven' }
}

dependencies {
    implementation 'org.kodikas:kodi-pursuit:1.0.0'
}
```

Version 1.0.0 was built and tested with FTC SDK 12.0.0. Your project's own SDK is used. The [setup page](https://ursachemihai.github.io/kodikas-kodipursuit/pages/setup.html) starts from an empty PC.

## A first path

```java
KodiPathChain path = KodiPathChain.builder(Pose2d.of(0.30, 0.60, 0.0))
        .hermiteQuinticTo(Vec2d.of(1.50, 1.20), Vec2d.of(1.5, 0.0), Vec2d.of(1.5, 0.0))
        .withConstantHeading(0.0)
        .build();
```

The [lessons](https://ursachemihai.github.io/kodikas-kodipursuit/pages/lesson-drive.html) show the rest of the robot around it. All examples there are compiled and run as tests.

## Auto builder

[Draw an Auto in the browser](https://ursachemihai.github.io/kodikas-kodipursuit/auto-builder/), try it on the screen and take the code for Kodi Pursuit, Pedro Pathing or Road Runner. [How it works](https://ursachemihai.github.io/kodikas-kodipursuit/pages/auto-builder.html).

## Simulator

[Drive a robot on this season's field](https://ursachemihai.github.io/kodikas-kodipursuit/simulator/), shoot, practise with faults and watch the match again. [How it works](https://ursachemihai.github.io/kodikas-kodipursuit/pages/tools.html).

Both tools are POLLEN first for now. More NECTAR support is coming soon.

## What is in this repository

| Folder | Content |
|---|---|
| `ftc-lib` | the library, its tests and the source of the website |
| `auto-builder` | the Auto builder, plain HTML and JavaScript without a build |
| `simulator` | the Simulator, which also uses files from `auto-builder` |
| `maven` | the finished library, which the website serves to Gradle |

Run the tests with `gradlew testDebugUnitTest`. [Change the library](https://ursachemihai.github.io/kodikas-kodipursuit/pages/contribute.html) lists the rules and explains how to edit the website.

## The team

[kodikas.site](https://kodikas.site/) · [Instagram](https://www.instagram.com/team_kodikas) · [YouTube](https://www.youtube.com/@kodikasrobotics) · [Facebook](https://www.facebook.com/kodikas.robotics/)

## Licence

[MIT](LICENSE). You may use and change it freely. Keep the copyright notice when you share the code.

FIRST and FIRST Tech Challenge are trademarks of FIRST. This is not an official FIRST project.
