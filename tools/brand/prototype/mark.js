const g = require('./geo.js');
const fs = require('fs');
const P = {
  meadow: '#82BD5E', meadowLight: '#A1CF6B', meadowDeep: '#69A852', sand: '#F5DEA8', cliff: '#CC9E7A',
  cliffBand: '#B3856B', shallows: '#8FE6DE', lagoon: '#5EC7D6', foam: '#F7FCFF', leaf: '#6BB054', leafLight: '#8FC961',
  blossom: '#FAC4D4', pink: '#F59BB8', bark: '#8F6347', walnut: '#2B1D12', teal: '#4D8585', tealLight: '#62A39E', tealDeep: '#3A6B6B',
  shadow: '#2B3A2E',
};
// Island top face, clockwise from the leftmost point.
const top = [[54, 232], [72, 166], [124, 122], [196, 104], [256, 101], [318, 98], [392, 114], [442, 162], [458, 230], [440, 296], [384, 340], [306, 364], [222, 366], [140, 346], [80, 300]];
const L = 8, R = 0, D = 52; // rightmost index, leftmost index, side depth
// River: centrelines as [x, y, halfWidth].
const lerp = (a, b, t) => a + (b - a) * t;
function quad(p0, p1, p2, n) { const o = []; for (let i = 0; i <= n; i++) { const t = i / n; o.push([0, 1, 2].map((k) => (1 - t) * (1 - t) * p0[k] + 2 * (1 - t) * t * p1[k] + t * t * p2[k])); } return o; }
function offset(line, side) { // side +1 = left of travel direction
  return line.map((p, i) => { const a = line[Math.max(0, i - 1)], b = line[Math.min(line.length - 1, i + 1)];
    const dx = b[0] - a[0], dy = b[1] - a[1], l = Math.hypot(dx, dy); return [p[0] + side * dy / l * p[2], p[1] - side * dx / l * p[2]]; }); }
