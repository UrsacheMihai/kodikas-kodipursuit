/* One robot, 56 balls, the Hive, the Flowers, the clock and the points of BIOBUZZ. No page code in here.
   Field meters from the corner at the bottom left, seen from the audience. */
(function (root) {
'use strict';
var A = root.KodiAuto, P = root.KodiPath, B = root.KodiFlight, S = A.SEASON, F = A.FIELD, RAD = A.RAD, wrap = P.wrap, clamp = P.clamp;
var TICK = .01, AUTO = 30, PAUSE = 8, TELEOP = 120, LAST = 60, MOST = 4, TIPPING = .55, BACK = 10, EVERY = 5, LONGEST = 600, SETTLE = 6;
var MIDDLE_RING = .108, FLOWER_FLOOR = .009, COLOR = {p: 'pollen', r: 'red', b: 'blue'};
var FAULTS = ['position', 'wheel', 'heading', 'battery', 'motor', 'launcher', 'intake'];

function num(v, low, high, normal) { return typeof v === 'number' && isFinite(v) ? clamp(v, low, high) : normal; }
function one(v, list) { return list.indexOf(v) >= 0 ? v : list[0]; }
/* Round example numbers, not a real robot. */
function robot(raw) {
  var r = raw && typeof raw === 'object' ? raw : {};
  return {kind: 'kodi-pursuit-robot', version: 1, drive: one(r.drive, A.DRIVES),
    length: num(r.length, .15, .7, .43), width: num(r.width, .15, .7, .43), high: num(r.high, .05, .73, .4), speed: num(r.speed, .1, 4, 1.5), accel: num(r.accel, .2, 10, 3), brake: num(r.brake, .2, 10, 3), turn: num(r.turn, 20, 700, 270), side: num(r.side, .2, 1, .8), limit: num(r.limit, 1, 30, 5),
    aim: one(r.aim, ['turret', 'body', 'driver']), exit: num(r.exit, .05, .73, .35), near: num(r.near, 20, 85, 65), away: num(r.away, 20, 85, 50), shot: num(r.shot, 2, 20, 9), spin: num(r.spin, 0, 1, .3), turns: one(r.turns, ['back', 'top']), wide: num(r.wide, 0, 15, 1.5), uneven: num(r.uneven, 0, 20, 2), rate: num(r.rate, .2, 10, 2), lead: r.lead !== false,
    mouth: num(r.mouth, .05, .7, .3), take: num(r.take, .2, 15, 4), nectar: r.nectar !== false, flowers: r.flowers !== false, place: r.place !== false};
}
function openRobot(raw) {
  if (raw && raw.kind === 'kodi-pursuit-robot' && raw.version === 1) return robot(raw);
  return null;
}
function setup(raw) {
  var s = raw && typeof raw === 'object' ? raw : {};
  return {side: one(s.side, ['red', 'blue']), mode: one(s.mode, ['full', 'teleop', 'free']), auto: one(s.auto, ['none', 'file', 'hand']), first: Math.round(num(s.first, 1, 30, 4)), next: Math.round(num(s.next, 1, 30, 8)), centric: one(s.centric, ['field', 'robot']), view: one(s.view, ['driver', 'audience']), surprise: s.surprise === true};
}
/* The same dice for the same number, so that a test can be repeated. */
function dice(seed) {
  var a = seed >>> 0;
  function next() { a = a + 0x6D2B79F5 | 0; var t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
  next.bell = function () { return Math.sqrt(-2 * Math.log(1 - next())) * Math.cos(2 * Math.PI * next()); };
  return next;
}

/* ---------- start of a match ---------- */
/* A tank robot cannot run an Auto that needs to move sideways or to look elsewhere. */
function canRun(cfg, auto) { return cfg.drive !== 'tank' || auto.steps.every(A.alongOnly); }
function Game(cfg, set, auto, seed) {
  this.cfg = robot(cfg); this.set = setup(set); this.rnd = dice(seed === undefined ? 1 : seed); this.table = B.table(this.cfg);
  this.auto = this.set.mode === 'full' && this.set.auto === 'file' && auto && canRun(this.cfg, auto) ? A.clean(auto) : null;
  this.tick = 0; this.time = 0; this.phase = this.set.mode === 'full' ? 'auto' : this.set.mode; this.over = false;
  this.faults = {}; this.hidden = null; this.marks = []; this.frames = []; this.states = []; this.last = {}; this.shots = []; this.news = [];
  this.input = {x: 0, y: 0, turn: 0, slow: false, shoot: false, eject: false}; this.intake = false; this.trim = 0;
  this.hive = {red: this.newHive(-1), blue: this.newHive(1)}; this.flowers = [[], [], [], []];
  this.hand = {r: 5, b: 5}; this.back = {r: 0, b: 0}; this.entered = {r: 0, b: 0}; this.load = []; this.balls = []; this.asleep = {};
  this.points = {red: this.none(), blue: this.none()};
  var i, k, me = this.set.side, z, at = this.start(), c = this.cfg;
  this.bot = {x: at.x, y: at.y, h: at.h, vx: 0, vy: 0, w: 0, turret: 0, length: c.length, width: c.width, high: c.high}; this.keepIn(this.bot); this.wheels = c.drive === 'swerve' ? new P.Wheels(c.length, c.width) : null;
  this.est = {x: this.bot.x, y: this.bot.y, h: this.bot.h}; this.nextShot = this.nextTake = this.nextEject = this.nextPlace = 0;
  for (i = 0; i < 4; i++) for (k = 0; k < 4; k++) this.flowers[i].push(this.add('p', 'flower', S.flowers[i][0], S.flowers[i][1]).id);
  for (i = 0; i < 4; i++) { this.add('p', 'free', .0356 + i * .0715, .0356); this.add('p', 'free', F - .0356 - i * .0715, F - .0356); }
  for (i = 0; i < 4; i++) this.load.push(this.add('p', 'bot').id);
  /* Robots that are not there: their balls lie against the wall in the Loading Zone (manual 10.3.1). */
  for (i = 0; i < 12; i++) { var side = i < 4 ? me : me === 'red' ? 'blue' : 'red'; z = S.zones.filter(function (q) { return q.kind === 'Loading Zone' && q.side === side; })[0].box; var row = i < 4 ? 0 : Math.floor((i - 4) / 4), x = .0356 + row * .0715; this.add('p', 'free', side === 'red' ? x : F - x, (z[1] + z[3]) / 2 + (i % 4 - 1.5) * .0715); }
  ['r', 'b'].forEach(function (k) { for (i = 0; i < 8; i++) { var b = this.add(k, i < 3 ? 'cell' : 'hand'); if (i < 3) this.hive[COLOR[k]].balls.push(b.id); } }, this);
  this.settleCells(); this.balls.forEach(function (b) { b.rest = true; b.touched = true; });
  if (this.auto) this.runner = new Runner(this);
  if (this.set.surprise) this.surpriseAt = 10 + this.rnd() * ((this.set.mode === 'full' ? AUTO + PAUSE + TELEOP : TELEOP) - 40);
  this.refresh(); this.record(true);
}
Game.prototype = {
  none: function () { return {leave: 0, autoPark: 0, tips: 0, tipPoints: 0, cell: 0, flowers: 0, bottom: 0, garden: 0, park: 0, total: 0}; },
  newHive: function (up) { return {up: up, tilt: up * B.TILT, balls: [], count: 0, tips: 0, tipping: null, spill: []}; },
  start: function () {
    if (this.auto) return {x: this.auto.start.x, y: this.auto.start.y, h: wrap(this.auto.start.h * RAD)};
    var red = this.set.side === 'red', y = this.cfg.length / 2; return {x: red ? .95 : F - .95, y: red ? y : F - y, h: red ? Math.PI / 2 : -Math.PI / 2};
  },
  add: function (k, s, x, y) { var b = {id: this.balls.length, k: k, r: k === 'p' ? B.POLLEN : B.NECTAR, s: s, x: x || 0, y: y || 0, z: 0, vx: 0, vy: 0, vz: 0, ax: 1, ay: 0, spin: 0, rest: false, touched: false, out: null, shot: null}; b.z = b.r; this.balls.push(b); return b; },
  mark: function (type, x, y, more) { if (this.full) return; this.marks.push([this.tick, type, Math.round((x || 0) * 1000), Math.round((y || 0) * 1000), more || 0]); if (this.marks.length > 4000) this.marks.shift(); },
  say: function (text, values) { this.news.push([text, values || []]); },
  own: function () { return this.set.side === 'red' ? 'r' : 'b'; },
  /* While an Auto from a file runs, nobody drives. */
  runsAlone: function () { return this.phase === 'auto' && !!this.runner; },
  isLate: function () { return this.phase === 'free' || this.phase === 'teleop' && this.left() <= LAST; },
  left: function () { return this.phase === 'auto' ? AUTO - this.time : this.phase === 'pause' ? AUTO + PAUSE - this.time : this.phase === 'teleop' ? this.ends() - this.time : 0; },
  ends: function () { return this.set.mode === 'full' ? AUTO + PAUSE + TELEOP : this.set.mode === 'teleop' ? TELEOP : Infinity; },
  has: function (f) { return this.faults[f] === true || this.hidden === f; },

  /* ---------- one hundredth of a second ---------- */
  step: function () {
    if (this.over) return;
    this.tick++; this.time = this.tick * TICK; this.clock(); if (this.over) return;
    if (this.surpriseAt && this.time >= this.surpriseAt) { this.surpriseAt = null; this.hidden = FAULTS[Math.floor(this.rnd() * FAULTS.length)]; this.mark('fault'); }
    var on = this.phase === 'teleop' || this.phase === 'free' || this.phase === 'auto' && (this.set.auto === 'hand' || !!this.runner), q = this.input;
    if (this.phase === 'auto' && this.runner) q = this.runner.step();
    if (!on) q = {x: 0, y: 0, turn: 0};
    if (!on) this.intake = false;
    this.shooting = !!q.shoot; this.drive(q, on); if (on) { this.shoot(q); this.collect(q); if (q.place) this.place(); }
    this.moveHive('red'); this.moveHive('blue'); this.moveBalls();
    if (this.tick % EVERY === 0) { this.refresh(); this.record(); }
  },
  clock: function () {
    var t = this.time, full = this.set.mode === 'full';
    if (this.phase === 'auto' && t >= AUTO) { this.endAuto(); this.phase = 'pause'; this.say('Auto is over. The robot must stand still.'); this.mark('phase'); }
    if (this.phase === 'pause' && t >= AUTO + PAUSE) { this.phase = 'teleop'; this.say('TeleOp. Go!'); this.mark('phase'); }
    if (this.phase === 'teleop' && !this.lateSaid && this.left() <= LAST) { this.lateSaid = true; this.say('60 seconds left. Flowers count now and all NECTAR may come in.'); this.mark('phase'); }
    if (this.phase === 'teleop' && t >= this.ends()) { this.phase = 'settle'; this.say('Time is up. The balls come to rest.'); this.mark('phase'); }
    if (this.phase === 'settle') {
      var still = this.balls.every(function (b) { return b.s !== 'free' || b.rest; }) && !this.hive.red.tipping && !this.hive.blue.tipping && !this.hive.red.spill.length && !this.hive.blue.spill.length;
      if (t >= this.ends() + .5 && still || t >= this.ends() + SETTLE) this.finish();
    }
  },
  finish: function () { if (this.over) return; if (this.phase === 'auto') this.endAuto(); this.over = true; this.refresh(); this.record(true); },
  endAuto: function () { var p = this.points[this.set.side]; this.autoLeave = this.offWall() ? 3 : 0; this.autoPark = this.parked() ? 5 : 0; p.leave = this.autoLeave; p.autoPark = this.autoPark; },

  /* ---------- driving ---------- */
  drive: function (q, on) {
    var b = this.bot, c = this.cfg, weak = this.has('battery') ? .65 : 1, f, l, w, k = (c.length + c.width) / 2, top = c.speed * weak, tank = c.drive === 'tank', side = c.drive === 'x' || c.drive === 'swerve' ? 1 : c.side, much;
    if (q.meters) { f = q.x; l = q.y; w = q.turn; much = tank ? Math.abs(f) / top + Math.abs(w) / (c.turn * RAD * weak) : P.strain(c.drive, f / top, l / (top * side)); if (much > 1) { f /= much; l /= much; if (tank) w /= much; } }
    else {
      var X = q.x, Y = q.y, big = Math.hypot(X, Y); if (big > 1) { X /= big; Y /= big; }
      if (tank) { f = Y; l = 0; } /* both sticks to the side turn it */
      else if (this.set.centric === 'field') { var s = this.set.side === 'red' ? 1 : -1, gx = Y * s, gy = -X * s, ch = Math.cos(this.est.h), sh = Math.sin(this.est.h); f = gx * ch + gy * sh; l = -gx * sh + gy * ch; } else { f = Y; l = -X; }
      w = tank ? clamp(q.turn - X, -1, 1) : q.turn; var sum = c.drive === 'h' ? Math.max(Math.abs(f) + Math.abs(w), Math.abs(l)) : c.drive === 'swerve' ? Math.hypot(f, l) + Math.abs(w) : Math.abs(f) + Math.abs(l) + Math.abs(w), go = (q.slow ? .4 : 1) / Math.max(1, sum); f *= go * c.speed; l *= go * c.speed * side; w *= go * c.turn * RAD;
    }
    this.aimAt();
    if (on && q.shoot && c.aim === 'body' && this.load.length) w = clamp(7 * this.turnLeft, -c.turn * RAD, c.turn * RAD);
    var speed = c.drive === 'h' ? P.strain('h', f, l / side) : Math.hypot(f, l); if (speed > top) { f *= top / speed; l *= top / speed; } w = clamp(w, -c.turn * RAD * weak, c.turn * RAD * weak);
    var pull = 1;
    if (this.wheels) { var can = this.wheels.step({x: f, y: l, w: w}, TICK); f = can.x; l = can.y; w = can.w; if (this.has('motor')) pull = .75; /* the wheel still turns the right way and rolls along, the other three pull */ }
    else if (this.has('motor') && (tank || c.drive === 'h')) { /* one motor has to pull the whole left side, assumed to reach 60 percent */
      var half = c.speed / (c.turn * RAD), lost = .4 * (f - half * w); f -= lost / 2; w += lost / (2 * half);
    } else if (this.has('motor')) { /* the front left wheel turns freely, so the other three pull the robot away */
      var fr = f + l + k * w, bl = f + l - k * w, br = f - l + k * w; f = (fr + bl + br) / 4; l = (fr + bl - br) / 4; w = (fr - bl + br) / (4 * k);
    }
    var ch2 = Math.cos(b.h), sh2 = Math.sin(b.h), gox = f * ch2 - l * sh2, goy = f * sh2 + l * ch2, keep = 1 - Math.exp(-TICK / .1), dx = (gox - b.vx) * keep, dy = (goy - b.vy) * keep, d = Math.hypot(dx, dy), most = (gox * b.vx + goy * b.vy >= b.vx * b.vx + b.vy * b.vy ? c.accel : c.brake) * weak * pull * TICK;
    if (d > most) { dx *= most / d; dy *= most / d; }
    if (tank) { /* it always moves the way it looks */
      var v = b.vx * ch2 + b.vy * sh2, dv = (f - v) * keep; most = (f * v >= v * v ? c.accel : c.brake) * weak * TICK; v += clamp(dv, -most, most); b.w += (w - b.w) * keep;
      var to = b.h + b.w * TICK; b.vx = v * Math.cos(to); b.vy = v * Math.sin(to);
    } else { b.vx += dx; b.vy += dy; b.w += (w - b.w) * keep; }
    var x = b.x, y = b.y, h = b.h; b.x += b.vx * TICK; b.y += b.vy * TICK; b.h = wrap(b.h + b.w * TICK); this.keepIn(b);
    this.sense(b.x - x, b.y - y, wrap(b.h - h));
    /* the turret turns at 360 degrees per second */
    if (c.aim === 'turret') { this.aimAt(); var way = clamp(wrap(this.wanted - b.turret), -2 * Math.PI * TICK, 2 * Math.PI * TICK); b.turret = wrap(b.turret + way); }
    if (b.x !== x || b.y !== y || b.h !== h) this.wake();
  },
  /* What the robot believes. The faults change this and not the robot. */
  sense: function (dx, dy, dh) {
    var e = this.est, turn = wrap(e.h - this.bot.h + dh), c = Math.cos(turn), s = Math.sin(turn), gx = dx * c - dy * s, gy = dx * s + dy * c;
    e.h = wrap(e.h + dh + (this.has('heading') ? 1.5 * RAD * TICK : 0));
    if (this.has('position')) return;
    if (this.has('wheel')) { gx = gx * 1.03 - .06 * dh * Math.sin(e.h); gy = gy * 1.03 + .06 * dh * Math.cos(e.h); }
    e.x += gx; e.y += gy;
  },
  /* In a corner the robot knows its place again. */
  corner: function () {
    var b = this.bot, square = Math.round(b.h / (Math.PI / 2)) * Math.PI / 2, half = Math.abs(Math.sin(square)) > .5, hx = (half ? b.width : b.length) / 2, hy = (half ? b.length : b.width) / 2;
    var x = b.x - hx < .03 ? hx : b.x + hx > F - .03 ? F - hx : null, y = b.y - hy < .03 ? hy : b.y + hy > F - .03 ? F - hy : null;
    if (x === null || y === null || Math.abs(wrap(b.h - square)) > 6 * RAD) return false;
    this.est.x = x; this.est.y = y; this.est.h = wrap(square); this.mark('corner', b.x, b.y); return true;
  },
  shape: function () { var b = this.bot; return A.corners(b.x, b.y, b.h, b.length, b.width); },
  offWall: function () { return this.shape().every(function (p) { return p[0] > .005 && p[1] > .005 && p[0] < F - .005 && p[1] < F - .005; }); },
  parked: function () { var me = this.set.side, z = S.zones.filter(function (q) { return q.kind === 'Loading Zone' && q.side === me; })[0].box; return this.cuts(z) !== null; },
  /* How the robot must move to get out of a box that is parallel to the walls, or null when it does not touch it. */
  cuts: function (z) {
    var b = this.bot, q = this.shape(), c = Math.cos(b.h), s = Math.sin(b.h), best = null, axes = [[1, 0], [0, 1], [c, s], [-s, c]], corners = [[z[0], z[1]], [z[2], z[1]], [z[2], z[3]], [z[0], z[3]]];
    for (var i = 0; i < 4; i++) {
      var a = axes[i], l1 = Infinity, h1 = -Infinity, l2 = Infinity, h2 = -Infinity;
      for (var k = 0; k < 4; k++) { var u = q[k][0] * a[0] + q[k][1] * a[1], v = corners[k][0] * a[0] + corners[k][1] * a[1]; l1 = Math.min(l1, u); h1 = Math.max(h1, u); l2 = Math.min(l2, v); h2 = Math.max(h2, v); }
      var over = Math.min(h1 - l2, h2 - l1); if (over <= 0) return null;
      if (!best || over < best[2]) best = h1 - l2 < h2 - l1 ? [-a[0], -a[1], over] : [a[0], a[1], over];
    }
    return best;
  },
  keepIn: function (b) {
    var me = this;
    function push(nx, ny, far) { b.x += nx * far; b.y += ny * far; var into = b.vx * nx + b.vy * ny; if (into < 0) { b.vx -= into * nx; b.vy -= into * ny; } }
    for (var n = 0; n < 3; n++) {
      S.solid.forEach(function (z) { var c = me.cuts(z); if (c) push(c[0], c[1], c[2]); });
      S.flowers.forEach(function (f) { var x = f[0] - b.x, y = f[1] - b.y, c = Math.cos(b.h), s = Math.sin(b.h), u = x * c + y * s, v = -x * s + y * c, eu = u - clamp(u, -b.length / 2, b.length / 2), ev = v - clamp(v, -b.width / 2, b.width / 2), d = Math.hypot(eu, ev); if (d < S.flowerRadius && d > 1e-9) push(-(eu * c - ev * s) / d, -(eu * s + ev * c) / d, S.flowerRadius - d); });
      var q = this.shape(), lx = Math.min(q[0][0], q[1][0], q[2][0], q[3][0]), hx = Math.max(q[0][0], q[1][0], q[2][0], q[3][0]), ly = Math.min(q[0][1], q[1][1], q[2][1], q[3][1]), hy = Math.max(q[0][1], q[1][1], q[2][1], q[3][1]);
      if (lx < 0) push(1, 0, -lx); if (hx > F) push(-1, 0, hx - F); if (ly < 0) push(0, 1, -ly); if (hy > F) push(0, -1, hy - F);
    }
  },

  /* ---------- shooting ---------- */
  target: function () { var me = this.set.side; return [S.hiveX[me], F / 2 + this.hive[me].up * B.OPENING.out]; },
  /* Aims from where the robot believes to be. wanted: angle of the turret, turnLeft: what is missing now. */
  aimAt: function () {
    var t = this.target(), e = this.est, b = this.bot, off = wrap(e.h - b.h), vx = b.vx * Math.cos(off) - b.vy * Math.sin(off), vy = b.vx * Math.sin(off) + b.vy * Math.cos(off), x = t[0] - e.x, y = t[1] - e.y, far = Math.hypot(x, y), s = B.look(this.table, far);
    if (this.cfg.lead) for (var i = 0; i < 4; i++) { x = t[0] - e.x - vx * s.sec; y = t[1] - e.y - vy * s.sec; far = Math.hypot(x, y); s = B.look(this.table, far); }
    this.far = far; this.goal = s; this.wanted = wrap(Math.atan2(y, x) + this.trim * RAD - e.h); this.turnLeft = wrap(this.wanted - (this.cfg.aim === 'turret' ? b.turret : 0));
  },
  shoot: function (q) {
    if (!q.shoot || !this.load.length || this.time < this.nextShot) return;
    var c = this.cfg, b = this.bot; if (c.aim !== 'driver' && Math.abs(this.turnLeft) > 1.5 * RAD) return;
    var power = Math.min(this.goal.speed, c.shot * (this.has('battery') ? .75 : 1)) * (this.has('launcher') ? .9 : 1) * (1 + this.rnd.bell() * c.uneven / 100), up = B.angle(c, this.far), way = b.h + (c.aim === 'turret' ? b.turret : 0) + this.rnd.bell() * c.wide * RAD;
    var ball = this.balls[this.load.shift()], t = this.target(); this.nextShot = this.time + 1 / c.rate;
    ball.s = 'free'; ball.rest = ball.touched = false; ball.x = b.x; ball.y = b.y; ball.z = c.exit; ball.ax = Math.cos(way); ball.ay = Math.sin(way); ball.spin = B.spinOf(c) * power; ball.vx = power * Math.cos(up) * ball.ax + b.vx; ball.vy = power * Math.cos(up) * ball.ay + b.vy; ball.vz = power * Math.sin(up);
    ball.shot = {id: this.shots.length, at: this.time, x: b.x, y: b.y, far: Math.hypot(t[0] - b.x, t[1] - b.y), wrong: (b.y - t[1]) * this.hive[this.set.side].up < 0, speed: power, up: up / RAD, path: [[0, c.exit]], end: null, high: null, beside: null};
    this.shots.push(ball.shot); this.mark('shot', b.x, b.y);
  },
  /* Follows a shot until it is in, or has touched something. */
  watch: function (b, side, before) {
    var s = b.shot, h = this.hive[side], now = B.inCell(b, S.hiveX[side], h.up, h.tilt), edge = B.CELL.far;
    if (!h.tipping && before[1] > edge && now[1] <= edge) {
      var p = (before[1] - edge) / (before[1] - now[1]), a = before[0] + p * (now[0] - before[0]), c = before[2] + p * (now[2] - before[2]);
      if (B.inOpening(a, c, b.r)) { this.score(b, side); if (s) this.ended(b, side === this.set.side ? 'in' : 'other'); return true; }
      if (s && !s.end && side === this.set.side && s.high === null && !b.touched) { s.high = B.OPENING.low + c * Math.cos(B.TILT); s.beside = -a * h.up; }
    }
    return false;
  },
  ended: function (b, how) {
    var s = b.shot; if (!s || s.end) return; b.shot = null;
    if (how === 'miss') how = s.wrong ? 'wrong' : s.high === null ? b.z > 1 ? 'rim' : 'short' : s.high > B.OPENING.high - b.r ? 'high' : s.high < B.OPENING.low + b.r ? 'low' : 'beside';
    s.end = how; this.mark(how === 'in' ? 'in' : 'miss', b.x, b.y);
  },
  score: function (b, side) {
    var h = this.hive[side]; b.s = 'cell'; b.rest = true; b.vx = b.vy = b.vz = b.spin = 0; h.balls.push(b.id); h.count++; this.settleCells();
    if (h.count >= (h.tips ? this.set.next : this.set.first)) h.tipping = this.time;
  },
  /* Puts the balls of a cell in rows, only for the picture. */
  settleCells: function () {
    ['red', 'blue'].forEach(function (side) { var h = this.hive[side]; h.balls.forEach(function (id, i) { var b = this.balls[id]; b.x = S.hiveX[side] + (i % 5 - 2) * .092; b.y = F / 2 + h.up * (.25 - .085 * (Math.floor(i / 5) % 3)); b.z = B.PIVOT + .1 + .08 * Math.floor(i / 15); }, this); }, this);
  },
  moveHive: function (side) {
    var h = this.hive[side], b, i;
    if (h.tipping !== null) {
      var p = (this.time - h.tipping) / TIPPING; h.tilt = B.TILT * h.up * (1 - 2 * Math.min(1, p));
      if (p >= 1) {
        for (i = 0; i < h.balls.length; i++) this.balls[h.balls[i]].out = h.up; h.up = -h.up; h.tilt = h.up * B.TILT; h.tipping = null; h.tips++; h.count = 0; h.spill = h.spill.concat(h.balls); h.balls = []; h.spillAt = this.time;
        this.mark('tip', S.hiveX[side], F / 2, side === 'red' ? 1 : 2); this.say(side === 'red' ? 'The red Hive tipped.' : 'The blue Hive tipped.');
      }
    }
    for (i = 0; h.spill.length && this.time >= h.spillAt && i < 4; i++) {
      b = this.balls[h.spill.shift()]; b.s = 'free'; b.rest = false; b.touched = true; b.spin = 0;
      var out = B.CELL.far + b.r + .01, tilt = B.TILT, up = .06; b.x = S.hiveX[side] + (i - 1.5) * .11 + (this.rnd() - .5) * .02; b.y = F / 2 + b.out * (out * Math.cos(tilt) + (B.CELL.floor + up) * -Math.sin(tilt)); b.z = B.PIVOT - out * Math.sin(tilt) + (B.CELL.floor + up) * Math.cos(tilt);
      var v = .5 + .5 * this.rnd(); b.vx = (this.rnd() - .5) * .5; b.vy = b.out * v * Math.cos(tilt); b.vz = -v * Math.sin(tilt); if (i === 3) { h.spillAt = this.time + .12; break; }
    }
  },

  /* ---------- picking up and placing ---------- */
  mouthAt: function (x, y) { var b = this.bot, u = x - b.x, v = y - b.y, c = Math.cos(b.h), s = Math.sin(b.h); return [u * c + v * s - b.length / 2, -u * s + v * c]; },
  collect: function (q) {
    var c = this.cfg, me = this, own = this.own(), best = null, near = Infinity;
    if (q.eject) { if (this.load.length && this.time >= this.nextEject) { this.nextEject = this.time + .25; var o = this.balls[this.load.pop()], b0 = this.bot, d = b0.length / 2 + o.r + .02; o.s = 'free'; o.rest = false; o.touched = true; o.spin = 0; o.x = clamp(b0.x + d * Math.cos(b0.h), o.r, F - o.r); o.y = clamp(b0.y + d * Math.sin(b0.h), o.r, F - o.r); o.z = o.r + .02; o.vx = b0.vx + .8 * Math.cos(b0.h); o.vy = b0.vy + .8 * Math.sin(b0.h); o.vz = 0; this.nextTake = this.time + .6; } return; }
    if (!this.intake || this.has('intake') || this.load.length >= MOST || this.time < this.nextTake) return;
    this.balls.forEach(function (b) { if (b.s !== 'free' || b.z > .15 || b.k !== 'p' && (!c.nectar || b.k !== own) || !b.touched || B.outside(b)) return; var p = me.mouthAt(b.x, b.y); if (p[0] > -.06 && p[0] < b.r + .03 && Math.abs(p[1]) <= c.mouth / 2 && p[0] < near) { near = p[0]; best = b; } });
    if (!best && c.flowers) S.flowers.forEach(function (f, i) { var list = me.flowers[i], p = me.mouthAt(f[0], f[1]); if (!best && list.length && me.balls[list[0]].k === 'p' && p[0] > 0 && p[0] < .12 && Math.abs(p[1]) < c.mouth / 2) { best = me.balls[list.shift()]; me.mark('flower', f[0], f[1]); } });
    if (!best) return;
    best.s = 'bot'; best.rest = true; best.vx = best.vy = best.vz = 0; best.out = null; this.load.push(best.id); this.nextTake = this.time + 1 / c.take;
  },
  stackHeight: function (list) { var z = FLOWER_FLOOR; list.forEach(function (id) { z += 2 * this.balls[id].r; }, this); return z; },
  /* NECTAR first. Answers with the reason when nothing happens. */
  place: function () {
    if (this.phase !== 'free' && this.phase !== 'teleop' && this.phase !== 'auto') return this.refuse('Not now.');
    if (!this.cfg.place) return this.refuse('This robot cannot place into a Flower.');
    if (this.time < this.nextPlace) return false;
    var me = this, at = -1; S.flowers.forEach(function (f, i) { var p = me.mouthAt(f[0], f[1]); if (p[0] > 0 && p[0] < .15 && Math.abs(p[1]) < .1) at = i; });
    if (at < 0) return this.refuse('Drive the front of the robot to a Flower first.');
    if (!this.load.length) return this.refuse('The robot is empty.');
    if (!this.isLate()) return this.refuse('Flowers count only in the last 60 seconds. Placing earlier is a foul.');
    var n = 0; for (var i = 0; i < this.load.length; i++) if (this.balls[this.load[i]].k !== 'p') { n = i; break; }
    var b = this.balls[this.load[n]]; if (this.stackHeight(this.flowers[at]) + b.r > B.FLOWER_HIGH + .02) return this.refuse('This Flower is full.');
    this.load.splice(n, 1); b.s = 'flower'; b.x = S.flowers[at][0]; b.y = S.flowers[at][1]; this.flowers[at].push(b.id); this.nextPlace = this.time + .4; this.mark('place', b.x, b.y); return true;
  },
  refuse: function (text) { this.say(text); return false; },
  /* How many NECTAR the drive team may bring in now. */
  allowed: function () { var k = this.own(), h = this.hive[this.set.side]; if (this.phase === 'settle' || this.over) return 0; return this.isLate() ? this.hand[k] : Math.min(this.hand[k], Math.max(0, h.tips + this.back[k] - this.entered[k])); },
  enter: function () {
    var k = this.own(), me = this.set.side; if (this.allowed() < 1) return this.refuse(this.hand[k] ? 'One NECTAR may come in after each TIP, all of them in the last 60 seconds.' : 'There is no NECTAR left outside the field.');
    var z = S.zones.filter(function (q) { return q.kind === 'Loading Zone' && q.side === me; })[0].box, b = this.balls.filter(function (q) { return q.s === 'hand' && q.k === k; })[0], spot = null, r = b.r;
    for (var i = 0; i < 7 && !spot; i++) { var x = (z[0] + z[2]) / 2, y = (z[1] + z[3]) / 2 + (i % 2 ? 1 : -1) * Math.ceil(i / 2) * .09; if (this.isFree(x, y, r)) spot = [x, y]; }
    if (!spot) return this.refuse('The Loading Zone is full.');
    b.s = 'free'; b.x = spot[0]; b.y = spot[1]; b.z = .15; b.vx = b.vy = b.vz = b.spin = 0; b.rest = false; b.touched = true; this.hand[k]--; this.entered[k]++; this.mark('nectar', b.x, b.y); return true;
  },
  isFree: function (x, y, r) { var p = this.mouthAt(x, y), b = this.bot; if (p[0] > -b.length - r && p[0] < r && Math.abs(p[1]) < b.width / 2 + r) return false; return this.balls.every(function (o) { return o.s !== 'free' || Math.hypot(o.x - x, o.y - y) > o.r + r; }); },

  /* ---------- balls ---------- */
  /* A ball that lies still costs nothing until the robot or another ball touches it. */
  wake: function () { var b = this.bot, far = Math.hypot(b.length, b.width) / 2 + .06; this.balls.forEach(function (o) { if (o.s === 'free' && o.rest && Math.abs(o.x - b.x) < far && Math.abs(o.y - b.y) < far) o.rest = false; }); },
  moveBalls: function () {
    var me = this, world = {tilt: {red: this.hive.red.tilt, blue: this.hive.blue.tilt}, robot: this.bot}, n = Math.round(TICK / B.STEP), moving = [], all = [], awake = {}, i, k;
    this.balls.forEach(function (b) {
      if (b.s !== 'free') return; all.push(b);
      if (!b.rest) {
        moving.push(b); awake[b.id] = true;
        for (i = 0; i < n && !b.rest && b.s === 'free'; i++) {
          var high = b.z > 1.2 && Math.abs(b.y - F / 2) < 1, r = high && B.inCell(b, S.hiveX.red, me.hive.red.up, me.hive.red.tilt), l = high && B.inCell(b, S.hiveX.blue, me.hive.blue.up, me.hive.blue.tilt);
          B.step(b, world); if (high && (me.watch(b, 'red', r) || me.watch(b, 'blue', l))) break;
        }
        if (b.shot && b.s === 'free') { var s = b.shot; if (!b.touched && s.path.length < 200) s.path.push([Math.hypot(b.x - s.x, b.y - s.y), b.z]); if (b.touched) me.ended(b, 'miss'); }
      }
      if (b.s !== 'free') return;
      if (B.outside(b)) { if (b.out === null) { b.out = me.time; } else if (me.time - b.out >= BACK) me.comeBack(b); } else b.out = null;
    });
    for (i = 0; i < moving.length; i++) for (k = 0; k < all.length; k++) {
      var a = moving[i], c = all[k]; if (a === c || awake[c.id] && a.id > c.id || !a.touched || !c.touched || a.s !== 'free' || c.s !== 'free') continue;
      var x = c.x - a.x, y = c.y - a.y, z = c.z - a.z, d2 = x * x + y * y + z * z, least = a.r + c.r; if (d2 >= least * least || d2 < 1e-9) continue;
      var d = Math.sqrt(d2), nx = x / d, ny = y / d, nz = z / d, half = (least - d) / 2, into = (a.vx - c.vx) * nx + (a.vy - c.vy) * ny + (a.vz - c.vz) * nz;
      if (half < .0004 && into < .02) continue;
      a.x -= nx * half; a.y -= ny * half; a.z = Math.max(a.r, a.z - nz * half); c.x += nx * half; c.y += ny * half; c.z = Math.max(c.r, c.z + nz * half); a.rest = c.rest = false;
      if (into > 0) { var p = into * (into > .25 ? .75 : .5); a.vx -= p * nx; a.vy -= p * ny; a.vz -= p * nz; c.vx += p * nx; c.vy += p * ny; c.vz += p * nz; }
    }
  },
  comeBack: function (b) {
    if (b.k !== 'p') { b.s = 'hand'; b.rest = true; b.out = null; this.hand[b.k]++; this.back[b.k]++; return; }
    var x = clamp(b.x, .3, F - .3), y = clamp(b.y, .3, F - .3); if (!this.isFree(x, y, b.r)) { x = clamp(x + (this.rnd() - .5) * .3, .1, F - .1); y = clamp(y + (this.rnd() - .5) * .3, .1, F - .1); if (!this.isFree(x, y, b.r)) return; }
    b.x = x; b.y = y; b.z = b.r; b.vx = b.vy = b.vz = 0; b.rest = true; b.out = null;
  },

  /* ---------- points ---------- */
  /* What the match would give if it ended now. */
  refresh: function () {
    var me = this, mine = this.set.side, full = this.set.mode === 'full';
    ['red', 'blue'].forEach(function (side) {
      var h = me.hive[side], p = me.none(), z = S.zones.filter(function (q) { return q.kind === 'Garden' && q.side === side; })[0].box;
      if (side === mine && full) { p.leave = me.phase === 'auto' ? me.offWall() ? 3 : 0 : me.autoLeave || 0; p.autoPark = me.phase === 'auto' ? me.parked() ? 5 : 0 : me.autoPark || 0; }
      if (side === mine && me.phase !== 'auto' && me.phase !== 'pause') p.park = me.parked() ? 5 : 0;
      p.tips = h.tips; p.tipPoints = 20 * h.tips; p.cell = 2 * h.balls.length;
      me.balls.forEach(function (b) { if (b.s === 'free' && b.z < .2 && b.x > z[0] - b.r && b.x < z[2] + b.r && b.y > z[1] - b.r && b.y < z[3] + b.r && !B.outside(b)) p.garden++; });
      me.points[side] = p;
    });
    this.flowers.forEach(function (list) {
      var z = FLOWER_FLOOR, inside = [], nectar; list.forEach(function (id) { var b = me.balls[id], top = z + 2 * b.r; if (top > MIDDLE_RING && z < B.FLOWER_HIGH) inside.push(b); z = top; });
      nectar = inside.filter(function (b) { return b.k !== 'p'; }); if (!nectar.length) return;
      me.points[COLOR[nectar[0].k]].bottom += 5; me.points[COLOR[nectar[nectar.length - 1].k]].flowers += 2 * inside.length;
    });
    ['red', 'blue'].forEach(function (s) { var p = me.points[s]; p.total = p.leave + p.autoPark + p.tipPoints + p.cell + p.flowers + p.bottom + p.garden + p.park; });
  },

  /* ---------- pictures for the replay ---------- */
  record: function (always) {
    if (this.full) return;
    var b = this.bot, e = this.est, m = function (v) { return Math.round(v * 1000); }, f = [this.tick, m(b.x), m(b.y), m(b.h), m(b.turret), (this.intake ? 1 : 0) + (this.shooting ? 2 : 0), m(e.x), m(e.y), m(e.h), m(this.hive.red.tilt / B.TILT), m(this.hive.blue.tilt / B.TILT)], me = this;
    this.balls.forEach(function (q) {
      var held = q.s === 'bot' || q.s === 'hand', x = held ? 0 : m(q.x), y = held ? 0 : m(q.y), z = held ? -1 : q.s === 'flower' ? m(FLOWER_FLOOR) + 60 * (1 + me.flowers.reduce(function (at, list) { var i = list.indexOf(q.id); return i >= 0 ? i : at; }, 0)) : m(q.z), key = x + '/' + y + '/' + z;
      if (me.last[q.id] !== key) { me.last[q.id] = key; f.push(q.id, x, y, z); }
    });
    var p = this.points, s = [p.red.total, p.blue.total, p.red.tips, p.blue.tips, this.load.map(function (id) { return me.balls[id].k; }).join('')], key = s.join('/');
    if (this.last.state !== key) { this.last.state = key; this.states.push([this.tick].concat(s)); }
    if (this.frames.length && this.frames[this.frames.length - 1][0] === this.tick) { if (f.length > 11 || always) this.frames[this.frames.length - 1] = this.frames[this.frames.length - 1].concat(f.slice(11)); } else this.frames.push(f);
    if (this.frames.length > LONGEST / TICK / EVERY) { this.result = {points: JSON.parse(JSON.stringify(this.points)), shots: this.shotCount()}; this.full = true; this.say('The recording is full after 10 minutes. You can go on driving.'); }
  },
  shotCount: function () { return [this.shots.filter(function (s) { return s.end === 'in'; }).length, this.shots.length]; },
  /* After a full recording, the result belongs to the recorded time. */
  match: function () { var r = this.result || {points: this.points, shots: this.shotCount()}; return {kind: 'kodi-pursuit-match', version: 1, setup: this.set, robot: this.cfg, points: r.points, shots: r.shots, hidden: this.hidden, balls: this.balls.map(function (b) { return b.k; }).join(''), frames: this.frames, states: this.states, marks: this.marks}; }
};

/* ---------- an Auto from the Auto builder ---------- */
function meaning(name) {
  var s = String(name).toLowerCase(), off = /\b(off|stop|opre\w*)\b/.test(s);
  if (/speed up|spin up|prepare|ready|preg/.test(s)) return 'ready';
  if (/shoot|launch|fire|score|trage|arunc|marcheaz/.test(s)) return off ? 'hold' : 'shoot';
  if (/reverse|eject|outtake|scoate/.test(s)) return off ? 'keep' : 'eject';
  if (/\bplace|\bpune/.test(s)) return 'place';
  if (/intake|collect|pick|colect|adun/.test(s)) return off ? 'off' : 'on';
  if (/flower|floare/.test(s)) return 'place';
  return '';
}
function Runner(game) { this.g = game; this.legs = A.plan(game.auto); this.n = -1; this.next(); }
Runner.prototype = {
  next: function () {
    var me = this, leg = this.legs[++this.n]; this.from = this.g.time; this.act = ''; this.follow = null; this.ejecting = this.ejecting || 0; if (!leg) return;
    if (leg.segs) this.follow = P.follow(leg, this.g.cfg.drive, function (e) { me.does(meaning(e.name)); });
    else { var q = this.g.auto.steps[leg.steps[0]]; if (q.type === 'action') { this.act = meaning(q.name); this.does(this.act); } }
  },
  does: function (what) { var g = this.g; if (what === 'on') g.intake = true; if (what === 'off') g.intake = false; if (what === 'shoot') this.shooting = true; if (what === 'hold') this.shooting = false; if (what === 'place') this.placing = true; if (what === 'eject') this.ejecting = g.time + 1; if (what === 'keep') this.ejecting = 0; },
  step: function () {
    var g = this.g, leg = this.legs[this.n], out = {meters: true, x: 0, y: 0, turn: 0};
    if (leg && !leg.segs && g.time - this.from >= leg.wait - 1e-9) { /* with 0 s the robot starts it and goes on */ if (leg.wait > 0) { if (this.act === 'shoot') this.shooting = false; if (this.act === 'eject') this.ejecting = 0; } this.next(); leg = this.legs[this.n]; }
    if (leg && leg.segs) {
      var b = g.bot, e = g.est, c = Math.cos(b.h), s = Math.sin(b.h), v = this.follow.update(e, {x: b.vx * c + b.vy * s, y: -b.vx * s + b.vy * c, w: b.w}, TICK); out.x = v.x; out.y = v.y; out.turn = v.w;
      if (this.follow.done) this.next();
      else if (g.time - this.from >= leg.limit - 1e-9) {
        if (g.auto.stuck === 'stop') { this.n = this.legs.length; this.follow = null; this.act = ''; this.shooting = this.placing = false; this.ejecting = 0; g.intake = false; out.x = out.y = out.turn = 0; g.news.push(['A drive took too long. The Auto ends here.']); } else this.next();
      }
    }
    if (!g.load.length) { this.shooting = false; this.ejecting = 0; }
    out.shoot = !!this.shooting; out.eject = this.act === 'eject' || this.ejecting > g.time; out.place = !!this.placing; this.placing = false; return out;
  }
};

/* ---------- reading a saved match ---------- */
function ints(a, least, most) { return Array.isArray(a) && a.length >= least && a.length <= most && a.every(function (v) { return typeof v === 'number' && isFinite(v) && Math.abs(v) < 1e6; }); }
/* Builds a new match from anything, or answers null. */
function openMatch(raw) {
  if (!raw || typeof raw !== 'object' || raw.kind !== 'kodi-pursuit-match' || raw.version !== 1 || typeof raw.balls !== 'string' || !/^[prb]{1,80}$/.test(raw.balls)) return null;
  var n = raw.balls.length, most = LONGEST / TICK / EVERY + 5, last = -1, zero = Game.prototype.none(), points = {};
  if (!Array.isArray(raw.frames) || raw.frames.length < 2 || raw.frames.length > most || !Array.isArray(raw.states) || !raw.states.length || raw.states.length > most || !Array.isArray(raw.marks) || raw.marks.length > 5000) return null;
  var ok = raw.frames.every(function (f) { if (!ints(f, 11, 11 + 8 * n) || (f.length - 11) % 4 || f[0] <= last || f[0] !== Math.floor(f[0])) return false; last = f[0]; for (var i = 11; i < f.length; i += 4) if (f[i] !== Math.floor(f[i]) || f[i] < 0 || f[i] >= n) return false; return true; });
  last = -1; ok = ok && raw.states.every(function (s) { if (!Array.isArray(s) || s.length !== 6 || !ints(s.slice(0, 5), 5, 5) || s[0] < last || typeof s[5] !== 'string' || !/^[prb]{0,4}$/.test(s[5])) return false; last = s[0]; return true; });
  ok = ok && raw.marks.every(function (m) { return Array.isArray(m) && m.length === 5 && ints([m[0], m[2], m[3], m[4]], 4, 4) && ['shot', 'in', 'miss', 'tip', 'fault', 'phase', 'corner', 'flower', 'place', 'nectar'].indexOf(m[1]) >= 0; });
  if (!ok) return null;
  ['red', 'blue'].forEach(function (s) { points[s] = {}; Object.keys(zero).forEach(function (k) { points[s][k] = num(raw.points && raw.points[s] && raw.points[s][k], 0, 9999, 0); }); });
  return {kind: raw.kind, version: 1, setup: setup(raw.setup), robot: robot(raw.robot), points: points, shots: ints(raw.shots, 2, 2) ? raw.shots.slice() : [0, 0], hidden: FAULTS.indexOf(raw.hidden) >= 0 ? raw.hidden : null, balls: raw.balls, frames: raw.frames.map(function (f) { return f.slice(); }), states: raw.states.map(function (s) { return s.slice(); }), marks: raw.marks.map(function (m) { return m.slice(); })};
}
/* Shows a recorded match at any time. */
function Tape(match) { this.m = match; this.i = -1; this.balls = []; this.from = match.frames[0][0]; this.to = match.frames[match.frames.length - 1][0]; this.reset(); }
Tape.prototype = {
  reset: function () { this.i = -1; this.balls = this.m.balls.split('').map(function (k) { return {k: k, x: 0, y: 0, z: -1}; }); },
  at: function (tick) {
    var F2 = this.m.frames, me = this; tick = clamp(tick, this.from, this.to);
    if (this.i >= 0 && F2[this.i][0] > tick) this.reset();
    while (this.i + 1 < F2.length && F2[this.i + 1][0] <= tick) { var f = F2[++this.i]; for (var k = 11; k < f.length; k += 4) { var b = this.balls[f[k]]; b.x = f[k + 1] / 1000; b.y = f[k + 2] / 1000; b.z = f[k + 3] < 0 ? -1 : f[k + 3] / 1000; } }
    var a = F2[this.i], n = F2[this.i + 1], p = n ? (tick - a[0]) / (n[0] - a[0]) : 0, balls = this.balls;
    function mix(j) { return (a[j] + (n ? p * (n[j] - a[j]) : 0)) / 1000; } function turn(j) { return wrap(a[j] / 1000 + (n ? p * wrap((n[j] - a[j]) / 1000) : 0)); }
    if (n && p > 0 && n.length > 11) { balls = balls.slice(); for (k = 11; k < n.length; k += 4) { b = me.balls[n[k]]; if (b.z >= 0 && n[k + 3] >= 0) balls[n[k]] = {k: b.k, x: b.x + p * (n[k + 1] / 1000 - b.x), y: b.y + p * (n[k + 2] / 1000 - b.y), z: b.z + p * (n[k + 3] / 1000 - b.z)}; } }
    var s = this.m.states[0]; for (k = 0; k < this.m.states.length && this.m.states[k][0] <= tick; k++) s = this.m.states[k];
    return {time: tick * TICK, robot: {x: mix(1), y: mix(2), h: turn(3), turret: turn(4)}, est: {x: mix(6), y: mix(7), h: turn(8)}, intake: !!(a[5] & 1), shooting: !!(a[5] & 2), tilt: {red: mix(9), blue: mix(10)}, balls: balls, red: s[1], blue: s[2], tips: [s[3], s[4]], load: s[5]};
  }
};
/* The part of a match at a time in seconds, and what is left of it. */
function phaseAt(mode, t) {
  if (mode === 'free') return ['free', t]; if (mode === 'teleop') return t < TELEOP ? ['teleop', TELEOP - t] : ['settle', 0];
  return t < AUTO ? ['auto', AUTO - t] : t < AUTO + PAUSE ? ['pause', AUTO + PAUSE - t] : t < AUTO + PAUSE + TELEOP ? ['teleop', AUTO + PAUSE + TELEOP - t] : ['settle', 0];
}
root.KodiGame = {Game: Game, Tape: Tape, TICK: TICK, MOST: MOST, FAULTS: FAULTS, robot: robot, canRun: canRun, openRobot: openRobot, setup: setup, openMatch: openMatch, phaseAt: phaseAt, meaning: meaning};
})(window);
