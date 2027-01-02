/* Reads a CSV log and answers questions about it. No page, no drawing. */
(function (root) {
'use strict';
var MOST_COLUMNS = 400;
function Problem(text, values) { this.text = text; this.values = values || []; }

/* One line of a CSV file, with or without quotation marks. */
function cells(line, mark) {
  if (line.indexOf('"') < 0) return line.split(mark);
  var out = [], now = '', inside = false;
  for (var i = 0; i < line.length; i++) {
    var c = line[i];
    if (inside) { if (c !== '"') now += c; else if (line[i + 1] === '"') { now += '"'; i++; } else inside = false; }
    else if (c === '"') inside = true;
    else if (c === mark) { out.push(now); now = ''; }
    else now += c;
  }
  out.push(now); return out;
}
function number(s, comma) {
  if (comma) s = s.replace(',', '.');
  return /^[+-]?(\d+\.?\d*|\.\d+)(e[+-]?\d+)?$/i.test(s) && isFinite(+s) ? +s : NaN;
}
/* A log is {name, times, columns, rows, skipped}. A column is {name, kind, values, min, max, empty}. kind is number, flag or text. */
function read(name, text) {
  var lines = text.replace(/^\uFEFF/, '').split(/\r\n|\n|\r/), first = 0;
  while (first < lines.length && !lines[first].trim()) first++;
  if (first === lines.length) throw new Problem('The file “{0}” is empty.', [name]);
  /* A log of the library always uses commas, whatever its titles contain. */
  var head = lines[first], mark = /^time_s,/.test(head) ? ',' : [',', ';', '\t'].sort(function (a, b) { return cells(head, b).length - cells(head, a).length; })[0], comma = mark !== ',';
  var names = cells(head, mark).map(function (s) { return s.trim(); });
  if (names.length < 2 || names.length > MOST_COLUMNS) throw new Problem('“{0}” is not a log. A log is a CSV file with a row of titles and at least two columns.', [name]);
  if (names.every(function (s) { return s === '' || !isNaN(number(s, comma)); })) throw new Problem('“{0}” has no titles in its first row.', [name]);
  var at = -1;
  names.forEach(function (s, i) { if (at < 0 && /^(time|t|seconds?|sec|timestamp)([ _(\[]*(s|sec|seconds|ms|millis|milliseconds)[)\]]*)?$/i.test(s)) at = i; });
  if (at < 0) at = 0;
  var scale = /(ms|millis|milliseconds)[)\]]*$/i.test(names[at]) ? .001 : 1, times = [], raw = names.map(function () { return []; }), skipped = 0;
  for (var i = first + 1; i < lines.length; i++) {
    if (!lines[i].trim()) continue;
    var row = cells(lines[i], mark), t = number((row[at] || '').trim(), comma) * scale;
    if (isNaN(t) || row.length !== names.length) { skipped++; continue; }
    if (times.length && t < times[times.length - 1]) throw new Problem('In “{0}” the time jumps back in line {1}. Are these two runs in one file?', [name, i + 1]);
    times.push(t);
    for (var c = 0; c < names.length; c++) raw[c].push(row[c].trim());
  }
  if (times.length < 2) throw new Problem('“{0}” has fewer than two rows with a time.', [name]);
  if (times[times.length - 1] === times[0]) throw new Problem('In “{0}” every row has the same time.', [name]);
  var used = Object.create(null), columns = [];
  names.forEach(function (title, c) {
    if (c === at) return;
    if (!title) title = '#' + (c + 1);
    while (used['$' + title]) title += "'";
    used['$' + title] = true;
    var values = raw[c], empty = 0, words = false, other = false, min = Infinity, max = -Infinity;
    var numbers = new Float64Array(values.length);
    values.forEach(function (s, r) {
      var v = NaN;
      if (s === '') empty++;
      else if (/^(nan|[+-]?inf(inity)?|null)$/i.test(s)) empty++;
      else if (/^true$/i.test(s)) v = 1; else if (/^false$/i.test(s)) v = 0;
      else { v = number(s, comma); if (isNaN(v)) words = true; }
      numbers[r] = v; if (v < min) min = v; if (v > max) max = v; if (v !== 0 && v !== 1 && !isNaN(v)) other = true;
    });
    if (empty === values.length) { columns.push({name: title, kind: 'empty', values: numbers, empty: empty}); return; }
    if (words) columns.push({name: title, kind: 'text', values: values, empty: empty});
    else columns.push({name: title, kind: other ? 'number' : 'flag', values: numbers, min: min, max: max, empty: empty});
  });
  return {name: name, times: Float64Array.from(times), columns: columns, rows: times.length, skipped: skipped};
}

