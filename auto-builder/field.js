/* The picture of the field, shared by the Auto builder and the Simulator. It only lists shapes in meters; each page draws them its own way.
   A shape has p (points) or c (x, y, radius) or t (words, x, y, turn, size in pixels). w is a line width in pixels, m one in meters. */
(function (root) {
/* A message that stays until a button is pressed. "lines" is a list of sentences, "buttons" a list of [words, action]. */
root.KodiNotice = function (title, lines, buttons) {
  var old = document.getElementById('notice'); if (old) old.remove();
  var box = document.createElement('div'), row = document.createElement('div'); box.id = 'notice'; box.setAttribute('role', 'alertdialog'); box.setAttribute('aria-labelledby', 'noticetitle');
  [title].concat(lines).forEach(function (s, i) { var p = document.createElement('p'); p.textContent = s; if (!i) p.id = 'noticetitle'; box.appendChild(p); });
  buttons.forEach(function (b) { var n = document.createElement('button'); n.type = 'button'; n.className = 'plain'; n.textContent = b[0]; n.onclick = function () { box.remove(); if (b[1]) b[1](); }; row.appendChild(n); });
  box.appendChild(row); document.body.appendChild(box); return box;
};
'use strict';
var A = root.KodiAuto, S = A.SEASON, F = A.FIELD, RED = '#e53935', BLUE = '#3f6bff';
function box(b, more) { more.p = [[b[0], b[1]], [b[2], b[1]], [b[2], b[3]], [b[0], b[3]]]; more.close = true; return more; }
function paint(side) { return side === 'red' ? RED : BLUE; }
function floor(season) {
  var out = [], i, areas = S.areas;
  if (season) ['red', 'blue'].forEach(function (s) { out.push(box(areas[s], {fill: paint(s), alpha: .25})); });
  out.push(box([0, 0, F, F], {fill: '#767a78'}));
  for (i = -2; i <= 2; i++) { var q = F / 2 + i * .597; out.push({p: [[q, 0], [q, F]], line: '#5c605e', w: 1}, {p: [[0, q], [F, q]], line: '#5c605e', w: 1}); }
  if (season) S.zones.forEach(function (z) {
    var b = z.box, c = paint(z.side), h = S.tape / 2, red = z.side === 'red';
    if (z.kind === 'Garden') { out.push(box(b, {fill: c})); return; }
    out.push(box(b, {fill: c, alpha: .2}));
    var wall = red ? b[0] : b[2], inner = red ? b[2] - h : b[0] + h;
    out.push({p: [[wall, b[1] + h], [inner, b[1] + h], [inner, b[3] - h], [wall, b[3] - h]], line: c, m: S.tape});
  });
  out.push(box([0, 0, F, F], {line: '#1b1e1c', w: 4}));
  return out;
}
/* full: for each Flower, the colour of the ball seen from above, or null when it is empty */
function flowers(full) {
  var out = [];
  S.flowers.forEach(function (f, i) { out.push({c: [f[0], f[1], S.flowerRadius], fill: '#caa14a', line: '#2b2412', w: 1.5}, {c: [f[0], f[1], .0356], fill: full && full[i] || '#4a4d4b'}); });
  return out;
}
/* tilt: 1 when the cell away from the audience is up, -1 when the one toward the audience is up, or something between while the Hive tips */
function hive(red, blue) {
  var h = S.hive, y = (h[1] + h[3]) / 2, out = [box(h, {line: '#e8ebe9', w: 1, dash: [5, 4]})], cells = [];
  S.solid.forEach(function (b) { out.push(box(b, {fill: '#d5d9d7'})); });
  out.push({p: [[h[0], y], [h[2], y]], line: '#d5d9d7', w: 1.5, dash: [3, 4]});
  [['red', red], ['blue', blue]].forEach(function (o) { [1, -1].forEach(function (side) { cells.push({side: side, color: paint(o[0]), x: S.hiveX[o[0]], up: (1 + side * o[1]) / 2}); }); });
  cells.sort(function (a, b) { return a.up - b.up; }).forEach(function (c) {
    /* seen from above: back wall, start of the roof and its tip, first lowered and then raised */
    function at(low, high) { return y + c.side * (low + (high - low) * c.up); }
    var back = at(.2071, .4721), edge = at(.5687, .1106), tip = at(.6499, .0294), up = c.up > .5;
    out.push({p: [[c.x - .2667, back], [c.x + .2667, back], [c.x + .2667, edge], [c.x, tip], [c.x - .2667, edge]], close: true, fill: c.color, alpha: up ? .62 : .16});
    out.push({p: [[c.x - .2667, back], [c.x + .2667, back], [c.x + .2667, edge], [c.x, tip], [c.x - .2667, edge]], close: true, line: c.color, w: up ? 3 : 1.5});
    if (c.up > .99) out.push({t: 'UP', at: [c.x, y + c.side * .41], size: 12, bold: true, fill: '#fff'});
  });
  return out;
}
/* The wheels of a robot seen from above, as shapes around its middle, x to the front. */
function wheels(drive, L, W) {
  function wheel(x, y, long, wide, turn) { var c = Math.cos(turn), s = Math.sin(turn); return [[1, 1], [1, -1], [-1, -1], [-1, 1]].map(function (p) { var u = p[0] * long / 2, v = p[1] * wide / 2; return [x + u * c - v * s, y + u * s + v * c]; }); }
  var x = L / 2 - .075, y = W / 2 - .03, out = [], q = Math.PI / 4;
  if (drive === 'tank') return [wheel(0, y, L - .06, .04, 0), wheel(0, -y, L - .06, .04, 0)];
  if (drive === 'swerve') { /* round modules with a wheel across them */
    [[1, 1], [1, -1], [-1, 1], [-1, -1]].forEach(function (p) { var mx = p[0] * (L / 2 - .07), my = p[1] * (W / 2 - .07), ring = []; for (var i = 0; i < 16; i++) ring.push([mx + .05 * Math.cos(i * q / 2), my + .05 * Math.sin(i * q / 2)]); out.push(ring, wheel(mx, my, .07, .025, 0)); });
    return out;
  }
  [[1, 1], [1, -1], [-1, 1], [-1, -1]].forEach(function (p) { out.push(drive === 'x' ? wheel(p[0] * (L / 2 - .055), p[1] * (W / 2 - .055), .08, .03, -p[0] * p[1] * q) : wheel(p[0] * x, p[1] * y, .1, .04, 0)); });
  if (drive === 'h') out.push(wheel(0, 0, .03, .1, 0));
  return out;
}
root.KodiField = {wheels: wheels, RED: RED, BLUE: BLUE, POLLEN: '#ffe100', EDGE: '#6b5d00', floor: floor, flowers: flowers, hive: hive};
})(window);
