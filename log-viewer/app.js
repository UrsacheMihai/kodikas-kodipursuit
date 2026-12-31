/* The page of the Log viewer: files, charts, time line, field and forms. */
(function () {
'use strict';
var L = window.KodiLog, D = window.KodiField, F = window.KodiAuto.FIELD, W = window.KodiWords;
var COLORS = ['#338ced', '#e76624', '#00a888', '#d28e05'], GRID = '#343b37', SOFT = '#b3bdb8', SURFACE = '#141816', LEFT = 58, RIGHT = 14, FOOT = 22, MOST_BYTES = 6e7;
var logs = [], log = null, places = Object.create(null), slots = Object.create(null), spot = null, view = [0, 1], now = 0, playing = false, last = null, tab = 'values', search = '', plots = [], outputs = [], shape = {long: .45, wide: .45, season: true}, queued = false;
function $(id) { return document.getElementById(id); }
function read(key) { try { return localStorage.getItem('pursuit-' + key); } catch (e) { return null; } }
function write(key, value) { try { localStorage.setItem('pursuit-' + key, value); } catch (e) { /* the page works without it */ } }
/* Text always goes in as text, never as HTML, because titles come from files. */
function put(node, props, kids) {
  Object.keys(props || {}).forEach(function (k) { var v = props[k]; if (v === null || v === undefined || v === false) return; if (k === 'text') node.textContent = v; else if (k.slice(0, 2) === 'on') node.addEventListener(k.slice(2), v); else node.setAttribute(k, v === true ? '' : v); });
  (kids || []).forEach(function (c) { if (c) node.appendChild(typeof c === 'string' ? document.createTextNode(c) : c); });
  return node;
}
function el(tag, props, kids) { return put(document.createElement(tag), props, kids); }
function clear(n) { while (n.firstChild) n.removeChild(n.firstChild); return n; }
function toast(s) { var t = $('toast'); t.textContent = s; t.className = 'on'; clearTimeout(toast.timer); toast.timer = setTimeout(function () { t.className = ''; }, 3500); }
function hint(s) { return el('p', {class: 'hint', text: s}); }
function seg(label, options, value, take) {
  return el('div', {class: 'lab', role: 'group', 'aria-label': label}, [el('span', {text: label}), el('div', {class: 'seg'}, options.map(function (o) { return el('button', {type: 'button', 'aria-pressed': String(o[0] === value), text: o[1], onclick: function () { take(o[0]); }}); }))]);
}
function choice(label, options, value, take, bare) {
  var s = el('select', {'aria-label': bare ? label : null}, options.map(function (o) { return el('option', {value: o[0], text: o[1]}); })); s.value = value;
  s.addEventListener('change', function () { take(s.value); }); return bare ? s : el('label', {}, [label, s]);
}
/* A number as people write it: enough digits to see a change, never more than four after the point. */
function say(v, step) {
  if (isNaN(v)) return '–'; if (!step && v && Math.abs(v) < 1e-3) return v.toExponential(2).replace(/\.?0+e/, 'e').replace(/-/g, '−');
  var size = step || Math.abs(v), digits = Math.max(0, Math.min(step ? 9 : 4, (step ? 0 : 2) - Math.floor(Math.log10(size || 1) + 1e-9))); if (!step && digits > 3) digits = size < .01 ? 4 : 3;
  var s = v.toFixed(digits); if (s.indexOf('.') > 0) s = step ? s : s.replace(/\.?0+$/, ''); return s.replace(/^-(0(\.0*)?)$/, '$1').replace('-', '−');
}
function clock(t) { return t.toFixed(2) + ' s'; }
function shown(c, r) { return c.kind === 'text' ? c.values[r] || '–' : c.kind === 'flag' ? (isNaN(c.values[r]) ? '–' : T(c.values[r] ? 'yes' : 'no')) : say(c.values[r]); }

/* ---------- files ---------- */
var asked = 0;
function open(files) {
  files = Array.prototype.slice.call(files); if (!files.length) return;
  var big = files.filter(function (f) { return f.size > MOST_BYTES; })[0]; if (big) { problem([T('“{0}” is larger than 60 MB. Record fewer rows per second.', [big.name])]); return; }
  var mine = ++asked;
  Promise.all(files.map(function (f) { return f.text().then(function (text) { try { return L.read(f.name, text); } catch (e) { if (e instanceof L.Problem) return e; throw e; } }, function () { return new L.Problem('“{0}” cannot be read.', [f.name]); }); })).then(function (found) {
    if (mine !== asked) return;
    var good = found.filter(function (l) { return l.times; }), bad = found.filter(function (l) { return !l.times; });
    if (good.length) { logs = good; start(good[0]); }
    if (bad.length) problem(bad.map(function (e) { return T(e.text, e.values); }));
  });
}
function problem(lines) { KodiNotice(T('This did not open'), lines, [[T('OK')]]); }
function key(l) { return l.columns.map(function (c) { return c.name; }).join(','); }
/* Files of the same OpMode have the same titles, so they open the way the person left them. */
function known() { try { var k = JSON.parse(read('logs')); return Array.isArray(k) ? k.filter(function (o) { return o && typeof o.key === 'string'; }) : []; } catch (e) { return []; } }
function remember() { if (!log || log.example) return; var k = key(log); write('logs', JSON.stringify([{key: k, places: places, spot: spot, shape: shape}].concat(known().filter(function (o) { return o.key !== k; })).slice(0, 6))); }
function start(l) {
  log = l; playing = false; drag = null; places = Object.create(null); slots = Object.create(null); search = ''; now = l.times[0]; view = [l.times[0], l.times[l.rows - 1]];
  var old = l.example ? null : known().filter(function (o) { return o.key === key(l); })[0], wanted = old && old.places && typeof old.places === 'object' ? old.places : L.choose(l);
  l.columns.forEach(function (c) { var p = Object.prototype.hasOwnProperty.call(wanted, c.name) ? wanted[c.name] : 0; if (allowed(c, p)) move(c, p); });
  spot = L.place(l);
  if (old && old.spot) { ['x', 'y', 'h'].forEach(function (k) { var c = L.column(l, old.spot[k]); if (old.spot[k] === '' || c && c.kind !== 'text' && c.kind !== 'empty') spot[k] = old.spot[k]; }); if (['m', 'cm', 'mm', 'in'].indexOf(old.spot.unit) >= 0) spot.unit = old.spot.unit; if (['deg', 'rad'].indexOf(old.spot.angle) >= 0) spot.angle = old.spot.angle; if (['corner', 'middle'].indexOf(old.spot.zero) >= 0) spot.zero = old.spot.zero; }
  shape = {long: .45, wide: .45, season: true};
  if (old && old.shape) { ['long', 'wide'].forEach(function (k) { if (old.shape[k] >= .05 && old.shape[k] <= 1.5) shape[k] = old.shape[k]; }); shape.season = old.shape.season !== false; }
  $('scrub').min = l.times[0]; $('scrub').max = l.times[l.rows - 1];
  rebuild(); if (l.skipped) toast(T('Rows left out because they are damaged: {0}', [l.skipped]));
}
function allowed(c, p) { return c.kind === 'number' ? [1, 2, 3, 4].indexOf(p) >= 0 : c.kind === 'flag' ? p === 'strip' || [1, 2, 3, 4].indexOf(p) >= 0 : c.kind === 'text' && p === 'strip'; }
function inChart(n) { return log.columns.filter(function (c) { return places[c.name] === n; }); }
/* A column keeps its colour as long as it stays in its chart. */
function move(c, p) {
  if (p && p !== 'strip') {
    var used = inChart(p).filter(function (o) { return o !== c; }).map(function (o) { return slots[o.name]; }), free = [0, 1, 2, 3].filter(function (i) { return used.indexOf(i) < 0; });
    if (!free.length) return false;
    if (places[c.name] !== p) slots[c.name] = free[0];
  }
  if (p) places[c.name] = p; else delete places[c.name]; return true;
}

/* ---------- charts ---------- */
function drawPlots() {
  var box = clear($('plots')); plots = [];
  if (!log) {
    put(box, {}, [el('div', {class: 'start'}, [el('h2', {text: T('See what your robot did')}), el('p', {text: T('Open the CSV file of a run. It stays on your device.')}), el('button', {type: 'button', class: 'big', text: T('Open a log'), onclick: function () { $('pick').click(); }})])]); return;
  }
  [1, 2, 3, 4].forEach(function (n) { var list = inChart(n); if (list.length) plots.push(plot(list, false)); });
  log.columns.forEach(function (c) { if (places[c.name] === 'strip') plots.push(plot([c], true)); });
  plots.forEach(function (p) { box.appendChild(p.node); });
  if (!plots.length) box.appendChild(el('p', {class: 'hold', text: T('Choose a value in the list to see it here.')}));
}
function plot(list, strip) {
  var canvas = el('canvas', {role: 'img', 'aria-label': (strip ? '' : T('Chart') + ': ') + list.map(function (c) { return c.name; }).join(', ')}), values = [];
  var names = list.map(function (c) { var b = el('b'); values.push(b); return el('span', {}, [strip ? null : el('i', {style: 'background:' + COLORS[slots[c.name]]}), c.name, b]); });
  var p = {list: list, strip: strip, canvas: canvas, values: values, node: el('figure', {class: strip ? 'strip' : 'chart'}, [el('figcaption', {}, names), canvas])};
  hand(p); return p;
}
/* The lines of a long log take time, so they are drawn once and kept. Only the time line is drawn again when it moves. */
function sized(o, draw) {
  var r = devicePixelRatio || 1, c = o.canvas, w = c.clientWidth, h = c.clientHeight, wide = Math.round(w * r), high = Math.round(h * r), g = c.getContext('2d'); if (!wide || !high) return null;
  if (!o.back || o.back.width !== wide || o.back.height !== high) { o.back = document.createElement('canvas'); o.back.width = c.width = wide; o.back.height = c.height = high; o.fresh = false; }
  if (!o.fresh) { var b = o.back.getContext('2d'); b.setTransform(r, 0, 0, r, 0, 0); b.clearRect(0, 0, w, h); draw(b, w, h); o.fresh = true; }
  g.setTransform(1, 0, 0, 1, 0, 0); g.clearRect(0, 0, wide, high); g.drawImage(o.back, 0, 0); g.setTransform(r, 0, 0, r, 0, 0); return {g: g, w: w, h: h};
}
function nice(span, most) { var raw = span / Math.max(1, most), p = Math.pow(10, Math.floor(Math.log10(raw))), q = raw / p; return (q <= 1 ? 1 : q <= 2 ? 2 : q <= 5 ? 5 : 10) * p; }
function ticks(a, b, step) { var out = []; for (var i = Math.ceil(a / step - 1e-6); i * step <= b + step * 1e-6 && out.length < 60; i++) out.push(i * step); return out; }
function font(g, size) { g.font = size + 'px "Segoe UI Variable Text","Segoe UI",system-ui,sans-serif'; }
function atX(t, w) { return LEFT + (t - view[0]) / (view[1] - view[0]) * (w - LEFT - RIGHT); }
function atTime(x, w) { return Math.max(view[0], Math.min(view[1], view[0] + (x - LEFT) / (w - LEFT - RIGHT) * (view[1] - view[0]))); }
function drawPlot(p) {
  var s = sized(p, function (g, w, h) { drawLines(p, g, w, h); }); if (!s) return; var g = s.g, w = s.w, right = w - RIGHT;
  if (p.strip) { mark(g, w, 0, s.h); return; }
  var i = L.rowAt(log, now), x = atX(log.times[i], w); g.lineWidth = 2;
  if (x >= LEFT - 1 && x <= right + 1) p.list.forEach(function (c) { if (isNaN(c.values[i])) return; g.beginPath(); g.arc(x, p.Y(c.values[i]), 5, 0, 7); g.fillStyle = COLORS[slots[c.name]]; g.fill(); g.strokeStyle = SURFACE; g.stroke(); });
  mark(g, w, 8, s.h - FOOT);
}
function drawLines(p, g, w, h) {
  if (w < LEFT + RIGHT + 10) { p.Y = function () { return 0; }; return; }
  var r = L.rows(log, view[0], view[1]), a = Math.max(0, r[0] - 1), b = Math.min(log.rows - 1, r[1] + 1), T0 = log.times, right = w - RIGHT;
  if (p.strip) { strip(p.list[0], g, w, h, a, b); return; }
  var low = Infinity, high = -Infinity, bottom = h - FOOT, top = 8;
  p.list.forEach(function (c) { for (var i = r[0]; i <= r[1]; i++) { var v = c.values[i]; if (v < low) low = v; if (v > high) high = v; } });
  if (low > high) { low = 0; high = 1; } if (high - low < 1e-9 * Math.max(1, Math.abs(high))) { var more = Math.max(Math.abs(high) * .1, .5); low -= more; high += more; }
  var pad = (high - low) * .06; low -= pad; high += pad;
  var Y = p.Y = function (v) { return bottom - (v - low) / (high - low) * (bottom - top); };
  font(g, 13); g.lineWidth = 1; g.strokeStyle = GRID; g.fillStyle = SOFT; g.textAlign = 'right'; g.textBaseline = 'middle';
  var step = nice(high - low, (bottom - top) / 34);
  ticks(low, high, step).forEach(function (v) { var y = Math.round(Y(v)) + .5; g.beginPath(); g.moveTo(LEFT, y); g.lineTo(right, y); g.stroke(); g.fillText(tick(v, step, Math.max(Math.abs(low), Math.abs(high))), LEFT - 8, y, LEFT - 10); });
  g.textBaseline = 'alphabetic'; g.textAlign = 'center'; var ts = nice(view[1] - view[0], (w - LEFT) / 80);
  ticks(view[0], view[1], ts).forEach(function (t) { var x = atX(t, w); if (x > right - 12) return; g.fillText(tick(t, ts, Math.max(Math.abs(view[0]), Math.abs(view[1]))) + ' s', Math.max(LEFT + 8, x), h - 5, 76); g.beginPath(); g.moveTo(x, bottom); g.lineTo(x, bottom + 4); g.stroke(); });
  g.save(); g.beginPath(); g.rect(LEFT, 0, right - LEFT, bottom + 2); g.clip(); g.lineWidth = 2; g.lineJoin = 'round';
  p.list.forEach(function (c) {
    var v = c.values, down = false, px = null, lo, hi, end; g.strokeStyle = COLORS[slots[c.name]]; g.beginPath();
    function flush() { if (px !== null && hi - lo > 1) { g.lineTo(px, lo); g.lineTo(px, hi); g.lineTo(px, end); } }
    for (var i = a; i <= b; i++) {
      if (isNaN(v[i])) { flush(); down = false; px = null; continue; }
      var x = atX(T0[i], w), y = Y(v[i]);
      if (!down) { g.moveTo(x, y); g.lineTo(x + .01, y); down = true; px = x; lo = hi = end = y; continue; }
      if (Math.abs(x - px) < .5) { if (y < lo) lo = y; if (y > hi) hi = y; end = y; continue; } /* many rows on one pixel: draw their range */
      flush(); g.lineTo(x, y); px = x; lo = hi = end = y;
    }
    flush(); g.stroke();
  });
  g.restore();
}
/* A label of an axis. Very large and very small numbers get a power of ten with enough digits, so two labels never look the same. */
function tick(v, step, most) {
  if (step >= 9e-5 && most < 1e10) return say(v, step);
  if (Math.abs(v) < step / 2) return '0'; var digits = Math.max(0, Math.min(15, Math.floor(Math.log10(Math.abs(v)) + 1e-9) - Math.floor(Math.log10(step) + 1e-9)));
  return v.toExponential(digits).replace('e+', 'e').replace(/-/g, '−');
}
function mark(g, w, top, bottom) {
  var i = L.rowAt(log, now), x = Math.round(atX(log.times[i], w)) + .5; if (x >= LEFT - 1 && x <= w - RIGHT + 1) { g.strokeStyle = '#fff'; g.lineWidth = 1; g.beginPath(); g.moveTo(x, top); g.lineTo(x, bottom); g.stroke(); }
  if (drag && drag.moved) { var a = atX(drag.from, w), b = atX(drag.to, w); g.fillStyle = '#ffffff30'; g.fillRect(Math.min(a, b), top, Math.abs(b - a), bottom - top); }
}
/* One coloured bar for each stretch of time with the same value. */
function strip(c, g, w, h, a, b) {
  var right = w - RIGHT, v = c.values, from = a, odd = 0; font(g, 13); g.textBaseline = 'middle'; g.textAlign = 'left';
  for (var n = 1; n <= a; n++) if (v[n] !== v[n - 1]) odd ^= 1; /* a bar keeps its shade while the person zooms */
  g.save(); g.beginPath(); g.rect(LEFT, 0, right - LEFT, h); g.clip(); g.fillStyle = '#232a26'; g.fillRect(LEFT, 2, right - LEFT, h - 4);
  function same(p, q) { return p === q || p !== p && q !== q; }
  for (var i = a; i <= b; i++) {
    if (i < b && same(v[i + 1], v[from])) continue;
    var x0 = Math.max(LEFT, atX(log.times[from], w)), x1 = Math.min(right, i < b ? atX(log.times[i + 1], w) : atX(log.times[b], w)), text = c.kind === 'text' ? v[from] : '';
    if (x1 > LEFT && x0 < right && (c.kind === 'flag' ? v[from] === 1 : text)) {
      g.fillStyle = c.kind === 'flag' ? '#b3fa3c' : odd ? '#5b6b63' : '#40504a'; g.fillRect(x0, 2, Math.max(1.5, x1 - x0 - (x1 - x0 > 4 && c.kind === 'text' ? 1 : 0)), h - 4);
      if (text && x1 - x0 > g.measureText(text).width + 12) { g.fillStyle = '#fff'; g.fillText(text, x0 + 6, h / 2 + .5); }
    }
    from = i + 1; odd ^= 1;
  }
  g.restore();
}

/* ---------- time ---------- */
function whole() { return [log.times[0], log.times[log.rows - 1]]; }
function look(from, to) {
  var all = whole(), least = Math.min(all[1] - all[0], Math.max(.05, (all[1] - all[0]) / log.rows * 4)), size = Math.min(all[1] - all[0], Math.max(least, to - from));
  if (to - from < size) { var m = (from + to) / 2; from = m - size / 2; } from = Math.max(all[0], Math.min(all[1] - size, from)); view = [from, from + size]; later(true);
}
function zoom(by, t) { if (!log) return; if (t === undefined) t = now >= view[0] && now <= view[1] ? now : (view[0] + view[1]) / 2; look(t - (t - view[0]) * by, t + (view[1] - t) * by); }
function go(t, follow) { var all = whole(); now = Math.max(all[0], Math.min(all[1], t)); if (follow && (now < view[0] || now > view[1])) { var size = view[1] - view[0]; look(now - size * .1, now + size * .9); } later(); }
function stepRow(n) { stop(); var i = Math.max(0, Math.min(log.rows - 1, L.rowAt(log, now) + n)); go(log.times[i], true); }
function stop() { if (playing) { playing = false; last = null; speak(); } }
var drag = null;
function hand(p) {
  var c = p.canvas; function t(e) { return atTime(e.clientX - c.getBoundingClientRect().left, c.clientWidth); }
  c.addEventListener('pointerdown', function (e) { if (e.button) return; stop(); if (e.pointerType !== 'touch') { drag = {from: t(e), to: t(e), x: e.clientX, moved: false}; try { c.setPointerCapture(e.pointerId); } catch (x) { /* already up */ } } go(t(e)); });
  c.addEventListener('pointermove', function (e) { if (drag) { drag.to = t(e); if (Math.abs(e.clientX - drag.x) > 6) drag.moved = true; } if (!playing || drag) go(t(e)); });
  c.addEventListener('pointerup', function () { var d = drag; drag = null; if (d && d.moved) look(Math.min(d.from, d.to), Math.max(d.from, d.to)); else later(); });
  c.addEventListener('pointercancel', function () { drag = null; later(); });
  c.addEventListener('wheel', function (e) { if (e.ctrlKey || e.metaKey || !e.deltaY || $('plots').scrollHeight > $('plots').clientHeight + 1 && !e.shiftKey) return; e.preventDefault(); zoom(e.deltaY > 0 ? 1.25 : .8, t(e)); }, {passive: false});
}
/* Draws at most once for each picture of the screen. */
var changed = false;
function later(range) { changed = changed || !!range; if (!queued) { queued = true; requestAnimationFrame(paint); } }
function paint() {
  queued = false; if (!log) { $('now').textContent = ''; return; }
  if (changed) { plots.forEach(function (p) { p.fresh = false; }); field.fresh = false; }
  plots.forEach(drawPlot); var i = L.rowAt(log, now), all = whole();
  plots.forEach(function (p) { p.list.forEach(function (c, n) { p.values[n].textContent = shown(c, i); }); });
  outputs.forEach(function (o) { o[1].textContent = shown(o[0], i); });
  $('now').textContent = clock(log.times[i]) + (log.example ? ' · ' + T('Simulated example, not a real robot') : ' · ' + log.name);
  if (document.activeElement !== $('scrub') || +$('scrub').value !== now) $('scrub').value = now; $('scrub').setAttribute('aria-valuetext', clock(log.times[i]));
  var span = all[1] - all[0], b = $('window').style; b.left = (view[0] - all[0]) / span * 100 + '%'; b.width = (view[1] - view[0]) / span * 100 + '%';
  $('whole').disabled = view[1] - view[0] > span * .9999; $('wider').disabled = $('whole').disabled;
  if (tab === 'field') drawMap(); if (changed && tab === 'numbers') drawNumbers(); changed = false;
}
function run(ms) {
  if (!playing) return; if (last !== null) { var all = whole(); go(now + Math.min(.25, (ms - last) / 1000), true); if (now >= all[1]) { stop(); return; } } last = ms; requestAnimationFrame(run);
}

/* ---------- panel ---------- */
function placeOptions(c) { var o = [['', T('Hidden')]]; if (c.kind !== 'text') [1, 2, 3, 4].forEach(function (n) { o.push([String(n), T('Chart {0}', [n])]); }); if (c.kind !== 'number') o.push(['strip', T('Strip')]); return o; }
function change(c, p) { if (!move(c, p)) toast(T('A chart holds four values. Choose another chart.')); remember(); drawPlots(); drawValues(); later(); }
/* Ticking a value puts it into the first empty chart. */
function first(c) { if (c.kind !== 'number') return 'strip'; for (var n = 1; n <= 4; n++) if (!inChart(n).length) return n; for (n = 4; n; n--) if (inChart(n).length < 4) return n; return 4; }
function drawValues() {
  var box = $('p-values'), focus = document.activeElement && document.activeElement.getAttribute('data-f'); clear(box); outputs = [];
  if (!log) { put(box, {}, [hint(T('The values of your log appear here.')), el('p', {}, [el('a', {href: guide(), text: T('How to record a log')})])]); return; }
  var list = el('ul', {class: 'values'});
  if (log.columns.length > 12) box.appendChild(el('input', {id: 'find', type: 'text', 'data-f': 'find', 'aria-label': T('Find a value'), placeholder: T('Find a value'), value: search, oninput: function (e) { search = e.target.value; fill(); }}));
  box.appendChild(list); fill();
  function fill() {
    clear(list); outputs = []; var q = search.trim().toLowerCase();
    log.columns.forEach(function (c, n) {
      if (q && c.name.toLowerCase().indexOf(q) < 0) return;
      if (c.kind === 'empty') { list.appendChild(el('li', {}, [el('span', {text: c.name}), el('em', {text: T('always empty')})])); return; }
      var tickbox = el('input', {type: 'checkbox', 'data-f': 'c' + n, onchange: function () { change(c, tickbox.checked ? first(c) : 0); }}), out = el('output', {'aria-live': 'off'}); tickbox.checked = !!places[c.name];
      var where = choice(T('Where to show {0}', [c.name]), placeOptions(c), String(places[c.name] || ''), function (v) { change(c, v === 'strip' ? v : +v); }, true); where.setAttribute('data-f', 's' + n);
      list.appendChild(el('li', {}, [el('label', {class: 'check'}, [tickbox, el('span', {text: c.name})]), out, where])); outputs.push([c, out]);
    });
    if (!list.firstChild) list.appendChild(el('li', {}, [T('No value has this in its name.')])); later();
  }
  if (focus) { var f = box.querySelector('[data-f="' + focus + '"]'); if (f) f.focus({preventScroll: true}); }
}
var map = null, field = {}, UNIT = {m: 1, cm: .01, mm: .001, in: .0254};
function bodyAt(i) {
  var k = UNIT[spot.unit], o = spot.zero === 'middle' ? F / 2 : 0, x = L.column(log, spot.x).values[i] * k + o, y = L.column(log, spot.y).values[i] * k + o, h = spot.h ? L.column(log, spot.h).values[i] * (spot.angle === 'deg' ? Math.PI / 180 : 1) : NaN;
  return isNaN(x) || isNaN(y) ? null : {x: x, y: y, h: h};
}
function drawField() {
  var box = clear($('p-field')); map = null; field = {}; if (!log) { box.appendChild(hint(T('Open a log to see the way of the robot.'))); return; }
  var names = [['', T('Not in this log')]].concat(log.columns.filter(function (c) { return c.kind === 'number' || c.kind === 'flag'; }).map(function (c) { return [c.name, c.name]; }));
  function set(k) { return function (v) {
    var all = Array.prototype.slice.call(box.querySelectorAll('button,select')), at = all.indexOf(document.activeElement), many = all.length; spot[k] = v; remember(); drawField(); later();
    var next = box.querySelectorAll('button,select'); if (at >= 0 && next.length === many) next[at].focus({preventScroll: true});
  }; }
  function size(k, label) { return el('label', {}, [label, el('span', {class: 'unit'}, [el('input', {type: 'text', inputmode: 'decimal', autocomplete: 'off', value: String(+(shape[k] * 100).toFixed(1)), onchange: function (e) { var v = parseFloat(e.target.value.replace(',', '.')) / 100; if (v >= .05 && v <= 1.5) { shape[k] = v; remember(); } e.target.value = String(+(shape[k] * 100).toFixed(1)); later(); }}), el('span', {text: 'cm'})])]); }
  if (spot.x && spot.y) {
    map = el('canvas', {id: 'map', role: 'img', 'aria-label': T('The way of the robot on the field, seen from above. The audience is at the bottom.')}); box.appendChild(map); field.canvas = map;
    map.addEventListener('click', function (e) {
      var r = map.getBoundingClientRect(), s = mapScale(r.width), x = (e.clientX - r.left - s.o) / s.k, y = F - (e.clientY - r.top - s.o) / s.k, best = 1e9, at = -1, range = L.rows(log, view[0], view[1]);
      for (var i = range[0]; i <= range[1]; i++) { var b = bodyAt(i), d = b ? Math.hypot(b.x - x, b.y - y) : 1e9; if (d < best) { best = d; at = i; } } if (at >= 0) { stop(); go(log.times[at]); }
    });
    box.appendChild(hint(T('Click the line to jump to that moment. The audience is at the bottom.')));
  } else box.appendChild(el('p', {class: 'box', text: T('Choose the columns with x and y, then the robot appears on the field.')}));
  var check = el('input', {type: 'checkbox', onchange: function () { shape.season = check.checked; field.fresh = false; remember(); later(); }}); check.checked = shape.season;
  put(box, {}, [el('div', {class: 'row'}, [choice('x', names, spot.x, set('x')), choice('y', names, spot.y, set('y')), choice(T('Heading'), names, spot.h, set('h'))]),
    seg(T('x and y are in'), [['m', 'm'], ['cm', 'cm'], ['mm', 'mm'], ['in', 'in']], spot.unit, set('unit')), seg(T('Heading is in'), [['rad', T('radians')], ['deg', T('degrees')]], spot.angle, set('angle')),
    seg(T('x = 0 and y = 0 is'), [['corner', T('the corner')], ['middle', T('the middle of the field')]], spot.zero, set('zero')), el('div', {class: 'row'}, [size('long', T('Robot length')), size('wide', T('Robot width'))]), el('label', {class: 'check'}, [check, el('span', {text: T('Show the BIOBUZZ field')})]),
    hint(T('This is where the robot believed it was. If its position was wrong, the picture is wrong too.'))]);
}
function mapScale(w) { var o = 10; return {o: o, k: (w - 2 * o) / F}; }
function drawMap() {
  if (!map || !map.isConnected) return; var s = sized(field, drawWay); if (!s) return;
  var g = s.g, m = mapScale(s.w), b = bodyAt(L.rowAt(log, now)); if (!b) return; g.save(); g.translate(m.o + b.x * m.k, m.o + (F - b.y) * m.k); g.strokeStyle = '#fff'; g.lineWidth = 2; g.fillStyle = '#a32e72';
  if (isNaN(b.h)) { g.beginPath(); g.arc(0, 0, 7, 0, 7); g.fill(); g.stroke(); } else { g.rotate(-b.h); var l = shape.long * m.k, w = shape.wide * m.k; g.beginPath(); g.rect(-l / 2, -w / 2, l, w); g.fill(); g.stroke(); g.beginPath(); g.moveTo(l * .42, 0); g.lineTo(-l * .12, -w * .17); g.lineTo(-l * .12, w * .17); g.closePath(); g.fillStyle = '#fff'; g.fill(); }
  g.restore();
}
function drawWay(g, wide, high) {
  var m = mapScale(wide); function X(x) { return m.o + x * m.k; } function Y(y) { return m.o + (F - y) * m.k; }
  g.fillStyle = SURFACE; g.fillRect(0, 0, wide, high);
  (shape.season ? D.floor(true).concat(D.flowers(), D.hive(1, 1).filter(function (o) { return o.fill !== D.RED && o.fill !== D.BLUE && o.line !== D.RED && o.line !== D.BLUE && !o.t; })) : D.floor(false)) /* the log does not say which side of a Hive is up */.forEach(function (o) {
    g.globalAlpha = o.alpha || 1; g.setLineDash(o.dash || []); g.beginPath(); if (o.c) g.arc(X(o.c[0]), Y(o.c[1]), o.c[2] * m.k, 0, 7); else if (o.p) { o.p.forEach(function (q, n) { if (n) g.lineTo(X(q[0]), Y(q[1])); else g.moveTo(X(q[0]), Y(q[1])); }); if (o.close) g.closePath(); } else return;
    if (o.fill) { g.fillStyle = o.fill; g.fill(); } if (o.line) { g.strokeStyle = o.line; g.lineWidth = o.m ? o.m * m.k : o.w || 1; g.stroke(); }
  });
  g.globalAlpha = 1; g.setLineDash([]); g.lineJoin = 'round'; var r = L.rows(log, view[0], view[1]);
  function line(a, b, color, thick) { var down = false; g.beginPath(); for (var i = a; i <= b; i++) { var q = bodyAt(i); if (!q) { down = false; continue; } if (down) g.lineTo(X(q.x), Y(q.y)); else g.moveTo(X(q.x), Y(q.y)); down = true; } g.strokeStyle = color; g.lineWidth = thick; g.stroke(); }
  line(0, log.rows - 1, '#ffffff60', 1.5); line(r[0], r[1], '#1f0a16', 5); line(r[0], r[1], '#b3fa3c', 2.5);
}
function drawNumbers() {
  var box = clear($('p-numbers')); if (!log) { box.appendChild(hint(T('Open a log to see its numbers.'))); return; }
  var r = L.rows(log, view[0], view[1]), gap = L.longestGap(log), lines = log.columns.filter(function (c) { return places[c.name] && c.kind === 'number'; }), flags = log.columns.filter(function (c) { return places[c.name] && c.kind === 'flag'; });
  function head(list) { return el('thead', {}, [el('tr', {}, [el('th')].concat(list.map(function (s) { return el('th', {scope: 'col', text: T(s)}); })))]); }
  function row(c, list) { return el('tr', {}, [el('th', {scope: 'row', text: c.name})].concat(list.map(function (s) { return el('td', {text: s}); }))); }
  put(box, {}, [hint(T('From {0} to {1}, the part you see in the charts.', [clock(log.times[r[0]]), clock(log.times[r[1]])])),
    lines.length ? el('table', {}, [head(['Smallest', 'Largest', 'Average']), el('tbody', {}, lines.map(function (c) { var s = L.sums(log, c, r[0], r[1]); return row(c, s ? [say(s.min), say(s.max), say(s.mean)] : ['–', '–', '–']); }))]) : null,
    flags.length ? el('table', {}, [head(['Time on', 'Switched on']), el('tbody', {}, flags.map(function (c) { var s = L.sums(log, c, r[0], r[1]); return row(c, s ? [Math.round(s.mean * 100) + ' %', s.starts + ' ×'] : ['–', '–']); }))]) : null,
    lines.length || flags.length ? null : hint(T('Choose a value in the list first.')),
    el('h2', {text: T('Whole run')}), el('table', {}, [el('tbody', {}, [[T('Length'), clock(log.times[log.rows - 1] - log.times[0])], [T('Rows'), String(log.rows)], [T('Longest time between two rows'), T('{0} at {1}', [(gap.sec * 1000).toFixed(0) + ' ms', clock(gap.at)])]].map(function (q) { return row({name: q[0]}, [q[1]]); }))]),
    hint(T('A long time between two rows means that a loop of the robot was slow.'))]);
}
function drawPanel() {
  var box = clear($('runs')); if (logs.length > 1) box.appendChild(choice(T('Run'), logs.map(function (l, i) { return [String(i), l.name]; }), String(logs.indexOf(log)), function (v) { start(logs[+v]); }));
  ['values', 'field', 'numbers'].forEach(function (n) { var on = n === tab; $('p-' + n).hidden = !on; $('t-' + n).setAttribute('aria-selected', String(on)); $('t-' + n).tabIndex = on ? 0 : -1; });
  outputs = []; if (tab === 'values') drawValues(); if (tab === 'field') drawField(); if (tab === 'numbers') drawNumbers();
}
function rebuild() { ['play', 'closer', 'wider', 'whole', 'scrub'].forEach(function (n) { $(n).disabled = !log; }); drawPlots(); drawPanel(); speak(); later(true); }

/* ---------- page ---------- */
function docs(p) { return '../' + (W.lang === 'ro' ? 'ro/' : '') + p; }
function guide() { return docs('pages/logging.html'); }
function help() { return docs('pages/log-viewer.html'); }
function speak() {
  document.documentElement.lang = W.lang; document.title = T('Log viewer') + ' | Pursuit';
  document.querySelectorAll('[data-t]').forEach(function (n) { n.textContent = T(n.getAttribute('data-t')); });
  $('play').textContent = T(playing ? 'Pause' : 'Play'); $('play').setAttribute('data-k', playing ? 'Pause' : 'Play');
  [['theme', 'Change between light and dark'], ['home', 'Pursuit, first page'], ['scrub', 'Time in the run'], ['closer', 'Zoom in'], ['wider', 'Zoom out'], ['plots', 'Charts. The arrow keys move the time.']].forEach(function (o) { $(o[0]).setAttribute('aria-label', T(o[1])); });
  $('lang').textContent = W.lang === 'ro' ? 'EN' : 'RO'; $('lang').setAttribute('aria-label', W.lang === 'ro' ? 'English' : 'Română'); $('home').href = docs('index.html'); $('docs').href = $('docs2').href = help();
}
W.lang = (read('lang') || navigator.language || 'en').slice(0, 2) === 'ro' ? 'ro' : 'en';
$('open').onclick = function () { $('pick').click(); };
$('pick').onchange = function () { open($('pick').files); $('pick').value = ''; };
$('example').onclick = function () { asked++; var l = L.read('example.csv', L.example()); l.example = true; logs = [l]; start(l); };
$('play').onclick = function () { if (playing) { stop(); return; } var all = whole(); if (now >= all[1]) now = all[0]; playing = true; last = null; speak(); go(now, true); requestAnimationFrame(run); };
$('closer').onclick = function () { zoom(.5); }; $('wider').onclick = function () { zoom(2); }; $('whole').onclick = function () { var all = whole(); look(all[0], all[1]); };
$('scrub').oninput = function () { stop(); go(+$('scrub').value, true); };
$('lang').onclick = function () { W.lang = W.lang === 'ro' ? 'en' : 'ro'; write('lang', W.lang); rebuild(); };
$('theme').onclick = function () { var d = document.documentElement, dark = d.dataset.theme ? d.dataset.theme === 'dark' : matchMedia('(prefers-color-scheme: dark)').matches; d.dataset.theme = dark ? 'light' : 'dark'; write('theme', d.dataset.theme); };
['values', 'field', 'numbers'].forEach(function (n, i, all) {
  $('t-' + n).onclick = function () { tab = n; drawPanel(); later(true); };
  $('t-' + n).onkeydown = function (e) { var to = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? 2 : 0; if (!to) return; e.preventDefault(); tab = all[(i + to) % 3]; drawPanel(); later(true); $('t-' + tab).focus(); };
});
$('plots').addEventListener('keydown', function (e) {
  if (!log || e.target !== $('plots') || e.ctrlKey || e.metaKey || e.altKey) return; var k = e.key, all = whole();
  if (k === 'ArrowRight' || k === 'ArrowLeft') stepRow((k === 'ArrowRight' ? 1 : -1) * (e.shiftKey ? 20 : 1)); else if (k === 'Home') { stop(); go(all[0], true); } else if (k === 'End') { stop(); go(all[1], true); } else if (k === '+' || k === '=') zoom(.5); else if (k === '-') zoom(2); else if (k === ' ') $('play').click(); else return; e.preventDefault();
});
/* The scrub bar moves in rows, not in steps of the browser. */
$('scrub').addEventListener('keydown', function (e) { if (!log) return; var n = {ArrowRight: 1, ArrowUp: 1, ArrowLeft: -1, ArrowDown: -1, PageUp: 20, PageDown: -20}[e.key]; if (n) { e.preventDefault(); stepRow(n); } });
var over = 0;
function files(e) { return e.dataTransfer && Array.prototype.indexOf.call(e.dataTransfer.types, 'Files') >= 0; }
document.addEventListener('dragenter', function (e) { if (files(e)) { over++; document.body.classList.add('drop'); } });
document.addEventListener('dragleave', function (e) { if (files(e) && --over <= 0) { over = 0; document.body.classList.remove('drop'); } });
document.addEventListener('dragover', function (e) { if (files(e)) e.preventDefault(); });
document.addEventListener('drop', function (e) { if (!files(e)) return; e.preventDefault(); over = 0; document.body.classList.remove('drop'); open(e.dataTransfer.files); });
new ResizeObserver(function () { later(); }).observe($('stage')); new ResizeObserver(function () { later(); }).observe($('panel'));
rebuild(); window.KodiLogPage = {state: function () { return {log: log, places: places, spot: spot, view: view, now: now}; }};
})();