/* The row whose time is nearest to t. */
function rowAt(log, t) {
  var a = log.times, lo = 0, hi = a.length - 1;
  while (hi - lo > 1) { var m = (lo + hi) >> 1; if (a[m] <= t) lo = m; else hi = m; }
  return t - a[lo] <= a[hi] - t ? lo : hi;
}
/* First and last row between two times. When there is none, both are the nearest row. */
function rows(log, from, to) {
  var a = rowAt(log, from), b = rowAt(log, to);
  while (a > 0 && log.times[a - 1] >= from) a--;
  while (b < log.rows - 1 && log.times[b + 1] <= to) b++;
  if (log.times[a] < from && a < b) a++;
  if (log.times[b] > to && b > a) b--;
  return [a, b];
}
/* Smallest, largest and average number between two rows. The average counts time, so an uneven log is fair. */
function sums(log, column, a, b) {
  var min = Infinity, max = -Infinity, sum = 0, time = 0, count = 0, plain = 0, starts = 0, before = 1, v = column.values;
  for (var i = a; i <= b; i++) {
    if (isNaN(v[i])) continue;
    count++; plain += v[i]; if (v[i] < min) min = v[i]; if (v[i] > max) max = v[i];
    if (v[i] === 1 && before === 0) starts++; before = v[i];
    if (i < b) { var dt = log.times[i + 1] - log.times[i]; sum += v[i] * dt; time += dt; }
  }
  return count ? {min: min, max: max, mean: time > 0 ? sum / time : plain / count, starts: starts, count: count} : null;
}
function longestGap(log) {
  var gap = 0, at = 0; for (var i = 1; i < log.rows; i++) { var d = log.times[i] - log.times[i - 1]; if (d > gap) { gap = d; at = log.times[i - 1]; } }
  return {sec: gap, at: at};
}

/* What to show first: a wanted value next to its measured value, then battery, then speed. Answer: place by column name, 1 to 4 or "strip". */
var WANTED = /(^|_|\b)(wanted|target|setpoint|goal|desired|commanded|ref|reference)(_|\b|$)/i;
function tokens(s) { return s.replace(/([a-z])([A-Z])/g, '$1_$2').toLowerCase().split(/[^a-z0-9]+/).filter(Boolean); }
function choose(log) {
  var out = Object.create(null), chart = 0, taken = Object.create(null), live = log.columns.filter(function (c) { return c.kind === 'number' && c.min !== c.max; });
  function add(list) { list = list.filter(function (c) { return !taken[c.name]; }); if (!list.length || chart === 4) return; chart++; list.slice(0, 4).forEach(function (c) { taken[c.name] = 1; out[c.name] = chart; }); }
  live.filter(function (c) { return WANTED.test(c.name); }).slice(0, 2).forEach(function (w) {
    var own = tokens(w.name.replace(WANTED, '_')), best = 0, mates = [];
    live.forEach(function (c) {
      if (c === w || WANTED.test(c.name)) return;
      var n = tokens(c.name).filter(function (x) { return own.indexOf(x) >= 0; }).length;
      if (n > best) { best = n; mates = []; } if (n && n === best) mates.push(c);
    });
    if (mates.length) add([w].concat(mates));
  });
  add(live.filter(function (c) { return /batt|volt/i.test(c.name); }));
  if (chart < 3) add(live.filter(function (c) { return /speed|vel/i.test(c.name) && !/turn|omega|ang/i.test(c.name); }).slice(0, 2));
  if (!chart) live.slice(0, 3).forEach(function (c) { add([c]); });
  log.columns.filter(function (c) { return c.kind === 'text' && c.values.some(function (v) { return v !== c.values[0]; }); }).slice(0, 2).concat(
    log.columns.filter(function (c) { return c.kind === 'flag' && c.min !== c.max; }).slice(0, 2)).forEach(function (c) { out[c.name] = 'strip'; });
  return out;
}
/* Which columns hold the place of the robot, found by their names. Lengths default to meters and angles to radians, as in the library. */
function place(log) {
  function find(pattern) { var c = log.columns.filter(function (c) { return (c.kind === 'number' || c.kind === 'flag') && pattern.test(c.name); })[0]; return c ? c.name : ''; }
  var start = '^(robot|pose|pos|position|field|odo|odom)?[ _.]*', x = find(new RegExp(start + 'x([ _(\\[]*(m|cm|mm|in|inch|inches)[)\\]]*)?$', 'i')), y = find(new RegExp(start + 'y([ _(\\[]*(m|cm|mm|in|inch|inches)[)\\]]*)?$', 'i')), h = find(new RegExp(start + '(heading|theta|yaw|h)([ _(\\[]*(deg|degrees|rad|radians)[)\\]]*)?$', 'i'));
  var u = /(mm|cm|m|in|inch|inches)[)\]]*$/i.exec(x.replace(/^.*?x/i, '')), low = false;
  if (x && y) low = [x, y].some(function (n) { return column(log, n).min < (u && /^in/i.test(u[1]) ? -12 : u && /^cm$/i.test(u[1]) ? -30 : u && /^mm$/i.test(u[1]) ? -300 : -.3); });
  return {x: x && y ? x : '', y: x && y ? y : '', h: h, unit: u ? (/^in/i.test(u[1]) ? 'in' : u[1].toLowerCase()) : 'm', angle: /deg/i.test(h) ? 'deg' : 'rad', zero: low ? 'middle' : 'corner'};
}
function column(log, name) { for (var i = 0; i < log.columns.length; i++) if (log.columns[i].name === name) return log.columns[i]; return null; }

