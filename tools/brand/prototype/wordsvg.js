const fs = require('fs');
const w = JSON.parse(fs.readFileSync('word.json'));
const h = w.glyphs[5];
// The sprig: a short stem from the top of the h that forks into a green leaf and a pink leaf.
const sx = h.x + 90, sy = -700;
function leaf(x, y, len, wid, ang) {
  const r = ang * Math.PI / 180, c = Math.cos(r), s = Math.sin(r);
  const P = (u, v) => [x + u * c - v * s, y + u * s + v * c].map((n) => Math.round(n)).join(' ');
  return `M${P(0, 0)}C${P(len * 0.3, -wid)} ${P(len * 0.8, -wid * 0.9)} ${P(len, 0)}C${P(len * 0.8, wid * 0.9)} ${P(len * 0.3, wid)} ${P(0, 0)}Z`;
}
const stem = `M${sx - 26} ${sy + 40}C${sx - 22} ${sy - 40} ${sx - 6} ${sy - 90} ${sx + 10} ${sy - 120}L${sx + 44} ${sy - 104}C${sx + 26} ${sy - 76} ${sx + 26} ${sy - 30} ${sx + 26} ${sy + 40}Z`;
const fork = [h.x + 90, -700];
const leafL = leaf(fork[0] - 6, fork[1], 200, 62, -128);
const leafR = leaf(fork[0] + 6, fork[1], 224, 68, -52);
const glyphs = w.glyphs.map((g) => g.d).join('');
const W = w.width, top = -1010, H = 1260;
const svg = (body, bg = '') => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="-20 ${top} ${W + 40} ${H}" width="${(W + 40) / 4}" height="${H / 4}">${bg}${body}</svg>`;
const ink = '#2B1D12';
fs.writeFileSync('word-walnut.svg', svg(`<rect x="-20" y="${top}" width="${W + 40}" height="${H}" fill="#E9CDA2"/><path d="${glyphs}" fill="${ink}"/><path d="${leafL}" fill="#5E9E45"/><path d="${leafR}" fill="#F39DB9"/>`));
fs.writeFileSync('word-toy.svg', svg(`<rect x="-20" y="${top}" width="${W + 40}" height="${H}" fill="#2E78AE"/>
<path d="${glyphs}${leafL}${leafR}" fill="#1A120A" opacity="0.35" transform="translate(0 90)"/>
<path d="${glyphs}${leafL}${leafR}" fill="#5B4330" transform="translate(0 56)"/>
<path d="${glyphs}" fill="#FFFAF2"/><path d="${leafL}" fill="#7DC15B"/><path d="${leafR}" fill="#F7A9C1"/>`));
fs.writeFileSync('word-mono.svg', svg(`<path d="${glyphs}${leafL}${leafR}" fill="${ink}"/>`));
