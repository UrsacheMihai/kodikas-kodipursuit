/* A flying, bouncing and rolling ball. Meters, seconds, radians; z is the height above the tiles.
   Weight, drag, lift and bounce are assumed values. The flight is compared with the team's own Java simulation in the tests. */
(function (root) {
'use strict';
var S = root.KodiAuto.SEASON, F = root.KodiAuto.FIELD;
var STEP = .002, G = 9.81, POLLEN = .03556, NECTAR = .045975, WEIGHT = .022;
/* Both balls have the same walls, so weight grows with the surface and the air slows both down alike. */
var AIR = .5 * 1.2 * Math.PI * POLLEN * POLLEN / WEIGHT, DRAG = .5;
var WALL = .31, THICK = .03, PEOPLE = 1.2, BOUNCE = .5, KEPT = .8, ROLL = .5, SOFT = .25, SLIDE = .3;
var MID = F / 2, PIVOT = 1.1163, TILT = Math.PI / 6, CELL = {near: .23925, far: .54505, half: .2667, open: .254, floor: -.0432, high: .3556, straight: .1933};
var OPENING = {low: 1.3514, middle: 1.4737, high: 1.6594, out: .423};
var FLOWER_HIGH = .546;

/* spin is how fast the skin of the ball turns: above 0 backspin, the air lifts the ball, and below 0 topspin, the air pushes it down. */
function forces(b, out) {
  var v = Math.sqrt(b.vx * b.vx + b.vy * b.vy + b.vz * b.vz), lift = b.spin && v > 0 ? (b.spin < 0 ? -1 : 1) * AIR * v / (2 + v / Math.abs(b.spin)) : 0, drag = AIR * DRAG * v;
  out[0] = -drag * b.vx - lift * b.ax * b.vz; out[1] = -drag * b.vy - lift * b.ay * b.vz; out[2] = -G - drag * b.vz + lift * (b.ax * b.vx + b.ay * b.vy);
}
var force = [0, 0, 0];
function move(b) {
  forces(b, force); var h = STEP * STEP / 2;
  b.x += b.vx * STEP + force[0] * h; b.y += b.vy * STEP + force[1] * h; b.z += b.vz * STEP + force[2] * h;
  b.vx += force[0] * STEP; b.vy += force[1] * STEP; b.vz += force[2] * STEP;
}
/* Flies toward a target that is "far" away and tells how high and how much to the side the ball is there. */
function fly(speed, up, off, spin, along, across, far, from) {
  var b = {x: 0, y: 0, z: from, ax: Math.cos(off), ay: Math.sin(off), spin: spin * speed, vx: speed * Math.cos(up) * Math.cos(off) + along, vy: speed * Math.cos(up) * Math.sin(off) + across, vz: speed * Math.sin(up)};
  for (var i = 1; i <= 1500; i++) {
    var x = b.x, y = b.y, z = b.z; move(b);
    var a = b.x >= far ? (far - x) / (b.x - x) : 2, f = b.z <= POLLEN ? (z - POLLEN) / (z - b.z) : 2, part = Math.min(a, f);
    if (part <= 1) return {arrives: a <= f, along: x + part * (b.x - x), across: y + part * (b.y - y), z: z + part * (b.z - z), sec: (i - 1 + part) * STEP};
  }
  return {arrives: false, along: b.x, across: b.y, z: b.z, sec: 3};
}
/* Spin of the launcher as a share of the launch speed. */
function spinOf(robot) { return robot.turns === 'top' ? -robot.spin : robot.spin; }
/* The speed that reaches the middle of the opening from each distance. */
function table(robot) {
  var list = [];
  for (var i = 0; i <= 76; i++) {
    var far = .3 + i * .05, up = angle(robot, far), low = 2, high = 20, f = null;
    for (var k = 0; k < 24; k++) { var m = (low + high) / 2, g = fly(m, up, 0, spinOf(robot), 0, 0, far, robot.exit); if (g.arrives && g.z >= OPENING.middle) { high = m; f = g; } else low = m; }
    list.push({far: far, speed: high, sec: f ? f.sec : 1, ok: !!f && high <= robot.shot});
  }
  return list;
}
function look(list, far) {
  var n = Math.max(0, Math.min(list.length - 1.001, (far - .3) / .05)), i = Math.floor(n), p = n - i, a = list[i], b = list[i + 1];
  return {speed: a.speed + p * (b.speed - a.speed), sec: a.sec + p * (b.sec - a.sec), ok: a.ok && b.ok};
}
/* Launch angle: one value close to the Hive (1 m) and one far away (3 m), even in between. */
function angle(robot, far) { var p = Math.max(0, Math.min(1, (far - 1) / 2)); return (robot.near + p * (robot.away - robot.near)) * Math.PI / 180; }

/* ---------- bounces ---------- */
function bounce(b, nx, ny, nz, ox, oy) {
  b.touched = true; b.spin = 0; ox = ox || 0; oy = oy || 0;
  var vx = b.vx - ox, vy = b.vy - oy, into = vx * nx + vy * ny + b.vz * nz; if (into >= 0) return;
  var hard = into < -SOFT, keep = hard ? KEPT : 1, back = hard ? -into * BOUNCE : 0;
  b.vx = (vx - into * nx) * keep + back * nx + ox; b.vy = (vy - into * ny) * keep + back * ny + oy; b.vz = (b.vz - into * nz) * keep + back * nz;
}
/* A box that is turned by "turn" seen from above and leans by "lean". ox, oy: its own speed. */
function box(b, cx, cy, cz, turn, lean, A, B, C, ox, oy) {
  var cH = Math.cos(turn), sH = Math.sin(turn), cT = Math.cos(lean), sT = Math.sin(lean), x = b.x - cx, y = b.y - cy, z = b.z - cz;
  var level = -x * sH + y * cH, a = x * cH + y * sH, d = level * cT + z * sT, c = -level * sT + z * cT;
  var ea = a - Math.max(-A, Math.min(A, a)), eb = d - Math.max(-B, Math.min(B, d)), ec = c - Math.max(-C, Math.min(C, c)), gap = Math.sqrt(ea * ea + eb * eb + ec * ec);
  if (gap >= b.r) return false;
  var push = b.r - gap;
  if (gap > 0) { ea /= gap; eb /= gap; ec /= gap; }
  else { var oa = A - Math.abs(a), ob = B - Math.abs(d), oc = C - Math.abs(c), least = Math.min(oa, ob, oc); ea = eb = ec = 0; if (least === oa) ea = a < 0 ? -1 : 1; else if (least === ob) eb = d < 0 ? -1 : 1; else ec = c < 0 ? -1 : 1; push += least; }
  var nl = eb * cT - ec * sT, nx = ea * cH - nl * sH, ny = ea * sH + nl * cH, nz = eb * sT + ec * cT;
  b.x += push * nx; b.y += push * ny; b.z += push * nz; bounce(b, nx, ny, nz, ox, oy);
  if (nz > .95 && Math.abs(b.vz) < SOFT) { var side = A < B, way = (side ? a : d) < 0 ? -SLIDE : SLIDE; b.vx = way * (side ? cH : -sH) + (ox || 0); b.vy = way * (side ? sH : cH) + (oy || 0); }
  return true;
}
function outside(b) { return b.x < 0 || b.y < 0 || b.x > F || b.y > F; }
/* Where a ball is, seen from a cell: across, out toward the opening, up from the pivot. side: 1 away from the audience, -1 toward it. */
function inCell(b, x, side, tilt) { var t = side * tilt, y = (b.y - MID) * side, z = b.z - PIVOT; return [b.x - x, y * Math.cos(t) + z * Math.sin(t), -y * Math.sin(t) + z * Math.cos(t) - CELL.floor]; }
/* Is this place in the opening, "less" away from its edges? The opening has a pointed roof. */
function inOpening(a, c, less) { var w = CELL.open; if (Math.abs(a) > w - less || c < less) return false; var roof = CELL.high - (CELL.high - CELL.straight) * Math.abs(a) / w; return c <= roof - less * 1.19; }
function hitHive(b, x, tilt) {
  if (b.z < .6 || Math.abs(b.x - x) > .4 || Math.abs(b.y - MID) > .8) return;
  for (var side = -1; side <= 1; side += 2) {
    var t = side * tilt, q = inCell(b, x, side, tilt), along = (CELL.near + CELL.far) / 2, up = CELL.floor + CELL.high / 2;
    if (q[1] > CELL.far - .02 && inOpening(q[0], q[2], b.r) && t > 0) continue; /* on its way in */
    box(b, x, MID + side * (along * Math.cos(t) - up * Math.sin(t)), PIVOT + along * Math.sin(t) + up * Math.cos(t), 0, side * t, CELL.half, (CELL.far - CELL.near) / 2, CELL.high / 2);
  }
}
function hitFlower(b) {
  if (b.z > FLOWER_HIGH + b.r) return;
  S.flowers.forEach(function (f) { var x = b.x - f[0], y = b.y - f[1], d = Math.sqrt(x * x + y * y), least = S.flowerRadius + b.r; if (d >= least || d === 0) return; if (b.z > FLOWER_HIGH) { b.vx += .02 * x / d; b.vy += .02 * y / d; if (b.vz < 0) bounce(b, 0, 0, 1); return; } b.x = f[0] + x / d * least; b.y = f[1] + y / d * least; bounce(b, x / d, y / d, 0);
    /* no room between the Flower and the wall: out along the wall */
    if (b.z >= WALL) return;
    var sx = b.x < b.r ? b.r : b.x > F - b.r ? F - b.r : null, sy = b.y < b.r ? b.r : b.y > F - b.r ? F - b.r : null, slide;
    if (sx !== null) { slide = least * least - (sx - f[0]) * (sx - f[0]); b.x = sx; b.y = f[1] + (y < 0 ? -1 : 1) * Math.sqrt(Math.max(0, slide)); } else if (sy !== null) { slide = least * least - (sy - f[1]) * (sy - f[1]); b.y = sy; b.x = f[0] + (x < 0 ? -1 : 1) * Math.sqrt(Math.max(0, slide)); }
  });
}
/* world: {tilt: {red, blue}, robot or null}. Returns nothing; b.rest tells that the ball lies still. */
function step(b, world) {
  var inside = !outside(b), i, r = world.robot;
  move(b);
  hitHive(b, S.hiveX.red, world.tilt.red); hitHive(b, S.hiveX.blue, world.tilt.blue);
  if (b.z < .16) S.solid.forEach(function (f) { box(b, (f[0] + f[2]) / 2, (f[1] + f[3]) / 2, .0273, 0, 0, S.foot / 2, (f[3] - f[1]) / 2, .0273); });
  if (r && b.touched && b.z < r.high + b.r) box(b, r.x, r.y, r.high / 2, r.h, 0, r.length / 2, r.width / 2, r.high / 2, r.vx, r.vy);
  if (inside || !outside(b)) hitFlower(b);
  if (b.z < WALL + b.r) for (i = 0; i < 4; i++) { var end = i % 2 ? F + THICK / 2 : -THICK / 2; if (i < 2) box(b, end, MID, WALL / 2, 0, 0, THICK / 2, MID + THICK, WALL / 2); else box(b, MID, end, WALL / 2, 0, 0, MID + THICK, THICK / 2, WALL / 2); }
  if (inside && outside(b) && b.z < WALL) { b.x = Math.max(b.r, Math.min(F - b.r, b.x)); b.y = Math.max(b.r, Math.min(F - b.r, b.y)); }
  var most = PEOPLE - b.r; if (b.x < -most || b.y < -most || b.x > F + most || b.y > F + most) { b.touched = true; b.spin = b.vx = b.vy = 0; b.x = Math.max(-most, Math.min(F + most, b.x)); b.y = Math.max(-most, Math.min(F + most, b.y)); }
  if (b.z > b.r) return;
  b.z = b.r;
  if (b.vz < -SOFT) { bounce(b, 0, 0, 1); return; }
  b.vz = 0; b.touched = true; var v = Math.sqrt(b.vx * b.vx + b.vy * b.vy), left = Math.max(0, v - ROLL * STEP);
  if (left === 0) { b.rest = true; b.vx = b.vy = 0; return; }
  b.vx *= left / v; b.vy *= left / v;
}
root.KodiFlight = {spinOf: spinOf, STEP: STEP, POLLEN: POLLEN, NECTAR: NECTAR, WALL: WALL, PIVOT: PIVOT, TILT: TILT, CELL: CELL, OPENING: OPENING, FLOWER_HIGH: FLOWER_HIGH, fly: fly, table: table, look: look, angle: angle, step: step, inCell: inCell, inOpening: inOpening, outside: outside};
})(window);
