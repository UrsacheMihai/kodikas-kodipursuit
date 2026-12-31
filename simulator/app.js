/* The page of the Simulator: controls, picture, replay, forms and files. */
(function () {
'use strict';
var A = window.KodiAuto, P = window.KodiPath, G = window.KodiGame, B = window.KodiFlight, D = window.KodiField, W = window.KodiWords, S = A.SEASON, F = A.FIELD, RAD = A.RAD, INCH = .0254;
var robot, set, auto, faults = {}, belief = true, unit = 'cm', tab = 'match', state = 'setup', game = null, tape = null, tapeTime = 0, playing = false, speed = 1, last = null, news = '', newsUntil = 0, sent = 0;
function $(id) { return document.getElementById(id); }
function read(key) { try { return localStorage.getItem('pursuit-' + key); } catch (e) { return null; } }
function write(key, value) { try { localStorage.setItem('pursuit-' + key, value); } catch (e) { if (!forgets && ['auto', 'robot', 'sim'].indexOf(key) >= 0) { forgets = true; KodiNotice(T('This browser does not keep your work.'), [T('Save it as a file before you close or reload the page.')], [[T('OK')]]); } } }
var forgets = false;
/* Opens an Auto at once if all of it fits. Otherwise the person decides first. */
function take(found, open) { if (!found.lost.length) { open(found.auto); return; } KodiNotice(T('Not everything in “{0}” fits.', [found.auto.name]), found.lost.map(function (p) { return T(p[0], p[1]); }), [[T('Open anyway'), function () { open(found.auto); }], [T('Cancel')]]); }
function parse(s) { try { return JSON.parse(s); } catch (e) { return null; } }
/* Text always goes in as text, never as HTML, because names come from files. */
function put(node, props, kids) {
  Object.keys(props || {}).forEach(function (k) { var v = props[k]; if (v === null || v === undefined || v === false) return; if (k === 'text') node.textContent = v; else if (k.slice(0, 2) === 'on') node.addEventListener(k.slice(2), v); else node.setAttribute(k, v === true ? '' : v); });
  (kids || []).forEach(function (c) { if (c) node.appendChild(typeof c === 'string' ? document.createTextNode(c) : c); });
  return node;
}
function el(tag, props, kids) { return put(document.createElement(tag), props, kids); }
function sv(tag, props, kids) { return put(document.createElementNS('http://www.w3.org/2000/svg', tag), props, kids); }
function clear(n) { while (n.firstChild) n.removeChild(n.firstChild); return n; }
function toast(s) { var t = $('toast'); t.textContent = s; t.className = 'on'; clearTimeout(toast.timer); toast.timer = setTimeout(function () { t.className = ''; }, 3500); }
function hint(s) { return el('p', {class: 'hint', text: s}); }
function plain(s, go, key) { return el('button', {type: 'button', class: 'plain', 'data-f': key, text: s, onclick: go}); }

/* ---------- form parts ---------- */
var KINDS = {
  length: {of: function () { return unit === 'in' ? INCH : .01; }, digits: 1, step: 1, name: function () { return unit === 'in' ? 'in' : 'cm'; }},
  speed: {of: function () { return 1; }, digits: 2, step: .1, name: function () { return 'm/s'; }}, accel: {of: function () { return 1; }, digits: 1, step: .1, name: function () { return 'm/s²'; }},
  angle: {of: function () { return 1; }, digits: 1, step: 1, name: function () { return '°'; }}, turning: {of: function () { return 1; }, digits: 0, step: 10, name: function () { return '°/s'; }},
  share: {of: function () { return .01; }, digits: 0, step: 5, name: function () { return '%'; }}, percent: {of: function () { return 1; }, digits: 1, step: .5, name: function () { return '%'; }},
  rate: {of: function () { return 1; }, digits: 1, step: .5, name: function () { return T('per second'); }}, balls: {of: function () { return 1; }, digits: 0, step: 1, name: function () { return T('balls'); }}
};
function show(v, k) { return String(+(v / k.of()).toFixed(k.digits)); }
function field(label, kind, value, take, key) {
  var k = KINDS[kind], input = el('input', {type: 'text', inputmode: 'decimal', autocomplete: 'off', 'data-f': key, value: show(value, k)});
  input.addEventListener('focus', function () { input.select(); });
  input.addEventListener('change', function () { var s = input.value.trim().replace(',', '.'); if (!/^(\d+\.?\d*|\.\d+)$/.test(s)) { input.value = show(value, k); return; } take(+s * k.of()); });
  input.addEventListener('keydown', function (e) { if (e.key !== 'ArrowUp' && e.key !== 'ArrowDown') return; var s = input.value.trim().replace(',', '.'); if (s === '' || !isFinite(s)) return; e.preventDefault(); take(Math.max(0, +(+s + (e.key === 'ArrowUp' ? 1 : -1) * k.step).toFixed(3)) * k.of()); });
  return el('label', {}, [label, el('span', {class: 'unit'}, [input, el('span', {text: k.name()})])]);
}
function seg(label, options, value, take, key) {
  return el('div', {class: 'lab', role: 'group', 'aria-label': label}, [el('span', {text: label}), el('div', {class: 'seg'}, options.map(function (o, n) { return el('button', {type: 'button', 'aria-pressed': String(o[0] === value), 'data-f': key + n, text: o[1], onclick: function () { take(o[0]); }}); }))]);
}
function check(label, more, value, take, key) { var i = el('input', {type: 'checkbox', 'data-f': key, onchange: function () { take(i.checked); }}); i.checked = value; return el('label', {class: 'check'}, [i, el('span', {}, [label, more ? el('small', {text: more}) : null])]); }
/* Draws a part of the panel again and keeps the keyboard focus. */
function keep(draw) { var a = document.activeElement, k = a && a.getAttribute && a.getAttribute('data-f'); draw(); if (k) { var n = document.querySelector('[data-f="' + k + '"]'); if (n && n !== document.activeElement) { n.focus({preventScroll: true}); if (n.type === 'text') n.select(); } } }

/* ---------- match tab ---------- */
var table = null, side = null, count = null;
function change(name, v) { set[name] = v; set = G.setup(set); write('sim', JSON.stringify(set)); preview(); later(); }
function drawMatch() {
  var box = clear($('p-match')); table = side = count = null;
  if (state === 'setup') {
    var teleop = set.mode !== 'full';
    put(box, {}, [
      el('p', {class: 'box', text: T('POLLEN first for now. More NECTAR support is coming soon.')}),
      seg(T('Your alliance'), [['red', T('Red')], ['blue', T('Blue')]], set.side, function (v) { change('side', v); }, 'side'),
      seg(T('What to play'), [['full', T('Whole match')], ['teleop', T('TeleOp')], ['free', T('Practice')]], set.mode, function (v) { change('mode', v); }, 'mode'),
      hint(T(set.mode === 'full' ? '30 s Auto, 8 s pause, 2 min TeleOp.' : set.mode === 'teleop' ? '2 minutes, with the balls as they lie at the start of a match.' : 'No clock. All NECTAR may come in and Flowers count at once.')),
      teleop ? null : seg(T('During Auto'), [['none', T('Stand still')], ['file', T('Run an Auto')], ['hand', T('I drive')]], set.auto, function (v) { change('auto', v); }, 'auto'),
      teleop || set.auto !== 'hand' ? null : hint(T('Only for practice. In a real match nobody may drive in Auto.')),
      teleop || set.auto !== 'file' ? null : el('div', {class: 'box'}, autoBox()),
      robot.drive === 'tank' ? hint(T('A tank drive moves forward and backward. Left and right turn it.')) : seg(T('Pushing the stick forward moves the robot'), [['field', T('away from you')], ['robot', T('where it looks')]], set.centric, function (v) { change('centric', v); }, 'centric'),
      seg(T('Look at the field from'), [['driver', T('your place')], ['audience', T('the audience')]], set.view, function (v) { change('view', v); }, 'view'),
      el('h2', {text: T('When the Hive tips')}), hint(T('The manual does not say how many balls are needed. These numbers are assumed. Test it on a real Hive.')),
      el('div', {class: 'row'}, [field(T('First TIP after'), 'balls', set.first, function (v) { change('first', v); }, 'first'), field(T('Next TIPS after'), 'balls', set.next, function (v) { change('next', v); }, 'next')])]);
    return;
  }
  table = el('tbody'); count = el('p', {class: 'hint'}); side = el('div', {class: 'side'}); var total = el('tr'); table.total = total;
  put(box, {}, [el('h2', {text: T(state === 'live' ? 'If the match ended now' : 'Result')}),
    el('table', {}, [el('thead', {}, [el('tr', {}, [el('th'), el('th', {scope: 'col', text: T('Red')}), el('th', {scope: 'col', text: T('Blue')})])]), table, el('tfoot', {}, [total])]), count,
    state === 'tape' && tape.m.hidden ? el('div', {class: 'box'}, [el('p', {text: T('The surprise fault was: {0}', [T(FAULTS[tape.m.hidden][0])])})]) : null,
    state === 'live' ? el('div', {}, [el('h2', {text: T('Last shot from the side')}), side]) : null,
    state === 'live' ? plain(T('End the match'), done, 'end') : null,
    hint(T('Simulated. Fouls are not counted, and the real field decides.'))]);
  fillTable();
}
function autoBox() {
  var kids = []; if (!G.canRun(robot, myAuto())) return [el('p', {text: T('“{0}” does not fit a tank drive, because the robot looks away from its path there. Choose the tank drive for it in the Auto builder. Until then the robot stands still in Auto.', [auto.name])}), el('p', {}, [el('a', {href: '../auto-builder/index.html', text: T('Open the Auto builder')})])]; if (!auto) return [el('p', {text: T('You have no Auto yet. The example runs instead. Draw your own in the Auto builder.')}), el('p', {}, [el('a', {href: '../auto-builder/index.html', text: T('Open the Auto builder')})])];
  kids.push(el('p', {text: T('Runs “{0}” from the Auto builder in this browser, or from a file you open here.', [auto.name])}));
  if (auto.start.x < F / 2 !== (set.side === 'red')) kids.push(el('p', {text: T('This Auto starts on the other side. Turn it by 180° for your alliance.')}), plain(T('Turn by 180°'), function () { auto = A.mirror(auto, 'rotate'); preview(); drawPanel(); }, 'half'));
  var lost = []; auto.steps.forEach(function (q) { (q.type === 'action' ? [q] : q.events || []).forEach(function (e) { if (!G.meaning(e.name) && lost.indexOf(e.name) < 0) lost.push(e.name); }); });
  if (lost.length) kids.push(el('p', {text: T('These actions do nothing here: {0}. Names with shoot, intake on, intake off, eject or place work.', [lost.join(', ')])}));
  return kids;
}
var ROWS = [['leave', 'Left the wall in Auto'], ['autoPark', 'Parked at the end of Auto'], ['tipPoints', 'Hive TIPS'], ['cell', 'Balls in the raised cell'], ['flowers', 'Balls in owned Flowers'], ['bottom', 'Lowest NECTAR in a Flower'], ['garden', 'Balls in the Garden'], ['park', 'Parked at the end']];
function fillTable() {
  if (!table) return; var p = game ? game.points : tape.m.points, n = game ? game.match().shots : tape.m.shots, mode = game ? game.set.mode : tape.m.setup.mode;
  clear(table); ROWS.forEach(function (r) { if (r[0] === 'leave' || r[0] === 'autoPark') if (mode !== 'full') return; var tips = r[0] === 'tipPoints'; table.appendChild(el('tr', {}, [el('th', {scope: 'row', text: T(r[1]) + (tips ? ' (' + p.red.tips + ' / ' + p.blue.tips + ')' : '')}), el('td', {text: String(p.red[r[0]])}), el('td', {text: String(p.blue[r[0]])})])); });
  put(clear(table.total), {}, [el('th', {scope: 'row', text: T('Total')}), el('td', {text: String(p.red.total)}), el('td', {text: String(p.blue.total)})]);
  count.textContent = n[1] ? T('{0} of {1} shots went into the Hive.', [n[0], n[1]]) : T('No shots yet.');
}
/* The last shot seen from the side: distance to the right, height up. */
function drawSide() {
  if (!side) return; var s = game.shots[game.shots.length - 1], key = s ? s.id + (s.end || '') + s.path.length : ''; if (side.key === key && side.firstChild) return; side.key = key;
  if (!s) { put(clear(side), {}, [el('p', {text: T('Hold the shoot button to launch.')})]); return; }
  var wide = Math.max(1.6, s.far + .5), tall = Math.max(2.1, Math.max.apply(null, s.path.map(function (p) { return p[1]; })) + .15), w = 390, h = Math.min(260, w * tall / wide), k = Math.min(w / wide, h / tall), O = B.OPENING;
  function x(v) { return (6 + v * k * .97).toFixed(1); } function y(v) { return (h - 6 - v * k * .97).toFixed(1); }
  var low = [s.far - .0706, O.low], high = [s.far + .107, O.high], svg = sv('svg', {viewBox: '0 0 ' + w + ' ' + h.toFixed(0), role: 'img', 'aria-label': T('Path of the last shot and the opening of the Hive')});
  if (!s.wrong) { svg.appendChild(sv('path', {d: 'M' + [low, [low[0] + .265, low[1] - .153], [high[0] + .265, high[1] - .153], high].map(function (p) { return x(p[0]) + ' ' + y(p[1]); }).join('L') + 'Z', fill: set.side === 'red' ? D.RED : D.BLUE, 'fill-opacity': .4})); svg.appendChild(sv('path', {d: 'M' + x(low[0]) + ' ' + y(low[1]) + 'L' + x(high[0]) + ' ' + y(high[1]), stroke: 'var(--ink)', 'stroke-width': 3})); }
  svg.appendChild(sv('path', {d: 'M0 ' + (h - 3) + 'H' + w, stroke: 'var(--edge)', 'stroke-width': 2}));
  svg.appendChild(sv('path', {d: 'M' + s.path.map(function (p) { return x(p[0]) + ' ' + y(p[1]); }).join('L'), fill: 'none', stroke: s.end === 'in' ? 'var(--s)' : 'var(--hot)', 'stroke-width': 3, 'stroke-linejoin': 'round'}));
  var why = !s.end ? 'In the air' : {in: 'In the Hive', other: 'In the Hive of the other alliance', low: 'Too low', high: 'Too high', short: 'Too short', rim: 'It hit the outside of the Hive', wrong: 'From the wrong side. The raised cell opens on the other side.', beside: s.beside > 0 ? 'Too far to the right' : 'Too far to the left'}[s.end];
  put(clear(side), {}, [svg, el('p', {text: T(why) + (/\.$/.test(T(why)) ? ' ' : '. ') + T('Distance {0} m, launch speed {1} m/s, angle {2}°.', [s.far.toFixed(2), s.speed.toFixed(1), s.up.toFixed(0)])})]);
}

/* ---------- robot tab ---------- */
function changeRobot(name, v) { robot[name] = v; robot = G.robot(robot); write('robot', JSON.stringify(robot)); if (state === 'setup') preview(); else if (state === 'live') toast(T('This counts from the next match on.')); later(); }
function drawRobot() {
  var box = clear($('p-robot')); function f(label, kind, name) { return field(label, kind, robot[name], function (v) { changeRobot(name, v); }, 'r' + name); } function c(label, more, name) { return check(label, more, robot[name], function (v) { changeRobot(name, v); }, 'r' + name); }
  var from = A.clean(parse(read('auto')));
  put(box, {}, [hint(T('These are example numbers. Measure your own robot, or practice will feel wrong.')),
    el('h2', {text: T('Size and driving')}), el('div', {class: 'row'}, [f(T('Length'), 'length', 'length'), f(T('Width'), 'length', 'width'), f(T('Height'), 'length', 'high')]),
    el('label', {}, [T('Drive of the robot'), el('select', {'data-f': 'rdrive', onchange: function () { changeRobot('drive', this.value); }}, [['mecanum', 'Mecanum'], ['x', 'X-drive'], ['h', 'H-drive'], ['tank', 'Tank'], ['swerve', 'Swerve']].map(function (o) { return el('option', {value: o[0], selected: robot.drive === o[0], text: T(o[1])}); }))]),
    robot.drive === 'tank' ? hint(T('A tank drive moves forward and backward. Left and right turn it.')) : robot.drive === 'swerve' ? hint(T('Its wheels need a moment to turn. The page assumes one and a half turns each second.')) : null,
    el('div', {class: 'row'}, [f(T('Top speed'), 'speed', 'speed'), f(T('Turning speed'), 'turning', 'turn')]), el('div', {class: 'row'}, [f(T('Acceleration'), 'accel', 'accel'), f(T('Braking'), 'accel', 'brake')]), robot.drive === 'mecanum' || robot.drive === 'h' ? f(T('Speed sideways, compared with forward'), 'share', 'side') : null,
    el('h2', {text: T('Launcher')}), seg(T('Who aims'), [['turret', T('A turret')], ['body', T('The robot turns')], ['driver', T('The driver')]], robot.aim, function (v) { changeRobot('aim', v); }, 'raim'),
    el('div', {class: 'row'}, [f(T('Angle at 1 m'), 'angle', 'near'), f(T('Angle at 3 m'), 'angle', 'away')]), hint(T('For a launcher with a fixed angle, enter the same number twice. The robot picks the launch speed for each distance.')),
    el('div', {class: 'row'}, [f(T('Highest launch speed'), 'speed', 'shot'), f(T('Launch height'), 'length', 'exit')]), f(T('Shots'), 'rate', 'rate'),
    seg(T('The wheel spins the ball'), [['back', T('Backspin')], ['top', T('Topspin')]], robot.turns, function (v) { changeRobot('turns', v); }, 'rturns'), f(T('Amount of spin'), 'share', 'spin'),
    hint(T('Backspin: the wheel is under the ball, and the air lifts the ball. Topspin: the wheel is above the ball, and the air pushes it down.')), hint(T('0% means no spin. At 100% the skin of the ball turns as fast as the ball flies.')),
    el('p', {}, [el('a', {href: docs('pages/spin.html'), text: T('More about spin')})]),
    el('div', {class: 'row'}, [f(T('Spread to the sides'), 'angle', 'wide'), f(T('Spread of the speed'), 'percent', 'uneven')]), hint(T('About 2 of 3 shots stay within the spread.')), c(T('Aims ahead while driving'), T('Without it, a moving robot misses.'), 'lead'),
    el('h2', {text: T('Intake')}), el('div', {class: 'row'}, [f(T('Width of the intake'), 'length', 'mouth'), f(T('Picks up'), 'rate', 'take')]), c(T('Takes its own NECTAR too'), '', 'nectar'), c(T('Takes POLLEN out of the Flowers'), T('Drive the front to a Flower with the intake on.'), 'flowers'), c(T('Can place into the top of a Flower'), '', 'place'),
    el('h2', {text: T('Robot file')}), hint(T('The Auto builder opens this file too and takes drive, size, speeds and accelerations from it.')),
    el('div', {class: 'foot'}, [plain(T('Save robot'), function () { download('robot.json', JSON.stringify(robot, null, 1) + '\n'); }, 'rsave'), plain(T('Open robot'), function () { $('pick').click(); }, 'ropen'), from ? plain(T('Take the numbers from the Auto builder'), function () { ['drive', 'length', 'width', 'speed', 'accel', 'brake', 'turn', 'limit'].forEach(function (k) { robot[k] = from.robot[k]; }); if (from.robot.side) robot.side = from.robot.side; changeRobot('kind', robot.kind); toast(T('Done')); }, 'rauto') : null, plain(T('Example numbers'), function () { robot = G.robot({}); changeRobot('kind', robot.kind); }, 'rnew')]),
    seg(T('Units'), [['cm', T('Centimeters')], ['in', T('Inches')]], unit, function (v) { unit = v; write('unit', v); later(); }, 'units')]);
}

/* ---------- faults ---------- */
var FAULTS = {
  position: ['The position sensor stops', 'The robot thinks that it stands still, so it aims wrong.'],
  wheel: ['A dead wheel was moved', 'The position drifts away a little with every turn.'],
  heading: ['The heading drifts', 'About 1.5° per second. Driving away from you slowly becomes driving to the side.'],
  battery: ['Weak battery', 'Slower driving and less launch speed.'],
  motor: ['One drive motor is dead', 'It is the front left one. The robot pulls to one side.'],
  launcher: ['The launcher is too slow', 'Every shot leaves with 10% less speed.'],
  intake: ['The intake is blocked', 'It picks up nothing.']
};
function drawFaults() {
  put(clear($('p-faults')), {}, [hint(T('Switch faults on and off at any time, also during a match. Practise what you will do when it happens.')),
    el('div', {id: 'faults'}, G.FAULTS.map(function (f) { return check(T(FAULTS[f][0]), T(f === 'motor' && robot.drive === 'swerve' ? 'It is the front left one. The robot speeds up and brakes more slowly.' : FAULTS[f][1]), !!faults[f], function (v) { faults[f] = v; if (game) { game.faults[f] = v; game.mark('fault', game.bot.x, game.bot.y); } }, 'f' + f); })),
    el('h2', {text: T('Surprise')}), check(T('One hidden fault in the next match'), T('It begins at some moment and the page tells you at the end what it was.'), set.surprise, function (v) { change('surprise', v); }, 'surprise'),
    el('h2', {text: T('Help')}), check(T('Show where the robot thinks it is'), T('A dashed outline, as soon as it is wrong.'), belief, function (v) { belief = v; paint(); }, 'belief'),
    hint(T('To correct the position, push the robot straight into a corner and use the corner button. Correct the aim by hand with the two trim buttons.'))]);
}

/* ---------- controls ---------- */
var CONTROLS = [
  ['Drive', ['W', 'A', 'S', 'D'], 'left stick'], ['Turn', ['Q', 'E'], 'right stick'], ['Slow', ['Shift'], 'LT / L2'], ['Shoot (hold)', ['Space'], 'RT / R2'], ['Intake on or off', ['F'], 'A / ✕'], ['Push balls out (hold)', ['R'], 'RB / R1'],
  ['Place into a Flower', ['V'], 'B / ○'], ['Bring in one NECTAR', ['N'], 'X / □'], ['I am in a corner', ['C'], 'Y / △'], ['Trim the aim left or right', ['Z', 'X'], 'D-pad'], ['Pause', ['P'], 'Start / Options']];
function drawKeys() {
  var pad = gamepad();
  put(clear($('p-keys')), {}, [el('table', {}, [el('thead', {}, [el('tr', {}, [el('th'), el('th', {scope: 'col', style: 'text-align:left', text: T('Keyboard')}), el('th', {scope: 'col', style: 'text-align:left', text: 'Gamepad'})])]), el('tbody', {}, CONTROLS.map(function (c) { var keys = el('td'); c[1].forEach(function (k, i) { if (i) keys.appendChild(document.createTextNode(' ')); keys.appendChild(el('kbd', {text: k === 'Space' ? T('Space') : k})); }); return el('tr', {}, [el('th', {scope: 'row', text: T(c[0])}), keys, el('td', {text: T(c[2])})]); }))]),
    el('div', {class: 'box'}, [el('p', {text: pad ? T('Gamepad found: {0}', [pad.id.slice(0, 60)]) : T(gamepad(true) ? 'The browser does not know the buttons of this gamepad. On a Logitech F310, set the switch at the back to X.' : 'No gamepad yet. Connect it and press any button.')})]),
    hint(T('The turning keys also work as the left and right arrows. Pause stops the clock, which a real match never does.'))]);
}

/* ---------- panel ---------- */
var TABS = ['match', 'robot', 'faults', 'keys'];
function setTab(t) { tab = t; TABS.forEach(function (n) { var on = n === t; $('t-' + n).setAttribute('aria-selected', String(on)); $('t-' + n).tabIndex = on ? 0 : -1; $('p-' + n).hidden = !on; }); drawPanel(); }
/* Forms are drawn again after the mouse button is up, so that a click right after typing is never lost. */
var down = false, waiting = false;
function later() { if (!waiting) { waiting = true; setTimeout(flush, 0); } }
function flush() { if (waiting && !down) { waiting = false; drawPanel(); } }
function up() { down = false; if (waiting) setTimeout(flush, 0); }
addEventListener('pointerdown', function (e) { down = e.button === 0; }, true); addEventListener('keydown', up, true); addEventListener('blur', up); ['pointerup', 'pointercancel'].forEach(function (n) { addEventListener(n, up, true); });
function drawPanel() { keep(function () { $('save').disabled = !tape; $('fresh').disabled = state === 'setup'; if (tab === 'match') drawMatch(); if (tab === 'robot') drawRobot(); if (tab === 'faults') drawFaults(); if (tab === 'keys') drawKeys(); }); if (state === 'live') drawSide(); }

/* ---------- picture ---------- */
var canvas = $('canvas'), pen = canvas.getContext('2d'), look = 'audience', scale = 1, left = 0, top = 0, far = 0, INK = '#e7ece9';
/* From the place of the drivers the picture is turned, so that away from you is up. */
function px(x, y) { return look === 'audience' ? [left + x * scale, top + (F - y) * scale] : look === 'red' ? [left + (F - y) * scale, top + (F - x) * scale] : [left + y * scale, top + x * scale]; }
function way(h) { return look === 'audience' ? -h : look === 'red' ? -h - Math.PI / 2 : -h + Math.PI / 2; }
function trace(points, close) { pen.beginPath(); points.forEach(function (p, i) { var q = px(p[0], p[1]); if (i) pen.lineTo(q[0], q[1]); else pen.moveTo(q[0], q[1]); }); if (close) pen.closePath(); }
function disc(x, y, r) { var q = px(x, y); pen.beginPath(); pen.arc(q[0], q[1], r * scale, 0, 2 * Math.PI); }
function words(s, x, y, size, color, bold, turn) { var q = px(x, y); pen.save(); pen.translate(q[0], q[1]); if (turn) pen.rotate(turn); pen.fillStyle = color; pen.font = (bold ? '600 ' : '') + size + 'px "Segoe UI",system-ui,sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'; pen.fillText(s, 0, 0); pen.restore(); }
function draw(o) {
  if (o.t) { words(T(o.t), o.at[0], o.at[1], o.size * P.clamp(scale / 120, .75, 1), o.fill, o.bold); return; }
  if (o.c) disc(o.c[0], o.c[1], o.c[2]); else trace(o.p, o.close);
  if (o.fill) { pen.globalAlpha = o.alpha || 1; pen.fillStyle = o.fill; pen.fill(); pen.globalAlpha = 1; }
  if (o.line) { pen.strokeStyle = o.line; pen.lineWidth = o.m ? o.m * scale : o.w; pen.setLineDash(o.dash || []); pen.stroke(); pen.setLineDash([]); }
}
var BALL = {p: [D.POLLEN, D.EDGE, B.POLLEN], r: ['#ff5a52', '#5e0f0b', B.NECTAR], b: ['#6c8dff', '#14235e', B.NECTAR]};
function ball(b) { var c = BALL[b.k]; disc(b.x, b.y, c[2] * (1 + .4 * Math.min(2.5, Math.max(0, b.z)))); pen.fillStyle = c[0]; pen.fill(); pen.strokeStyle = c[1]; pen.lineWidth = 1; pen.stroke(); }
/* A ball that is higher up is drawn bigger. */
function drawBot(at, cfg, sideName, ghost, turret, intake) {
  var q = px(at.x, at.y), l = 1 / scale; pen.save(); pen.translate(q[0], q[1]); pen.rotate(way(at.h)); pen.scale(scale, -scale); pen.lineWidth = 2 * l; pen.beginPath(); pen.rect(-cfg.length / 2, -cfg.width / 2, cfg.length, cfg.width);
  if (ghost) { pen.setLineDash([6 * l, 4 * l]); pen.strokeStyle = '#4dd0e1'; pen.stroke(); pen.restore(); pen.setLineDash([]); return; }
  pen.globalAlpha = .85; pen.fillStyle = sideName === 'red' ? '#8c1d18' : '#1f3a99'; pen.fill(); pen.globalAlpha = 1; pen.strokeStyle = '#fff'; pen.stroke();
  pen.fillStyle = 'rgba(18,23,26,.75)'; D.wheels(cfg.drive, cfg.length, cfg.width).forEach(function (w) { pen.beginPath(); w.forEach(function (p, i) { if (i) pen.lineTo(p[0], p[1]); else pen.moveTo(p[0], p[1]); }); pen.fill(); });
  pen.fillStyle = intake ? '#7ddc8a' : '#c3cbc7'; pen.fillRect(cfg.length / 2 - .03, -cfg.mouth / 2, .03, cfg.mouth);
  pen.rotate(turret); pen.beginPath(); pen.arc(0, 0, .07, 0, 2 * Math.PI); pen.fillStyle = '#20262a'; pen.fill(); pen.stroke(); pen.fillStyle = '#fff'; pen.fillRect(0, -.018, .13, .036); pen.restore();
}
function scene() {
  if (tape && state === 'tape') { var v = tape.at(Math.round(tapeTime / G.TICK)); v.cfg = tape.m.robot; v.side = tape.m.setup.side; v.mode = tape.m.setup.mode; v.marks = tape.m.marks; return v; }
  var g = game, p = g.points; return {time: g.time, robot: g.bot, est: g.est, intake: g.intake, tilt: {red: g.hive.red.tilt / B.TILT, blue: g.hive.blue.tilt / B.TILT}, red: p.red.total, blue: p.blue.total, load: g.load.map(function (id) { return g.balls[id].k; }).join(''), cfg: g.cfg, side: g.set.side, mode: g.set.mode, marks: g.marks,
    balls: g.balls.map(function (b) { if (b.s === 'bot' || b.s === 'hand') return {k: b.k, x: 0, y: 0, z: -1}; if (b.s === 'flower') return {k: b.k, x: b.x, y: b.y, z: .01 + .06 * (1 + Math.max.apply(null, g.flowers.map(function (l) { return l.indexOf(b.id); })))}; return b; })};
}
function paint() {
  var box = canvas.getBoundingClientRect(), dots = window.devicePixelRatio || 1, w = Math.round(box.width * dots), h = Math.round(box.height * dots); if (!w || !h) return;
  if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
  var v = scene(), full = [null, null, null, null], stack = [-1, -1, -1, -1], many = [0, 0, 0, 0], want = 0, low = [], high = []; look = set.view === 'audience' ? 'audience' : v.side;
  v.balls.forEach(function (b) {
    if (b.z < 0) return; want = Math.max(want, -b.x, -b.y, b.x - F, b.y - F);
    for (var i = 0; i < 4; i++) if (b.z < .6 && Math.abs(b.x - S.flowers[i][0]) < .003 && Math.abs(b.y - S.flowers[i][1]) < .003) { many[i]++; if (b.z > stack[i]) { stack[i] = b.z; full[i] = BALL[b.k][0]; } return; }
    (b.z < .78 ? low : high).push(b);
  });
  /* the picture slowly gets wider while balls are outside */
  want = want > 0 ? want + .1 : 0; far = Math.abs(want - far) < .01 || state === 'setup' ? want : far + (want - far) * .1;
  var sides = Math.max(.26, far), ends = Math.max(.12, far), turned = look !== 'audience', X = turned ? ends : sides, Y = turned ? sides : ends;
  scale = Math.max(1, Math.min(box.width / (F + 2 * X), box.height / (F + 2 * Y))); left = (box.width - F * scale) / 2; top = (box.height - F * scale) / 2;
  pen.setTransform(dots, 0, 0, dots, 0, 0); pen.clearRect(0, 0, box.width, box.height); pen.lineJoin = 'round';
  D.floor(true).forEach(draw);
  words(T('Red alliance'), -.13, F / 2, 13, INK, true, turned ? 0 : -Math.PI / 2); words(T('Blue alliance'), F + .13, F / 2, 13, INK, true, turned ? 0 : Math.PI / 2); words(T('Audience'), F / 2, -.065, 12, INK, false, look === 'red' ? Math.PI / 2 : look === 'blue' ? -Math.PI / 2 : 0);
  D.flowers(full).forEach(draw); low.forEach(ball); D.hive(v.tilt.red, v.tilt.blue).forEach(draw);
  var r = v.robot, t = [S.hiveX[v.side], F / 2 + (v.tilt[v.side] > 0 ? 1 : -1) * B.OPENING.out], turret = v.cfg.aim === 'turret' ? r.turret : 0, d = Math.hypot(t[0] - r.x, t[1] - r.y);
  if (v.load && state !== 'setup') { trace([[r.x, r.y], [r.x + d * Math.cos(r.h + turret), r.y + d * Math.sin(r.h + turret)]]); pen.strokeStyle = '#ffe36b'; pen.lineWidth = 2; pen.stroke(); }
  drawBot(r, v.cfg, v.side, false, turret, v.intake);
  if (belief && v.est && (Math.hypot(v.est.x - r.x, v.est.y - r.y) > .03 || Math.abs(P.wrap(v.est.h - r.h)) > 3 * RAD)) drawBot(v.est, v.cfg, v.side, true);
  S.flowers.forEach(function (f, i) { var q = .15; words(String(many[i]), f[0] + (f[0] < .1 ? q : f[0] > F - .1 ? -q : 0), f[1] + (f[1] < .1 ? q : f[1] > F - .1 ? -q : 0), 13, '#fff', true); });
  high.sort(function (a, b) { return a.z - b.z; }).forEach(ball);
  for (var i = v.marks.length - 1; i >= 0; i--) { var m = v.marks[i], age = v.time - m[0] * G.TICK; if (state === 'live' && age > 1) break; if (age < 0 || age > 1 || m[1] !== 'in' && m[1] !== 'miss') continue; disc(m[2] / 1000, m[3] / 1000, .08 + .1 * age); pen.globalAlpha = 1 - age; pen.strokeStyle = m[1] === 'in' ? '#7dff9b' : '#ff7a70'; pen.lineWidth = 4; pen.stroke(); pen.globalAlpha = 1; }
  var ph = state === 'live' && game.phase === 'settle' ? ['settle', 0] : G.phaseAt(v.mode, v.time), sec = v.mode === 'free' ? ph[1] : Math.ceil(ph[1] - 1e-6), clock = Math.floor(sec / 60) + ':' + ('0' + Math.floor(sec % 60)).slice(-2);
  text('red', String(v.red)); text('blue', String(v.blue)); text('clock', clock); text('phase', T(state === 'setup' ? 'Ready' : {auto: 'Auto', pause: 'Pause before TeleOp', teleop: 'TeleOp', free: 'Practice', settle: 'End'}[ph[0]]));
  var key = v.load + v.intake + W.lang; if ($('load').key !== key) { $('load').key = key; put(clear($('load')), {role: 'img', 'aria-label': T('{0} of 4 balls on the robot', [v.load.length])}, [0, 1, 2, 3].map(function (n) { return el('i', {class: v.load.charAt(n)}); }).concat(el('span', {class: v.intake ? 'on' : '', text: T(v.intake ? 'Intake on' : 'Intake off')}))); }
}
function text(id, s) { var n = $(id); if (n.textContent !== s) n.textContent = s; }

/* ---------- keyboard, gamepad and touch ---------- */
var held = {}, was = [], pad = {x: 0, y: 0, turn: 0, shoot: false, seen: false};
var ACTIONS = {
  intake: function () { game.intake = !game.intake; }, place: function () { game.place(); }, nectar: function () { game.enter(); }, left: function () { trim(1); }, right: function () { trim(-1); },
  corner: function () { note(T(game.corner() ? 'The robot knows its place again.' : 'Push the robot straight into a corner first.')); }
};
/* While an Auto from a file runs, only the drive team may bring in NECTAR. */
function act(name) { if (name !== 'nectar' && game.runsAlone()) note(T('The Auto drives alone. Your keys work again in TeleOp.')); else ACTIONS[name](); }
function trim(d) { game.trim = P.clamp(game.trim + d, -30, 30); note(T('Aim trim {0}°', [(game.trim > 0 ? '+' : '') + game.trim + (game.trim > 0 ? ' ' + T('left') : game.trim < 0 ? ' ' + T('right') : '')])); }
var PRESS = {KeyF: 'intake', KeyV: 'place', KeyN: 'nectar', KeyC: 'corner', KeyZ: 'left', KeyX: 'right'}, HOLD = {KeyW: 1, KeyA: 1, KeyS: 1, KeyD: 1, KeyQ: 1, KeyE: 1, ArrowLeft: 1, ArrowRight: 1, ShiftLeft: 1, ShiftRight: 1, Space: 1, KeyR: 1};
function busy(e) { var t = e.target; return /^(INPUT|SELECT|TEXTAREA)$/.test(t.tagName) && t.type !== 'checkbox' && !(t.type === 'range' && e.code === 'Space') || t.type === 'checkbox' && e.code === 'Space' || /^(BUTTON|A)$/.test(t.tagName) && e.code === 'Space' || t.getAttribute && t.getAttribute('role') === 'tab' && /^Arrow/.test(e.code); }
addEventListener('keydown', function (e) {
  if (e.key === 'Meta') letGo();
  if (e.ctrlKey || e.metaKey || e.altKey || busy(e)) return;
  if (state === 'tape' && e.code === 'Space') { e.preventDefault(); if (!e.repeat) toggle(); return; }
  if (state !== 'live') { if (e.code === 'Space' && e.target === $('field')) { e.preventDefault(); toggle(); } return; }
  if (e.code === 'KeyP' && !e.repeat) { toggle(); return; }
  if (HOLD[e.code]) { held[e.code] = true; e.preventDefault(); }
  if (PRESS[e.code] && playing && !e.repeat) { e.preventDefault(); act(PRESS[e.code]); }
});
addEventListener('keyup', function (e) { delete held[e.code]; });
var lifts = [];
function letGo() { held = {}; lifts.forEach(function (lift) { lift(); }); pad.x = pad.y = pad.turn = 0; pad.shoot = false; }
addEventListener('blur', letGo); addEventListener('contextmenu', letGo); document.addEventListener('visibilitychange', function () { if (document.hidden) { letGo(); if (state === 'live' && playing) { toggle(); note(T('Paused, because the page was hidden.')); } } });
/* Only gamepads whose buttons the browser knows. Flight sticks and other devices would drive the robot by accident. */
function gamepad(strange) { var all = navigator.getGamepads ? navigator.getGamepads() : []; for (var i = 0; i < all.length; i++) if (all[i] && all[i].connected && (all[i].mapping === 'standard') !== !!strange) return all[i]; return null; }
['gamepadconnected', 'gamepaddisconnected'].forEach(function (n) { addEventListener(n, function () { was = []; if (tab === 'keys') drawPanel(); toast(T(n === 'gamepadconnected' ? 'Gamepad connected' : 'Gamepad lost')); }); });
function soft(v) { v = v || 0; return Math.abs(v) < .08 ? 0 : v; }
function input() {
  function k(a, b) { return held[a] || held[b] ? 1 : 0; }
  var q = {x: k('KeyD') - k('KeyA') + pad.x, y: k('KeyW') - k('KeyS') + pad.y, turn: k('KeyQ', 'ArrowLeft') - k('KeyE', 'ArrowRight') - pad.turn, slow: !!k('ShiftLeft', 'ShiftRight'), shoot: !!held.Space || pad.shoot, eject: !!held.KeyR}, g = gamepad();
  if (g) {
    var b = g.buttons, on = b.map(function (o) { return o.pressed || o.value > .4; }); q.x += soft(g.axes[0]); q.y -= soft(g.axes[1]); q.turn -= soft(g.axes[2]); q.slow = q.slow || on[6]; q.shoot = q.shoot || on[7]; q.eject = q.eject || on[5];
    [[0, 'intake'], [1, 'place'], [2, 'nectar'], [3, 'corner'], [14, 'left'], [15, 'right']].forEach(function (p) { if (on[p[0]] && !was[p[0]] && playing) act(p[1]); }); if (on[9] && !was[9]) toggle(); was = on;
  }
  q.x = P.clamp(q.x, -1, 1); q.y = P.clamp(q.y, -1, 1); q.turn = P.clamp(q.turn, -1, 1); return q;
}
function stick(id, move) {
  var n = $(id), knob = el('i'), finger = null; n.appendChild(knob);
  function go(e) { var b = n.getBoundingClientRect(), x = (e.clientX - b.left - b.width / 2) / 45, y = (e.clientY - b.top - b.height / 2) / 45, d = Math.hypot(x, y); if (d > 1) { x /= d; y /= d; } knob.style.transform = 'translate(' + 41 * x + 'px,' + 41 * y + 'px)'; move(soft(x), soft(-y)); }
  function lift() { finger = null; knob.style.transform = ''; move(0, 0); }
  lifts.push(lift); n.addEventListener('pointerdown', function (e) { e.preventDefault(); if (finger !== null) return; finger = e.pointerId; n.setPointerCapture(finger); go(e); }); n.addEventListener('pointermove', function (e) { if (e.pointerId === finger) go(e); });
  ['pointerup', 'pointercancel', 'lostpointercapture'].forEach(function (k) { n.addEventListener(k, function (e) { if (e.pointerId === finger) lift(); }); });
}
function drawPads() {
  pad.shoot = false;
  put(clear($('padB')), {}, [el('button', {type: 'button', text: T('Shoot'), onpointerdown: function (e) { e.preventDefault(); this.setPointerCapture(e.pointerId); pad.shoot = true; }, onpointerup: function () { pad.shoot = false; }, onpointercancel: function () { pad.shoot = false; }, onlostpointercapture: function () { pad.shoot = false; }})].concat([['intake', 'Intake'], ['place', 'Flower'], ['nectar', 'NECTAR'], ['corner', 'Corner']].map(function (o) { return el('button', {type: 'button', text: T(o[1]), onclick: function () { if (state === 'live' && playing) act(o[0]); }}); })));
}

/* ---------- match, pause and replay ---------- */
function note(s, sec) { news = s; newsUntil = performance.now() + (sec || 3) * 1000; text('now', s); }
function preview() { if (state !== 'setup') return; tape = null; game = new G.Game(robot, set, myAuto(), 1); far = 0; paint(); buttons(); text('now', ready()); }
function ready() { return T('Press Start. W A S D or the left stick drives, Space or the right trigger shoots.'); }
function myAuto() { return auto || A.example(robot.drive); }
function begin() {
  game = new G.Game(robot, set, myAuto(), Date.now() % 1e9); G.FAULTS.forEach(function (f) { game.faults[f] = !!faults[f]; }); tape = null; state = 'live'; playing = true; last = null; far = 0; letGo(); buttons(); setTab(tab === 'keys' || tab === 'robot' ? 'match' : tab); $('field').focus({preventScroll: true}); note(T(set.mode === 'full' && set.auto === 'file' && !game.auto ? 'This Auto does not fit a tank drive. The robot stands still.' : set.mode === 'full' && set.auto !== 'hand' ? 'Auto runs. You drive after the pause.' : 'Go!')); run();
}
function done() { letGo(); if (game.tick < 10) { fresh(); return; } game.finish(); var raw = game.match(), hidden = game.hidden; tape = new G.Tape(raw); tapeTime = tape.to * G.TICK; state = 'tape'; playing = false; game = null; buttons(); setTab('match'); paint(); note(T('Match over. Press Play to watch it again.') + (hidden ? ' ' + T('The surprise fault was: {0}', [T(FAULTS[hidden][0])]) : ''), 8); }
function fresh() { letGo(); playing = false; state = 'setup'; tape = null; preview(); setTab('match'); }
function toggle() {
  if (state === 'setup') { begin(); return; } playing = !playing; if (state === 'tape' && playing && tapeTime >= tape.to * G.TICK - .01) tapeTime = 0; last = null; letGo(); buttons(); if (state === 'live') { note(T(playing ? 'Go!' : 'Pause')); if (playing) $('field').focus({preventScroll: true}); } run();
}
function buttons() {
  var t = state === 'tape'; text('play', T(state === 'setup' ? 'Start' : t ? playing ? 'Pause' : 'Play' : playing ? 'Pause' : 'Go on')); $('line').hidden = $('speed').hidden = !t; $('load').hidden = t; $('pads').hidden = !touch || state !== 'live';
  if (!t) return; var all = tape.to * G.TICK, box = clear($('blocks')); $('scrub').max = all; $('scrub').value = tapeTime;
  tape.m.marks.forEach(function (m) { if (['in', 'miss', 'tip', 'fault'].indexOf(m[1]) >= 0) box.appendChild(el('s', {class: m[1], style: 'left:' + (100 * m[0] * G.TICK / all).toFixed(2) + '%'})); });
  keep(function () { put(clear($('speed')), {role: 'group', 'aria-label': T('Speed of the replay')}, [1, 2, 4].map(function (v) { return el('button', {type: 'button', 'aria-pressed': String(v === speed), 'data-f': 'speed' + v, text: v + '×', onclick: function () { speed = v; buttons(); }}); })); });
}
var running = false;
function run() { if (!running) { running = true; requestAnimationFrame(frame); } }
function frame(now) {
  running = false; var pass = last === null ? 0 : Math.min(.1, (now - last) / 1000); last = now;
  if (state === 'live') {
    var q = input(); if (state !== 'live') return; if (playing) { game.input = q; frame.rest = (frame.rest || 0) + pass; while (frame.rest >= G.TICK && !game.over) { frame.rest -= G.TICK; game.step(); } }
    if (game.news.length) { var n = game.news.pop(); game.news = []; note(T(n[0], n[1]), 4); }
    if (game.over) { done(); return; }
    if (now - sent > 200) { sent = now; if (tab === 'match') { fillTable(); drawSide(); } if (now > newsUntil) text('now', status()); }
    paint(); run(); return;
  }
  if (state === 'tape' && playing) { tapeTime = Math.min(tape.to * G.TICK, tapeTime + pass * speed); $('scrub').value = tapeTime; if (tapeTime >= tape.to * G.TICK) { playing = false; buttons(); } paint(); if (playing) run(); }
}
function status() {
  if (!playing) return T('Pause'); var g = game, t = g.target(), wrong = (g.bot.y - t[1]) * g.hive[g.set.side].up < 0;
  if (g.phase === 'auto' && set.auto !== 'hand') return T('Auto runs. You drive after the pause.'); if (g.phase === 'pause') return T('Auto is over. The robot must stand still.');
  if (g.load.length && wrong) return T('The raised cell opens on the other side of the Hive.');
  if (g.load.length && g.goal && !g.goal.ok) return T('Too far or too close for this launcher.');
  var n = g.allowed(); if (n) return T('{0} NECTAR may come in now.', [n]);
  return T('{0} m to the opening of the Hive', [Math.hypot(t[0] - g.bot.x, t[1] - g.bot.y).toFixed(1)]) + (g.trim ? ', ' + T('Aim trim {0}°', [g.trim]) : '') + '.';
}

/* ---------- files and the top of the page ---------- */
function download(name, content) { var u = URL.createObjectURL(new Blob([content], {type: 'application/json'})), a = el('a', {href: u, download: name}); document.body.appendChild(a); a.click(); a.remove(); setTimeout(function () { URL.revokeObjectURL(u); }, 5000); }
function openFile(file) {
  var bad = T('This is not a match, robot or Auto file from Pursuit.'); if (!file) return; if (file.size > 2e7) { toast(bad); return; }
  file.text().then(function (s) {
    var raw = parse(s), m = G.openMatch(raw), r = G.openRobot(raw), a = A.inspect(raw);
    if (m) { letGo(); playing = false; game = null; tape = new G.Tape(m); state = 'tape'; tapeTime = 0; far = 0; buttons(); setTab('match'); paint(); note(T('Press Play to watch the match.')); }
    else if (r) { robot = r; changeRobot('kind', r.kind); setTab('robot'); toast(T('Robot opened')); }
    else if (a.auto) take(a, function (a) { auto = a; if (state === 'setup') { set.mode = 'full'; change('auto', 'file'); setTab('match'); } toast(T('Auto “{0}” opened', [a.name])); });
    else toast(bad);
  }, function () { toast(bad); });
}
/* On the website the guide is one folder up. In a copy of the project it is inside ftc-lib. */
var local = location.protocol === 'file:', touch = window.matchMedia && matchMedia('(pointer:coarse)').matches;
function findDocs() { if (!local && !/\.github\.io$/.test(location.hostname) && window.fetch) fetch('../pages/tools.html', {method: 'HEAD'}).then(function (r) { if (!r.ok) { local = true; speak(); } }, function () { /* offline: the links stay as they are */ }); }
function docs(path) { return (local ? '../ftc-lib/docs/' : '../') + (W.lang === 'ro' ? 'ro/' : '') + path; }
function speak() {
  document.documentElement.lang = W.lang; document.title = T('Simulator') + ' | Pursuit';
  Array.prototype.forEach.call(document.querySelectorAll('[data-t]'), function (n) { n.textContent = T(n.getAttribute('data-t')); });
  $('theme').setAttribute('aria-label', T('Change between light and dark')); $('theme').title = T('Change between light and dark'); $('home').setAttribute('aria-label', T('Pursuit, first page')); $('scrub').setAttribute('aria-label', T('Time in the match')); canvas.setAttribute('aria-label', T('Field from above')); $('field').setAttribute('aria-label', T('Field. The keys drive the robot while this is selected.'));
  $('lang').textContent = W.lang === 'ro' ? 'EN' : 'RO'; $('lang').setAttribute('aria-label', W.lang === 'ro' ? 'English' : 'Română'); $('home').href = docs('index.html'); $('docs').href = $('docs2').href = docs('pages/tools.html'); drawPads(); buttons();
}
robot = G.robot(parse(read('robot'))); set = G.setup(parse(read('sim')) || {auto: 'file'}); auto = A.clean(parse(read('auto'))); unit = read('unit') === 'in' ? 'in' : 'cm';
W.lang = (read('lang') || navigator.language || 'en').slice(0, 2) === 'ro' ? 'ro' : 'en';
stick('padL', function (x, y) { pad.x = x; pad.y = y; }); stick('padR', function (x) { pad.turn = x; });
speak(); findDocs(); preview(); setTab('match');
$('play').onclick = toggle; $('fresh').onclick = fresh; $('open').onclick = function () { $('pick').click(); }; $('pick').onchange = function () { openFile(this.files[0]); this.value = ''; };
$('save').onclick = function () { download('match.json', JSON.stringify(tape.m) + '\n'); };
$('scrub').oninput = function () { tapeTime = +this.value; if (playing) { playing = false; buttons(); } paint(); }; $('field').addEventListener('pointerdown', function () { $('field').focus({preventScroll: true}); });
$('lang').onclick = function () { W.lang = W.lang === 'ro' ? 'en' : 'ro'; write('lang', W.lang); speak(); drawPanel(); paint(); text('now', state === 'setup' ? ready() : ''); };
$('theme').onclick = function () { var d = document.documentElement, dark = d.dataset.theme ? d.dataset.theme === 'dark' : matchMedia('(prefers-color-scheme: dark)').matches; d.dataset.theme = dark ? 'light' : 'dark'; write('theme', d.dataset.theme); };
TABS.forEach(function (t, i) { $('t-' + t).onclick = function () { setTab(t); }; $('t-' + t).onkeydown = function (e) { var n = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? 3 : 0; if (n) { n = TABS[(i + n) % 4]; setTab(n); $('t-' + n).focus(); } }; });
if (window.ResizeObserver) new ResizeObserver(paint).observe($('field')); else addEventListener('resize', paint);
window.KodiSim = {game: function () { return game; }};
})();