function cap(c, r, from, to, n) { const o = []; for (let i = 1; i < n; i++) { const a = lerp(from, to, i / n); o.push([c[0] + Math.cos(a) * r, c[1] + Math.sin(a) * r]); } return o; }
function river(o) {
  const fork = o.fork;
  const trunk = quad(o.mouth, [lerp(o.mouth[0], fork[0], 0.5) + o.bend, lerp(o.mouth[1], fork[1], 0.5), lerp(o.mouth[2], fork[2], 0.5)], fork, 3);
  const left = quad(fork, o.leftMid, o.leftTip, 3), right = quad(fork, o.rightMid, o.rightTip, 3);
  // offset(+1) is the traveller's left. Going up the trunk that is the screen's left bank.
  const tl = offset(trunk, 1), tr = offset(trunk, -1);
  const lo = offset(left, 1), li = offset(left, -1), ri = offset(right, 1), ro = offset(right, -1);
  const ang = (a, b) => Math.atan2(b[1] - a[1], b[0] - a[0]);
  const la = ang(left[left.length - 2], o.leftTip), ra = ang(right[right.length - 2], o.rightTip);
  return [
    ...tl.slice(0, -1), ...lo.slice(1),
    ...cap(o.leftTip, o.leftTip[2], la - Math.PI / 2, la + Math.PI / 2, 4),
    ...li.slice(1).reverse().slice(0, -1), [fork[0], fork[1] - o.crotch],
    ...ri.slice(2),
    ...cap(o.rightTip, o.rightTip[2], ra - Math.PI / 2, ra + Math.PI / 2, 4),
    ...ro.slice(1).reverse().slice(0, -1), ...tr.slice(0, -1).reverse(),
  ];
}
const riv = river({ mouth: [260, 386, 27], fork: [254, 262, 19], bend: -12, leftMid: [212, 244, 17], leftTip: [176, 204, 14], rightMid: [296, 242, 17], rightTip: [330, 214, 14], crotch: 6 });
function crown(cx, cy, r, k) {
  // The outline of three overlapping puffs, sampled along rays from the centre.
  const puffs = [[-0.36, 0.12, 0.62], [0.34, 0.08, 0.66], [-0.02, -0.3, 0.7]].map(([x, y, rr]) => [cx + x * r * k, cy + y * r * k, rr * r * k]);
  const pts = [];
  const N = 28;
  for (let i = 0; i < N; i++) {
    const a = -Math.PI / 2 + i * 2 * Math.PI / N, dx = Math.cos(a), dy = Math.sin(a);
    let best = 0;
    for (const [px, py, pr] of puffs) {
      const ox = cx - px, oy = cy - py, b = ox * dx + oy * dy, c = ox * ox + oy * oy - pr * pr, disc = b * b - c;
      if (disc >= 0) best = Math.max(best, -b + Math.sqrt(disc));
    }
    pts.push([cx + dx * best, cy + dy * best * (dy > 0 ? 0.86 : 1)]);
  }
  return g.closedPath(pts);
}
function tree(cx, cy, r, fill, light, deep) {
  return [
    `<ellipse cx="${cx + r * 0.06}" cy="${cy + r * 1.22}" rx="${r * 0.56}" ry="${r * 0.17}" fill="${P.shadow}" opacity="0.22"/>`,
    `<path d="M${cx - r * 0.14} ${cy + r * 0.4}L${cx - r * 0.11} ${cy + r * 1.18}Q${cx} ${cy + r * 1.28} ${cx + r * 0.11} ${cy + r * 1.18}L${cx + r * 0.14} ${cy + r * 0.4}Z" fill="${P.bark}"/>`,
    `<path d="${crown(cx + r * 0.04, cy + r * 0.07, r, 1)}" fill="${deep}"/>`,
    `<path d="${crown(cx - r * 0.02, cy - r * 0.02, r, 0.94)}" fill="${fill}"/>`,
    `<ellipse cx="${cx - r * 0.34}" cy="${cy - r * 0.42}" rx="${r * 0.26}" ry="${r * 0.17}" fill="${light}" opacity="0.9" transform="rotate(-28 ${cx - r * 0.34} ${cy - r * 0.42})"/>`,
  ].join('\n');
}
function rabbit(x, y, s) {
  return [
    `<ellipse cx="${x + s * 0.1}" cy="${y + s * 0.98}" rx="${s * 0.62}" ry="${s * 0.16}" fill="${P.shadow}" opacity="0.2"/>`,
    `<ellipse cx="${x - s * 0.18}" cy="${y - s * 0.62}" rx="${s * 0.13}" ry="${s * 0.38}" fill="#F7EEDF" transform="rotate(-14 ${x - s * 0.18} ${y - s * 0.62})"/>`,
    `<ellipse cx="${x + s * 0.14}" cy="${y - s * 0.6}" rx="${s * 0.13}" ry="${s * 0.38}" fill="#F7EEDF" transform="rotate(16 ${x + s * 0.14} ${y - s * 0.6})"/>`,
    `<ellipse cx="${x + s * 0.14}" cy="${y - s * 0.58}" rx="${s * 0.06}" ry="${s * 0.25}" fill="#F7B5BF" transform="rotate(16 ${x + s * 0.14} ${y - s * 0.58})"/>`,
    `<ellipse cx="${x + s * 0.12}" cy="${y + s * 0.5}" rx="${s * 0.55}" ry="${s * 0.46}" fill="#F2E6D3"/>`,
    `<circle cx="${x}" cy="${y}" r="${s * 0.38}" fill="#FFF8EE"/>`,
    `<circle cx="${x + s * 0.62}" cy="${y + s * 0.62}" r="${s * 0.16}" fill="#FFFFFF"/>`,
    `<circle cx="${x - s * 0.1}" cy="${y - s * 0.02}" r="${s * 0.065}" fill="#211C21"/>`,
  ].join('\n');
}
const topPath = g.closedPath(top);
const side = g.extrusion(top, L, R, D);
const sil = g.silhouette(top, L, R, D);
const shallows = g.closedPath(g.scale(top, 1.12, 256, 236, D + 6));
const foam = g.closedPath(g.scale(top, 1.035, 256, 236, D + 1));
const rivPath = g.closedPath(riv);
const defs = `<defs>
<linearGradient id="topG" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#9ACB63"/><stop offset="1" stop-color="#72B052"/></linearGradient>
<linearGradient id="sideG" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#C79373"/><stop offset="1" stop-color="#9C6E57"/></linearGradient>
<linearGradient id="leafG" x1="0" y1="0" x2="0.3" y2="1"><stop offset="0" stop-color="#7DC15B"/><stop offset="1" stop-color="#52983F"/></linearGradient>
<linearGradient id="blossomG" x1="0" y1="0" x2="0.3" y2="1"><stop offset="0" stop-color="#FFD3DF"/><stop offset="1" stop-color="#F3A2BC"/></linearGradient>
<linearGradient id="riverG" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#7FD9E0"/><stop offset="1" stop-color="#4FB8D3"/></linearGradient>
</defs>`;
const markBody = `
<path d="${shallows}" fill="${P.shallows}" opacity="0.9"/>
<path d="${foam}" fill="${P.foam}"/>
<path d="${side}" fill="url(#sideG)"/>
<path d="${g.closedPath(g.scale(top, 0.985, 256, 236, 8))}" fill="${P.sand}"/>
<path d="${topPath}" fill="url(#topG)"/>
<path d="M236 362 L286 364 L284 420 Q262 428 240 420 Z" fill="${P.shallows}"/>
<path d="${rivPath}" fill="url(#riverG)"/>
${tree(150, 134, 64, 'url(#leafG)', '#A6DB7A', '#3F7F34')}
${tree(380, 156, 50, 'url(#blossomG)', '#FFF0F4', '#E58AA9')}
${rabbit(154, 286, 30)}
`;
const svg = (w, h, body, bg = '') => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${w} ${h}" width="${w}" height="${h}">${bg}${body}</svg>`;
fs.writeFileSync('mark.svg', svg(512, 512, defs + `<g transform="translate(0 30)">${markBody}</g>`));
const iconBg = `<defs><linearGradient id="sea" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${P.tealLight}"/><stop offset="1" stop-color="${P.tealDeep}"/></linearGradient></defs><rect width="1024" height="1024" rx="0" fill="url(#sea)"/>`;
fs.writeFileSync('icon.svg', svg(1024, 1024, `<g transform="translate(112 150) scale(1.5625)">${markBody}</g>`, iconBg));
fs.writeFileSync('small.svg', svg(512, 512, `<path d="${sil} ${rivPath}" fill-rule="evenodd" fill="${P.walnut}" transform="translate(0 30)"/>`));

