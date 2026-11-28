"""Generate ClickGUI controls and icons with Pillow.

Optional --reference copies the reference's decorative header separator.
"""
import argparse
import json
import math
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]

ASSETS = ROOT / 'src/main/resources/assets/darkiridium'
SPRITES = ASSETS / 'textures/gui/sprites/clickgui'
ICONS = ASSETS / 'textures/gui/clickgui'


def controls():
    SPRITES.mkdir(parents=True, exist_ok=True)
    for name, radius in [('window', 40), ('group', 28), ('control', 24), ('tab', 22), ('key', 12)]:
        for outline in (False, True):
            scale = 4
            image = Image.new('RGBA', (128 * scale, 128 * scale))
            draw = ImageDraw.Draw(image)
            draw.rounded_rectangle((0, 0, 128 * scale - 1, 128 * scale - 1), radius=radius * scale, fill='white')
            if outline:
                draw.rounded_rectangle((2 * scale, 2 * scale, 126 * scale - 1, 126 * scale - 1),
                                       radius=(radius - 2) * scale, fill=(0, 0, 0, 0))
            filename = name + ('_outline' if outline else '')
            image.save(SPRITES / (filename + '.png'))
            metadata = {'gui': {'scaling': {'type': 'nine_slice', 'width': 128, 'height': 128, 'border': radius + 2}}}
            (SPRITES / (filename + '.png.mcmeta')).write_text(json.dumps(metadata) + '\n', encoding='utf-8')


def icons():
    ICONS.mkdir(parents=True, exist_ok=True)
    s = 16
    for name in ('eye', 'sliders', 'layers', 'pin', 'droplet', 'logout', 'search', 'settings'):
        im = Image.new('RGBA', (24 * s, 24 * s))
        draw = ImageDraw.Draw(im)
        def line(points, closed=False):
            if closed:
                points = points + [points[0]]
            draw.line([(round(x * s), round(y * s)) for x, y in points], fill='white', width=2 * s, joint='curve')
            for x, y in (points[:1] + points[-1:]) if not closed else []:
                draw.ellipse(((x - 1) * s, (y - 1) * s, (x + 1) * s, (y + 1) * s), fill='white')
        def circle(x, y, r):
            draw.ellipse(((x - r) * s, (y - r) * s, (x + r) * s, (y + r) * s), outline='white', width=2 * s)
        def cubic(a, b, c, d):
            return [((1-t)**3*a[0]+3*(1-t)**2*t*b[0]+3*(1-t)*t*t*c[0]+t**3*d[0],
                     (1-t)**3*a[1]+3*(1-t)**2*t*b[1]+3*(1-t)*t*t*c[1]+t**3*d[1]) for t in [i/48 for i in range(49)]]
        if name == 'eye':
            line(cubic((2,12),(5,1.3),(19,1.3),(22,12)) + cubic((22,12),(19,22.7),(5,22.7),(2,12)), True)
            circle(12,12,3)
        elif name == 'settings':
            points = []
            for i in range(144):
                angle = math.tau * i / 144
                radius = 8.5 + 1.35 * math.cos(6 * angle)
                points.append((12 + radius * math.cos(angle), 12 + radius * math.sin(angle)))
            line(points, True)
            circle(12, 12, 3.15)
        elif name == 'sliders':
            for a,b in [((3,4),(10,4)),((14,4),(21,4)),((3,12),(6,12)),((10,12),(21,12)),
                        ((3,20),(14,20)),((18,20),(21,20)),((12,2),(12,6)),((8,10),(8,14)),((16,18),(16,22))]: line([a,b])
        elif name == 'layers':
            line([(12,3),(22,9),(12,15),(2,9)], True); line([(2,15),(12,21),(22,15)])
        elif name == 'pin':
            pts = [(12 + 7 * math.cos(math.pi + i * math.pi / 36), 9 + 7 * math.sin(math.pi + i * math.pi / 36)) for i in range(37)]
            pts += cubic((19,9),(19,15),(12,22),(12,22)) + cubic((12,22),(12,22),(5,15),(5,9))
            line(pts,True); circle(12,9,2.5)
        elif name == 'droplet':
            line([(12,3)] + cubic((12,3),(8,8),(5,10),(5,14)) + cubic((5,14),(5,23.3),(19,23.3),(19,14))
                 + cubic((19,14),(19,10),(16,8),(12,3)), True)
        elif name == 'logout':
            line([(9,3),(5,3),(3,5),(3,19),(5,21),(9,21)]); line([(9,12),(21,12)]); line([(16,7),(21,12),(16,17)])
        else:
            circle(10.8,10.8,7.8); line([(16.5,16.5),(21,21)])
        im.resize((192,192), Image.Resampling.LANCZOS).save(ICONS / (name+'.png'))


def reference_icons(path):
    """Recover reusable alpha masks from the supplied flat-color icon regions."""
    reference = Image.open(path).convert('RGB')
    for name, x, y, size, background, foreground in [
        ('eye',704,56,36,(42,34,80),(228,218,255)),
        ('sliders',912,56,36,(20,19,31),(154,150,184)),
        ('layers',1104,56,36,(20,19,31),(154,150,184)),
        ('pin',1318,56,36,(20,19,31),(154,150,184)),
        ('droplet',1540,56,36,(20,19,31),(154,150,184)),
        ('logout',2288,56,36,(20,19,31),(216,212,238)),
        ('search',86,216,32,(20,19,31),(142,139,171))]:
        crop = reference.crop((x,y,x+size,y+size))
        mask = Image.new('RGBA',crop.size)
        pixels = []
        for pixel in crop.getdata():
            alpha = sum((pixel[i]-background[i])/(foreground[i]-background[i]) for i in range(3))/3
            pixels.append((255,255,255,round(255*max(0,min(1,alpha)))))
        mask.putdata(pixels)
        mask.resize((192,192),Image.Resampling.LANCZOS).save(ICONS/(name+'.png'))


def cosmetics():
    icon=Image.new('RGBA',(384,384)); draw=ImageDraw.Draw(icon)
    draw.rounded_rectangle((32,130,173,250),radius=32,outline='white',width=24)
    draw.rounded_rectangle((211,130,352,250),radius=32,outline='white',width=24)
    draw.line((173,155,192,145,211,155),fill='white',width=24,joint='curve')
    draw.line((20,114,32,170),fill='white',width=24); draw.line((364,114,352,170),fill='white',width=24)
    icon.resize((192,192),Image.Resampling.LANCZOS).save(ICONS/'glasses.png')
    texture=Image.new('RGBA',(64,32),(25,23,32,255)); draw=ImageDraw.Draw(texture)
    draw.rectangle((0,0,31,1),fill=(65,60,76,255)); draw.rectangle((0,8,31,9),fill=(38,34,47,255))
    draw.rectangle((32,0,63,31),fill=(120,51,210,210))
    draw.line((32,5,44,0),fill=(212,175,255,235),width=1)
    target=ASSETS/'textures/entity/cosmetics'; target.mkdir(parents=True,exist_ok=True)
    texture.save(target/'glasses.png')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(); parser.add_argument('--reference', type=Path); args = parser.parse_args()
    controls(); icons(); cosmetics()
    if args.reference:
        reference_icons(args.reference)
        Image.open(args.reference).crop((0,146,2400,148)).save(ICONS / 'separator.png')
    print('ClickGUI controls and icons prepared')
