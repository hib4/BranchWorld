// Geometry helpers: closed/open Catmull-Rom splines to cubic Bezier path data.
const f = (n) => (Math.round(n * 10) / 10).toString();
function segs(pts, closed, tension = 1) {
  const n = pts.length, out = [];
  const at = (i) => closed ? pts[(i + n) % n] : pts[Math.max(0, Math.min(n - 1, i))];
  const last = closed ? n : n - 1;
  for (let i = 0; i < last; i++) {
    const p0 = at(i - 1), p1 = at(i), p2 = at(i + 1), p3 = at(i + 2);
    const c1 = [p1[0] + (p2[0] - p0[0]) / 6 * tension, p1[1] + (p2[1] - p0[1]) / 6 * tension];
    const c2 = [p2[0] - (p3[0] - p1[0]) / 6 * tension, p2[1] - (p3[1] - p1[1]) / 6 * tension];
    out.push({ p1, c1, c2, p2 });
  }
  return out;
}
const C = (s, dy = 0) => `C${f(s.c1[0])} ${f(s.c1[1] + dy)} ${f(s.c2[0])} ${f(s.c2[1] + dy)} ${f(s.p2[0])} ${f(s.p2[1] + dy)}`;
const Crev = (s, dy = 0) => `C${f(s.c2[0])} ${f(s.c2[1] + dy)} ${f(s.c1[0])} ${f(s.c1[1] + dy)} ${f(s.p1[0])} ${f(s.p1[1] + dy)}`;
function closedPath(pts, tension = 1) {
  const s = segs(pts, true, tension);
  return `M${f(pts[0][0])} ${f(pts[0][1])}` + s.map((x) => C(x)).join('') + 'Z';
}
// The side of an island piece: the lower chain of a closed spline from key index l to r (through the bottom),
// pushed down by d, with vertical sides.
function extrusion(pts, l, r, d, tension = 1) {
  const s = segs(pts, true, tension), n = pts.length, chain = [];
  for (let i = l; i !== r; i = (i + 1) % n) chain.push(s[i]);
  let p = `M${f(pts[l][0])} ${f(pts[l][1])}` + chain.map((x) => C(x)).join('');
  p += `L${f(pts[r][0])} ${f(pts[r][1] + d)}`;
  p += chain.slice().reverse().map((x) => Crev(x, d)).join('') + 'Z';
  return p;
}
// The silhouette of the whole piece: top chain from r back to l, then the lower chain pushed down by d.
function silhouette(pts, l, r, d, tension = 1) {
  const s = segs(pts, true, tension), n = pts.length, top = [], low = [];
  for (let i = r; i !== l; i = (i + 1) % n) top.push(s[i]);
  for (let i = l; i !== r; i = (i + 1) % n) low.push(s[i]);
  let p = `M${f(pts[r][0])} ${f(pts[r][1])}` + top.map((x) => C(x)).join('');
  p += `L${f(pts[l][0])} ${f(pts[l][1] + d)}` + low.map((x) => C(x, d)).join('');
  return p + 'Z';
}
const scale = (pts, k, cx, cy, dy = 0) => pts.map(([x, y]) => [cx + (x - cx) * k, cy + (y - cy) * k + dy]);
const circle = (cx, cy, r) => `M${f(cx - r)} ${f(cy)}A${f(r)} ${f(r)} 0 1 0 ${f(cx + r)} ${f(cy)}A${f(r)} ${f(r)} 0 1 0 ${f(cx - r)} ${f(cy)}Z`;
module.exports = { f, segs, closedPath, extrusion, silhouette, scale, circle };