const bgs = { teal: ['#62A39E', '#3A6B6B'], sea: ['#6CCBD3', '#2E78AE'], deep: ['#3F93B8', '#1E4E7A'], dusk: ['#7FB7B0', '#2F6170'] };
for (const [name, [a, b]] of Object.entries(bgs)) {
  const bg = `<defs><linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${a}"/><stop offset="1" stop-color="${b}"/></linearGradient></defs><rect width="1024" height="1024" fill="url(#bg)"/>`;
  fs.writeFileSync(`icon-${name}.svg`, svg(1024, 1024, defs + `<g transform="translate(62 90) scale(1.76)">${markBody}</g>`, bg));
}

// --- Small marks ---
const rivRev = g.closedPath(riv.slice().reverse());
function crownSimple(cx, cy, r) { return crown(cx, cy, r, 1); }
const treesSil = `${crownSimple(150, 132, 64)}${crownSimple(380, 156, 50)}`;
const smallColour = `
<path d="${foam}" fill="${P.foam}"/>
<path d="${side}" fill="url(#sideG)"/>
<path d="${topPath}" fill="url(#topG)"/>
<path d="${rivPath}" fill="url(#riverG)"/>
<path d="${crown(154, 138, 64, 1)}" fill="#3F7F34"/><path d="${crown(150, 132, 64, 0.94)}" fill="url(#leafG)"/>
<path d="${crown(384, 160, 50, 1)}" fill="#E58AA9"/><path d="${crown(380, 156, 50, 0.94)}" fill="url(#blossomG)"/>`;
const vb = (body, extra = '') => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="30 50 452 452" width="452" height="452">${extra}${body}</svg>`;
fs.writeFileSync('small-colour.svg', vb(defs + smallColour));
fs.writeFileSync('small-colour-bg.svg', `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs><linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3F93B8"/><stop offset="1" stop-color="#1E4E7A"/></linearGradient></defs><rect width="512" height="512" rx="112" fill="url(#bg)"/>${defs}<g transform="translate(20 28) scale(0.93)">${smallColour}</g></svg>`);
fs.writeFileSync('mono-trees.svg', vb(`<path d="${sil}${treesSil}${rivRev}" fill="#2B1D12"/>`));
fs.writeFileSync('mono-plain.svg', vb(`<path d="${sil}${rivRev}" fill="#2B1D12"/>`));
