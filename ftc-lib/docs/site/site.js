(function () {
'use strict';
var root = document.documentElement.dataset.root, calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
/* The words of the interface in the language of the page. English is the key. */
var words = window.WORDS || {};
function T(s) { return words[s] || s; }
function tr(html) { return html.replace(/\{\{([^}]+)\}\}/g, function (all, s) { return T(s); }); }
function $(q, at) { return (at || document).querySelector(q); }
function all(q, at) { return Array.prototype.slice.call((at || document).querySelectorAll(q)); }
function clamp(v, a, b) { return Math.max(a, Math.min(b, v)); }
function esc(s) { return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;'); }

/* ---------- theme, menu, copy ---------- */
$('#theme').onclick = function () {
  var now = document.documentElement.dataset.theme || (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
  var next = now === 'dark' ? 'light' : 'dark';
  document.documentElement.dataset.theme = next;
  try { localStorage.setItem('pursuit-theme', next); } catch (e) { /* private window */ }
};
var menu = $('#menu');
function drawer(open) { document.body.classList.toggle('drawer', open); menu.setAttribute('aria-expanded', open); }
menu.onclick = function () { drawer(!document.body.classList.contains('drawer')); };
var here = $('#side [aria-current]');
if (here) $('#side').scrollTop = Math.max(0, here.offsetTop - 260);

function copy(text, button) {
  function done(word) { var old = button.dataset.word || (button.dataset.word = button.textContent); button.textContent = word; setTimeout(function () { button.textContent = old; }, 1600); }
  function byHand() {
    var box = document.createElement('textarea');
    box.value = text; box.style.cssText = 'position:fixed;opacity:0'; document.body.appendChild(box); box.select();
    var ok = false; try { ok = document.execCommand('copy'); } catch (e) { ok = false; }
    box.remove(); done(ok ? T('Copied') : T('Select it by hand'));
  }
  if (navigator.clipboard && window.isSecureContext) navigator.clipboard.writeText(text).then(function () { done(T('Copied')); }, byHand); else byHand();
}
document.addEventListener('click', function (e) {
  var b = e.target.closest('.copy,.copyfile');
  if (b) copy(b.dataset.file || $('code', b.closest('figure')).textContent, b);
  if (document.body.classList.contains('drawer') && !e.target.closest('#side,#menu')) drawer(false);
});

/* ---------- page contents ---------- */
var toc = all('aside a'), marks = toc.map(function (a) { return document.getElementById(decodeURIComponent(a.hash.slice(1))); });
function spy() {
  var at = 0;
  marks.forEach(function (m, i) { if (m && m.getBoundingClientRect().top < 130) at = i; });
  if (innerHeight + scrollY >= document.body.scrollHeight - 4 && scrollY > 0) at = marks.length - 1;
  toc.forEach(function (a, i) { a.classList.toggle('on', i === at); });
}
if (toc.length) { addEventListener('scroll', spy, {passive: true}); spy(); }

/* ---------- cards ---------- */
/* Every link to a page, a part of a page, a class, a method or a word shows the line that the search has for it. */
var card = document.createElement('div'), entries = {}, base = new URL(root || './', location.href).href, wait = 0, shown = null;
card.id = 'card'; card.hidden = true; card.setAttribute('role', 'tooltip'); document.body.appendChild(card);
window.INDEX.forEach(function (e) { if (!entries[e[2]]) entries[e[2]] = e; });
function entryOf(a) {
  if (a.dataset.h) return entries[a.dataset.h];
  var url = a.href.split('?')[0];
  return url.indexOf(base) === 0 ? entries[decodeURIComponent(url.slice(base.length)).replace(/^$|\/$/, function (s) { return s + 'index.html'; })] : null;
}
function brief(text) {
  if (text.length <= 230) return text;
  var cut = text.slice(0, 230), end = Math.max(cut.lastIndexOf('. '), cut.lastIndexOf('? '));
  return end > 90 ? cut.slice(0, end + 1) : cut.slice(0, cut.lastIndexOf(' ')) + '…';
}
function showCard(a) {
  var e = entryOf(a);
  if (!e || !e[3]) return;
  card.innerHTML = '<b>' + esc(e[0]) + '</b><small>' + esc(e[1]) + '</small>' + (e[4] ? '<code>' + esc(e[4]) + '</code>' : '') + '<p>' + esc(brief(e[3])) + '</p>';
  card.hidden = false; shown = a;
  var r = a.getClientRects()[0] || a.getBoundingClientRect(), h = card.offsetHeight, w = card.offsetWidth, wide = document.documentElement.clientWidth;
  var beside = a.closest('#side') && r.right + w + 24 < wide;
  card.style.left = (beside ? r.right + 12 : clamp(r.left, 12, wide - w - 12)) + scrollX + 'px';
  card.style.top = (beside ? clamp(r.top, 70, Math.max(70, innerHeight - h - 12)) : r.top > h + 80 ? r.top - h - 8 : r.bottom + 8) + scrollY + 'px';
  a.setAttribute('aria-describedby', 'card');
}
function hideCard() { clearTimeout(wait); card.hidden = true; if (shown) shown.removeAttribute('aria-describedby'); shown = null; }
/* A finger has no hover: a tap on a word of an example shows its card, a tap on a link opens the link. */
var finger = false;
function overCard(e) {
  var a = e.target.closest && e.target.closest(finger ? '[data-h]' : 'a[href]:not(.anchor):not(.skip):not(.logo):not([role=option]),[data-h]');
  if (a === shown && a) return;
  hideCard();
  if (a) wait = setTimeout(function () { showCard(a); }, e.type === 'focusin' ? 0 : 140);
}
document.addEventListener('mouseover', overCard);
document.addEventListener('focusin', overCard);
document.addEventListener('focusout', hideCard);
document.addEventListener('mouseleave', hideCard);
document.addEventListener('keydown', function (e) { if (e.key === 'Escape') hideCard(); });
document.addEventListener('pointerdown', function (e) { finger = e.pointerType === 'touch'; hideCard(); }, true);
document.addEventListener('pointermove', function (e) { finger = e.pointerType === 'touch'; }, {passive: true, capture: true});
addEventListener('scroll', hideCard, {passive: true, capture: true});

/* ---------- search ---------- */
var box = document.createElement('dialog');
box.id = 'search'; box.setAttribute('aria-label', T('Search'));
box.innerHTML = tr('<input type="search" placeholder="{{Search pages, classes and methods}}" aria-label="{{Search}}" autocomplete="off" spellcheck="false" role="combobox" aria-controls="hits" aria-expanded="true"><div id="hits" role="listbox"></div><footer>{{Arrow keys to choose, Enter to open, Esc to close}}</footer>');
document.body.appendChild(box);
var field = $('input', box), hits = $('#hits'), chosen = 0;
var START = ['setup', 'lesson-drive', 'paths', 'problems', 'classes'];
function rank(entry, words) {
  var name = entry[0].toLowerCase(), text = entry[3].toLowerCase(), tail = name.split('.').pop(), score = 0;
  for (var i = 0; i < words.length; i++) {
    var w = words[i];
    if (name === w || tail === w) score += 100;
    else if (name.indexOf(w) === 0) score += 60;
    else if (tail.indexOf(w) === 0) score += 50;
    else if (name.indexOf(w) >= 0) score += 35;
    else if (text.indexOf(w) >= 0) score += entry[2].indexOf('api/') === 0 ? 4 : 12;
    else return 0;
  }
  if (entry[2].indexOf('api/') !== 0) score += 14;
  if (entry[2].indexOf('#') < 0) score += 8;
  return score - name.length / 50;
}
function mark(text, words) {
  var safe = words.map(function (w) { return w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'); }).filter(Boolean).join('|');
  if (!safe) return esc(text);
  return text.split(new RegExp('(' + safe + ')', 'ig')).map(function (p, i) { return i % 2 ? '<mark>' + esc(p) + '</mark>' : esc(p); }).join('');
}
function near(text, words) {
  var low = text.toLowerCase(), at = -1;
  words.forEach(function (w) { var i = low.indexOf(w); if (i >= 0 && (at < 0 || i < at)) at = i; });
  return at > 60 ? '…' + text.slice(at - 30) : text;
}
function search() {
  var words = field.value.toLowerCase().split(/\s+/).filter(Boolean), found;
  if (words.length) {
    found = window.INDEX.map(function (e) { return [rank(e, words), e]; }).filter(function (x) { return x[0] > 0; })
      .sort(function (a, b) { return b[0] - a[0]; }).slice(0, 30).map(function (x) { return x[1]; });
  } else found = START.map(function (slug) { return window.INDEX.filter(function (e) { return e[2].replace('ro/', '') === 'pages/' + slug + '.html'; })[0]; }).filter(Boolean);
  hits.innerHTML = found.map(function (e, i) {
    return '<a role="option" id="hit' + i + '" tabindex="-1" href="' + root + esc(e[2]) + '"><b>' + mark(e[0], words) + '</b><small>' + esc(e[1]) + '</small><p>' + mark(near(e[3], words), words) + '</p></a>';
  }).join('') || '<p class="none">' + T('Nothing found. Try a shorter word, such as “path” or “motor”.') + '</p>';
  hits.scrollTop = 0; choose(0);
}
function choose(i) {
  var list = all('a', hits);
  if (!list.length) { field.removeAttribute('aria-activedescendant'); return; }
  chosen = (i + list.length) % list.length;
  list.forEach(function (a, n) { a.classList.toggle('on', n === chosen); a.setAttribute('aria-selected', n === chosen); });
  field.setAttribute('aria-activedescendant', 'hit' + chosen);
  list[chosen].scrollIntoView({block: 'nearest'});
}
function openSearch() { if (!box.open) { field.value = ''; search(); box.showModal(); field.focus(); } }
$('#find').onclick = openSearch;
field.oninput = search;
field.onkeydown = function (e) {
  if (e.key === 'ArrowDown') { choose(chosen + 1); e.preventDefault(); }
  if (e.key === 'ArrowUp') { choose(chosen - 1); e.preventDefault(); }
  if (e.key === 'Enter') { var a = all('a', hits)[chosen]; if (a) { box.close(); location.href = a.href; } }
};
hits.addEventListener('click', function (e) { if (e.target.closest('a')) box.close(); });
box.addEventListener('click', function (e) { if (e.target === box) box.close(); });
document.addEventListener('keydown', function (e) {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); openSearch(); }
  if (e.key === '/' && !/INPUT|SELECT|TEXTAREA/.test(document.activeElement.tagName)) { e.preventDefault(); openSearch(); }
  if (e.key === 'Escape' && document.body.classList.contains('drawer')) { drawer(false); menu.focus(); }
});

/* ---------- the library's path maths, copied from the Java code ---------- */
var FIELD = 3.6576, LIMITS = {vMax: 1.85, accel: 2.65, decel: 2.85, lateral: 2.40, kGvf: 2.50, kHeading: 4.20, maxOmega: 5.2};
function wrap(a) { return Math.atan2(Math.sin(a), Math.cos(a)); }
/* QuinticBezier.fromWaypointsAutoC2 */
function curve(a, va, b, vb) {
  if (Math.hypot(va.x, va.y) < 1e-6) va = {x: b.x - a.x, y: b.y - a.y};
  if (Math.hypot(vb.x, vb.y) < 1e-6) vb = {x: b.x - a.x, y: b.y - a.y};
  var p1 = {x: a.x + va.x / 5, y: a.y + va.y / 5}, p4 = {x: b.x - vb.x / 5, y: b.y - vb.y / 5};
  var c = {p: [a, p1, {x: 2 * p1.x - a.x, y: 2 * p1.y - a.y}, {x: 2 * p4.x - b.x, y: 2 * p4.y - b.y}, p4, b], s: [], n: 128};
  var last = at(c, 0), sum = 0;
  for (var i = 0; i <= c.n; i++) {
    for (var j = 1; i && j <= 4; j++) { var q = at(c, (i - 1 + j / 4) / c.n); sum += Math.hypot(q.x - last.x, q.y - last.y); last = q; }
    c.s.push({s: sum, k: bend(c, i / c.n)});
  }
  c.length = sum;
  return c;
}
function mix(points, t) {
  while (points.length > 1) points = points.slice(1).map(function (p, i) { return {x: points[i].x * (1 - t) + p.x * t, y: points[i].y * (1 - t) + p.y * t}; });
  return points[0];
}
function diff(points) { var n = points.length - 1; return points.slice(1).map(function (p, i) { return {x: n * (p.x - points[i].x), y: n * (p.y - points[i].y)}; }); }
function at(c, t) { return mix(c.p, t); }
function slope(c, t) { return mix(diff(c.p), t); }
function bend(c, t) { var d = slope(c, t), e = mix(diff(diff(c.p)), t); return (d.x * e.y - d.y * e.x) / Math.pow(Math.max(Math.hypot(d.x, d.y), 1e-6), 3); }
function lengthAt(c, t) { var f = clamp(t, 0, 1) * c.n, i = Math.min(c.n - 1, Math.floor(f)); return c.s[i].s + (c.s[i + 1].s - c.s[i].s) * (f - i); }
function closest(c, p, from, to) {
  var best = from, score = 1e9, step = (to - from) / 60, t, i, q, d;
  for (var round = 0; round < 3; round++) {
    var mid = best, lo = round ? mid - step : from, span = round ? 2 * step : to - from;
    for (i = 0; i <= 60; i++) { t = clamp(lo + span * i / 60, 0, 1); q = at(c, t); d = (q.x - p.x) * (q.x - p.x) + (q.y - p.y) * (q.y - p.y); if (d < score) { score = d; best = t; } }
    step = span / 60;
  }
  return best;
}
/* GuidedVectorField.computeInto */
function steer(c, t, p, k) {
  var b = at(c, t), d = slope(c, t), n = Math.max(Math.hypot(d.x, d.y), 1e-9), tx = d.x / n, ty = d.y / n;
  var off = (p.x - b.x) * -ty + (p.y - b.y) * tx, e = k * off, m = 1 / Math.sqrt(1 + e * e);
  return {x: (tx + e * ty) * m, y: (ty - e * tx) * m, off: off};
}
/* VelocityEnvelope.computeTargetSpeed */
function speedLimit(c, t, L, end) {
  var s = lengthAt(c, t), v = Math.min(L.vMax, Math.sqrt(end * end + 2 * L.decel * Math.max(0, c.length - s)), Math.sqrt(L.lateral / Math.max(Math.abs(bend(c, t)), 1e-5)));
  for (var i = Math.max(0, Math.floor(t * c.n)); i <= c.n; i++) if (c.s[i].s >= s) v = Math.min(v, Math.sqrt(L.lateral / Math.max(Math.abs(c.s[i].k), 1e-5) + 2 * L.decel * (c.s[i].s - s)));
  return Math.max(0, v);
}
window.FtcLibDocs = {curve: curve, at: at, bend: bend, lengthAt: lengthAt, closest: closest, steer: steer, speedLimit: speedLimit, LIMITS: LIMITS};

/* ---------- drawing ---------- */
var NS = 'http://www.w3.org/2000/svg';
function el(kind, attrs, into) { var e = document.createElementNS(NS, kind); set(e, attrs); if (into) into.appendChild(e); return e; }
function set(e, attrs) { for (var a in attrs) e.setAttribute(a, attrs[a]); return e; }
/* The field in meters. +x is to the right and +y is up, so the drawing is flipped once here. */
function drawField(into, label, x0, y0, w, h) {
  var svg = el('svg', {viewBox: x0 + ' ' + -(y0 + h) + ' ' + w + ' ' + h, role: 'group', 'aria-label': label}, into), g = el('g', {transform: 'scale(1,-1)'}, svg);
  var tiles = el('g', {stroke: '#fff', 'stroke-width': .008, opacity: .34}, g);
  for (var i = 0; i <= 6; i++) {
    var v = i * FIELD / 6;
    if (v >= x0 - .01 && v <= x0 + w + .01) el('path', {d: 'M' + v + ' ' + Math.max(0, y0) + 'V' + Math.min(FIELD, y0 + h)}, tiles);
    if (v >= y0 - .01 && v <= y0 + h + .01) el('path', {d: 'M' + Math.max(0, x0) + ' ' + v + 'H' + Math.min(FIELD, x0 + w)}, tiles);
  }
  g.point = function (e) { var m = g.getScreenCTM().inverse(); return {x: e.clientX * m.a + e.clientY * m.c + m.e, y: e.clientX * m.b + e.clientY * m.d + m.f}; };
  return g;
}
function drawRobot(into, size, color) {
  var g = el('g', {}, into), s = size || .42, c = color || '#1f0a16';
  el('rect', {x: -s / 2, y: -s / 2, width: s, height: s, rx: .045, fill: c}, g);
  [[1, 1], [1, -1], [-1, 1], [-1, -1]].forEach(function (w) { el('rect', {x: w[0] * s * .34 - s * .13, y: w[1] * s * .5 - s * .07, width: s * .26, height: s * .14, rx: .015, fill: '#fff', stroke: c, 'stroke-width': .012}, g); });
  el('path', {d: 'M' + s * .32 + ' 0L' + s * .02 + ' ' + s * .2 + 'V' + -s * .2 + 'Z', fill: '#b3fa3c'}, g);
  g.put = function (p) { set(g, {transform: 'translate(' + p.x + ' ' + p.y + ') rotate(' + p.h * 180 / Math.PI + ')'}); };
  return g;
}
function trace(curves) { return curves.map(function (c, n) { var d = ''; for (var i = n ? 1 : 0; i <= 60; i++) { var p = at(c, i / 60); d += (d || n ? 'L' : 'M') + p.x.toFixed(4) + ' ' + p.y.toFixed(4); } return d; }).join(''); }
/* A thing on the field that mouse, finger and arrow keys can move. */
function handle(into, field, label, square, move) {
  var g = el('g', {class: 'grab', tabindex: 0, role: 'button', 'aria-label': label}, into);
  el('circle', {r: .16, fill: 'transparent'}, g);
  if (square) el('rect', {class: 'ring', x: -.045, y: -.045, width: .09, height: .09, fill: '#1f0a16', stroke: '#fff', 'stroke-width': .015}, g);
  else el('circle', {class: 'ring', r: .075, fill: '#fff', stroke: '#1f0a16', 'stroke-width': .022}, g);
  g.onpointerdown = function (e) { g.setPointerCapture(e.pointerId); g.focus({preventScroll: true}); e.preventDefault(); e.stopPropagation(); };
  g.onpointermove = function (e) { if (g.hasPointerCapture(e.pointerId)) move(field.point(e)); };
  g.onkeydown = function (e) {
    var step = e.shiftKey ? .2 : .05, d = {ArrowLeft: [-step, 0], ArrowRight: [step, 0], ArrowUp: [0, step], ArrowDown: [0, -step]}[e.key];
    if (d) { move({x: g.at.x + d[0], y: g.at.y + d[1]}); e.preventDefault(); }
  };
  g.put = function (p) { g.at = p; set(g, {transform: 'translate(' + p.x + ' ' + p.y + ')'}); };
  return g;
}
function frames(step) {
  var last = 0, live = false, id = 0;
  function tick(now) { if (!live) return; var dt = last ? Math.min(.05, (now - last) / 1000) : .016; last = now; if (step(dt) === false) { live = false; return; } id = requestAnimationFrame(tick); }
  return {start: function () { if (!live) { live = true; last = 0; id = requestAnimationFrame(tick); } }, stop: function () { live = false; cancelAnimationFrame(id); }, running: function () { return live; }};
}
/* A simple stand-in for robot and follower: the same direction and speed limits, no friction, no slip. */
function Runner(curves, limits, heading) {
  var seg = 0, t = 0, v = .2, first = at(curves[0], 0);
  var me = {x: first.x, y: first.y, h: heading(0, 0, first), time: 0, off: 0, v: 0, done: false};
  me.step = function (dt) {
    var c = curves[seg], last = seg === curves.length - 1, end = !last ? limits.vMax : 0;
    if (end) end = Math.min(end, speedLimit(curves[seg + 1], 0, limits, seg + 2 < curves.length ? limits.vMax : 0));
    t = closest(c, me, Math.max(0, t - .02), Math.min(1, t + .24));
    var u = steer(c, t, me, limits.kGvf), stop = at(c, 1), left = Math.hypot(stop.x - me.x, stop.y - me.y);
    v = Math.min(v + limits.accel * dt, speedLimit(c, t, limits, end));
    if (last && left < .16) { v = Math.min(limits.vMax, 4 * left); u = {x: (stop.x - me.x) / Math.max(left, 1e-6), y: (stop.y - me.y) / Math.max(left, 1e-6), off: u.off}; }
    me.x += u.x * v * dt; me.y += u.y * v * dt; me.off = u.off; me.v = v;
    var turn = wrap(heading(seg, t, me) - me.h);
    me.h = wrap(me.h + clamp(turn * limits.kHeading * 2, -limits.maxOmega, limits.maxOmega) * dt);
    me.time += dt;
    if (t > .995 && !last) { seg++; t = 0; }
    me.done = last && left < .012 && Math.abs(turn) < .04 || me.time > 25;
    return me;
  };
  return me;
}

/* ---------- live parts of the pages ---------- */
var demos = {
  hero: function (d) {
    var f = drawField(d, T('A robot following a path. Drag the white points to change it.'), -.03, .5796, FIELD + .06, 2.4984);
    var pts = [{x: .42, y: 1.02}, {x: 1.9, y: 2.42}, {x: 3.2, y: 1.2}], v = [{x: 2.4, y: -.3}, {x: 2, y: .3}, {x: .8, y: -2}];
    var line = el('path', {fill: 'none', stroke: '#b3fa3c', 'stroke-width': .055, 'stroke-linecap': 'round'}, f), curves, run, wait = 0;
    var bot = drawRobot(f);
    function face(s, t) { var q = slope(curves[s], t); return Math.atan2(q.y, q.x); }
    function build() { curves = [curve(pts[0], v[0], pts[1], v[1]), curve(pts[1], v[1], pts[2], v[2])]; set(line, {d: trace(curves)}); run = Runner(curves, Object.assign({}, LIMITS, {vMax: 1.1}), face); hs.forEach(function (h, i) { h.put(pts[i]); }); bot.put(run); }
    var hs = pts.map(function (p, i) { return handle(f, f, [T('Start of the path'), T('Middle of the path'), T('End of the path')][i], false, function (q) { pts[i] = {x: clamp(q.x, .25, FIELD - .25), y: clamp(q.y, .8, 2.8)}; build(); }); });
    f.appendChild(bot); bot.style.pointerEvents = 'none';
    build();
    if (calm) { var mid = at(curves[0], .55); bot.put({x: mid.x, y: mid.y, h: face(0, .55)}); return; }
    var loop = frames(function (dt) { if (run.done) { wait += dt; if (wait > 1) { wait = 0; build(); } } else bot.put(run.step(dt)); });
    seen(d, loop);
  },
  path: function (d) {
    var pts = [{x: .6, y: .6, vx: 2.2, vy: 0}, {x: 2.1, y: 1.7, vx: 1.4, vy: 1.4}, {x: 3, y: 3, vx: 0, vy: 1.6}], mode = 'tangent', angle = 90, goal = {x: 1, y: 3}, push = 0, curves, run, best;
    var split = add(d, '<div class="split"></div>'), left = add(split, '<div></div>'), right = add(split, '<div></div>');
    var f = drawField(left, T('Field with a path. Points can be dragged or moved with the arrow keys.'), -.06, -.06, FIELD + .12, FIELD + .12);
    var line = el('path', {fill: 'none', stroke: '#b3fa3c', 'stroke-width': .05, 'stroke-linecap': 'round'}, f), arms = el('path', {stroke: '#fff', 'stroke-width': .014, fill: 'none'}, f), trail = el('path', {fill: 'none', stroke: '#fff', 'stroke-width': .02, 'stroke-dasharray': '.05 .04'}, f);
    var bot = drawRobot(f), hand = el('g', {}, f);
    right.innerHTML = tr('<dl><dt>{{Length}}</dt><dd data-o=len></dd><dt>{{Time, simulated}}</dt><dd data-o=time></dd><dt>{{Speed}}</dt><dd data-o=v></dd><dt>{{Beside the path}}</dt><dd data-o=off></dd></dl>' +
      '<div class=row><label>{{Robot looks}} <select><option value=tangent>{{along the path}}</option><option value=constant>{{in one direction}}</option><option value=linear>{{and turns on the way}}</option><option value=lock>{{at a point}}</option></select></label></div>' +
      '<div class=row data-o=angle><label>{{Heading}} <input type=range min=-180 max=180 step=5 value=90><output></output></label></div>' +
      '<div class=row><button data-b=run>{{Drive}}</button><button data-b=push>{{Push the robot}}</button></div><div class=row><button class=off data-b=add>{{Add a point}}</button><button class=off data-b=del>{{Remove the last}}</button></div>');
    var out = {}; all('[data-o]', right).forEach(function (o) { out[o.dataset.o] = o; });
    var code = add(d, '<figure class=code><figcaption><span>{{Java for this path}}</span><button class=copy>{{Copy}}</button></figcaption><pre><code></code></pre></figure>');
    add(d, '<p class=hint>{{This is a simplified simulation with a perfect robot. It uses the library’s formulas for the direction and the speed, and the default limits. The time on a real robot will be longer.}}</p>');
    function head(s, t, p) {
      var q = slope(curves[s], t), n = curves.length;
      if (mode === 'constant') return angle * Math.PI / 180;
      if (mode === 'lock') return Math.atan2(goal.y - p.y, goal.x - p.x);
      if (mode === 'linear') { var a = startHeading(); return a + wrap(angle * Math.PI / 180 - a) * (s + lengthAt(curves[s], t) / curves[s].length) / n; }
      return Math.atan2(q.y, q.x);
    }
    function startHeading() { return mode === 'constant' ? angle * Math.PI / 180 : mode === 'lock' ? Math.atan2(goal.y - pts[0].y, goal.x - pts[0].x) : Math.atan2(pts[0].vy, pts[0].vx); }
    function n2(v) { return (Math.abs(v) < .005 ? 0 : v).toFixed(2); }
    function vec(x, y) { return 'Vec2d.of(' + n2(x) + ', ' + n2(y) + ')'; }
    function deg(r) { return 'Math.toRadians(' + (Math.round(wrap(r) * 1800 / Math.PI) / 10).toFixed(1) + ')'; }
    function java() {
      var s = 'KodiPathChain path = KodiPathChain.builder(\n                Pose2d.of(' + n2(pts[0].x) + ', ' + n2(pts[0].y) + ', ' + deg(startHeading()) + '))\n', a = startHeading();
      for (var i = 1; i < pts.length; i++) {
        var p = pts[i], o = pts[i - 1];
        s += '        .hermiteQuinticTo(' + vec(p.x, p.y) + ',\n                ' + vec(o.vx, o.vy) + ', ' + vec(p.vx, p.vy) + ')\n';
        if (mode === 'constant') s += '        .withConstantHeading(' + deg(angle * Math.PI / 180) + ')\n';
        if (mode === 'lock') s += '        .withTargetLock(' + vec(goal.x, goal.y) + ')\n';
        if (mode === 'linear') s += '        .withLinearHeading(' + deg(a + wrap(angle * Math.PI / 180 - a) * i / (pts.length - 1)) + ')\n';
        if (i < pts.length - 1) s += '        .withEndVelocity(' + LIMITS.vMax + ')\n';
      }
      return s + '        .build();';
    }
    function hands() {
      hand.textContent = '';
      pts.forEach(function (p, i) {
        p.dir = handle(hand, f, T('Direction at point') + ' ' + (i + 1), true, function (q) { p.vx = clamp((q.x - p.x) * 5, -6, 6); p.vy = clamp((q.y - p.y) * 5, -6, 6); build(); });
        p.dot = handle(hand, f, T('Point') + ' ' + (i + 1), false, function (q) { p.x = clamp(q.x, 0, FIELD); p.y = clamp(q.y, 0, FIELD); build(); });
      });
      if (mode === 'lock') { goal.dot = handle(hand, f, T('Point to look at'), false, function (q) { goal.x = clamp(q.x, 0, FIELD); goal.y = clamp(q.y, 0, FIELD); build(); }); el('path', {d: 'M-.12 0H.12M0 -.12V.12', stroke: '#1f0a16', 'stroke-width': .02}, goal.dot); }
    }
    function build() {
      curves = pts.slice(1).map(function (p, i) { var o = pts[i]; return curve(o, {x: o.vx, y: o.vy}, p, {x: p.vx, y: p.vy}); });
      loop.stop(); push = 0; set(line, {d: trace(curves)}); set(trail, {d: ''});
      set(arms, {d: pts.map(function (p) { return 'M' + p.x + ' ' + p.y + 'L' + (p.x + p.vx / 5) + ' ' + (p.y + p.vy / 5); }).join('')});
      pts.forEach(function (p) { p.dot.put({x: p.x, y: p.y}); p.dir.put({x: p.x + p.vx / 5, y: p.y + p.vy / 5}); });
      if (mode === 'lock') goal.dot.put({x: goal.x, y: goal.y});
      run = Runner(curves, LIMITS, head); bot.put(run); best = Runner(curves, LIMITS, head);
      while (!best.done) best.step(.01);
      out.len.textContent = curves.reduce(function (a, c) { return a + c.length; }, 0).toFixed(2) + ' m';
      out.time.textContent = best.time > 25 ? T('does not arrive') : best.time.toFixed(1) + ' s'; out.v.textContent = '0.00 m/s'; out.off.textContent = '0 cm';
      out.angle.style.display = mode === 'constant' || mode === 'linear' ? '' : 'none'; $('output', out.angle).textContent = angle + '°';
      $('code', code).textContent = java();
    }
    var way = '';
    var loop = frames(function (dt) {
      if (push > 0) { var u = push * dt * 3; run.x += u; run.y -= u; push = Math.max(0, push - dt * 4); }
      run.step(dt); bot.put(run); way += (way ? 'L' : 'M') + run.x.toFixed(3) + ' ' + run.y.toFixed(3); set(trail, {d: way});
      out.v.textContent = run.v.toFixed(2) + ' m/s'; out.off.textContent = Math.abs(run.off * 100).toFixed(0) + ' cm';
      return !run.done;
    });
    $('select', right).onchange = function () { mode = this.value; hands(); build(); };
    $('input', right).oninput = function () { angle = +this.value; build(); };
    right.onclick = function (e) {
      var b = e.target.dataset.b;
      if (b === 'run') { build(); way = ''; loop.start(); }
      if (b === 'push') { if (!loop.running()) { build(); way = ''; loop.start(); } push = 1; }
      if (b === 'add') { var l = pts[pts.length - 1]; addPoint({x: clamp(l.x > 1.8 ? l.x - .8 : l.x + .8, .2, 3.4), y: clamp(l.y > 1.8 ? l.y - .6 : l.y + .6, .2, 3.4)}); }
      if (b === 'del' && pts.length > 2) { pts.pop(); hands(); build(); }
    };
    function addPoint(q) { if (pts.length > 8) return; var l = pts[pts.length - 1]; pts.push({x: q.x, y: q.y, vx: q.x - l.x, vy: q.y - l.y}); hands(); build(); }
    f.ownerSVGElement.ondblclick = function (e) { if (!e.target.closest('.grab')) addPoint(f.point(e)); };
    hands(); build();
  },
  drive: function (d) {
    var x = 1.2, y = 0, w = 0, split = add(d, '<div class="split"></div>');
    var svg = el('svg', {viewBox: '-1.5 -1.5 3 3', role: 'group', 'aria-label': T('Drag the dot to choose the direction')}, split), g = el('g', {transform: 'rotate(-90) scale(1,-1)'}, svg);
    g.point = function (e) { var m = g.getScreenCTM().inverse(); return {x: e.clientX * m.a + e.clientY * m.c + m.e, y: e.clientX * m.b + e.clientY * m.d + m.f}; };
    el('circle', {r: 1.4, fill: 'none', stroke: '#fff', 'stroke-width': .012, opacity: .5}, g);
    el('rect', {x: -.5, y: -.42, width: 1, height: .84, rx: .05, fill: '#1f0a16'}, g);
    el('path', {d: 'M.42 0L.2 .14V-.14Z', fill: '#b3fa3c'}, g);
    var wheels = [[.36, .54], [.36, -.54], [-.36, .54], [-.36, -.54]].map(function (p) { el('rect', {x: p[0] - .2, y: p[1] - .08, width: .4, height: .16, rx: .03, fill: '#fff', stroke: '#1f0a16', 'stroke-width': .02}, g); return {bar: el('path', {stroke: '#b3fa3c', 'stroke-width': .07, fill: 'none'}, g), p: p}; });
    var arrow = el('path', {stroke: '#b3fa3c', 'stroke-width': .05, fill: 'none', 'stroke-linecap': 'round'}, g);
    var dot = handle(g, g, T('Direction'), false, function (q) { var n = Math.max(1, Math.hypot(q.x, q.y) / 1.4); x = q.x / n; y = q.y / n; draw(); });
    var right = add(split, '<div><dl><dt>{{Front left}}</dt><dd></dd><dt>{{Front right}}</dt><dd></dd><dt>{{Back left}}</dt><dd></dd><dt>{{Back right}}</dt><dd></dd></dl><div class=row><label>{{Turn}} <input type=range min=-4 max=4 step=.25 value=0><output></output></label></div><div class=row><button>{{Forward}}</button><button>{{Left}}</button><button>{{Turn left}}</button></div></div>');
    function draw() {
      if (Math.abs(x) < .06) x = 0; if (Math.abs(y) < .06) y = 0;
      var r = w * .35, p = [x - y - r, x + y + r, x + y - r, x - y + r], top = Math.max(1.7, Math.abs(p[0]), Math.abs(p[1]), Math.abs(p[2]), Math.abs(p[3]));
      all('dd', right).forEach(function (o, i) { o.textContent = (Math.abs(p[i]) < .005 ? 0 : p[i] / top).toFixed(2); });
      wheels.forEach(function (o, i) { set(o.bar, {d: 'M' + o.p[0] + ' ' + o.p[1] * 1.42 + 'h' + p[i] / top * .6}); });
      set(arrow, {d: 'M0 0L' + x + ' ' + y}); dot.put({x: x, y: y}); $('output', right).textContent = w.toFixed(2) + ' rad/s';
    }
    $('input', right).oninput = function () { w = +this.value; draw(); };
    all('button', right).forEach(function (b, i) { b.onclick = function () { x = i ? 0 : 1.2; y = i === 1 ? 1.2 : 0; w = i === 2 ? 3 : 0; $('input', right).value = w; draw(); }; });
    draw();
  },
  loop: function (d) {
    var steps = [[T('Forget old readings'), T('The hub’s stored values are cleared, so nothing old is used.')], [T('Read sensors'), T('<b>readSensors</b> of every subsystem.')], [T('Run commands'), T('First the buttons are checked, then every active command runs once.')], [T('Decide'), T('<b>compute</b> of every subsystem.')], [T('Check the battery'), T('The power for each group is updated.')], [T('Move motors'), T('<b>writeActuators</b> of every subsystem sends the new power.')]], i = 0;
    var list = add(d, '<ol>' + steps.map(function (s, n) { return '<li><b>' + (n + 1) + '</b><b>' + s[0] + '</b><span>' + s[1] + '</span></li>'; }).join('') + '</ol>');
    var row = add(d, '<div class=row><button>{{Next step}}</button><span role=status></span></div>'), loops = 0;
    function draw() { all('li', list).forEach(function (l, n) { l.classList.toggle('on', n === i); }); $('span', row).textContent = T('Loop') + ' ' + (loops + 1) + ', ' + T('step') + ' ' + (i + 1); }
    $('button', row).onclick = function () { i++; if (i === steps.length) { i = 0; loops++; } draw(); };
    draw();
  },
  button: function (d) {
    var down = false, held = 0, since = 0, hold = false, log = [];
    var big = add(d, '<button class=big>{{Press or hold me}}</button>'), bar = add(d, '<div class=bar><b>{{Held}}</b><span><i></i></span><output></output></div>'), say = add(d, '<p role=status></p>');
    function draw(word) { $('i', bar).style.width = clamp(held / .5, 0, 1) * 100 + '%'; $('output', bar).textContent = held.toFixed(2) + ' s'; if (word) { log.unshift(word); log.length = Math.min(log.length, 3); } say.innerHTML = log.length ? '<b>' + log[0] + '</b>' + log.slice(1).map(function (l) { return '<br>' + l; }).join('') : T('Under 0.25 s the tap command starts when you let go. From 0.25 s on the hold command runs until you let go.'); }
    function clock() { held = (performance.now() - since) / 1000; if (!hold && held >= .25) { hold = true; draw(T('The hold command starts')); } else draw(); }
    var loop = frames(clock);
    function press() { if (down) return; down = true; held = 0; since = performance.now(); hold = false; loop.start(); }
    function release() { if (!down) return; clock(); down = false; loop.stop(); draw(hold ? T('The hold command is stopped') : T('The tap command starts')); }
    big.onpointerdown = function (e) { big.setPointerCapture(e.pointerId); press(); };
    big.onpointerup = big.onpointercancel = big.onblur = release;
    big.onkeydown = function (e) { if ((e.key === ' ' || e.key === 'Enter') && !e.repeat) press(); };
    big.onkeyup = function (e) { if (e.key === ' ' || e.key === 'Enter') release(); };
    big.oncontextmenu = function (e) { e.preventDefault(); };
    draw();
  },
  lift: function (d) {
    var goal = .4, svg = el('svg', {viewBox: '0 0 640 280', role: 'img', 'aria-label': T('The height of a lift over time')}, d), g = el('g', {fill: 'none', stroke: '#fff'}, svg);
    function px(t) { return 52 + t * 285; } function py(h) { return 240 - h * 400; }
    el('path', {d: 'M52 12V240H630', 'stroke-width': 1.5}, g);
    el('path', {d: 'M52 ' + py(goal) + 'H630', 'stroke-width': 1.5, 'stroke-dasharray': '7 6'}, g);
    [[46, py(goal) + 5, '40 cm', 'end'], [46, 245, '0', 'end'], [px(1), 264, '1 s', 'middle'], [px(2), 264, '2 s', 'middle']].forEach(function (t) { el('text', {x: t[0], y: t[1], 'text-anchor': t[3], stroke: 'none'}, svg).textContent = t[2]; });
    var line = el('path', {stroke: '#b3fa3c', 'stroke-width': 4, 'stroke-linejoin': 'round'}, g);
    var kinds = [[T('Too weak'), 1.5, 0, .12], [T('Without holding power'), 8, .5, 0], [T('It swings'), 16, 0, .12], [T('Good'), 8, .5, .12]];
    var row = add(d, '<div class=row>' + kinds.map(function (k) { return '<button aria-pressed=false>' + k[0] + '</button>'; }).join('') + '</div>');
    var sets = add(d, '<div class=row>' + [['kP', 0, 20, .5], ['kD', 0, 1, .05], ['HOLD_POWER', 0, .3, .01]].map(function (s) { return '<label><code>' + s[0] + '</code> <input type=range min=' + s[1] + ' max=' + s[2] + ' step=' + s[3] + '><output></output></label>'; }).join('') + '</div>');
    var say = add(d, '<p class=hint role=status></p>'), hands = all('input', sets);
    function draw() {
      var k = hands.map(function (h) { return +h.value; }), h = 0, v = 0, old = 0, top = 0, path = 'M' + px(0) + ' ' + py(0);
      for (var n = 1; n <= 200; n++) {
        var p = clamp(k[2] + k[0] * (goal - h) - k[1] * (h - old) / .02, -.4, 1); old = h;
        for (var i = 0; i < 10; i++) { v += (25 * (p - .12) - 8 * v) * .002; h += v * .002; if (h < 0) { h = 0; v = Math.max(0, v); } if (h > .55) { h = .55; v = Math.min(0, v); } }
        top = Math.max(top, h); if (n <= 100) path += 'L' + px(n * .02).toFixed(1) + ' ' + py(h).toFixed(1);
      }
      set(line, {d: path});
      all('output', sets).forEach(function (o, i) { o.textContent = k[i].toFixed(2); });
      all('button', row).forEach(function (b, i) { b.setAttribute('aria-pressed', kinds[i][1] === k[0] && kinds[i][2] === k[1] && kinds[i][3] === k[2]); });
      var over = Math.max(0, top - goal) * 100, off = (h - goal) * 100;
      say.textContent = T('Highest above the target:') + ' ' + over.toFixed(1) + ' cm. ' + T('After 4 s it is off by:') + ' ' + (Math.abs(off) < .05 ? 0 : off).toFixed(1) + ' cm.';
    }
    function pick(i) { hands.forEach(function (h, n) { h.value = kinds[i][n + 1]; }); draw(); }
    all('button', row).forEach(function (b, i) { b.onclick = function () { pick(i); }; });
    sets.oninput = draw; pick(1);
  },
  battery: function (d) {
    var low = false, row = add(d, '<div class=row><label>{{Battery}} <input type=range min=8 max=13 step=.1 value=12.4><output></output></label></div>');
    var bars = [T('Scoring'), T('Drivetrain'), T('Helpers')].map(function (n) { return add(d, '<div class=bar><b>' + n + '</b><span><i></i></span><output></output></div>'); }), say = add(d, '<p role=status></p>');
    function draw() {
      var v = +$('input', row).value;
      if (!low && v < 9.6) low = true; else if (low && v >= 10.2) low = false;
      var r = clamp(v - 9.6, 0, 1), s = [12 / Math.max(v, 9), low ? .55 : v < 10.6 ? .55 + .45 * r : 1, low ? 0 : v < 10.6 ? .35 + .65 * r : 1];
      bars.forEach(function (b, i) { $('i', b).style.width = Math.min(1, s[i] / 1.34) * 100 + '%'; $('output', b).textContent = Math.round(s[i] * 100) + ' %'; });
      $('output', row).textContent = v.toFixed(1) + ' V';
      say.textContent = low ? T('The helpers are off. They start again at 10.2 V.') : v < 10.6 ? T('The drivetrain and the helpers get less.') : T('Everything runs normally.');
    }
    $('input', row).oninput = draw; draw();
  },
  mirror: function (d) {
    var p = {x: 2.5, y: .9, h: .5}, kind = 2, names = ['DIAGONAL_TRANSPOSE', 'LATERAL_X_MIRROR', 'ROTATIONAL_180'];
    var split = add(d, '<div class="split"></div>'), f = drawField(split, T('Drag the dark robot. The white one is its mirror image.'), -.06, -.06, FIELD + .12, FIELD + .12);
    var right = add(split, '<div><p>{{Drag the dark robot. The white one shows where it is for the other alliance.}}</p><div class=row>' + names.map(function (n) { return '<button>' + n + '</button>'; }).join('') + '</div><div class=row><label>{{Heading}} <input type=range min=-180 max=180 step=5 value=30></label></div><p class=hint role=status></p></div>');
    var other = drawRobot(f, .42, '#fff'), own = drawRobot(f);
    all('rect,path', other).forEach(function (e, i) { if (i) set(e, {fill: '#1f0a16'}); });
    var hand = handle(f, f, T('Robot'), false, function (q) { p.x = clamp(q.x, 0, FIELD); p.y = clamp(q.y, 0, FIELD); draw(); }); hand.style.opacity = .001;
    function draw() {
      var m = [{x: p.y, y: p.x, h: Math.PI / 2 - p.h}, {x: p.x, y: FIELD - p.y, h: -p.h}, {x: FIELD - p.x, y: FIELD - p.y, h: p.h + Math.PI}][kind];
      own.put(p); other.put(m); hand.put({x: p.x, y: p.y});
      all('button', right).forEach(function (b, i) { b.setAttribute('aria-pressed', i === kind); });
      $('.hint', right).textContent = T('Now at x') + ' ' + m.x.toFixed(2) + ' m, y ' + m.y.toFixed(2) + ' m, ' + T('heading') + ' ' + Math.round(wrap(m.h) * 180 / Math.PI) + '°';
    }
    all('button', right).forEach(function (b, i) { b.onclick = function () { kind = i; draw(); }; });
    $('input', right).oninput = function () { p.h = this.value * Math.PI / 180; draw(); };
    draw();
  },
  field: function (d) {
    var split = add(d, '<div class="split"></div>'), f = drawField(split, T('A robot on the field, driving forward'), .6, .6, 2.45, 2.45);
    var right = add(split, '<div><div class=row><label>{{Heading}} <input type=range min=-180 max=180 step=5 value=30><output></output></label></div><dl><dt>{{Heading in radians}}</dt><dd></dd><dt>{{Robot speed, forward}}</dt><dd>1.00 m/s</dd><dt>{{Field speed, x}}</dt><dd></dd><dt>{{Field speed, y}}</dt><dd></dd></dl></div>');
    var axes = el('g', {stroke: '#fff', 'stroke-width': .022, fill: 'none'}, f);
    el('path', {d: 'M.75 .75H1.35M1.27 .69L1.35 .75L1.27 .81M.75 .75V1.35M.69 1.27L.75 1.35L.81 1.27'}, axes);
    [['x', 1.42, .72], ['y', .72, 1.42]].forEach(function (t) { var e = el('text', {transform: 'translate(' + t[1] + ' ' + t[2] + ') scale(1,-1)', style: 'font-size:.13px'}, f); e.textContent = '+' + t[0]; });
    var arrow = el('path', {stroke: '#b3fa3c', 'stroke-width': .045, fill: 'none', 'stroke-linecap': 'round'}, f), bot = drawRobot(f, .5);
    function draw() {
      var a = $('input', right).value * Math.PI / 180, c = {x: 1.9, y: 1.85}, o = all('dd', right), dx = Math.cos(a), dy = Math.sin(a);
      bot.put({x: c.x, y: c.y, h: a}); var tx = c.x + dx * .85, ty = c.y + dy * .85;
      set(arrow, {d: 'M' + c.x + ' ' + c.y + 'L' + tx + ' ' + ty + 'M' + (tx - .12 * Math.cos(a - .5)) + ' ' + (ty - .12 * Math.sin(a - .5)) + 'L' + tx + ' ' + ty + 'L' + (tx - .12 * Math.cos(a + .5)) + ' ' + (ty - .12 * Math.sin(a + .5))});
      $('output', right).textContent = $('input', right).value + '°'; o[0].textContent = a.toFixed(2);
      o[2].textContent = (Math.abs(dx) < .005 ? 0 : dx).toFixed(2) + ' m/s'; o[3].textContent = (Math.abs(dy) < .005 ? 0 : dy).toFixed(2) + ' m/s';
    }
    $('input', right).oninput = draw; draw();
  }
};
function add(into, html) { var t = document.createElement('div'); t.innerHTML = tr(html); return into.appendChild(t.firstElementChild); }
function seen(d, loop) { if (window.IntersectionObserver) new IntersectionObserver(function (e) { if (e[0].isIntersecting) loop.start(); else loop.stop(); }).observe(d); else loop.start(); }
all('[data-demo]').forEach(function (d) { demos[d.dataset.demo](d); });
})();
