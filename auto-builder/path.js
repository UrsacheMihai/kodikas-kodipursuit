/* Curves, the path follower and a simple robot. Meters, seconds and radians everywhere.
   The follower is a copy of PursuitFollower.java. Change both together. */
(function (root) {
'use strict';
var EPS = 1e-9, PI = Math.PI;
function clamp(v, a, b) { return v < a ? a : v > b ? b : v; }
/* Into (-180°, 180°], as in MathUtil.wrapAngleRad. */
function wrap(a) { var n = a / (2 * PI), r = a - 2 * PI * Math.round(n); return r <= -PI && a > 0 ? PI : r; }

/* ---------- curves ---------- */
function Curve(points) {
  var p = this.p = points, n = this.n = points.length - 1;
  this.d1 = []; this.d2 = [];
  for (var i = 0; i < n; i++) this.d1.push([n * (p[i + 1][0] - p[i][0]), n * (p[i + 1][1] - p[i][1])]);
  for (i = 0; i < n - 1; i++) this.d2.push([(n - 1) * (this.d1[i + 1][0] - this.d1[i][0]), (n - 1) * (this.d1[i + 1][1] - this.d1[i][1])]);
}
function bezier(p, t) {
  var u = 1 - t, n = p.length - 1, x = 0, y = 0, b, i;
  if (n === 5) { b = [u * u * u * u * u, 5 * u * u * u * u * t, 10 * u * u * u * t * t, 10 * u * u * t * t * t, 5 * u * t * t * t * t, t * t * t * t * t]; }
  else if (n === 4) b = [u * u * u * u, 4 * u * u * u * t, 6 * u * u * t * t, 4 * u * t * t * t, t * t * t * t];
  else if (n === 3) b = [u * u * u, 3 * u * u * t, 3 * u * t * t, t * t * t];
  else if (n === 2) b = [u * u, 2 * u * t, t * t];
  else b = [u, t];
  for (i = 0; i <= n; i++) { x += b[i] * p[i][0]; y += b[i] * p[i][1]; }
  return [x, y];
}
Curve.prototype.at = function (t) { return bezier(this.p, t); };
Curve.prototype.slope = function (t) { return bezier(this.d1, t); };
Curve.prototype.bend = function (t) { return bezier(this.d2, t); };
Curve.prototype.curvature = function (t) {
  var d = this.slope(t), e = this.bend(t), q = d[0] * d[0] + d[1] * d[1], m = q * Math.sqrt(q);
  return m <= EPS ? 0 : (d[0] * e[1] - d[1] * e[0]) / m;
};
Curve.prototype.tangent = function (t) {
  var d = this.slope(t);
  if (d[0] * d[0] + d[1] * d[1] <= EPS * EPS) {
    d = this.bend(t);
    if (t >= 1 - 1e-6) d = [-d[0], -d[1]];
    if (d[0] * d[0] + d[1] * d[1] <= EPS * EPS) d = this.slope(clamp(t < .5 ? t + 1e-4 : t - 1e-4, 0, 1));
  }
  var m = Math.sqrt(d[0] * d[0] + d[1] * d[1]);
  return m > EPS ? [d[0] / m, d[1] / m] : [0, 0];
};
function line(a, b) { var x = b[0] - a[0], y = b[1] - a[1]; return new Curve([a, [a[0] + x / 3, a[1] + y / 3], [a[0] + 2 * x / 3, a[1] + 2 * y / 3], b]); }
/* The same curve as hermiteQuinticTo(end, startDirection, endDirection). */
function smooth(a, va, b, vb) {
  var p1 = [a[0] + va[0] / 5, a[1] + va[1] / 5], p4 = [b[0] - vb[0] / 5, b[1] - vb[1] / 5];
  return new Curve([a, p1, [2 * p1[0] - a[0], 2 * p1[1] - a[1]], [2 * p4[0] - b[0], 2 * p4[1] - b[1]], p4, b]);
}

/* ---------- length table, as in ArcLengthTable.java ---------- */
var NODES = [.960289856497536232, .796666477413626740, .525532409916328986, .183434642495649805], WEIGHTS = [.101228536290376259, .222381034453374471, .313706645877887287, .362683783378361983], N = 128;
function Table(curve) {
  this.c = curve; this.s = [0]; this.k = [curve.curvature(0)]; this.xy = [curve.at(0)];
  for (var i = 1; i <= N; i++) {
    var a = (i - 1) / N, half = .5 / N, mid = a + half, sum = 0;
    for (var j = 0; j < 4; j++) for (var g = -1; g < 2; g += 2) { var d = curve.slope(mid + g * half * NODES[j]); sum += WEIGHTS[j] * Math.sqrt(d[0] * d[0] + d[1] * d[1]); }
    this.s.push(this.s[i - 1] + half * sum); this.k.push(curve.curvature(i / N)); this.xy.push(curve.at(i / N));
  }
  this.length = this.s[N];
}
Table.prototype.sAt = function (t) {
  if (t <= 0) return 0; if (t >= 1) return this.length;
  var f = t * N, i = Math.min(N - 1, Math.floor(f)); return this.s[i] + (f - i) * (this.s[i + 1] - this.s[i]);
};
function gap(p, x, y) { var a = p[0] - x, b = p[1] - y; return a * a + b * b; }
Table.prototype.project = function (x, y, last) {
  var c = this.c, xy = this.xy, from = 0, to = N, local = false, i, d;
  var lo = Math.max(0, Math.floor(Math.max(0, last - .18) * N)), hi = Math.min(N, Math.ceil(Math.min(1, last + .24) * N)), near = Infinity;
  for (i = lo; i <= hi; i++) { d = gap(xy[i], x, y); if (d < near) near = d; }
  if (near <= .36) { from = lo; to = hi; local = true; }
  var i1 = from, d1 = Infinity, i2 = -1, d2 = Infinity;
  for (i = from; i <= to; i++) { d = gap(xy[i], x, y); if (d < d1) { d1 = d; i1 = i; } }
  for (i = from; i <= to; i++) { if (Math.abs(i - i1) <= 3) continue; d = gap(xy[i], x, y); if (d < d2) { d2 = d; i2 = i; } }
  var best = this.refine(x, y, i1 / N), bestD = gap(c.at(best), x, y), t;
  if (i2 >= 0) { t = this.refine(x, y, i2 / N); d = gap(c.at(t), x, y); if (d < bestD) { bestD = d; best = t; } }
  t = this.refine(x, y, last); d = gap(c.at(t), x, y); if (d < bestD) { bestD = d; best = t; }
  if (!local || from === 0) { d = gap(xy[0], x, y); if (d < bestD) { bestD = d; best = 0; } }
  if (!local || to === N) { d = gap(xy[N], x, y); if (d < bestD) best = 1; }
  return best;
};
Table.prototype.refine = function (x, y, seed) {
  var c = this.c, t = clamp(seed, 0, 1), odd = false;
  for (var i = 0; i < 3; i++) {
    var p = c.at(t), d = c.slope(t), e = c.bend(t), rx = p[0] - x, ry = p[1] - y, now = rx * rx + ry * ry, grad = rx * d[0] + ry * d[1], q = d[0] * d[0] + d[1] * d[1];
    if (q <= 1e-2) odd = true;
    if (q <= 1e-8) { t = this.golden(x, y, t, now); odd = false; break; }
    if (Math.abs(grad) <= 1e-12) break;
    var hess = q + rx * e[0] + ry * e[1];
    if (hess <= .1 * q) odd = true;
    var step = -grad / Math.max(hess > 1e-4 * q ? hess : q, EPS), a = 1, ok = false, next = t;
    for (var l = 0; l < 4; l++) { var u = clamp(t + a * step, 0, 1); if (gap(c.at(u), x, y) <= now + 1e-14) { next = u; ok = true; break; } a *= .5; }
    if (!ok) odd = true;
    t = next;
  }
  return odd ? this.golden(x, y, t, gap(c.at(t), x, y)) : t;
};
Table.prototype.golden = function (x, y, mid, now) {
  var phi = .6180339887498949, a = Math.max(0, mid - 1.5 / N), b = Math.min(1, mid + 1.5 / N), c = b - phi * (b - a), d = a + phi * (b - a), C = this.c, fc = gap(C.at(c), x, y), fd = gap(C.at(d), x, y);
  for (var i = 0; i < 28; i++) {
    if (fc < fd) { b = d; d = c; fd = fc; c = b - phi * (b - a); fc = gap(C.at(c), x, y); } else { a = c; c = d; fc = fd; d = a + phi * (b - a); fd = gap(C.at(d), x, y); }
  }
  var m = .5 * (a + b); return gap(C.at(m), x, y) < now ? m : mid;
};

/* ---------- limits, as in PathConstraints.java ---------- */
function limits(more) {
  var c = {vMax: 1.85, accel: 2.65, decel: 2.85, lateral: 2.4, omega: 5.2, kGvf: 2.5, kCent: .28, kPH: 4.2, kDH: .22, tol: .032, tolH: .0384, settleV: .08, minV: .1, minTurn: .38, breakaway: .12, capture: .16,
    pX: 4.45, pY: 4, iPos: 1.8, dX: .77, dY: .7, pH: 5.2, iH: 2.5, dH: .55, winPos: .1, winH: 8 * PI / 180, maxIPos: .22, maxIH: .65, dwell: .065};
  for (var k in more) c[k] = more[k];
  return c;
}
/* A robot that looks along the path has to turn with every bend. A fifth of its turning speed stays free for corrections. */
function bendSpeed(seg, bend) {
  var L = seg.limits, k = Math.max(Math.abs(bend), 1e-5), v = Math.max(L.lateral, 1e-3) / k;
  if (seg.look !== 'tangent' && seg.look !== 'back') return v;
  var turning = .8 * Math.max(L.omega, 1e-3) / k; return Math.min(v, turning * turning);
}
function targetSpeed(seg, t, endV) {
  var L = seg.limits, T = seg.table, decel = Math.max(L.decel, 1e-3), s = T.sAt(t), left = Math.max(0, T.length - s), end = Math.max(0, endV === undefined ? seg.endV : endV);
  var v = Math.min(L.vMax, Math.min(Math.sqrt(end * end + 2 * decel * left), Math.sqrt(bendSpeed(seg, seg.curve.curvature(t)))));
  for (var i = Math.max(0, Math.floor(t * N)); i <= N; i++) {
    if (T.s[i] < s) continue;
    var a = Math.sqrt(bendSpeed(seg, T.k[i]) + 2 * decel * (T.s[i] - s)); if (a < v) v = a;
  }
  return Math.max(0, v);
}
/* A segment: {curve, look: 'tangent'|'back'|'constant'|'linear'|'point', from, to, point, endV, limits, events: [{before, id}]} */
function prepare(segs) {
  segs.forEach(function (s) { s.table = s.table || new Table(s.curve); });
  for (var i = segs.length - 2; i >= 0; i--) if (segs[i].endV > 0) segs[i].endV = Math.min(segs[i].endV, targetSpeed(segs[i + 1], 0));
  return segs;
}

/* ---------- PursuitFollower.java ---------- */
function Follower(segs, fire) { this.segs = prepare(segs); this.fire = fire || function () {}; this.i = 0; this.t = 0; this.cmd = 0; this.done = !segs.length; this.fired = {}; this.reset(); }
Follower.prototype.reset = function () { this.hold = this.ix = this.iy = this.ih = this.dwell = this.refD = this.refV = this.refA = 0; this.profile = this.captured = this.full = false; };
Follower.prototype.events = function (left) { var me = this, i = this.i; (this.segs[i].events || []).forEach(function (e, n) { var key = i + '/' + n; if (!me.fired[key] && left <= Math.max(0, e.before)) { me.fired[key] = true; me.fire(e); } }); };
function build(sum, err, window, dead, max, dt) {
  if (window <= 0 || max <= 0 || Math.abs(err) > window || sum * err < 0) return 0;
  return clamp(Math.abs(err) <= dead || dt <= 0 ? sum : sum + err * dt, -max, max);
}
/* pose {x, y, h}, speed {x, y, w} seen from the robot. Returns the wanted speed seen from the robot. */
Follower.prototype.update = function (pose, v, dt) {
  var stop = {x: 0, y: 0, w: 0};
  if (this.done || !isFinite(pose.x + pose.y + pose.h)) return stop;
  dt = dt > 0 && isFinite(dt) ? dt : 0;
  var seg = this.segs[this.i], c = seg.curve, T = seg.table, L = seg.limits;
  this.t = T.project(pose.x, pose.y, this.t);
  var s = T.sAt(this.t), left = Math.max(0, T.length - s);
  this.events(left);
  var through = seg.endV > EPS;
  if (through && (this.t >= .99 || left <= .085)) {
    this.events(0);
    if (this.i + 1 < this.segs.length) {
      this.i++; this.reset(); seg = this.segs[this.i]; c = seg.curve; T = seg.table; L = seg.limits;
      this.t = T.project(pose.x, pose.y, 0); s = T.sAt(this.t); left = Math.max(0, T.length - s); this.events(left); through = seg.endV > EPS;
    } else { this.done = true; return stop; }
  }
  var t = this.t, near = c.at(t), tan = c.tangent(t), nor = [-tan[1], tan[0]], off = (pose.x - near[0]) * nor[0] + (pose.y - near[1]) * nor[1];
  var e = L.kGvf * off, inv = 1 / Math.sqrt(1 + e * e), gx = (tan[0] - e * nor[0]) * inv, gy = (tan[1] - e * nor[1]) * inv;
  this.off = off;
  var target = targetSpeed(seg, t), speed = Math.sqrt(v.x * v.x + v.y * v.y);
  if (!through) { var dec = Math.max(L.decel, 1e-3), tau = dec * .112; target = Math.min(target, Math.max(0, Math.sqrt(tau * tau + 2 * dec * left) - tau)); }
  if (dt > 0) { var seed = Math.max(Math.min(this.cmd, speed + .55), .2); this.cmd = target > seed + L.accel * dt ? seed + L.accel * dt : target; } else this.cmd = target;
  var end = c.at(1), ex = end[0] - pose.x, ey = end[1] - pose.y, dist = Math.sqrt(ex * ex + ey * ey), kappa = c.curvature(t), cap = Math.max(L.tol, L.capture);
  /* past the end, right beside it and on a path without length, only the end point shows the way */
  var last = c.tangent(1), only = left <= L.tol || t >= .99 && ex * last[0] + ey * last[1] < 0;
  if (!through) { if (only || (t >= .94 || left <= cap) && dist <= cap) this.captured = true; else if (this.captured && dist > 2.5 * cap) this.reset(); } else if (this.captured) this.reset();
  var inside = !through && this.captured, braking = false, over = 0, weight = 0, before = target;
  var forth = (v.x * Math.cos(pose.h) - v.y * Math.sin(pose.h)) * tan[0] + (v.x * Math.sin(pose.h) + v.y * Math.cos(pose.h)) * tan[1];
  if (!through && !this.full && left < .85 && forth >= 0 && speed > target + .02) { over = speed - (target + .02); weight = clamp((.85 - left) / .45, .25, 1); this.cmd = Math.max(0, target - 2.25 * weight * over); braking = true; }
  var floor = Math.min(Math.max(0, L.minV), L.vMax);
  if (!inside && !braking && dist > L.tol && this.cmd < floor) this.cmd = floor;
  var big = .55 * Math.max(this.cmd, .25), cent = clamp(.68 * L.kCent * this.cmd * this.cmd * kappa, -big, big);
  var ch = Math.cos(pose.h), sh = Math.sin(pose.h), vn = (v.x * ch - v.y * sh) * nor[0] + (v.x * sh + v.y * ch) * nor[1];
  var gt = gx * tan[0] + gy * tan[1], gn = gx * nor[0] + gy * nor[1], vt, vnGo, vN, most;
  if (braking) { vt = Math.max(-.55, target * gt - 2.25 * weight * over); vnGo = Math.max(before, Math.min(L.vMax, 1.15)) * gn; vN = vnGo + cent - .65 * (vn - vnGo); most = Math.min(Math.max(before, .7), L.vMax); }
  else { vt = this.cmd * gt; vnGo = (!through && dist > cap ? Math.max(this.cmd, Math.min(L.vMax, .85)) : this.cmd) * gn; vN = vnGo + cent - .55 * (vn - vnGo); most = this.cmd; }
  var rx = vt * tan[0] + vN * nor[0], ry = vt * tan[1] + vN * nor[1], mag = Math.sqrt(rx * rx + ry * ry);
  if (mag > most && mag > EPS) { rx *= most / mag; ry *= most / mag; }
  var share = T.length > EPS ? s / T.length : 1;
  if (inside) share += clamp((cap - Math.max(dist, L.tol)) / Math.max(1e-3, cap - L.tol), 0, 1) * (1 - share);
  /* heading, as in HeadingController.java */
  var want, ff = 0;
  if (seg.look === 'tangent') { want = Math.atan2(tan[1], tan[0]); ff = this.cmd * kappa; }
  else if (seg.look === 'back') { want = Math.atan2(-tan[1], -tan[0]); ff = this.cmd * kappa; }
  else if (seg.look === 'linear') { var turn = wrap(seg.to - seg.from); want = wrap(seg.from + clamp(share, 0, 1) * turn); if (T.length > 1e-3) ff = this.cmd / T.length * turn; }
  else if (seg.look === 'point') { var px = seg.point[0] - pose.x, py = seg.point[1] - pose.y, pd = px * px + py * py; if (pd > 1e-4) { want = Math.atan2(py, px); ff = (px * -ry - py * -rx) / pd; } else want = pose.h; }
  else want = seg.to;
  var eh = wrap(want - pose.h), w = L.kPH * eh + ff - L.kDH * (v.w - ff);
  if (Math.abs(eh) > L.tolH && L.minTurn > 0 && L.breakaway > 0 && Math.abs(v.w) < L.breakaway && Math.abs(ff) < .05) {
    var least = (1 - Math.abs(v.w) / L.breakaway) * L.minTurn; if (w * eh >= 0 && Math.abs(w) < least) w = eh < 0 ? -least : least;
  }
  w = clamp(w, -L.omega, L.omega);
  var bx = rx * ch + ry * sh, by = -rx * sh + ry * ch;
  if (!inside) { this.reset(); return {x: bx, y: by, w: w}; }
  /* the last centimeters */
  if (!only || dist <= cap) this.hold += dt;
  var fullAt = .94 * cap; if (dist <= fullAt || t >= .99 || only) this.full = true;
  var beta = 1; if (!this.full) { var q = clamp((cap - dist) / Math.max(1e-6, cap - fullAt), 0, 1); beta = q * q * (3 - 2 * q); }
  var goal;
  if (seg.look === 'tangent') goal = Math.atan2(last[1], last[0]);
  else if (seg.look === 'back') goal = Math.atan2(-last[1], -last[0]);
  else if (seg.look === 'point') { px = seg.point[0] - pose.x; py = seg.point[1] - pose.y; goal = px * px + py * py > 1e-4 ? Math.atan2(py, px) : pose.h; }
  else goal = seg.to;
  var xB = ex * ch + ey * sh, yB = -ex * sh + ey * ch, hB = wrap(goal - pose.h);
  var mp = L.iPos > 1e-9 ? Math.max(0, L.maxIPos) / L.iPos : 0, mh = L.iH > 1e-9 ? Math.max(0, L.maxIH) / L.iH : 0;
  this.ix = build(this.ix, xB, L.winPos, .25 * L.tol, mp, dt); this.iy = build(this.iy, yB, L.winPos, .25 * L.tol, mp, dt); this.ih = build(this.ih, hB, L.winH, .25 * L.tolH, mh, dt);
  var aT = Math.max(L.decel, 1e-3), ax = last[0] * ch + last[1] * sh, ay = -last[0] * sh + last[1] * ch, along = xB * ax + yB * ay, vAlong = v.x * ax + v.y * ay;
  if (!this.profile) {
    if (this.full) {
      this.profile = true; this.refD = Math.max(0, along); this.refV = Math.max(0, vAlong); this.refA = 0;
      var room = Math.max(.02, this.refD - .004 * this.refV);
      if (this.refV > .45 && this.refD > .04) { var need = this.refV * this.refV / (2 * room); if (need >= .45 * aT) this.refA = clamp(need, .45 * aT, .96 * aT); }
    }
  } else if (this.refA > 0 && dt > 0) {
    if (along <= 0 || this.refV <= 0) this.refV = this.refD = this.refA = 0;
    else { var was = this.refV; this.refV = Math.max(0, was - this.refA * dt); this.refD = Math.max(0, this.refD - .5 * (was + this.refV) * dt); if (this.refV <= 0 || this.refD <= 0) this.refV = this.refD = this.refA = 0; }
  }
  var f = 0, rX = 0, rY = 0, rVx = 0, rVy = 0;
  if (this.refA > 0 && this.refV > 0) {
    var soon = Math.max(0, this.refV - this.refA * .03), lead = soon > 0 ? this.refA * .158 * clamp(soon / .09, 0, 1) : 0;
    f = Math.max(-.45, soon - lead); rX = this.refD * ax; rY = this.refD * ay; rVx = this.refV * ax; rVy = this.refV * ay;
  }
  var ox = f * ax + L.pX * (xB - rX) + L.iPos * this.ix - L.dX * (v.x - rVx), oy = f * ay + L.pY * (yB - rY) + L.iPos * this.iy - L.dY * (v.y - rVy), ow = L.pH * hB + L.iH * this.ih - L.dH * v.w;
  var cv = Math.abs(kappa) > 1e-5 ? Math.sqrt(Math.max(L.lateral, 1e-3) / Math.abs(kappa)) : L.vMax, top = Math.min(L.vMax, Math.max(1.4, cv)), m = Math.sqrt(ox * ox + oy * oy);
  if (m > top && m > EPS) { ox *= top / m; oy *= top / m; }
  ow = clamp(ow, -L.omega, L.omega);
  ox = (1 - beta) * bx + beta * ox; oy = (1 - beta) * by + beta * oy; ow = (1 - beta) * w + beta * ow;
  this.cmd = Math.sqrt(ox * ox + oy * oy);
  var good = dist <= L.tol && Math.abs(hB) <= L.tolH && speed <= L.settleV && Math.abs(v.w) <= .08;
  this.dwell = good ? this.dwell + dt : 0;
  var slow = speed <= L.settleV, settled = good && this.dwell >= Math.max(0, L.dwell) - 1e-9 || this.hold >= 1.25 && dist <= (slow ? 2.5 : 1.75) * L.tol && Math.abs(hB) <= (slow ? 2 : 1.75) * L.tolH;
  if (settled) {
    this.events(0);
    if (this.i + 1 < this.segs.length) { this.i++; this.t = 0; } else this.done = true;
    this.cmd = 0; this.reset(); return stop;
  }
  return {x: ox, y: oy, w: ow};
};

/* ---------- TankFollower.java ---------- */
var LEAD = .112, STILL = .15;
/* With a goal it turns on the spot to that heading, otherwise it follows the segments. */
function Tank(segs, fire, goal, limits) {
  this.goal = goal; this.L = limits; this.segs = goal === undefined ? prepare(segs) : []; this.fire = fire || function () {}; this.fired = {};
  this.i = 0; this.t = 0; this.cmd = 0; this.held = 0; this.done = goal === undefined && !this.segs.length; this.forget();
}
Tank.prototype.events = Follower.prototype.events;
Tank.prototype.forget = function () { this.ending = false; this.late = this.calm = 0; };
/* 1 when the robot looks the right way, 0 from 60 degrees on. */
function part(error) { return Math.max(0, (Math.cos(error) - .5) / .5); }
function braking(meters, L) { var d = Math.max(L.decel, 1e-3), late = d * LEAD; return Math.max(0, Math.sqrt(late * late + 2 * d * Math.max(0, meters)) - late); }
/* The help against friction grows until the robot turns, and gets smaller when it turns well. */
Tank.prototype.steer = function (error, expected, w, slow, L, dt) {
  var out = L.kPH * error + expected - L.kDH * (w - expected), rate = Math.abs(w), still = L.breakaway;
  var needed = L.minTurn > 0 && Math.abs(error) > L.tolH && Math.abs(expected) < .05 && out * error >= 0;
  if (needed && this.heldLeft !== error > 0) { this.heldLeft = error > 0; this.held = 0; }
  if (needed && rate < 4 * still) {
    var most = Math.max(L.minTurn, .5 * L.omega), fade = clamp((4 * still - rate) / (3 * still), 0, 1), help = (rate < still ? L.minTurn : 0) + fade * (most - L.minTurn) * 3 * this.held;
    if (Math.abs(out) < help) out = error < 0 ? -help : help;
  }
  if (!slow) this.held = 0; else if (needed && rate < still) this.held = Math.min(this.held + dt, 1 / 3); else if (rate >= 4 * still) this.held = Math.max(0, this.held - dt);
  return clamp(out, -L.omega, L.omega);
};
function signed(size, like) { return like < 0 ? -size : size; }
function bendAt(T, s) {
  if (s <= 0) return T.k[0]; if (s >= T.length || T.length <= EPS) return T.k[N];
  var low = 0, high = N; while (low + 1 < high) { var mid = low + high >> 1; if (T.s[mid] <= s) low = mid; else high = mid; }
  var d = T.s[high] - T.s[low]; return d <= EPS ? T.k[low] : T.k[low] + (s - T.s[low]) / d * (T.k[high] - T.k[low]);
}
Tank.prototype.locate = function (pose) {
  var T = this.segs[this.i].table; this.t = T.project(pose.x, pose.y, this.t);
  var left = Math.max(0, T.length - T.sAt(this.t)); this.events(left); return left;
};
/* The robot stops before it changes between forward and backwards, and at a corner of more than 30 degrees. */
Tank.prototype.endV = function () {
  var a = this.segs[this.i], b = this.segs[this.i + 1]; if (!b) return a.endV;
  var u = a.curve.tangent(1), v = b.curve.tangent(0); return a.look !== b.look || u[0] * v[0] + u[1] * v[1] < Math.cos(PI / 6) ? 0 : a.endV;
};
Tank.prototype.next = function () {
  this.events(0); if (this.i + 1 >= this.segs.length) { this.done = true; return false; }
  this.i++; this.t = 0; if (this.ending) this.cmd = 0; this.forget(); return true;
};
Tank.prototype.reached = function (settled, correcting, w, L, dt) {
  if (correcting || Math.abs(w) <= STILL) this.late += dt;
  this.calm = settled ? this.calm + dt : 0; return this.calm >= Math.max(L.dwell, EPS) || this.late >= 1.25;
};
Tank.prototype.update = function (pose, v, dt) {
  var stop = {x: 0, y: 0, w: 0}, L = this.L, e;
  if (this.done) return stop;
  if (!isFinite(pose.x + pose.y + pose.h)) { this.cmd = 0; return stop; }
  dt = dt > 0 && isFinite(dt) ? dt : 0;
  if (this.goal !== undefined) {
    e = wrap(this.goal - pose.h);
    if (this.reached(Math.abs(e) <= L.tolH && Math.abs(v.w) <= STILL, Math.abs(e) <= 10 * PI / 180, v.w, L, dt)) { this.done = true; return stop; }
    return {x: 0, y: 0, w: this.steer(e, 0, v.w, true, L, dt)};
  }
  var end = this.endV(), left = this.locate(pose);
  if (end > EPS && (this.t >= .99 || left <= .085)) { if (!this.next()) return stop; end = this.endV(); left = this.locate(pose); }
  var seg = this.segs[this.i], c = seg.curve, T = seg.table, through = end > EPS, side = seg.look === 'back' ? -1 : 1, travel = side > 0 ? pose.h : pose.h + PI; L = seg.limits;
  var last = c.at(1), ex = last[0] - pose.x, ey = last[1] - pose.y, zone = Math.max(L.tol, L.capture), turn, go, along = 0, tan;
  this.ending = !through && (this.ending || left <= zone);
  if (this.ending) {
    tan = c.tangent(1); along = ex * tan[0] + ey * tan[1];
    var beside = ey * tan[0] - ex * tan[1], near = .5 * L.tol;
    e = wrap(Math.atan2(tan[1], tan[0]) + Math.atan(L.kGvf * beside) * clamp((along - near) / Math.max(zone, EPS), 0, 1) - travel); turn = 0;
    go = along > 0 ? Math.min(braking(along, L), L.pX * along, L.vMax) : Math.max(L.pX * along, -Math.min(.3, L.vMax));
    if (Math.abs(along) <= L.tol) { if (Math.abs(along) <= near) go = 0; } else if (Math.abs(go) < L.minV) go = signed(Math.min(L.minV, L.vMax), along);
    go *= part(e); go = signed(Math.min(Math.abs(go), (this.cmd * go > 0 ? Math.abs(this.cmd) : 0) + L.accel * dt), go); this.cmd = go;
    if (this.reached(Math.abs(along) <= L.tol && Math.abs(e) <= L.tolH && Math.abs(v.x) <= L.settleV && Math.abs(v.w) <= STILL, part(e) > 0, v.w, L, dt)) { this.next(); return stop; }
  } else {
    var p = c.at(this.t); tan = c.tangent(this.t); var off = (pose.y - p[1]) * tan[0] - (pose.x - p[0]) * tan[1], pull = L.kGvf * off;
    e = wrap(Math.atan2(tan[1] - pull * tan[0], tan[0] + pull * tan[1]) - travel);
    var bend = c.curvature(this.t), most = targetSpeed(seg, this.t, end); if (!through) most = Math.min(most, braking(left, L));
    most = Math.max(most, Math.min(L.minV, L.vMax)) * part(e);
    go = this.cmd = Math.min(most, Math.max(0, this.cmd) + L.accel * dt);
    var slant = wrap(travel - Math.atan2(tan[1], tan[0])), forward = go * Math.cos(slant) / Math.max(.2, 1 - bend * off);
    turn = bendAt(T, T.length - left + forward * LEAD) * forward - L.kGvf * go * Math.sin(slant) / (1 + pull * pull);
  }
  return {x: side * go, y: 0, w: this.steer(e, turn, v.w, Math.abs(go) <= L.minV, L, dt)};
};
/* The follower for one leg of an Auto on this drive. */
function follow(leg, drive, fire) {
  if (drive !== 'tank') return new Follower(leg.segs, fire);
  return leg.turn ? new Tank(null, fire, leg.segs[0].to, leg.segs[0].limits) : new Tank(leg.segs, fire);
}
/* How much too fast the wheels would have to turn: more than 1 means all of them slow down together. */
function strain(drive, f, l) { return drive === 'h' ? Math.max(Math.abs(f), Math.abs(l)) : Math.hypot(f, l); }

/* The four wheels of a swerve robot. Each one needs time to turn, and pushes less while it points the wrong way.
   Like SwerveDrive.java it rolls backwards instead of turning further than a quarter. The turning speed is assumed. */
var WHEEL_TURNS = 3 * Math.PI, RESTS = .015;
function Wheels(L, W) { this.at = [[1, 1], [1, -1], [-1, 1], [-1, -1]].map(function (p) { return {x: p[0] * Math.max(.05, L / 2 - .07), y: p[1] * Math.max(.05, W / 2 - .07), a: 0, back: false}; }); }
/* Takes the wanted speed of the robot and answers with the one the wheels can give now. */
Wheels.prototype.step = function (o, dt) {
  var x = 0, y = 0, turn = 0, size = 0;
  this.at.forEach(function (q) {
    var u = o.x - o.w * q.y, v = o.y + o.w * q.x, go = Math.hypot(u, v); size += q.x * q.x + q.y * q.y; if (go < RESTS) return;
    var off = wrap(Math.atan2(v, u) + (q.back ? Math.PI : 0) - q.a);
    if (Math.abs(off) > 95 * Math.PI / 180) { q.back = !q.back; off = wrap(off + Math.PI); }
    var by = clamp(off, -WHEEL_TURNS * dt, WHEEL_TURNS * dt); q.a = wrap(q.a + by); go *= Math.max(0, Math.cos(off - by)) * (q.back ? -1 : 1);
    var gx = go * Math.cos(q.a), gy = go * Math.sin(q.a); x += gx / 4; y += gy / 4; turn += q.x * gy - q.y * gx;
  });
  return {x: x, y: y, w: turn / size};
};

/* ---------- a simple robot: it reaches the wanted speed with a delay and never slips ---------- */
var DELAY = .1, DT = .01, KEEP = 1 - Math.exp(-DT / DELAY);
/* "base" is {drive, speed, side, length, width}. side is the top speed sideways divided by the one forward, or null when nobody measured it. */
function Robot(x, y, h, base) { this.x = x; this.y = y; this.h = h; this.vx = this.vy = this.w = 0; this.base = base || {drive: 'mecanum', side: null}; this.wheels = this.base.drive === 'swerve' ? new Wheels(base.length, base.width) : null; }
Robot.prototype.seen = function () { var c = Math.cos(this.h), s = Math.sin(this.h); return {x: this.vx * c + this.vy * s, y: -this.vx * s + this.vy * c, w: this.w}; };
Robot.prototype.step = function (o) {
  var c = Math.cos(this.h), s = Math.sin(this.h), b = this.base;
  if (b.drive === 'tank') { /* it always moves the way it looks */
    var v = this.vx * c + this.vy * s; v += (o.x - v) * KEEP; this.w += (o.w - this.w) * KEEP; this.h = wrap(this.h + this.w * DT);
    this.vx = v * Math.cos(this.h); this.vy = v * Math.sin(this.h); this.x += this.vx * DT; this.y += this.vy * DT; return;
  }
  if (this.wheels) o = this.wheels.step(o, DT);
  if (b.side) { var much = strain(b.drive, o.x / b.speed, o.y / (b.speed * b.side)); if (much > 1) o = {x: o.x / much, y: o.y / much, w: o.w}; }
  this.vx += (o.x * c - o.y * s - this.vx) * KEEP; this.vy += (o.x * s + o.y * c - this.vy) * KEEP; this.w += (o.w - this.w) * KEEP;
  this.x += this.vx * DT; this.y += this.vy * DT; this.h = wrap(this.h + this.w * DT);
};
/* Runs the legs of an Auto: {segs, limit} drives, {wait} stands still. With "stop" the first drive that takes too long ends the Auto. */
function simulate(start, legs, most, stop, base) {
  var bot = new Robot(start.x, start.y, start.h, base), frames = [], marks = [], times = [], time = 0, late = [], REST = {x: 0, y: 0, w: 0};
  function note(leg, seg) { frames.push([time, bot.x, bot.y, bot.h, Math.sqrt(bot.vx * bot.vx + bot.vy * bot.vy), leg, seg]); }
  note(0, 0);
  for (var n = 0; n < legs.length && time < most; n++) {
    var leg = legs[n], from = time, f, k;
    if (leg.segs) {
      f = follow(leg, bot.base.drive, function (e) { marks.push({time: time, x: bot.x, y: bot.y, event: e}); });
      while (!f.done && time < most) {
        if (time - from >= leg.limit - 1e-9) { late.push(n); break; }
        bot.step(f.update(bot, bot.seen(), DT)); time += DT; note(n, f.i);
      }
    } else for (k = Math.round(leg.wait / DT); k > 0 && time < most; k--) { bot.step(REST); time += DT; note(n, 0); }
    times.push([from, time]);
    if (stop && late.length) break;
  }
  return {frames: frames, marks: marks, times: times, total: time, late: late, cut: time >= most};
}
root.KodiPath = {Curve: Curve, Table: Table, Follower: Follower, Tank: Tank, Wheels: Wheels, follow: follow, strain: strain, line: line, smooth: smooth, limits: limits, simulate: simulate, wrap: wrap, clamp: clamp, DT: DT};
})(window);
