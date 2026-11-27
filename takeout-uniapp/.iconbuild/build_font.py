
import os, json, base64, sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.subset import Subsetter, Options

root = r"C:/software/code/takeout/takeout-uniapp/.iconbuild"
cp = {}
for line in open(os.path.join(root,"msr.codepoints"), encoding="utf-8"):
    p = line.split()
    if len(p) >= 2:
        cp[p[0]] = int(p[1], 16)

names = ["rice_bowl","ramen_dining","restaurant","soup_kitchen","storefront","elderly",
"favorite","close","location_on","receipt_long","shopping_cart","call","chat_bubble","star",
"person","home","edit","photo_camera","campaign","alarm","schedule","block","warning",
"check_circle","sentiment_satisfied","delete","heart_broken","edit_note","assignment",
"visibility","search","sentiment_dissatisfied","mail","payments","check","refresh","bolt",
"nightlight","two_wheeler"]

missing = [n for n in names if n not in cp]
print("MISSING_NAMES", missing)
codepoints = sorted(set(cp[n] for n in names if n in cp))
print("glyphs", len(codepoints))

src = os.path.join(root, "msr_var.ttf")
f = TTFont(src)
print("axes", sorted(a.axisTag for a in f["fvar"].axes))
inst = instantiateVariableFont(f, {"FILL":1, "GRAD":0, "opsz":24, "wght":400})
opts = Options()
opts.layout_features = ["*"]
opts.name_IDs = ["*"]
opts.notdef_outline = True
opts.recalc_bounds = True
sub = Subsetter(options=opts)
sub.populate(unicodes=codepoints)
sub.subset(inst)
outttf = os.path.join(root, "ap-icons.ttf")
inst.save(outttf)
size = os.path.getsize(outttf)
print("TTF_BYTES", size)
b64 = base64.b64encode(open(outttf,"rb").read()).decode()
open(os.path.join(root,"font-b64.txt"),"w").write(b64)
print("B64_CHARS", len(b64))
# emit name->codepoint json for component
m = {n: format(cp[n], "X") for n in names if n in cp}
json.dump(m, open(os.path.join(root,"icon-map.json"),"w"), ensure_ascii=False)
print("MAP", json.dumps(m, ensure_ascii=False))
