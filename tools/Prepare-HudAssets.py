from pathlib import Path

from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/darkiridium/textures/gui'
ICONS = ROOT/'hud'
ICONS.mkdir(parents=True, exist_ok=True)
SCALE = 12
STROKE = round(1.65 * SCALE)


def create_icon(name, design):
    canvas = Image.new('RGBA', (24*SCALE, 24*SCALE))
    draw = ImageDraw.Draw(canvas)

    def path(*points):
        pixels = [(round(x*SCALE), round(y*SCALE)) for x, y in points]
        draw.line(pixels, fill='white', width=STROKE, joint='curve')
        for x, y in (pixels[0], pixels[-1]):
            half = STROKE / 2
            draw.ellipse((x-half, y-half, x+half, y+half), fill='white')

    def ellipse(left, top, right, bottom):
        draw.ellipse(tuple(round(v*SCALE) for v in (left, top, right, bottom)), outline='white', width=STROKE)

    def rectangle(left, top, right, bottom, radius=2):
        draw.rounded_rectangle(tuple(round(v*SCALE) for v in (left, top, right, bottom)),
                               radius=round(radius*SCALE), outline='white', width=STROKE)

    design(path, ellipse, rectangle)
    canvas.resize((128, 128), Image.Resampling.LANCZOS).save(ICONS/(name+'.png'))


create_icon('activity', lambda p, e, r: p((2,12),(7,12),(10,5),(14,19),(17,12),(22,12)))
create_icon('signal', lambda p, e, r: [p((x,19),(x,y)) for x,y in [(5,15),(10,12),(15,8),(20,4)]])
create_icon('effects', lambda p, e, r: (
    p((12,3),(13.8,10.2),(21,12),(13.8,13.8),(12,21),(10.2,13.8),(3,12),(10.2,10.2),(12,3)),
    p((18.5,4),(21.5,4)), p((20,2.5),(20,5.5))))
create_icon('person', lambda p, e, r: (e(8,3,16,11), p((4,21),(4,18),(7,15),(17,15),(20,18),(20,21))))
create_icon('direction', lambda p, e, r: (p((6,11),(12,5),(18,11)), p((12,5),(12,20))))
create_icon('keys', lambda p, e, r: (
    r(2.5,6,21.5,18), [p((x,10),(x+.2,10)) for x in (7,12,17)], p((8,14),(16,14))))
create_icon('timer', lambda p, e, r: (e(4,6,20,22),p((9,2.5),(15,2.5)),p((12,9),(12,14),(15,16))))
create_icon('bell', lambda p, e, r: (p((3,17),(6,13),(6,9),(8,5),(12,4),(16,5),(18,9),(18,13),(21,17),(3,17)),
                                      p((10,20),(12,21),(14,20))))
create_icon('target', lambda p, e, r: (e(5,5,19,19),e(10,10,14,14),
    p((12,2),(12,7)),p((12,17),(12,22)),p((2,12),(7,12)),p((17,12),(22,12))))
create_icon('shield', lambda p, e, r: p((12,3),(20,6),(20,12),(18,16),(12,21),(6,16),(4,12),(4,6),(12,3)))
create_icon('head', lambda p, e, r: p((4,17),(4,11),(6,6),(9,4),(15,4),(18,6),(20,11),(20,17),(16,17),(16,13),(8,13),(8,17),(4,17)))
create_icon('body', lambda p, e, r: p((8,4),(5,6),(2,13),(6,15),(8,12),(8,20),(16,20),(16,12),(18,15),(22,13),(19,6),(16,4),(12,7),(8,4)))
create_icon('legs', lambda p, e, r: p((6,4),(18,4),(19,21),(14,21),(12,10),(10,21),(5,21),(6,4)))
create_icon('boots', lambda p, e, r: p((6,4),(13,4),(13,12),(19,15),(21,17),(21,20),(5,20),(5,15),(6,12),(6,4)))
create_icon('grid', lambda p, e, r: [r(x,y,x+6,y+6,1.3) for x in (4,14) for y in (4,14)])
create_icon('note', lambda p, e, r: (p((10,17),(10,6),(19,4),(19,15)),e(4,15,10,20),e(13,13,19,18)))
create_icon('previous', lambda p, e, r: (p((6,5),(6,19)),p((17,5),(8,12),(17,19),(17,5))))
create_icon('stop', lambda p, e, r: r(6,6,18,18,1))
create_icon('next', lambda p, e, r: (p((18,5),(18,19)),p((7,5),(16,12),(7,19),(7,5))))

sprite = ROOT/'sprites/hud_panel.png'
shape = Image.new('RGBA', (256, 256))
ImageDraw.Draw(shape).rounded_rectangle((0,0,255,255), radius=48, fill='white')
shape.resize((128,128), Image.Resampling.LANCZOS).save(sprite)
sprite.with_suffix('.png.mcmeta').write_text(
    '{"gui":{"scaling":{"type":"nine_slice","width":32,"height":32,"border":6}}}\n', encoding='utf-8')
