/* What an Auto is: reading files safely, turning steps into curves, and finding mistakes. */
(function (root) {
'use strict';
var P = root.KodiPath, wrap = P.wrap, clamp = P.clamp, RAD = Math.PI / 180;
var DRIVES = ['mecanum', 'x', 'h', 'tank', 'swerve'], FIELD = 3.5857, AUTO_SECONDS = 30, MOST_STEPS = 60, MOST_EVENTS = 8, MOST_SEGMENTS = 16;

/* The 2026-2027 field, seen from above with the audience at the bottom. Meters from the bottom left corner. */
var SEASON = {
  name: 'BIOBUZZ',
  zones: [
    {side: 'red', kind: 'Garden', box: [0, 0, .5887, .0508]}, {side: 'blue', kind: 'Garden', box: [2.997, 3.5349, 3.5857, 3.5857]},
    {side: 'red', kind: 'Loading Zone', box: [0, 2.4001, .2794, 2.9765]}, {side: 'blue', kind: 'Loading Zone', box: [3.3063, .6092, 3.5857, 1.1856]}
  ],
  flowers: [[.06464, 1.19869], [1.19869, 3.52108], [2.38703, .06464], [3.52108, 2.38703]], flowerRadius: .061,
  hive: [1.16475, 1.29815, 2.42095, 2.28755], foot: .0502, tape: .0508, hiveX: {red: 1.469, blue: 2.1167},
  raised: {red: -1, blue: 1}, areas: {red: [-1.3716, .5633, 0, 3.0225], blue: [3.5857, .5633, 4.9573, 3.0225]}
};
SEASON.solid = [[SEASON.hive[0], SEASON.hive[1], SEASON.hive[0] + SEASON.foot, SEASON.hive[3]], [SEASON.hive[2] - SEASON.foot, SEASON.hive[1], SEASON.hive[2], SEASON.hive[3]]];

/* ---------- reading ---------- */
/* While inspect() runs, "lost" counts everything that clean() leaves out or replaces. */
var lost = null;
function replaced(yes) { if (yes && lost) lost.values++; }
function need(v) { replaced(v === undefined); return v; }
function num(v, low, high, normal) { var ok = typeof v === 'number' && isFinite(v), n = ok ? clamp(v, low, high) : normal; replaced(v !== undefined && n !== v); return n; }
function words(v, normal, most) { var s = typeof v === 'string' ? v.replace(/[\u0000-\u001f\u007f\u2028\u2029]/g, ' ').trim().slice(0, most || 40) : normal; replaced(v !== undefined && s !== v); return s; }
function one(v, list) { var ok = list.indexOf(v) >= 0; replaced(v !== undefined && !ok); return ok ? v : list[0]; }
function yes(v) { replaced(v !== undefined && typeof v !== 'boolean'); return v === true; }
function some(list, good, most, kind) { var ok = list.filter(good); if (lost) { lost[kind] += list.length - ok.length; lost[kind === 'kinds' ? 'steps' : kind] += Math.max(0, ok.length - most); } return ok.slice(0, most); }
function angle(v, normal) { return num(v, -1e6, 1e6, null) === null ? normal : Math.round(wrap(v * RAD) / RAD * 100) / 100; }
/* Builds a new Auto from anything, so that a damaged or foreign file can never bring in something unexpected. */
function clean(raw) {
  if (!raw || typeof raw !== 'object' || raw.kind !== 'kodi-pursuit-auto' || raw.version !== 1 || !Array.isArray(raw.steps)) return null;
  var r = raw.robot || {}, s = raw.start || {};
  replaced(raw.robot !== undefined && (!raw.robot || typeof raw.robot !== 'object'));
  return fit({kind: 'kodi-pursuit-auto', version: 1, name: words(raw.name, 'My Auto') || 'My Auto', field: one(raw.field, ['season', 'empty']), stuck: one(raw.stuck, ['stop', 'go']),
    robot: {drive: one(r.drive, DRIVES), side: r.side === null || r.drive === 'x' || r.drive === 'tank' || r.drive === 'swerve' ? null : num(r.side, .2, 1, null), length: num(r.length, .15, .7, .43), width: num(r.width, .15, .7, .43), speed: num(r.speed, .1, 4, 1.3), accel: num(r.accel, .2, 10, 2), brake: num(r.brake, .2, 10, 2), turn: num(r.turn, 20, 700, 220), limit: num(r.limit, 1, 30, 5)},
    start: {x: num(need(s.x), 0, FIELD, .9), y: num(need(s.y), 0, FIELD, .3), h: angle(need(s.h), 90)},
    steps: some(raw.steps, function (q) { return q && ['drive', 'turn', 'wait', 'action'].indexOf(q.type) >= 0; }, MOST_STEPS, 'kinds').map(function (q) {
      if (q.type === 'turn') return {type: 'turn', h: angle(need(q.h), 0)};
      if (q.type === 'wait') return {type: 'wait', sec: num(need(q.sec), 0, 30, 1)};
      if (q.type === 'action') return {type: 'action', name: words(need(q.name), 'action'), sec: num(need(q.sec), 0, 30, 1)};
      replaced(q.events !== undefined && !Array.isArray(q.events));
      return {type: 'drive', x: num(need(q.x), 0, FIELD, 1), y: num(need(q.y), 0, FIELD, 1), curve: yes(q.curve), a0: angle(q.a0, 0), k0: num(q.k0, .1, 5, 1), a1: angle(q.a1, 0), k1: num(q.k1, .1, 5, 1),
        look: one(q.look, ['tangent', 'back', 'constant', 'linear', 'point']), h: angle(q.h, 0), px: num(q.px, 0, FIELD, FIELD / 2), py: num(q.py, 0, FIELD, FIELD / 2), through: yes(q.through), speed: q.speed === null ? null : num(q.speed, .1, 4, null),
        events: some(Array.isArray(q.events) ? q.events : [], function (e) { return e && typeof e === 'object'; }, MOST_EVENTS, 'events').map(function (e) { return {name: words(need(e.name), 'action'), before: num(need(e.before), 0, 6, .3)}; })};
    })});
}
/* A tank drive only looks along its path or backwards. Takes the one that is closer to what was drawn. */
function alongOnly(q) { return q.type !== 'drive' || q.look === 'tangent' || q.look === 'back'; }
function fit(auto) {
  if (auto.robot.drive === 'tank') auto.steps.forEach(function (q, i) {
    if (alongOnly(q)) return; var b = walk(auto)[i];
    q.look = Math.abs(wrap((b.end - (q.look === 'constant' ? b.out : b.into)) * RAD)) > Math.PI / 2 ? 'back' : 'tangent'; replaced(true);
  });
  return auto;
}
/* Reads a file and tells what does not fit: {auto, lost: list of [words, values], empty when everything fits}. */
function inspect(raw) {
  lost = {steps: 0, kinds: 0, events: 0, values: 0}; var auto, l = lost;
  try { auto = clean(raw); } finally { lost = null; }
  return {auto: auto, lost: !auto ? [] : [
    ['Steps left out, because an Auto has at most {1}: {0}', [l.steps, MOST_STEPS]], ['Steps left out, because this page does not know them: {0}', [l.kinds]],
    ['Actions on the way left out, because a drive has at most {1}: {0}', [l.events, MOST_EVENTS]], ['Values that were missing or not allowed and are replaced: {0}', [l.values]]
  ].filter(function (p) { return p[1][0] > 0; })};
}
function example(drive) {
  if (drive === 'tank') return clean({kind: 'kodi-pursuit-auto', version: 1, name: 'Example', field: 'season', robot: {drive: 'tank'}, start: {x: .9, y: .218, h: 90}, steps: [
    {type: 'drive', x: 1, y: .62, curve: true, a0: 90, a1: 70, look: 'tangent', events: [{name: 'speed up shooter', before: .3}]},
    {type: 'action', name: 'shoot', sec: 2.5},
    {type: 'turn', h: 125},
    {type: 'drive', x: .75, y: 2.1, curve: true, a0: 125, a1: 80, look: 'tangent', through: true, events: [{name: 'intake on', before: .1}]},
    {type: 'drive', x: 1.19, y: 3.2, curve: true, a0: 80, a1: 90, look: 'tangent', speed: .8},
    {type: 'wait', sec: 1.5},
    {type: 'drive', x: 1.1, y: 3, curve: true, a0: -90, a1: -120, look: 'back'},
    {type: 'action', name: 'shoot', sec: 2.5},
    {type: 'turn', h: 24},
    {type: 'drive', x: .32, y: 2.65, look: 'back', curve: false}
  ]});
  return clean({kind: 'kodi-pursuit-auto', version: 1, name: 'Example', field: 'season', robot: {drive: drive}, start: {x: .9, y: .218, h: 90}, steps: [
    {type: 'drive', x: 1.05, y: .62, curve: true, a0: 90, a1: 60, look: 'linear', h: 60, events: [{name: 'speed up shooter', before: .3}]},
    {type: 'action', name: 'shoot', sec: 2.5},
    {type: 'drive', x: .8, y: 2.6, curve: true, a0: 150, a1: 60, k0: 1.2, look: 'linear', h: 60, through: true, events: [{name: 'intake on', before: .1}]},
    {type: 'drive', x: 1.19, y: 3.23, curve: true, a0: 60, a1: 90, look: 'tangent', speed: .8},
    {type: 'wait', sec: 1.5},
    {type: 'drive', x: 1, y: 3, look: 'linear', h: -60, curve: false},
    {type: 'action', name: 'shoot', sec: 2.5},
    {type: 'drive', x: .32, y: 2.7, look: 'constant', curve: false}
  ]});
}
function empty(robot, field, stuck) { return clean({kind: 'kodi-pursuit-auto', version: 1, name: 'My Auto', field: field, stuck: stuck, robot: robot, steps: []}); }

/* ---------- shape ---------- */
/* Where each step begins: position and heading. */
function walk(auto) {
  var x = auto.start.x, y = auto.start.y, h = auto.start.h, out = [];
  auto.steps.forEach(function (q) {
    var b = {x: x, y: y, h: h};
    if (q.type === 'turn') h = q.h;
    if (q.type === 'drive') {
      b.chord = Math.hypot(q.x - x, q.y - y); b.dir = b.chord > 1e-6 ? Math.atan2(q.y - y, q.x - x) / RAD : h;
      b.out = q.curve ? q.a0 : b.dir; b.into = q.curve ? q.a1 : b.dir;
      x = q.x; y = q.y;
      if (q.look === 'tangent') h = b.into;
      if (q.look === 'back') h = angle(angle(b.into) + 180);
      if (q.look === 'linear') h = q.h;
      if (q.look === 'point') h = Math.hypot(q.px - x, q.py - y) > .01 ? Math.atan2(q.py - y, q.px - x) / RAD : b.into;
      b.end = h;
    }
    out.push(b);
  });
  return out;
}
/* Only two drives with at least one curve between them can be driven through without a corner. */
function canPass(auto, i) { var a = auto.steps[i], b = auto.steps[i + 1]; return !!(a && b && a.type === 'drive' && b.type === 'drive' && (a.curve || b.curve) && (auto.robot.drive !== 'tank' || a.look === b.look)); }
function passes(auto, i) { return canPass(auto, i) && auto.steps[i].through; }
/* Keeps the direction the same on both sides of a point that is driven through. "led" is the step whose handle was just moved. */
function tidy(auto, led) {
  auto.steps.forEach(function (q, i) {
    if (!passes(auto, i)) return;
    var b = auto.steps[i + 1], at = walk(auto);
    if (!b.curve) q.a1 = angle(at[i + 1].dir); else if (!q.curve) b.a0 = angle(at[i].dir); else if (led === i + 1) q.a1 = b.a0; else b.a0 = q.a1;
  });
  return auto;
}
function curveOf(q, b, plain) {
  var a = [b.x, b.y], z = [q.x, q.y];
  if (!q.curve) return P.line(a, z);
  var u = b.chord * (plain ? 1 : q.k0), w = b.chord * (plain ? 1 : q.k1), s = q.a0 * RAD, e = q.a1 * RAD;
  return P.smooth(a, [u * Math.cos(s), u * Math.sin(s)], z, [w * Math.cos(e), w * Math.sin(e)]);
}
function limitsOf(auto, q) { var r = auto.robot; return P.limits({vMax: Math.min(r.speed, q && q.speed || r.speed), accel: r.accel, decel: r.brake, lateral: r.accel, omega: r.turn * RAD}); }
/* Groups the steps into legs. A leg is everything between two stops. */
function plan(auto) {
  var at = walk(auto), legs = [], open = null;
  auto.steps.forEach(function (q, i) {
    var b = at[i];
    if (q.type === 'wait' || q.type === 'action') { legs.push({wait: q.sec, steps: [i]}); return; }
    if (q.type === 'turn') { legs.push({turn: true, steps: [i], limit: auto.robot.limit, segs: [{curve: P.line([b.x, b.y], [b.x, b.y]), look: 'linear', from: b.h * RAD, to: wrap(q.h * RAD), endV: 0, limits: limitsOf(auto)}]}); return; }
    var go = passes(auto, i), L = limitsOf(auto, q);
    var seg = {curve: curveOf(q, b), look: q.look, from: wrap(b.h * RAD), to: wrap((q.look === 'linear' ? q.h : b.h) * RAD), point: [q.px, q.py], limits: L, endV: go ? Math.min(L.vMax, limitsOf(auto, auto.steps[i + 1]).vMax) : 0, events: q.events.map(function (e) { return {before: e.before, name: e.name, step: i}; })};
    if (!open) { open = {segs: [], steps: [], limit: auto.robot.limit}; legs.push(open); }
    open.segs.push(seg); open.steps.push(i);
    if (!go) open = null;
  });
  return legs;
}
function run(auto) {
  var legs = plan(auto), sim = P.simulate({x: auto.start.x, y: auto.start.y, h: wrap(auto.start.h * RAD)}, legs, 90, auto.stuck === 'stop', auto.robot);
  sim.legs = legs;
  sim.times = legs.map(function (l, i) { return sim.times[i] || [sim.total, sim.total]; });
  /* time of every single step, also inside a leg that is driven through */
  sim.steps = auto.steps.map(function () { return null; });
  legs.forEach(function (l, n) { l.steps.forEach(function (i, k) { sim.steps[i] = [sim.times[n][k ? 1 : 0], sim.times[n][1]]; }); });
  sim.frames.forEach(function (f) { var l = legs[f[5]]; if (l && f[6] > 0) { var i = l.steps[f[6]]; if (f[0] < sim.steps[i][0]) { sim.steps[i][0] = f[0]; sim.steps[l.steps[f[6] - 1]][1] = f[0]; } } });
  return sim;
}

/* ---------- mistakes ---------- */
function corners(x, y, h, L, W) { var c = Math.cos(h), s = Math.sin(h); return [[L, W], [L, -W], [-L, -W], [-L, W]].map(function (p) { return [x + (p[0] * c - p[1] * s) / 2, y + (p[0] * s + p[1] * c) / 2]; }); }
function apart(q, box, x, y, h, L, W) {
  var lowX = Infinity, lowY = Infinity, topX = -Infinity, topY = -Infinity;
  q.forEach(function (p) { lowX = Math.min(lowX, p[0]); topX = Math.max(topX, p[0]); lowY = Math.min(lowY, p[1]); topY = Math.max(topY, p[1]); });
  if (topX <= box[0] || lowX >= box[2] || topY <= box[1] || lowY >= box[3]) return true;
  var c = Math.cos(h), s = Math.sin(h), a = [], b = [];
  [[box[0], box[1]], [box[2], box[1]], [box[2], box[3]], [box[0], box[3]]].forEach(function (p) { var u = p[0] - x, v = p[1] - y; a.push(u * c + v * s); b.push(-u * s + v * c); });
  return Math.min.apply(null, a) >= L / 2 || Math.max.apply(null, a) <= -L / 2 || Math.min.apply(null, b) >= W / 2 || Math.max.apply(null, b) <= -W / 2;
}
/* How deep a Flower is inside the robot, in meters. */
function inFlower(f, x, y, h, L, W) {
  var c = Math.cos(h), s = Math.sin(h), u = Math.abs((f[0] - x) * c + (f[1] - y) * s) - L / 2, v = Math.abs(-(f[0] - x) * s + (f[1] - y) * c) - W / 2;
  return SEASON.flowerRadius - (u <= 0 && v <= 0 ? Math.max(u, v) : Math.hypot(Math.max(0, u), Math.max(0, v)));
}
/* Each problem is [step or -1, words, values for {0}, {1}]. */
function check(auto, sim) {
  var out = [], at = walk(auto), r = auto.robot, wall = {}, hive = {}, flower = {};
  function say(i, text, values) { out.push({step: i, text: text, values: values || []}); }
  if (sim.cut) say(-1, 'The Auto takes longer than 90 s. The rest is not simulated.');
  else if (sim.total > AUTO_SECONDS + 1e-6) say(-1, 'The Auto takes {0} s. Only {1} s are allowed.', [sim.total.toFixed(1), AUTO_SECONDS]);
  sim.frames.forEach(function (f, n) {
    if (n % 3 && n < sim.frames.length - 1) return;
    var leg = sim.legs[f[5]], i = n === 0 || !leg ? -1 : leg.steps[Math.min(f[6], leg.steps.length - 1)], q = corners(f[1], f[2], f[3], r.length, r.width);
    if (!wall[i] && q.some(function (p) { return Math.min(p[0], p[1]) < -.005 || Math.max(p[0], p[1]) > FIELD + .005; })) { wall[i] = true; say(i, 'The robot hits the wall.'); }
    if (auto.field === 'season' && !hive[i] && SEASON.solid.some(function (b) { return !apart(q, b, f[1], f[2], f[3], r.length, r.width); })) { hive[i] = true; say(i, 'The robot hits a foot of the Hive.'); }
    /* touching a Flower to collect from it is fine */
    if (auto.field === 'season' && !flower[i] && SEASON.flowers.some(function (o) { return inFlower(o, f[1], f[2], f[3], r.length, r.width) > .01; })) { flower[i] = true; say(i, 'The robot hits a Flower.'); }
  });
  if (r.drive === 'tank') sim.legs.forEach(function (l, n) {
    if (!l.segs || l.turn || sim.late.indexOf(n) >= 0) return; var f = null, end = l.segs[l.segs.length - 1].curve.at(1);
    for (var k = sim.frames.length - 1; k >= 0 && !f; k--) if (sim.frames[k][5] === n) f = sim.frames[k];
    var off = f ? Math.hypot(f[1] - end[0], f[2] - end[1]) : 0; if (off > .06) say(l.steps[l.steps.length - 1], 'The robot stops {0} cm beside the end point, because a tank drive cannot move sideways.', [Math.round(off * 100)]);
  });
  sim.late.forEach(function (n) { say(sim.legs[n].steps[0], auto.stuck === 'stop' ? 'The robot does not arrive within {0} s. The Auto ends here.' : 'The robot does not arrive within {0} s and goes on with the next step.', [r.limit]); });
  auto.steps.forEach(function (q, i) {
    var b = at[i];
    if (q.type === 'turn' && Math.abs(Math.abs(wrap((q.h - b.h) * RAD)) - Math.PI) < .02 || q.type === 'drive' && q.look === 'linear' && Math.abs(Math.abs(wrap((q.h - b.h) * RAD)) - Math.PI) < .02) say(i, 'Half a turn can go left or right. Use 175° instead of 180° to choose the side.');
    if (q.type !== 'drive') return;
    if (b.chord < .02) say(i, 'This drive has no length. Move its end point.');
    var first = i === 0 || !passes(auto, i - 1), away = q.look === 'tangent' ? b.out : q.look === 'back' ? b.out + 180 : q.look === 'point' ? Math.atan2(q.py - b.y, q.px - b.x) / RAD : b.h;
    if (first && b.chord >= .02 && Math.abs(wrap((away - b.h) * RAD)) > 25 * RAD) say(i, 'The robot starts this drive turned {0}° away. Add a Turn before it.', [Math.round(Math.abs(wrap((away - b.h) * RAD)) / RAD)]);
    q.events.forEach(function (e) { if (!e.name) say(i, 'An action on the way has no name.'); });
  });
  auto.steps.forEach(function (q, i) { if (q.type === 'action' && !q.name) say(i, 'This action has no name.'); });
  sim.legs.forEach(function (l) { if (l.segs && l.segs.length > MOST_SEGMENTS) say(l.steps[MOST_SEGMENTS], 'More than {0} drives without a stop. Let the robot stop once in between.', [MOST_SEGMENTS]); });
  return out.sort(function (a, b) { return a.step - b.step; });
}
/* How far Road Runner's own curve is from the drawn one. */
function strayed(q, b) {
  if (!q.curve || Math.abs(q.k0 - 1) < .005 && Math.abs(q.k1 - 1) < .005) return 0;
  var a = curveOf(q, b), z = curveOf(q, b, true), far = 0, points = [];
  for (var i = 0; i <= 160; i++) points.push(a.at(i / 160));
  for (i = 0; i <= 40; i++) { var p = z.at(i / 40), near = Infinity; points.forEach(function (o) { near = Math.min(near, Math.hypot(o[0] - p[0], o[1] - p[1])); }); far = Math.max(far, near); }
  return far;
}
/* The same Auto for the other alliance. */
function mirror(auto, how) {
  var half = how === 'rotate';
  function near(v) { return Math.round(v * 1e6) / 1e6; } function X(x) { return near(FIELD - x); } function Y(y) { return half ? near(FIELD - y) : y; } function H(h) { return angle(half ? h + 180 : 180 - h); }
  auto.start = {x: X(auto.start.x), y: Y(auto.start.y), h: H(auto.start.h)};
  auto.steps.forEach(function (q) { if (q.type === 'turn') q.h = H(q.h); if (q.type === 'drive') { q.x = X(q.x); q.y = Y(q.y); q.a0 = H(q.a0); q.a1 = H(q.a1); q.h = H(q.h); q.px = X(q.px); q.py = Y(q.py); } });
  return auto;
}
root.KodiAuto = {DRIVES: DRIVES, alongOnly: alongOnly, inspect: inspect, FIELD: FIELD, SEASON: SEASON, AUTO_SECONDS: AUTO_SECONDS, MOST_STEPS: MOST_STEPS, MOST_EVENTS: MOST_EVENTS, RAD: RAD, clean: clean, example: example, empty: empty, angle: angle, walk: walk, canPass: canPass, passes: passes, tidy: tidy, curveOf: curveOf, plan: plan, run: run, check: check, strayed: strayed, mirror: mirror, corners: corners};
})(window);
