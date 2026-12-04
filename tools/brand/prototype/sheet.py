import sys
from PIL import Image
files = sys.argv[2:]; ims = [Image.open(f).convert('RGBA') for f in files]
W = sum(i.width for i in ims) + 20 * (len(ims) + 1); H = max(i.height for i in ims) + 40
out = Image.new('RGBA', (W, H), (240, 236, 228, 255)); x = 20
for i in ims: out.paste(i, (x, 20), i); x += i.width + 20
out.save(sys.argv[1])
