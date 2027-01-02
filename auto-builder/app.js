/* The page itself: field, steps, playback, files and code. */
(function () {
'use strict';
var A = window.KodiAuto, P = window.KodiPath, C = window.KodiCode, W = window.KodiWords, F = A.FIELD, D = window.KodiField, RAD = A.RAD, INCH = .0254;
var auto, sim, notes, sel = null, tab = 'steps', library = 'kodi', unit = 'cm', time = 0, playing = false, undo = [], redo = [], lastKey = '', px = .004;
function $(id) { return document.getElementById(id); }
function read(key) { try { return localStorage.getItem('pursuit-' + key); } catch (e) { return null; } }
function write(key, value) { try { localStorage.setItem('pursuit-' + key, value); } catch (e) { if (!forgets && ['auto', 'robot', 'sim'].indexOf(key) >= 0) { forgets = true; KodiNotice(T('This browser does not keep your work.'), [T('Save it as a file before you close or reload the page.')], [[T('OK')]]); } } }
var forgets = false;
/* Opens an Auto at once if all of it fits. Otherwise the person decides first. */
function take(found, open) { if (!found.lost.length) { open(found.auto); return; } KodiNotice(T('Not everything in “{0}” fits.', [found.auto.name]), found.lost.map(function (p) { return T(p[0], p[1]); }), [[T('Open anyway'), function () { open(found.auto); }], [T('Cancel')]]); }
/* Text always goes in as text, never as HTML, because names come from files. */
function put(node, props, kids) {
  Object.keys(props || {}).forEach(function (k) { var v = props[k]; if (v === null || v === undefined || v === false) return; if (k === 'text') node.textContent = v; else if (k.slice(0, 2) === 'on') node.addEventListener(k.slice(2), v); else node.setAttribute(k, v === true ? '' : v); });
  (kids || []).forEach(function (c) { if (c) node.appendChild(typeof c === 'string' ? document.createTextNode(c) : c); });
  return node;
}
function el(tag, props, kids) { return put(document.createElement(tag), props, kids); }
function sv(tag, props, kids) { return put(document.createElementNS('http://www.w3.org/2000/svg', tag), props, kids); }
function clear(n) { while (n.firstChild) n.removeChild(n.firstChild); return n; }
function icon(d) { return sv('svg', {viewBox: '0 0 24 24', 'aria-hidden': 'true'}, [sv('path', {d: d})]); }
var CROSS = 'M6 6l12 12M18 6L6 18', BACK = 'M9 14L4 9l5-5M4 9h10a6 6 0 0 1 0 12h-3', AGAIN = 'M15 14l5-5-5-5M20 9H10a6 6 0 0 0 0 12h3';
function toast(s) { var t = $('toast'); t.textContent = s; t.className = 'on'; clearTimeout(toast.timer); toast.timer = setTimeout(function () { t.className = ''; }, 3500); }

/* ---------- units ---------- */
function len(v) { return unit === 'cm' ? (v * 100).toFixed(1).replace(/\.0$/, '') : (v / INCH).toFixed(1); }
var KINDS = {
  length: {of: function () { return unit === 'cm' ? .01 : INCH; }, digits: 1, step: 1, name: function () { return unit === 'cm' ? 'cm' : 'in'; }},
  speed: {of: function () { return unit === 'cm' ? 1 : INCH; }, digits: 2, step: .1, name: function () { return unit === 'cm' ? 'm/s' : 'in/s'; }},
  accel: {of: function () { return unit === 'cm' ? 1 : INCH; }, digits: 2, step: .1, name: function () { return unit === 'cm' ? 'm/s²' : 'in/s²'; }},
  angle: {of: function () { return 1; }, digits: 1, step: 1, name: function () { return '°'; }},
  turning: {of: function () { return 1; }, digits: 0, step: 10, name: function () { return '°/s'; }},
  share: {of: function () { return .01; }, digits: 0, step: 5, name: function () { return '%'; }},
  seconds: {of: function () { return 1; }, digits: 2, step: .1, name: function () { return 's'; }}
};
function show(v, kind) { return v === null ? '' : String(+(v / kind.of()).toFixed(kind.digits)); }

/* ---------- changes ---------- */
function text() { return JSON.stringify(auto); }
/* "key" joins many small moves of the same thing into one step of Undo. */
function change(edit, key, led) {
  var before = text(); edit(auto); auto = A.clean(auto); A.tidy(auto, led);
  if (text() !== before) { if (!key || key !== lastKey) { undo.push(before); if (undo.length > 200) undo.shift(); } redo = []; lastKey = key || ''; }
  if (sel !== null && sel >= auto.steps.length) sel = auto.steps.length - 1;
  update();
}
function step(from, to) { if (!from.length) return; to.push(text()); auto = A.clean(JSON.parse(from.pop())); lastKey = ''; if (sel >= auto.steps.length) sel = null; update(); }
function update() {
  sim = A.run(auto); notes = A.check(auto, sim); time = Math.min(time, sim.total);
  write('auto', text()); drawPath(); drawBar(); later(); moveRobot();
}
/* The panel is rebuilt after the mouse button is up, so that a click is never lost, and the keyboard focus stays where it was. */
var held = false, waiting = false;
function later() { if (waiting) return; waiting = true; setTimeout(flush, 0); }
function flush() { if (held) return; waiting = false; drawPanel(); }
function release() { held = false; if (waiting) setTimeout(flush, 0); }
addEventListener('pointerdown', function (e) { held = e.button === 0; }, true);
addEventListener('keydown', release, true); addEventListener('blur', release);
['pointerup', 'pointercancel'].forEach(function (n) { addEventListener(n, release, true); });
function keep(draw) {
  var a = document.activeElement, k = a && a.getAttribute && a.getAttribute('data-f'), whole = k && a.tagName === 'INPUT' && a.selectionStart === 0 && a.selectionEnd === a.value.length;
  draw();
  if (k && document.activeElement !== a) { var n = document.querySelector('[data-f="' + k + '"]'); if (!n || n.disabled) n = document.querySelector('#steps .sel .head') || document.querySelector('#steps .head'); if (n) { n.focus({preventScroll: true}); if (whole) n.select(); } }
}
function choose(i, quiet) { sel = i; lastKey = ''; if (tab !== 'steps' && !quiet) setTab('steps'); drawPath(); later(); if (!quiet) reveal = true; }
var reveal = false;

/* ---------- form parts ---------- */
function field(label, kind, value, set, key, empty) {
  var k = KINDS[kind], input = el('input', {type: 'text', inputmode: kind === 'angle' ? 'text' : 'decimal', autocomplete: 'off', 'data-f': key, value: show(value, k)});
  function take(v) { set(v === null ? null : v * k.of()); }
  input.addEventListener('focus', function () { input.select(); });
  input.addEventListener('change', function () { var s = input.value.trim().replace(',', '.').replace(/\u2212/g, '-'); if (s === '' && empty) return take(null); if (!/^-?(\d+\.?\d*|\.\d+)$/.test(s)) { input.value = show(value, k); return; } take(+s); });
  input.addEventListener('keydown', function (e) { if (e.key !== 'ArrowUp' && e.key !== 'ArrowDown') return; var s = input.value.trim().replace(',', '.'); if (!isFinite(s) || s === '') return; e.preventDefault(); take(+(+s + (e.key === 'ArrowUp' ? 1 : -1) * k.step * (e.shiftKey ? 10 : 1)).toFixed(3)); });
  return el('label', {}, [label, el('span', {class: 'unit'}, [input, el('span', {text: k.name()})])]);
}
function word(label, value, set, key) { return el('label', {}, [label, el('input', {type: 'text', maxlength: 40, list: 'used', autocomplete: 'off', 'data-f': key, value: value, onchange: function () { set(this.value); }})]); }
function seg(label, options, value, set, key) {
  return el('div', {class: 'lab', role: 'group', 'aria-label': label}, [el('span', {text: label}), el('div', {class: 'seg'}, options.map(function (o, n) {
    return el('button', {type: 'button', 'aria-pressed': String(o[0] === value), disabled: o[2], 'data-f': key + n, text: o[1], onclick: function () { set(o[0]); }}); }))]);
}
function plain(label, run, key, off) { return el('button', {type: 'button', class: 'plain', disabled: off, 'data-f': key, text: label, onclick: run}); }
function hint(s) { return el('p', {class: 'hint', text: s}); }

/* ---------- steps ---------- */
var KIND = {drive: 'Drive', turn: 'Turn', wait: 'Wait', action: 'Action'};
function describe(q, b) {
  function deg(h) { return String(+h.toFixed(1)).replace('-', '\u2212'); }
  if (q.type === 'turn') return T('to {0}°', [deg(q.h)]);
  if (q.type === 'wait') return q.sec + ' s';
  if (q.type === 'action') return (q.name || T('no name yet')) + (q.sec ? ', ' + q.sec + ' s' : '');
  var s = T('to') + ' (' + len(q.x) + ', ' + len(q.y) + ') ' + KINDS.length.name() + ', ' + T(q.curve ? 'curve' : 'straight');
  s += ', ' + (q.look === 'tangent' ? T('along the path') : q.look === 'back' ? T('backwards along the path') : q.look === 'point' ? T('at a point') : T('looks to {0}°', [deg(b.end)]));
  return s + (A.passes(auto, auto.steps.indexOf(q)) ? ', ' + T('without a stop') : '');
}
function edit(i, key, make, led) { return function (v) { change(function (a) { make(a.steps[i], v, a); }, key, led); }; }
function stepForm(i, at) {
  var q = auto.steps[i], b = at[i], id = 'f' + i, out = [];
  function num(label, kind, name, empty, led) { return field(label, kind, q[name], edit(i, '', function (s, v) { s[name] = v; }, led), id + name, empty); }
  if (q.type === 'turn') out.push(el('div', {class: 'row'}, [num(T('Turn to'), 'angle', 'h')]));
  if (q.type === 'wait') out.push(el('div', {class: 'row'}, [num(T('How long'), 'seconds', 'sec')]));
  if (q.type === 'action') out.push(word(T('What the robot does'), q.name, edit(i, '', function (s, v) { s.name = v; }), id + 'name'), el('div', {class: 'row'}, [num(T('How long it takes'), 'seconds', 'sec')]), hint(T('In the code this is a method with the same name. You fill it with your own commands.')));
  if (q.type === 'drive') {
    out.push(el('div', {class: 'row'}, [num(T('x, to the right'), 'length', 'x'), num(T('y, up'), 'length', 'y')]));
    out.push(seg(T('Path'), [[false, T('Straight')], [true, T('Curve')]], q.curve, edit(i, '', function (s, v) { if (v && !s.curve) { s.a0 = b.dir; s.a1 = b.dir; s.k0 = s.k1 = 1; } s.curve = v; }), id + 'curve'));
    if (q.curve) out.push(el('div', {class: 'row'}, [num(T('Leaves toward'), 'angle', 'a0', false, i), num(T('Arrives toward'), 'angle', 'a1', false, i)]), hint(T('Drag the two squares on the field to bend the curve. A longer arm makes a wider bend.')));
    out.push(el('label', {}, [T('The robot looks'), el('select', {'data-f': id + 'look', onchange: function () { var v = this.value; edit(i, '', function (s) { if (v === 'linear' && s.look !== 'linear') s.h = A.angle(b.end); s.look = v; })(); }}, [['tangent', 'along the path'], ['back', 'backwards along the path'], ['constant', 'the same way as before'], ['linear', 'and turns evenly to'], ['point', 'at a point']].slice(0, auto.robot.drive === 'tank' ? 2 : 5).map(function (o) { return el('option', {value: o[0], selected: q.look === o[0], text: T(o[1])}); }))]));
    if (q.look === 'linear') out.push(el('div', {class: 'row'}, [num(T('Heading at the end'), 'angle', 'h')]));
    if (q.look === 'point') out.push(el('div', {class: 'row'}, [num(T('Point x'), 'length', 'px'), num(T('Point y'), 'length', 'py')]));
    var can = A.canPass(auto, i);
    out.push(seg(T('At the end'), [[false, T('Stop')], [true, T('Drive through'), !can]], can && q.through, edit(i, '', function (s, v) { s.through = v; }), id + 'through'));
    if (!can) out.push(hint(T(auto.robot.drive === 'tank' ? 'The robot can only drive through when another drive follows, one of the two is a curve and both go forward or both backwards.' : 'The robot can only drive through when another drive follows and one of the two is a curve.')));
    out.push(num(T('Slower here (empty: normal speed)'), 'speed', 'speed', true));
    if (q.events.length) out.push(el('div', {class: 'lab', text: T('On the way')}));
    q.events.forEach(function (e, n) {
      out.push(el('div', {class: 'event'}, [word(T('Action name'), e.name, edit(i, '', function (s, v) { s.events[n].name = v; }), id + 'en' + n), field(T('Before the end'), 'length', e.before, edit(i, '', function (s, v) { s.events[n].before = v; }), id + 'eb' + n),
        el('button', {type: 'button', class: 'del', 'data-f': id + 'ex' + n, 'aria-label': T('Remove this action'), title: T('Remove this action'), onclick: function () { edit(i, '', function (s) { s.events.splice(n, 1); })(); }}, [icon(CROSS)])]));
    });
  }
  out.push(el('div', {class: 'foot'}, [
    q.type === 'drive' ? plain(T('Add an action on the way'), edit(i, '', function (s) { s.events.push({name: '', before: .3}); }), id + 'ea', q.events.length >= A.MOST_EVENTS) : null,
    plain(T('Move up'), function () { swap(i, i - 1); }, 'up', i === 0), plain(T('Move down'), function () { swap(i, i + 1); }, 'down', i === auto.steps.length - 1),
    plain(T('Duplicate'), function () { insert(JSON.parse(JSON.stringify(auto.steps[i])), i + 1); }, 'dup'), plain(T('Delete'), function () { remove(i); }, 'del')]));
  return el('div', {class: 'form'}, out);
}
function swap(i, j) { if (j < 0 || j >= auto.steps.length) return; sel = j; change(function (a) { var s = a.steps[i]; a.steps[i] = a.steps[j]; a.steps[j] = s; }); }
function remove(i) { sel = i > 0 ? i - 1 : auto.steps.length > 1 ? 0 : null; change(function (a) { a.steps.splice(i, 1); }); }
function insert(q, i) { if (auto.steps.length >= A.MOST_STEPS) { toast(T('An Auto has at most {0} steps.', [A.MOST_STEPS])); return; } sel = i; reveal = true; change(function (a) { a.steps.splice(i, 0, q); }); }
function place() { return sel === null ? auto.steps.length : sel + 1; }
/* Position and heading before the step that would be added now. */
function here(i) { var at = A.walk(auto); if (i < at.length) return at[i]; if (!i) return auto.start; var q = auto.steps[i - 1], b = at[i - 1]; return q.type === 'drive' ? {x: q.x, y: q.y, h: b.end} : {x: b.x, y: b.y, h: q.type === 'turn' ? q.h : b.h}; }
function add(type, x, y) {
  var i = place(), b = here(i), r = Math.max(auto.robot.length, auto.robot.width) / 2 + .02;
  if (type === 'turn') return insert({type: 'turn', h: A.angle(b.h + 90)}, i);
  if (type === 'wait') return insert({type: 'wait', sec: 1}, i);
  if (type === 'action') return insert({type: 'action', name: '', sec: 1}, i);
  if (x === undefined) {
    var c = Math.cos(b.h * RAD), s = Math.sin(b.h * RAD); x = P.clamp(b.x + .6 * c, r, F - r); y = P.clamp(b.y + .6 * s, r, F - r);
    if (Math.hypot(x - b.x, y - b.y) < .2) { var d = Math.hypot(F / 2 - b.x, F / 2 - b.y) || 1; x = b.x + .6 * (F / 2 - b.x) / d; y = b.y + .6 * (F / 2 - b.y) / d; }
  }
  insert({type: 'drive', x: Math.round(x * 100) / 100, y: Math.round(y * 100) / 100, curve: false, a0: 0, a1: 0, k0: 1, k1: 1, look: 'constant', h: b.h, px: F / 2, py: F / 2, through: false, speed: null, events: []}, i);
}
function drawSteps() {
  var at = A.walk(auto), bad = {}, list = clear($('steps')), used = clear($('used')), seen = {};
  notes.forEach(function (n) { bad[n.step] = true; });
  function row(i, mark, title, small, clock, form) {
    var on = sel === i;
    list.appendChild(el('li', {class: (on ? 'sel ' : '') + (bad[i] && i >= 0 ? 'bad' : '')}, [el('button', {type: 'button', class: 'head', 'aria-expanded': String(on), 'data-f': 'step' + i, onclick: function () { choose(on ? null : i, true); if (!on && i >= 0) { seek(sim.steps[i][0]); } }}, [el('i', {text: mark}), el('span', {}, [el('b', {text: title}), el('small', {text: small})]), el('em', {text: clock})]), on ? form() : null]));
  }
  row(-1, 'S', T('Start'), '(' + len(auto.start.x) + ', ' + len(auto.start.y) + ') ' + KINDS.length.name() + ', ' + T('looks to {0}°', [+auto.start.h.toFixed(1)]), '', function () {
    function f(label, kind, name) { return field(label, kind, auto.start[name], function (v) { change(function (a) { a.start[name] = v; }); }, 'start' + name); }
    return el('div', {class: 'form'}, [el('div', {class: 'row'}, [f(T('x, to the right'), 'length', 'x'), f(T('y, up'), 'length', 'y'), f(T('Direction'), 'angle', 'h')])]);
  });
  auto.steps.forEach(function (q, i) {
    row(i, String(i + 1), T(KIND[q.type]), describe(q, at[i]), (sim.steps[i][1] - sim.steps[i][0]).toFixed(1) + ' s', function () { return stepForm(i, at); });
    (q.type === 'action' ? [q] : q.events || []).forEach(function (e) { if (e.name && !seen['_' + e.name]) { seen['_' + e.name] = true; used.appendChild(el('option', {value: e.name})); } });
  });
  put(clear($('add')), {}, [hint(auto.steps.length ? T('Add after step {0}:', [place() || T('Start')]) : T('Add:'))].concat(['drive', 'turn', 'wait', 'action'].map(function (t) { return el('button', {type: 'button', 'data-f': 'add' + t, text: T(KIND[t]), onclick: function () { add(t); }}); }),
    [hint(T('Double-click the field to drive there. Drag the round points to move them.')), hint(T('POLLEN first for now. More NECTAR support is coming soon.')), auto.steps.length ? null : plain(T('Show the example'), function () { sel = null; change(function () { auto = A.example(auto.robot.drive); }); }, 'example')]));
  if (reveal) { reveal = false; var s = list.querySelector('.sel'); if (s && innerWidth > 860) s.scrollIntoView({block: 'nearest'}); }
}

/* ---------- robot and field ---------- */
var DRIVES = [['mecanum', 'Mecanum'], ['x', 'X-drive'], ['h', 'H-drive'], ['tank', 'Tank'], ['swerve', 'Swerve']];
/* Takes values into the robot of the Auto. A tank drive changes drives that would need to move sideways. */
function setRobot(values) {
  /* the untouched example becomes the one that fits the drive */
  function steps(a) { return JSON.stringify([a.start, a.steps]); }
  var fits = values.drive === 'tank' ? 'tank' : 'mecanum';
  if ((fits === 'tank') !== (auto.robot.drive === 'tank') && steps(auto) === steps(A.tidy(A.example(auto.robot.drive)))) { sel = null; change(function (a) { var e = A.example(fits); a.start = e.start; a.steps = e.steps; Object.keys(values).forEach(function (k) { a.robot[k] = values[k]; }); }); return 0; }
  var many = values.drive === 'tank' ? auto.steps.filter(function (q) { return !A.alongOnly(q); }).length : 0;
  change(function (a) { Object.keys(values).forEach(function (k) { a.robot[k] = values[k]; }); });
  if (many) toast(T('A tank drive only looks along its path. Changed drives: {0}. Undo brings them back.', [many]));
  return many;
}
function drawRobotTab() {
  var r = auto.robot, box = clear($('p-robot'));
  function f(label, kind, name) { return field(label, kind, r[name], function (v) { change(function (a) { a.robot[name] = v; }); }, 'robot' + name); }
  put(box, {}, [el('h2', {text: T('Robot')}), hint(T('These are example numbers. Measure your own robot, or the times will be wrong.')),
    el('label', {}, [T('Drive of the robot'), el('select', {'data-f': 'robotdrive', onchange: function () { setRobot({drive: this.value}); }}, DRIVES.map(function (o) { return el('option', {value: o[0], selected: r.drive === o[0], text: T(o[1])}); }))]),
    r.drive === 'tank' ? hint(T('It cannot move sideways. Every drive goes along its path, forward or backwards.')) : r.drive === 'swerve' ? hint(T('Its wheels need a moment to turn. The page assumes one and a half turns each second.')) : null,
    el('div', {class: 'row'}, [f(T('Length'), 'length', 'length'), f(T('Width'), 'length', 'width')]), el('div', {class: 'row'}, [f(T('Top speed in Auto'), 'speed', 'speed'), f(T('Turning speed'), 'turning', 'turn')]),
    el('div', {class: 'row'}, [f(T('Acceleration'), 'accel', 'accel'), f(T('Braking'), 'accel', 'brake')]), r.drive === 'mecanum' || r.drive === 'h' ? field(T('Speed sideways, compared with forward (empty: the same)'), 'share', r.side, function (v) { change(function (a) { a.robot.side = v; }); }, 'robotside', true) : null, f(T('Give up on a drive after'), 'seconds', 'limit'),
    seg(T('After that, the Auto'), [['stop', T('Ends')], ['go', T('Goes on')]], auto.stuck, function (v) { change(function (a) { a.stuck = v; }); }, 'stuck'),
    hint(T('If the Auto goes on, the next step runs from the wrong place, for example a shot.')),
    el('h2', {text: T('Field')}), seg(T('Drawing'), [['season', 'BIOBUZZ 2026–2027'], ['empty', T('Empty field')]], auto.field, function (v) { change(function (a) { a.field = v; }); drawField(); }, 'drawing'),
    seg(T('Units'), [['cm', T('Centimeters')], ['in', T('Inches')]], unit, function (v) { unit = v; write('unit', v); later(); }, 'units'),
    hint(T('(0, 0) is the bottom left corner of the field, seen from the audience. 0° points right and 90° points up.')),
    el('h2', {text: T('Other alliance')}), hint(T('Changes the whole Auto to the other side of the field.')),
    el('div', {class: 'foot'}, [plain(T('Turn by 180° (this season)'), function () { change(function (a) { A.mirror(a, 'rotate'); }); }, 'half'), plain(T('Mirror left and right'), function () { change(function (a) { A.mirror(a, 'left'); }); }, 'mirror')])]);
}

/* ---------- code ---------- */
var JAVA = /(\/\*[\s\S]*?\*\/|\/\/[^\n]*)|("(?:\\.|[^"\\\n])*")|(@\w+)|\b(\d[\d.]*)\b|\b(package|import|static|public|private|protected|final|class|extends|void|new|return|if|while|for|null|this|double|int|boolean|true|false)\b|\b([A-Z]\w*)\b|\b([a-z]\w*)(?=\()/g;
function paint(code) { var pre = el('pre', {tabindex: 0}), from = 0; code.replace(JAVA, function (all) { var at = arguments[arguments.length - 2], kind; for (kind = 1; kind < 8 && arguments[kind] === undefined; kind++); if (at > from) pre.appendChild(document.createTextNode(code.slice(from, at))); pre.appendChild(el('i', {class: ' csanktf'.charAt(kind), text: all})); from = at + all.length; return all; }); pre.appendChild(document.createTextNode(code.slice(from))); return pre; }
function download(name, content, type) { var u = URL.createObjectURL(new Blob([content], {type: type})), a = el('a', {href: u, download: name}); document.body.appendChild(a); a.click(); a.remove(); setTimeout(function () { URL.revokeObjectURL(u); }, 5000); }
function drawCode() {
  var kind = auto.robot.drive, no = C.unfit(library, kind), code = no ? '' : C[library](auto), name = C.className(auto.name) + '.java', tips = [], drives = auto.steps.filter(function (q) { return q.type === 'drive'; }), box = clear($('p-code'));
  function tip(s, more) { tips.push(el('p', {text: s})); if (more) tips.push(more); }
  function link(page, s) { return el('p', {}, [el('a', {href: docs('pages/' + page + '.html'), text: T(s)})]); }
  var choose = seg(T('Library'), [['kodi', 'Pursuit'], ['pedro', 'Pedro Pathing'], ['road', 'Road Runner']], library, function (v) { library = v; write('library', v); later(); }, 'library');
  if (no) { put(box, {}, [choose, el('div', {class: 'box'}, [el('p', {text: T(no)})])]); return; }
  if (library === 'kodi' && kind === 'tank') tip(T('Needs Pursuit 2.4.0, the classes Robot and WaitSeconds from the lessons, and FollowTankPath and TurnTank from the page about the tank drive. In Robot, write Drive instead of MecanumDrive and create a TankDrive.'), link('tank', 'Open the page about the tank drive'));
  else if (library === 'kodi') {
    tip(T('Needs Pursuit 2.4.0 and the classes Robot, FollowPath and WaitSeconds from the lessons.'), link('lesson-path', 'Open the lesson'));
    if (kind === 'swerve') tip(T('In Robot and FollowPath, write Drive instead of MecanumDrive, and create your drive with SwerveDrive. It was tested in simulation only.'), link('swerve', 'Open the page about swerve'));
    else if (kind !== 'mecanum') tip(T('In Robot and FollowPath, write Drive instead of MecanumDrive, and create your drive with HolonomicDrive.'), link('drives', 'Open the page about drives'));
  }
  if (library === 'pedro' && kind === 'h') tip(T('Pedro Pathing has no class for an H-drive. You need your own class that implements Drivetrain.'));
  if (library === 'pedro' && kind === 'swerve') tip(T('Your Constants class must use the Swerve class of Pedro Pathing, tuned for your robot.'));
  if (library !== 'kodi' && kind === 'x') tip(T('An X-drive uses the mecanum class of this library, because its wheels are mixed the same way. Tune it for your robot.'));
  if (library === 'pedro') { tip(T('Needs Pedro Pathing 3.0.2 and your own tuned Constants class from its Quickstart. Pedro Pathing takes its speeds from there, not from this page.')); if (drives.some(function (q) { return q.speed !== null; })) tip(T('This code leaves out your slower speeds. Set speeds in your Constants class.')); }
  if (library === 'road') {
    if (drives.length) tip(T('Road Runner does not give up on a drive. A blocked robot keeps pushing until the Auto ends.'));
    tip(T(kind === 'tank' ? 'Needs Road Runner 1.0 and the tuned TankDrive class from its Quickstart.' : 'Needs Road Runner 1.0 and the tuned MecanumDrive class from its Quickstart.'));
    var at = A.walk(auto), far = Math.max.apply(null, [0].concat(auto.steps.map(function (q, i) { return q.type === 'drive' ? A.strayed(q, at[i]) : 0; })));
    if (far > .01) tip(T('Road Runner chooses the length of the arms itself. Its path differs from your drawing by up to {0}.', [len(far) + ' ' + KINDS.length.name()]), plain(T('Fit the drawing to Road Runner'), function () { change(function (a) { a.steps.forEach(function (q) { if (q.type === 'drive') q.k0 = q.k1 = 1; }); }); }, 'fit'));
    if (drives.some(function (q) { return q.look === 'point'; })) tip(T('Road Runner cannot look at a point. It turns evenly to the last direction instead.'));
    if (auto.steps.some(function (q, i) { return A.passes(auto, i); })) tip(T('Road Runner turns smoothly between drives without a stop, so the robot may look a little different on the way.'));
    if (auto.steps.some(function (q, i) { return q.type === 'drive' && A.alongOnly(q) && !(i > 0 && A.passes(auto, i - 1)) && Math.abs(P.wrap((at[i].out + (q.look === 'back' ? 180 : 0) - at[i].h) * RAD)) > .5 * RAD; })) tip(T('Road Runner turns on the spot before a drive that looks along the path.'));
  }
  var same = Object.create(null); auto.steps.forEach(function (q) { (q.type === 'action' ? [q] : q.events || []).forEach(function (e) { var m = C.methodName(e.name); same[m] = same[m] || []; if (same[m].indexOf(e.name) < 0) same[m].push(e.name); }); });
  Object.keys(same).forEach(function (m) { if (same[m].length > 1) tip(T('Two actions become the same method {0}(): {1}', [m, same[m].join(', ')])); });
  var pre = paint(code);
  put(box, {}, [choose, el('div', {class: 'box'}, tips),
    el('figure', {class: 'code'}, [el('figcaption', {}, [el('span', {text: 'TeamCode / ' + name}), plain(T('Copy'), function () { copy(code, pre); }, 'copy'), plain(T('Download'), function () { download(name, code, 'text/x-java-source'); }, 'download')]), pre]),
    hint(T('Try it slowly first, with free space around the robot and a finger on STOP. The screen shows a simulation, not your robot.'))]);
}
function copy(code, pre) {
  function byHand() { var r = document.createRange(); r.selectNodeContents(pre); var s = getSelection(); s.removeAllRanges(); s.addRange(r); var ok = false; try { ok = document.execCommand('copy'); } catch (e) { ok = false; } toast(T(ok ? 'Copied' : 'Select it by hand')); }
  if (navigator.clipboard && isSecureContext) navigator.clipboard.writeText(code).then(function () { toast(T('Copied')); }, byHand); else byHand();
}

/* ---------- panel ---------- */
function setTab(t) { tab = t; ['steps', 'robot', 'code'].forEach(function (n) { var on = n === t; $('t-' + n).setAttribute('aria-selected', String(on)); $('t-' + n).tabIndex = on ? 0 : -1; $('p-' + n).hidden = !on; }); later(); }
function drawPanel() {
  keep(function () {
    $('undo').disabled = !undo.length; $('redo').disabled = !redo.length;
    if (document.activeElement !== $('name')) $('name').value = auto.name;
    put(clear($('notes')), {}, notes.map(function (n) { return el('button', {type: 'button', onclick: function () { if (n.step >= 0) { choose(n.step); seek(sim.steps[n.step][0]); } else choose(null); }}, [el('b', {text: n.step >= 0 ? T('Step {0}', [n.step + 1]) : '!'}), el('span', {text: T(n.text, n.values)})]); }));
    if (tab === 'steps') drawSteps(); if (tab === 'robot') drawRobotTab(); if (tab === 'code') drawCode();
  });
}

/* ---------- field ---------- */
var svg, ground, paths, robot, grips, EDGE = .02, SIDE = .26, VIEW = F + 2 * EDGE + .14;
function X(x) { return +x.toFixed(4); } function Y(y) { return +(F - y).toFixed(4); }
function rect(b, props) { props.x = X(b[0]); props.y = Y(b[3]); props.width = X(b[2] - b[0]); props.height = X(b[3] - b[1]); return sv('rect', props); }
function label(x, y, s, size, props) { props = props || {}; props.x = X(x); props.y = Y(y); props['font-size'] = size * px; props.text = s; props['text-anchor'] = props['text-anchor'] || 'middle'; return sv('text', props); }
/* Draws the shapes of field.js as SVG. */
function figure(o) {
  var stroke = {fill: o.fill || 'none', 'fill-opacity': o.alpha, stroke: o.line, 'stroke-width': o.m || (o.w ? o.w * px : null), 'stroke-dasharray': o.dash ? o.dash.map(function (d) { return d * px; }).join(' ') : null};
  if (o.t) return label(o.at[0], o.at[1] - o.size * .36 * px, T(o.t), o.size, {fill: o.fill, 'font-weight': 600});
  if (o.c) { stroke.cx = X(o.c[0]); stroke.cy = Y(o.c[1]); stroke.r = o.c[2]; return sv('circle', stroke); }
  stroke.d = 'M' + o.p.map(function (p) { return X(p[0]) + ' ' + Y(p[1]); }).join('L') + (o.close ? 'Z' : ''); return sv('path', stroke);
}
function drawField() {
  var season = auto.field === 'season', up = A.SEASON.raised, all = D.floor(season); clear(ground);
  if (season) all = all.concat(D.flowers([D.POLLEN, D.POLLEN, D.POLLEN, D.POLLEN]), D.hive(up.red, up.blue));
  all.forEach(function (o) { ground.appendChild(figure(o)); });
  if (season) [['Red alliance', -.14, -90], ['Blue alliance', F + .14, 90]].forEach(function (o) { var n = label(o[1], F / 2, T(o[0]), 13, {fill: '#e7ece9', 'font-weight': 600, 'dominant-baseline': 'middle'}); n.setAttribute('transform', 'rotate(' + o[2] + ' ' + X(o[1]) + ' ' + Y(F / 2) + ')'); ground.appendChild(n); });
  ground.appendChild(label(F / 2, -18 * px, T('Audience'), 13, {fill: '#e7ece9'}));
}
function trace(q, b) { var c = A.curveOf(q, b), d = '', n = q.curve ? 60 : 1; for (var i = 0; i <= n; i++) { var p = c.at(i / n); d += (i ? 'L' : 'M') + X(p[0]) + ' ' + Y(p[1]); } return d; }
function arrow(x, y, h, reach) { return [x + reach * Math.cos(h * RAD), y + reach * Math.sin(h * RAD)]; }
function drawPath() {
  var active = document.activeElement && document.activeElement.getAttribute && document.activeElement.getAttribute('data-g'), at = A.walk(auto), r = auto.robot, bad = {}, big = 11 * px;
  clear(paths); clear(grips); notes.forEach(function (n) { bad[n.step] = true; });
  /* where the robot stands at every stop */
  sim.legs.forEach(function (l, n) { if (!l.segs) return; var f = null; for (var k = sim.frames.length - 1; k >= 0; k--) if (sim.frames[k][5] === n) { f = sim.frames[k]; break; } if (f) paths.appendChild(sv('path', {d: shape(f[1], f[2], f[3]), fill: 'none', stroke: '#fff', 'stroke-opacity': .35, 'stroke-width': 1.5 * px})); });
  auto.steps.forEach(function (q, i) {
    if (q.type !== 'drive') return; var d = trace(q, at[i]), on = sel === i;
    paths.appendChild(sv('path', {d: d, fill: 'none', stroke: '#141816', 'stroke-width': (on ? 9 : 6.5) * px, 'stroke-linecap': 'round', 'stroke-linejoin': 'round'}));
    paths.appendChild(sv('path', {d: d, fill: 'none', stroke: bad[i] ? '#ff8ac6' : '#b3fa3c', 'stroke-width': (on ? 6 : 3.5) * px, 'stroke-linecap': 'round', 'stroke-linejoin': 'round'}));
    paths.appendChild(sv('path', {d: d, fill: 'none', stroke: 'transparent', 'stroke-width': 18 * px, style: 'cursor:pointer', onclick: function () { choose(i); }}));
  });
  sim.marks.forEach(function (m) { var s = 6 * px; paths.appendChild(sv('path', {d: 'M' + X(m.x) + ' ' + (Y(m.y) - s) + 'l' + s + ' ' + s + 'l' + -s + ' ' + s + 'l' + -s + ' ' + -s + 'z', fill: '#ff8ac6', stroke: '#1f0a16', 'stroke-width': px})); if (m.event.name) paths.appendChild(label(m.x + 10 * px, m.y - 4 * px, m.event.name, 12, {fill: '#ffc4e2', 'text-anchor': 'start', stroke: '#1f0a16', 'stroke-width': 3 * px, 'paint-order': 'stroke'})); });
  function grip(id, name, x, y, draw) {
    var g = sv('g', {class: 'grab', tabindex: 0, role: 'button', 'aria-label': name, 'data-g': id}, [sv('circle', {class: 'hit', cx: X(x), cy: Y(y), r: 20 * px, fill: 'transparent'})].concat(draw)); grips.appendChild(g);
  }
  function round(x, y, s, on) { return [sv('circle', {class: 'ring', cx: X(x), cy: Y(y), r: big, fill: on ? '#b3fa3c' : '#fff', stroke: '#1f0a16', 'stroke-width': 2 * px}), label(x, y - 4.6 * px, s, 13, {fill: '#1f0a16', 'font-weight': 700, 'pointer-events': 'none'})]; }
  function arm(id, name, x, y, tip, kind) {
    var s = 7 * px; paths.appendChild(sv('path', {d: 'M' + X(x) + ' ' + Y(y) + 'L' + X(tip[0]) + ' ' + Y(tip[1]), stroke: '#fff', 'stroke-width': 1.5 * px, 'stroke-dasharray': kind === 'square' ? null : 4 * px + ' ' + 3 * px}));
    grip(id, name, tip[0], tip[1], [kind === 'square' ? sv('rect', {class: 'ring', x: X(tip[0]) - s, y: Y(tip[1]) - s, width: 2 * s, height: 2 * s, fill: '#fff', stroke: '#1f0a16', 'stroke-width': 2 * px}) : sv('circle', {class: 'ring', cx: X(tip[0]), cy: Y(tip[1]), r: s, fill: '#ff8ac6', stroke: '#1f0a16', 'stroke-width': 2 * px})]);
  }
  var reach = r.length / 2 + 26 * px, q = sel !== null && sel >= 0 ? auto.steps[sel] : null, b = q && at[sel];
  auto.steps.forEach(function (s, i) { if (s.type === 'drive' && i !== sel) grip('p' + i, T('End of step {0}', [i + 1]), s.x, s.y, round(s.x, s.y, String(i + 1))); });
  grip('s', T('Start of the Auto'), auto.start.x, auto.start.y, round(auto.start.x, auto.start.y, 'S', sel === -1));
  if (q && q.type === 'drive') grip('p' + sel, T('End of step {0}', [sel + 1]), q.x, q.y, round(q.x, q.y, String(sel + 1), true));
  if (sel === -1) arm('sh', T('Heading at the start'), auto.start.x, auto.start.y, arrow(auto.start.x, auto.start.y, auto.start.h, reach));
  if (q && q.type === 'turn') arm('h' + sel, T('Heading after step {0}', [sel + 1]), b.x, b.y, arrow(b.x, b.y, q.h, reach));
  if (q && q.type === 'drive') {
    if (q.look === 'linear') arm('h' + sel, T('Heading after step {0}', [sel + 1]), q.x, q.y, arrow(q.x, q.y, q.h, reach));
    if (q.look === 'point') arm('t' + sel, T('Point to look at'), q.x, q.y, [q.px, q.py]);
    if (q.curve) { arm('a' + sel, T('Direction in which the curve leaves'), b.x, b.y, arrow(b.x, b.y, q.a0, armLength(b, q.k0)), 'square'); arm('b' + sel, T('Direction in which the curve arrives'), q.x, q.y, arrow(q.x, q.y, q.a1 + 180, armLength(b, q.k1)), 'square'); }
  }
  if (active) { var again = grips.querySelector('[data-g="' + active + '"]') || grips.querySelector('[data-g="' + (sel >= 0 && q && q.type === 'drive' ? 'p' + sel : 's') + '"]'); if (again) again.focus({preventScroll: true}); }
}
function armLength(b, k) { return 24 * px + k * Math.max(b.chord, .05) / 3; }
function armBack(b, reach) { return P.clamp((reach - 24 * px) * 3 / Math.max(b.chord, .05), .1, 5); }
function shape(x, y, h) { return 'M' + A.corners(x, y, h, auto.robot.length, auto.robot.width).map(function (p) { return X(p[0]) + ' ' + Y(p[1]); }).join('L') + 'Z'; }
function frame() { return sim.frames[Math.max(0, Math.min(sim.frames.length - 1, Math.round(time / P.DT)))]; }
function moveRobot() {
  var f = frame(), L = auto.robot.length, c = Math.cos(f[3]), s = Math.sin(f[3]), W2 = auto.robot.width * .4, hits = [[L / 2, W2], [L / 2, -W2], [L / 2 - .035, -W2], [L / 2 - .035, W2]].map(function (p) { return X(f[1] + p[0] * c - p[1] * s) + ' ' + Y(f[2] + p[0] * s + p[1] * c); });
  robot.childNodes[1].setAttribute('d', D.wheels(auto.robot.drive, L, auto.robot.width).map(function (w) { return 'M' + w.map(function (p) { return X(f[1] + p[0] * c - p[1] * s) + ' ' + Y(f[2] + p[0] * s + p[1] * c); }).join('L') + 'Z'; }).join(''));
  robot.firstChild.setAttribute('d', shape(f[1], f[2], f[3])); robot.firstChild.setAttribute('fill', auto.start.x < F / 2 ? '#8c1d18' : '#1f3a99'); robot.lastChild.setAttribute('d', 'M' + hits.join('L') + 'Z');
  $('clock').textContent = T('{0} of {1} s', [time.toFixed(1), sim.total.toFixed(1)]);
  $('scrub').value = time; $('scrub').setAttribute('aria-valuetext', time.toFixed(1) + ' s');
  var i = current(), kids = $('blocks').children; for (var n = 0; n < kids.length; n++) if (kids[n].tagName === 'I') kids[n].classList.toggle('on', kids[n].getAttribute('data-i') === String(i));
  $('now').textContent = !auto.steps.length ? '' : i < 0 ? T('Simulated. A real robot takes longer and is less exact.') : T('Step {0}', [i + 1]) + ': ' + T(KIND[auto.steps[i].type]) + (auto.steps[i].type === 'action' && auto.steps[i].name ? ' (' + auto.steps[i].name + ')' : '') + '. ' + T('Speed {0} m/s', [f[4].toFixed(1)]);
}
function current() { if (time <= 0 || time >= sim.total - 1e-6) return -1; for (var i = 0; i < sim.steps.length; i++) if (time >= sim.steps[i][0] && time < sim.steps[i][1]) return i; return -1; }
function drawBar() {
  var wide = $('line').clientWidth;
  var all = Math.max(sim.total, A.AUTO_SECONDS), box = clear($('blocks'));
  $('scrub').max = all;
  sim.steps.forEach(function (s, i) { if (s[1] > s[0]) box.appendChild(el('i', {class: auto.steps[i].type, 'data-i': i, style: 'left:' + 100 * s[0] / all + '%;width:' + 100 * (s[1] - s[0]) / all + '%', text: wide * (s[1] - s[0]) / all < 15 ? '' : String(i + 1)})); });
  if (sim.total > A.AUTO_SECONDS + 1e-6) box.appendChild(el('u', {style: 'left:' + 100 * A.AUTO_SECONDS / all + '%'}));
}
function seek(t) { time = P.clamp(t, 0, sim.total); moveRobot(); }
function play(on) {
  playing = on; $('play').textContent = T(on ? 'Pause' : 'Play'); if (!on) return;
  if (time >= sim.total - .01) time = 0; var last = null;
  requestAnimationFrame(function tick(now) { if (!playing) return; if (last !== null) seek(time + Math.min(.1, (now - last) / 1000)); last = now; if (time >= sim.total) play(false); else requestAnimationFrame(tick); });
}

/* ---------- mouse, touch and keys on the field ---------- */
function point(e) { var m = svg.getScreenCTM(), p = svg.createSVGPoint(); p.x = e.clientX; p.y = e.clientY; p = p.matrixTransform(m.inverse()); return [p.x, F - p.y]; }
function snap(h, free) { var near = Math.round(h / 45) * 45; return A.angle(!free && Math.abs(h - near) < 4 ? near : Math.round(h)); }
function cm(v) { return P.clamp(Math.round(v * 100) / 100, 0, F); }
var drag = null, turnNo = 0;
function moveTo(id, x, y, key, free) {
  var i = +id.slice(1), kind = id === 'sh' ? 'sh' : id.charAt(0), at = A.walk(auto)[i];
  change(function (a) {
    var q = a.steps[i], from;
    if (kind === 's') { a.start.x = cm(x); a.start.y = cm(y); }
    if (kind === 'sh') a.start.h = snap(Math.atan2(y - a.start.y, x - a.start.x) / RAD, free);
    if (kind === 'p') { q.x = cm(x); q.y = cm(y); }
    if (kind === 't') { q.px = cm(x); q.py = cm(y); }
    if (kind === 'h') { from = q.type === 'turn' ? at : q; q.h = snap(Math.atan2(y - from.y, x - from.x) / RAD, free); }
    if (kind === 'a') { q.a0 = snap(Math.atan2(y - at.y, x - at.x) / RAD, free); q.k0 = Math.round(armBack(at, Math.hypot(x - at.x, y - at.y)) * 100) / 100; }
    if (kind === 'b') { q.a1 = snap(Math.atan2(q.y - y, q.x - x) / RAD, free); q.k1 = Math.round(armBack(at, Math.hypot(x - q.x, y - q.y)) * 100) / 100; }
  }, key, kind === 'a' ? i : undefined);
}
function pick(id) { var i = id.charAt(0) === 's' ? -1 : +id.slice(1); if (sel !== i) choose(i); }
function keys(e, id) {
  var dir = {ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, 1], ArrowDown: [0, -1]}[e.key], i = +id.slice(1), kind = id === 'sh' ? 'sh' : id.charAt(0), n = e.shiftKey ? 10 : 1;
  if (e.key === 'Enter') { e.preventDefault(); pick(id); return true; }
  if ((e.key === 'Delete' || e.key === 'Backspace') && kind === 'p') { e.preventDefault(); remove(i); return true; }
  if (!dir) return false; e.preventDefault(); var turn = -dir[0] * n, move = .01 * n;
  change(function (a) {
    var q = a.steps[i];
    if (kind === 's') { a.start.x = cm(a.start.x + dir[0] * move); a.start.y = cm(a.start.y + dir[1] * move); }
    if (kind === 'sh') a.start.h += turn; if (kind === 'h') q.h += turn;
    if (kind === 'p') { q.x = cm(q.x + dir[0] * move); q.y = cm(q.y + dir[1] * move); }
    if (kind === 't') { q.px = cm(q.px + dir[0] * move); q.py = cm(q.py + dir[1] * move); }
    if (kind === 'a') { q.a0 += turn; q.k0 += .05 * dir[1] * n; } if (kind === 'b') { q.a1 += turn; q.k1 += .05 * dir[1] * n; }
  }, 'keys' + id, kind === 'a' ? i : undefined);
  return true;
}
function build() {
  svg = sv('svg', {viewBox: -SIDE + ' ' + -EDGE + ' ' + (F + 2 * SIDE) + ' ' + VIEW, role: 'group'}); ground = sv('g', {'pointer-events': 'none'}); paths = sv('g'); grips = sv('g');
  robot = sv('g', {'pointer-events': 'none'}, [sv('path', {'fill-opacity': .85, stroke: '#fff', 'stroke-width': .012}), sv('path', {fill: '#12171a', 'fill-opacity': .75}), sv('path', {fill: '#7ddc8a'})]);
  put(svg, {}, [ground, robot, paths, grips]); $('field').appendChild(svg);
  svg.addEventListener('pointerdown', function (e) {
    var g = e.target.closest && e.target.closest('.grab'); if (!g || e.button) return; var id = g.getAttribute('data-g'), p = point(e), c = g.querySelector('.hit');
    e.preventDefault(); drag = {id: id, key: 'drag' + ++turnNo, dx: +c.getAttribute('cx') - p[0], dy: F - c.getAttribute('cy') - p[1], x: e.clientX, y: e.clientY, moved: false}; svg.setPointerCapture(e.pointerId); pick(id); g = grips.querySelector('[data-g="' + id + '"]'); if (g) g.focus({preventScroll: true});
  });
  svg.addEventListener('pointermove', function (e) { if (!drag) return; if (!drag.moved && Math.hypot(e.clientX - drag.x, e.clientY - drag.y) < 4) return; drag.moved = true; var p = point(e); moveTo(drag.id, p[0] + drag.dx, p[1] + drag.dy, drag.key, e.altKey); });
  ['pointerup', 'pointercancel'].forEach(function (n) { svg.addEventListener(n, function () { drag = null; }); });
  svg.addEventListener('dblclick', function (e) { if (e.target.closest('.grab')) return; var p = point(e); if (p[0] > 0 && p[1] > 0 && p[0] < F && p[1] < F) add('drive', p[0], p[1]); });
  svg.addEventListener('keydown', function (e) { if (e.ctrlKey || e.metaKey) return; var g = e.target.closest('.grab'); if (g && keys(e, g.getAttribute('data-g'))) e.stopPropagation(); });
  function size() { var b = svg.getBoundingClientRect(), w = Math.min(b.width / (F + 2 * SIDE), b.height / VIEW); drawBar(); moveRobot(); if (w > 20 && Math.abs(1 / w - px) > px * .01) { px = 1 / w; drawField(); drawPath(); } }
  if (window.ResizeObserver) new ResizeObserver(size).observe($('field')); else addEventListener('resize', size); size();
}

