# Prototype the wordmark: Fredoka Bold outlines with custom letterfit; writes word.json (path + advance) per glyph.
import json, sys
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
font = TTFont('/Users/hiba/AndroidStudioProjects/BranchWorld/shared/src/commonMain/composeResources/font/fredoka_bold.ttf')
gs = font.getGlyphSet(); cmap = font.getBestCmap(); upm = font['head'].unitsPerEm
hhea = font['hhea']; os2 = font['OS/2']
print('upm', upm, 'capH', getattr(os2, 'sCapHeight', None), 'xH', getattr(os2, 'sxHeight', None), 'asc', hhea.ascent, 'desc', hhea.descent)
text = sys.argv[1] if len(sys.argv) > 1 else 'BranchWorld'
track = json.loads(sys.argv[2]) if len(sys.argv) > 2 else {}
x = 0; parts = []
kern = {}
for i, ch in enumerate(text):
    name = cmap[ord(ch)]
    pen = SVGPathPen(gs)
    tp = TransformPen(pen, (1, 0, 0, -1, x, 0))
    gs[name].draw(tp)
    parts.append({'ch': ch, 'x': x, 'd': pen.getCommands(), 'adv': gs[name].width})
    x += gs[name].width + track.get(str(i), track.get('all', 0))
json.dump({'upm': upm, 'width': x, 'glyphs': parts}, open('word.json', 'w'))
print('width', x)