/* A made-up run of a made-up robot. The battery gives way at 17 s, the shooter slows down and the robot has to wait. With a good battery that does not happen. */
function example(good) {
  var stops = [[0, .9, .3, 90], [2.6, .9, 1.5, 60], [5.6, .9, 1.5, 60], [8.6, .5, 2.7, 120], [10, .5, 2.7, 120], [12.6, 1.0, 1.4, 60], [18.4, 1.0, 1.4, 60], [21.4, .45, .75, 180], [24, .45, .75, 180]];
  var names = ['DRIVE', 'SHOOT', 'DRIVE', 'COLLECT', 'DRIVE', 'SHOOT', 'PARK', 'DONE'], dt = .05, speed = 0, rpm = 0, old = null, wantedOld = 0, out = ['time_s,x_m,y_m,heading_deg,speed_wanted_mps,speed_mps,shooter_wanted_rpm,shooter_rpm,battery_v,ready,state'];
  for (var n = 0; n <= 480; n++) {
    var t = n * dt, i = 0; while (i < stops.length - 2 && t >= stops[i + 1][0]) i++;
    var a = stops[i], b = stops[i + 1], u = Math.min(1, (t - a[0]) / (b[0] - a[0])), s = u * u * u * (10 - 15 * u + 6 * u * u), ds = 30 * u * u * (1 - u) * (1 - u) / (b[0] - a[0]);
    var x = a[1] + (b[1] - a[1]) * s, y = a[2] + (b[2] - a[2]) * s, wanted = Math.hypot(b[1] - a[1], b[2] - a[2]) * ds, state = names[i];
    speed += (wantedOld - speed) * .45; wantedOld = wanted;
    var goal = t > .5 && t < 18.4 ? 3000 : 0, weak = !good && t > 16.4 && t < 17.2, shot = state === 'SHOOT' && [3.4, 4, 4.6, 13.6, 14.2, 14.8, good ? 15.4 : 18.05].some(function (q) { return t >= q && t < q + .05 - 1e-6; });
    rpm += ((weak ? 2350 : goal) - rpm) * (goal ? .14 : .04); if (shot) rpm -= 260;
    var load = .35 * speed + (goal ? .25 + (goal - rpm) / 3000 * 1.3 : 0) + (weak ? 1.9 : 0), volts = 12.9 - .015 * t - load + .03 * Math.sin(n * 1.7);
    var ready = state === 'SHOOT' && Math.abs(goal - rpm) < 80 ? 1 : 0;
    out.push([t, x + .006 * Math.sin(n * .9), y + .006 * Math.cos(n * .7), a[3] + (b[3] - a[3]) * s, wanted, Math.max(0, speed + .012 * Math.sin(n * 1.3)), goal, Math.max(0, rpm + 9 * Math.sin(n * 2.1)), volts, ready, state].map(function (v) { return typeof v === 'number' ? String(+v.toFixed(4)) : v; }).join(','));
  }
  return out.join('\n') + '\n';
}
root.KodiLog = {read: read, rowAt: rowAt, rows: rows, sums: sums, longestGap: longestGap, choose: choose, place: place, column: column, example: example, Problem: Problem};
})(window);
