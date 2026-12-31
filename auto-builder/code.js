/* Turns an Auto into a complete Java file for one of three path libraries. */
(function (root) {
'use strict';
var A = root.KodiAuto, P = root.KodiPath, RAD = A.RAD, INCH = .0254;
var JAVA = 'abstract assert boolean break byte case catch char class const continue default do double else enum extends final finally float for goto if implements import instanceof int interface long native new package private protected public return short static strictfp super switch synchronized this throw throws transient try void volatile while true false null var record yield sealed permits'.split(' ');
/* Methods that an OpMode already has, or that the exported file uses itself. */
var TAKEN = 'start stop loop init initLoop init_loop internalInit wait notify notifyAll getClass hashCode toString clone finalize equals sleep idle follow limits turn pause drive speed after runOpMode waitForStart opModeIsActive opModeInInit isStarted isStopRequested requestOpModeStop terminateOpModeNow resetRuntime getRuntime updateTelemetry initialize startMatch stopMatch tickLoop tickInitLoop onInit onInitLoop onStart onLoop onStop getScheduler runTightLoop stepNanoTimeLoop stepInitLoopWallClock isInitialized getLoopCount getLastDtSeconds getLastElapsedSeconds stayHere inTime getLastInitDtSeconds getSmoothedLoopHz telemetryCompact getTelemetryCompact isEngineStarted resetStartTime handleLoop run line curve path'.split(' ');
var CLASSES = 'Robot Drive HolonomicDrive FollowTankPath TurnTank MecanumDrive Odometry FollowPath WaitSeconds FirstAuto DriveTeleOp Autonomous Command Commands KodiOpMode KodiPathChain PathConstraints Pose2d Vec2d Vector2d Path Paths Pose Follower Constants Angle ElapsedTime LinearOpMode OpMode Action Actions VelConstraint AccelConstraint ProfileAccelConstraint MinVelConstraint AngularVelConstraint TranslationalVelConstraint Arrays OnTheWay Object String Runnable Math Override Localizer PinpointLocalizer OTOSLocalizer TankDrive Drawing Tuning R BuildConfig'.split(' ');
function plain(s) { return (s.normalize ? s.normalize('NFD').replace(/[\u0300-\u036f]/g, '') : s).replace(/[^A-Za-z0-9]+/g, ' ').trim().split(' ').filter(Boolean); }
function big(w) { return w.charAt(0).toUpperCase() + w.slice(1); }
function className(name) { var n = plain(name).map(big).join(''); if (!n) n = 'MyAuto'; if (/^[0-9]/.test(n)) n = 'Auto' + n; return CLASSES.indexOf(n) >= 0 ? n + 'Auto' : n; }
function methodName(name) {
  var w = plain(name), n = w.map(function (p, i) { return i ? big(p) : /^[A-Z0-9]+$/.test(p) ? p.toLowerCase() : p.charAt(0).toLowerCase() + p.slice(1); }).join('');
  if (!n) n = 'action'; if (/^[0-9]/.test(n)) n = 'action' + n;
  return JAVA.indexOf(n) >= 0 || TAKEN.indexOf(n) >= 0 || /^(drive[0-9]*|internal[A-Z].*)$/.test(n) ? n + 'Action' : n;
}
function text(s) { return '"' + s.replace(/[\\"]/g, '\\$&').replace(/[^\x20-\x7e]/g, function (c) { return '\\u' + ('000' + c.charCodeAt(0).toString(16)).slice(-4); }) + '"'; }
function fix(v, n) { var s = v.toFixed(n); return /^-0\.?0*$/.test(s) ? s.slice(1) : s; }
function rad(degrees) { return 'Math.toRadians(' + fix(A.angle(degrees), 2).replace(/0$/, '') + ')'; }
function imports(list) {
  var java = list.filter(function (l) { return /^java\./.test(l); }), other = list.filter(function (l) { return !/^java\./.test(l); }).sort();
  return other.map(function (l) { return 'import ' + l + ';\n'; }).join('') + (java.length ? '\n' + java.sort().map(function (l) { return 'import ' + l + ';\n'; }).join('') : '');
}
function names(auto) { var all = []; auto.steps.forEach(function (q) { (q.type === 'action' ? [q] : q.events || []).forEach(function (e) { var n = methodName(e.name); if (all.indexOf(n) < 0) all.push(n); }); }); return all; }
function methods(auto) { return names(auto).map(function (n) { return '\n    private void ' + n + '() {\n        // Your code goes here. It must return at once and never wait.\n    }\n'; }).join(''); }

/* ---------- Pursuit 2.4.0: meters from the field corner ---------- */
function kodi(auto) {
  var at = A.walk(auto), name = className(auto.name), body = '', order = [], n = 0, drives = false, waits = false, r = auto.robot, tank = r.drive === 'tank', paths = false;
  function v(x, y) { return 'Vec2d.of(' + fix(x, 3) + ', ' + fix(y, 3) + ')'; }
  function pose(b) { return 'Pose2d.of(' + fix(b.x, 3) + ', ' + fix(b.y, 3) + ', ' + rad(b.h) + ')'; }
  A.plan(auto).forEach(function (leg) {
    var q = auto.steps[leg.steps[0]], b = at[leg.steps[0]];
    if (!leg.segs) {
      if (q.type === 'action') order.push('Commands.runOnce(this::' + methodName(q.name) + ')');
      if (q.sec > 0) { waits = true; order.push('new WaitSeconds(' + fix(q.sec, 2) + ')'); }
      return;
    }
    drives = waits = true;
    if (tank && leg.turn) { order.push('inTime(new TurnTank(robot.drive, robot.odometry, ' + rad(q.h) + ', limits(' + fix(leg.segs[0].limits.vMax, 2) + ')))'); return; }
    n++; paths = true;
    var id = (leg.turn ? 'turn' : 'drive') + n, top = leg.segs[0].limits.vMax;
    body += '\n        KodiPathChain ' + id + ' = KodiPathChain.builder(' + (leg.steps[0] === 0 ? 'start' : pose(b)) + ')\n                .withConstraints(limits(' + fix(top, 2) + '))\n';
    if (leg.turn) body += '                .lineTo(' + v(b.x, b.y) + ') // no distance: it only turns\n                .withLinearHeading(' + rad(q.h) + ')\n';
    else leg.steps.forEach(function (i, k) {
      var q = auto.steps[i], b = at[i], s = leg.segs[k], c = b.chord;
      body += q.curve ? '                .hermiteQuinticTo(' + v(q.x, q.y) + ',\n                        ' + v(c * q.k0 * Math.cos(q.a0 * RAD), c * q.k0 * Math.sin(q.a0 * RAD)) + ', ' + v(c * q.k1 * Math.cos(q.a1 * RAD), c * q.k1 * Math.sin(q.a1 * RAD)) + ')\n' : '                .lineTo(' + v(q.x, q.y) + ')\n';
      if (s.limits.vMax !== top) { top = s.limits.vMax; body += '                .withConstraints(limits(' + fix(top, 2) + '))\n'; }
      body += '                ' + (q.look === 'tangent' ? '.withHeadingTangent()' : q.look === 'back' ? '.withBackwardsHeading()' : q.look === 'constant' ? '.withConstantHeading(' + rad(b.h) + ')' : q.look === 'linear' ? '.withLinearHeading(' + rad(q.h) + ')' : '.withTargetLock(' + v(q.px, q.py) + ')') + '\n';
      if (k < leg.steps.length - 1) body += '                .withEndVelocity(' + fix(s.endV, 2) + ')\n';
      q.events.forEach(function (e) { body += '                .onDistanceRemaining(' + fix(e.before, 2) + ', Commands.runOnce(this::' + methodName(e.name) + '))\n'; });
    });
    body += '                .build();\n';
    order.push(tank ? 'inTime(new FollowTankPath(robot.drive, robot.odometry, ' + id + ', getScheduler()))' : 'follow(' + id + ')');
  });
  var list = ['com.qualcomm.robotcore.eventloop.opmode.Autonomous', 'org.kodikas.ftclib.command.Command', 'org.kodikas.ftclib.command.Commands', 'org.kodikas.ftclib.hardware.KodiOpMode', 'org.kodikas.ftclib.math.Pose2d'];
  if (paths) list.push('org.kodikas.ftclib.pursuit.KodiPathChain', 'org.kodikas.ftclib.math.Vec2d');
  if (drives) list.push('org.kodikas.ftclib.pursuit.PathConstraints');
  /* What drives: a path, or on a tank drive any move, because turning has a command of its own there. */
  var takes = tank ? 'private Command inTime(Command move)' : 'private Command follow(KodiPathChain path)', move = tank ? 'move' : 'new FollowPath(robot.drive, robot.odometry, path, getScheduler())', does = tank ? 'Runs one drive or turn.' : 'Drives one path.';
  return 'package org.firstinspires.ftc.teamcode;\n\n' + imports(list) + '\n// Made with the Kodikas Pursuit Reimagined Auto builder for Pursuit 2.4.0.\n// Meters from the bottom left field corner, seen from the audience. 0 degrees points right.\n' +
    '@Autonomous(name = ' + text(auto.name) + ')\npublic class ' + name + ' extends KodiOpMode {\n    private final Pose2d start = ' + pose(auto.start) + ';\n    private Robot robot;\n    private Command routine;\n' + (drives && auto.stuck === 'stop' ? '    private boolean stuck;\n' : '') + '\n' +
    '    @Override\n    protected void onInit() {\n        robot = new Robot(hardwareMap, getScheduler());\n' + body + '\n        routine = Commands.sequence(\n                ' + ['Commands.waitUntil(robot.odometry::isReady)'].concat(order).join(',\n                ') + ');\n    }\n' +
    '\n    @Override\n    protected void onStart() {\n        robot.odometry.startAt(start);\n        getScheduler().schedule(routine);\n    }\n\n    @Override\n    protected void onStop() {\n        if (robot != null) {\n            robot.drive.stop();\n        }\n    }\n' + methods(auto) +
    (drives ? auto.stuck === 'stop' ? '\n    /** ' + does + ' If the robot does not arrive in time, it stops and the rest of the Auto does not run. */\n    ' + takes + ' {\n        return Commands.sequence(\n                Commands.race(\n                        ' + move + ',\n                        Commands.sequence(\n                                new WaitSeconds(' + fix(r.limit, 2) + '),\n                                Commands.runOnce(() -> stuck = true))),\n                Commands.waitUntil(() -> !stuck));\n    }\n' :
      '\n    /** ' + does + ' If the robot does not arrive in time, it goes on with the next step from where it is. */\n    ' + takes + ' {\n        return Commands.race(\n                ' + move + ',\n                new WaitSeconds(' + fix(r.limit, 2) + '));\n    }\n' : '') +
    (drives ?
      '\n    private static PathConstraints limits(double metersPerSecond) {\n        PathConstraints limits = new PathConstraints();\n        limits.maxVelMPerS = metersPerSecond;\n        limits.maxAccelMPerS2 = ' + fix(r.accel, 2) + ';\n        limits.maxDecelMPerS2 = ' + fix(r.brake, 2) + ';\n        limits.maxLateralAccelMPerS2 = ' + fix(r.accel, 2) + ';\n        limits.maxOmegaRadPerSec = ' + rad2(r.turn) + ';\n        return limits;\n    }\n' : '') + '}\n';
}
function rad2(degrees) { return 'Math.toRadians(' + fix(degrees, 1) + ')'; }

/* ---------- Pedro Pathing 3.0.2: inches from the field corner ---------- */
function pedro(auto) {
  var at = A.walk(auto), name = className(auto.name), body = '', order = '', n = 0, stop = auto.stuck === 'stop', list = ['com.pedropathing.follower.Follower', 'com.pedropathing.math.Pose', 'com.qualcomm.robotcore.eventloop.opmode.Autonomous', 'com.qualcomm.robotcore.eventloop.opmode.LinearOpMode', 'org.firstinspires.ftc.teamcode.pedro.Constants'], use = {};
  function i2(v) { return fix(v / INCH, 2); }
  function p(a) { return 'new Pose(' + i2(a[0]) + ', ' + i2(a[1]) + ')'; }
  function pose(x, y, h) { return 'new Pose(' + i2(x) + ', ' + i2(y) + ', ' + rad(h) + ')'; }
  A.plan(auto).forEach(function (leg) {
    var q = auto.steps[leg.steps[0]], b = at[leg.steps[0]];
    if (!leg.segs) { if (q.type === 'action') { use.run = true; order += '        run(this::' + methodName(q.name) + ');\n'; } if (q.sec > 0) { use.pause = true; order += '        pause(' + fix(q.sec, 2) + ');\n'; } return; }
    if (leg.turn) { use.turn = true; order += '        turn(' + rad(q.h) + ');\n'; return; }
    n++; use.drive = true;
    var parts = [], events = [];
    leg.steps.forEach(function (i, k) {
      var q = auto.steps[i], b = at[i], s = leg.segs[k], c = s.curve.p; use[q.curve ? 'curve' : 'line'] = true;
      parts.push((q.curve ? 'curve(' + p(c[0]) + ', ' + p(c[1]) + ', ' + p(c[2]) + ',\n                        ' + p(c[3]) + ', ' + p(c[4]) + ', ' + p(c[5]) + ')' : 'line(' + p(c[0]) + ', ' + p(c[3]) + ')') + '\n                        ' +
        (q.look === 'tangent' ? '.tangent()' : q.look === 'back' ? '.reverseTangent()' : q.look === 'constant' ? '.constant(' + rad(b.h) + ')' : q.look === 'linear' ? '.linear(' + rad(b.h) + ', ' + rad(q.h) + ')' : '.facingPoint(' + p([q.px, q.py]) + ')'));
      q.events.forEach(function (e) { use.events = true; events.push('new OnTheWay(' + k + ', ' + i2(e.before) + ', this::' + methodName(e.name) + ')'); });
    });
    if (parts.length > 1) { use.path = true; body += '        Path drive' + n + ' = path(\n                ' + parts.join(',\n                ') + ');\n'; }
    else body += '        Path drive' + n + ' = ' + parts[0].replace(/\n {24}/g, '\n                ') + ';\n';
    order += '        follow(drive' + n + events.map(function (e) { return ',\n                ' + e; }).join('') + ');\n';
  });
  if (use.drive) list.push('com.pedropathing.paths.Path'); if (use.turn) list.push('com.pedropathing.utils.Angle'); if (use.drive || use.turn || use.pause) list.push('com.qualcomm.robotcore.util.ElapsedTime');
  var statics = ['curve', 'line', 'path'].filter(function (s) { return use[s]; }).map(function (s) { return 'import static com.pedropathing.api.Paths.' + s + ';\n'; }).join('');
  var help = '';
  if (use.drive) help += '\n    /** Follows a path until the robot stands at its end. ' + (stop ? 'If it does not arrive in time, the rest of the Auto does not run.' : 'If it does not arrive in time, the next step runs from where it is.') + ' */\n    private void follow(Path path' + (use.events ? ', OnTheWay... actions' : '') + ') {\n        if (!opModeIsActive()) {\n            return;\n        }\n        ElapsedTime time = new ElapsedTime();\n        follower.follow(path);\n        while (opModeIsActive() && follower.isBusy() && time.seconds() < LIMIT_SECONDS) {\n            follower.update();\n' + (use.events ? '            for (OnTheWay action : actions) {\n                action.check();\n            }\n' : '') + '        }\n        if (follower.isBusy()) {\n            follower.hold(follower.pose()); // too late: stop pushing\n' + (stop ? '            stayHere();\n' : '') + '        }\n    }\n';
  if (use.turn) help += '\n    /** Turns on the spot. ' + (stop ? 'If that takes too long, the rest of the Auto does not run.' : 'If that takes too long, the next step runs.') + ' */\n    private void turn(double heading) {\n        if (!opModeIsActive()) {\n            return;\n        }\n        ElapsedTime time = new ElapsedTime();\n        ElapsedTime steady = new ElapsedTime();\n        Pose here = follower.pose();\n        follower.hold(new Pose(here.x(), here.y(), heading));\n        while (opModeIsActive() && steady.seconds() < 0.15) {\n            if (time.seconds() > LIMIT_SECONDS) {\n                follower.hold(follower.pose());\n' + (stop ? '                stayHere();\n' : '') + '                return;\n            }\n            follower.update();\n            if (Math.abs(Angle.normalizeSigned(heading - follower.pose().heading())) > Math.toRadians(2.0)) {\n                steady.reset();\n            }\n        }\n    }\n';
  if (stop && (use.drive || use.turn)) help += '\n    /** Keeps the robot in its place until the end of the Auto. */\n    private void stayHere() {\n        while (opModeIsActive()) {\n            follower.update();\n        }\n    }\n';
  if (use.run) help += '\n    /** Starts an action, but never after STOP. */\n    private void run(Runnable action) {\n        if (opModeIsActive()) {\n            action.run();\n        }\n    }\n';
  if (use.pause) help += '\n    /** Waits, while the robot keeps its place. */\n    private void pause(double seconds) {\n        ElapsedTime time = new ElapsedTime();\n        while (opModeIsActive() && time.seconds() < seconds) {\n            follower.update();\n        }\n    }\n';
  if (use.events) help += '\n    /** Starts something once, a distance before the end of one part of a path. */\n    private final class OnTheWay {\n        private final int part;\n        private final double inchesBefore;\n        private final Runnable action;\n        private boolean done;\n\n        OnTheWay(int part, double inchesBefore, Runnable action) {\n            this.part = part;\n            this.inchesBefore = inchesBefore;\n            this.action = action;\n        }\n\n        void check() {\n            int now = follower.pathIndex();\n            boolean passed = !follower.following() || now > part;\n            if (!done && (passed || (now == part && follower.remainingDistance() <= inchesBefore))) {\n                done = true;\n                action.run();\n            }\n        }\n    }\n';
  return 'package org.firstinspires.ftc.teamcode;\n\n' + imports(list) + (statics ? '\n' + statics : '') + '\n// Made with the Kodikas Pursuit Reimagined Auto builder for Pedro Pathing 3.0.2.\n// Inches from the bottom left field corner, seen from the audience. 0 degrees points right.\n' +
    '@Autonomous(name = ' + text(auto.name) + ')\npublic class ' + name + ' extends LinearOpMode {\n' + (use.drive || use.turn ? '    private static final double LIMIT_SECONDS = ' + fix(auto.robot.limit, 2) + ';\n' : '') + '    private Follower follower;\n\n    @Override\n    public void runOpMode() {\n        follower = Constants.create(hardwareMap);\n        Pose start = ' + pose(auto.start.x, auto.start.y, auto.start.h) + ';\n' + body +
    '\n        waitForStart();\n        if (isStopRequested()) {\n            return;\n        }\n        follower.setPose(start);\n        follower.hold(start);\n' + order + '        follower.stop();\n        follower.update();\n    }\n' + methods(auto) + help + '}\n';
}

/* ---------- Road Runner 1.0: inches from the field center ---------- */
/* The same angle in the exported code, where 180 and -180 degrees are the same direction. */
function same(a, b) { return Math.round((A.angle(a) - A.angle(b)) * 100) % 36000 === 0; }
function road(auto) {
  var at = A.walk(auto), name = className(auto.name), body = '', r = auto.robot, tank = r.drive === 'tank', kind = tank ? 'TankDrive' : 'MecanumDrive', list = ['com.acmerobotics.roadrunner.Action', 'com.acmerobotics.roadrunner.Pose2d', 'com.acmerobotics.roadrunner.ftc.Actions', 'com.qualcomm.robotcore.eventloop.opmode.Autonomous', 'com.qualcomm.robotcore.eventloop.opmode.LinearOpMode'], drives = false, turned = true, H = A.FIELD / 2;
  function i2(v) { return fix(v / INCH, 2); }
  function v(x, y) { return 'new Vector2d(' + i2(x - H) + ', ' + i2(y - H) + ')'; }
  function pose(x, y, h) { return 'new Pose2d(' + i2(x - H) + ', ' + i2(y - H) + ', ' + rad(h) + ')'; }
  function add(s) { body += '                .' + s + '\n'; }
  A.plan(auto).forEach(function (leg) {
    var q = auto.steps[leg.steps[0]], b = at[leg.steps[0]];
    if (!leg.segs) { if (q.type === 'action') add('stopAndAdd(this::' + methodName(q.name) + ')'); if (q.sec > 0) add('waitSeconds(' + fix(q.sec, 2) + ')'); if (q.type === 'action' || q.sec > 0) turned = true; return; }
    if (leg.turn) { if (!same(q.h, b.h)) { add('turnTo(' + rad(q.h) + ')'); turned = true; } return; } /* Road Runner stops with an error at a turn by nothing */
    drives = true;
    var many = leg.steps.length > 1;
    if (!turned) add('endTrajectory()');
    /* Road Runner keeps the angle between robot and path that it has at the start, so the robot must look along the path first. */
    var way = A.angle(b.out) + (q.look === 'back' ? 180 : 0);
    if (A.alongOnly(q) && !same(way, b.h)) add('turnTo(' + rad(way) + ')');
    leg.steps.forEach(function (i, k) {
      var q = auto.steps[i], b = at[i], next = auto.steps[leg.steps[k + 1]], speed = ', speed(drive, ' + i2(leg.segs[k].limits.vMax) + '), accel';
      var length = new P.Table(A.curveOf(q, b, true)).length;
      /* TankDrive refuses even the smallest part to the side, so there a straight line is also a spline between exactly the same angles. */
      if (!k && (q.curve || tank)) add('setTangent(' + rad(b.out) + ')');
      q.events.forEach(function (e) { add('afterDisp(' + i2(Math.max(0, length - e.before)) + ', this::' + methodName(e.name) + ')'); });
      /* The direction at a joint before a straight line comes from the same numbers as the line, otherwise Road Runner sees a corner and stops. */
      var into = tank ? rad(b.into) : next && !next.curve ? 'Math.atan2(' + i2(next.y - H) + ' - ' + i2(q.y - H).replace(/^-(.*)/, '(-$1)') + ', ' + i2(next.x - H) + ' - ' + i2(q.x - H).replace(/^-(.*)/, '(-$1)') + ')' : rad(q.a1);
      var end = b.end, mode = q.look === 'constant' ? 'Constant' : many ? 'Spline' : A.alongOnly(q) ? '' : 'Linear';
      if (many && q.look === 'constant' && !leg.steps.every(function (j) { return auto.steps[j].look === 'constant'; })) mode = 'Spline';
      if (many && A.alongOnly(q) && leg.steps.every(function (j) { return auto.steps[j].look === q.look; })) mode = '';
      if (q.curve || tank) add('splineTo' + (mode === 'Constant' ? 'ConstantHeading(' + v(q.x, q.y) : mode ? mode + 'Heading(' + pose(q.x, q.y, end) : '(' + v(q.x, q.y)) + ',\n                        ' + into + speed + ')');
      else add('strafeTo' + (mode === 'Constant' ? 'ConstantHeading(' + v(q.x, q.y) : mode ? mode + 'Heading(' + v(q.x, q.y) + ', ' + rad(end) : '(' + v(q.x, q.y)) + speed + ')');
    });
    turned = false;
  });
  if (drives) list.push('com.acmerobotics.roadrunner.AccelConstraint', 'com.acmerobotics.roadrunner.AngularVelConstraint', 'com.acmerobotics.roadrunner.MinVelConstraint', 'com.acmerobotics.roadrunner.ProfileAccelConstraint', 'com.acmerobotics.roadrunner.TranslationalVelConstraint', 'com.acmerobotics.roadrunner.Vector2d', 'com.acmerobotics.roadrunner.VelConstraint', 'java.util.Arrays');
  return 'package org.firstinspires.ftc.teamcode;\n\n' + imports(list) + '\n// Made with the Kodikas Pursuit Reimagined Auto builder for Road Runner 1.0 (ftc 0.1.25, core and actions 1.0.1).\n// Inches from the field center. The audience is at the bottom and 0 degrees points right.\n' +
    '@Autonomous(name = ' + text(auto.name) + ')\npublic class ' + name + ' extends LinearOpMode {\n    @Override\n    public void runOpMode() {\n        Pose2d start = ' + pose(auto.start.x, auto.start.y, auto.start.h) + ';\n        ' + kind + ' drive = new ' + kind + '(hardwareMap, start);\n' + (drives ? '        AccelConstraint accel = new ProfileAccelConstraint(-' + i2(r.brake) + ', ' + i2(r.accel) + ');\n' : '') +
    '\n        Action auto = drive.actionBuilder(start)\n' + body + '                .build();\n\n        waitForStart();\n        if (isStopRequested()) {\n            return;\n        }\n        Actions.runBlocking(auto);\n    }\n' + methods(auto) +
    (drives ? '\n    private static VelConstraint speed(' + kind + ' drive, double inchesPerSecond) {\n        return new MinVelConstraint(Arrays.asList(\n                drive.kinematics.new WheelVelConstraint(' + kind + '.PARAMS.maxWheelVel),\n                new TranslationalVelConstraint(inchesPerSecond),\n                new AngularVelConstraint(' + rad2(r.turn) + ')));\n    }\n' : '') + '}\n';
}
/* Why a library cannot drive this robot, or an empty text. */
function unfit(library, drive) {
  if (library === 'pedro' && drive === 'tank') return 'Pedro Pathing 3.0.2 cannot follow a path with a tank drive. Choose Pursuit or Road Runner.';
  if (library === 'road' && drive === 'swerve') return 'The Quickstart of Road Runner 1.0 has no class for a swerve drive. Choose Pursuit or Pedro Pathing.';
  if (library === 'road' && drive === 'h') return 'The Quickstart of Road Runner 1.0 has no class for an H-drive. Choose Pursuit.';
  return '';
}
root.KodiCode = {unfit: unfit, kodi: kodi, pedro: pedro, road: road, className: className, methodName: methodName};
})(window);