/* ---------- top of the page ---------- */
/* On the website the guide is one folder up. In a copy of the project it is inside ftc-lib. */
var local = location.protocol === 'file:';
function findDocs() { if (!local && !/\.github\.io$/.test(location.hostname) && window.fetch) fetch('../pages/auto-builder.html', {method: 'HEAD'}).then(function (r) { if (!r.ok) { local = true; speak(); later(); } }, function () { /* offline: the links stay as they are */ }); }
function docs(path) { var home = local ? '../ftc-lib/docs/' : '../'; return home + (W.lang === 'ro' ? 'ro/' : '') + path; }
function speak() {
  document.documentElement.lang = W.lang; document.title = T('Auto builder') + ' | Pursuit';
  Array.prototype.forEach.call(document.querySelectorAll('[data-t]'), function (n) { n.textContent = T(n.getAttribute('data-t')); });
  function name(id, s) { $(id).setAttribute('aria-label', T(s)); $(id).title = T(s); }
  name('undo', 'Undo'); name('redo', 'Redo'); name('theme', 'Change between light and dark'); $('home').setAttribute('aria-label', T('Pursuit, first page')); $('name').setAttribute('aria-label', T('Name of the Auto')); $('scrub').setAttribute('aria-label', T('Time in the Auto'));
  svg.setAttribute('aria-label', T('Field from above. The points can be dragged or moved with the arrow keys.'));
  $('lang').textContent = W.lang === 'ro' ? 'EN' : 'RO'; $('lang').setAttribute('aria-label', W.lang === 'ro' ? 'English' : 'Română'); $('home').href = docs('index.html'); $('docs2').href = $('docs').href = docs('pages/auto-builder.html'); $('play').textContent = T(playing ? 'Pause' : 'Play');
}
function openFile(file) {
  if (!file) return; if (file.size > 5e6) { toast(T('This is not an Auto file from this page.')); return; }
  file.text().then(function (s) { var a = null, raw = null; try { raw = JSON.parse(s); a = A.inspect(raw); } catch (e) { a = null; } if (raw && raw.kind === 'kodi-pursuit-robot' && raw.version === 1) { var own = {}; ['drive', 'side', 'length', 'width', 'speed', 'accel', 'brake', 'turn', 'limit'].forEach(function (k) { own[k] = raw[k]; }); var many = setRobot(own); setTab('robot'); if (!many) toast(T('Robot opened')); return; } if (!a || !a.auto) { toast(T('This is not an Auto file from this page.')); return; }
    take(a, function (a) { play(false); sel = null; time = 0; change(function () { auto = a; }); drawField(); toast(T('Opened {0}', [a.name])); }); }, function () { toast(T('This is not an Auto file from this page.')); });
}
function save() { download((C.className(auto.name) || 'Auto') + '.json', JSON.stringify(auto, null, 1) + '\n', 'application/json'); }

