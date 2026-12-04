// usage: node render.js in.svg out.png width [height]
const sharp = require('sharp');
const [,, input, out, w, h] = process.argv;
sharp(input, { density: 600 }).resize(parseInt(w), h ? parseInt(h) : undefined, { fit: 'contain', background: { r: 0, g: 0, b: 0, alpha: 0 } }).png().toFile(out).then(() => console.log('ok', out));