var stored = null; try { stored = A.clean(JSON.parse(read('auto'))); } catch (e) { stored = null; }
auto = A.tidy(stored || A.example()); unit = read('unit') === 'in' ? 'in' : 'cm'; library = ['pedro', 'road'].indexOf(read('library')) >= 0 ? read('library') : 'kodi';
W.lang = (read('lang') || navigator.language || 'en').slice(0, 2) === 'ro' ? 'ro' : 'en';
sim = A.run(auto); notes = A.check(auto, sim);
$('undo').appendChild(icon(BACK)); $('redo').appendChild(icon(AGAIN));
build(); speak(); findDocs(); drawField(); setTab('steps'); update();
$('undo').onclick = function () { step(undo, redo); drawField(); }; $('redo').onclick = function () { step(redo, undo); drawField(); };
$('save').onclick = save; $('open').onclick = function () { $('pick').click(); }; $('pick').onchange = function () { openFile(this.files[0]); this.value = ''; };
$('fresh').onclick = function () { play(false); sel = null; time = 0; change(function (a) { auto = A.empty(a.robot, a.field, a.stuck); }); toast(T('New Auto. Undo brings the old one back.')); };
$('name').onchange = function () { var v = this.value; change(function (a) { a.name = v; }); this.value = auto.name; };
$('play').onclick = function () { play(!playing); }; $('scrub').oninput = function () { if (playing) play(false); seek(+this.value); };
$('lang').onclick = function () { W.lang = W.lang === 'ro' ? 'en' : 'ro'; write('lang', W.lang); speak(); drawField(); drawPath(); moveRobot(); later(); };
$('theme').onclick = function () { var d = document.documentElement, dark = d.dataset.theme ? d.dataset.theme === 'dark' : matchMedia('(prefers-color-scheme: dark)').matches; d.dataset.theme = dark ? 'light' : 'dark'; write('theme', d.dataset.theme); };
['steps', 'robot', 'code'].forEach(function (t, i, all) { $('t-' + t).onclick = function () { setTab(t); }; $('t-' + t).onkeydown = function (e) { var n = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? 2 : 0; if (n) { n = all[(i + n) % 3]; setTab(n); $('t-' + n).focus(); } }; });
addEventListener('keydown', function (e) {
  var typing = /^(INPUT|SELECT|TEXTAREA)$/.test(e.target.tagName) && e.target.type !== 'range', k = e.key.toLowerCase();
  if ((e.ctrlKey || e.metaKey) && k === 's') { e.preventDefault(); if (typing) e.target.blur(); save(); return; }
  if (typing) return;
  if ((e.ctrlKey || e.metaKey) && (k === 'z' || k === 'y')) { e.preventDefault(); if (k === 'y' || e.shiftKey) step(redo, undo); else step(undo, redo); drawField(); return; }
  if (e.key === ' ' && e.target.tagName !== 'BUTTON' && e.target.tagName !== 'A') { e.preventDefault(); play(!playing); }
});
})();
