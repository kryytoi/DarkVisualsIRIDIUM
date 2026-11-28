"""Software previews using exported production geometry; not game screenshots.

The reference variant is 2400 x 1280, the same size as ClickGUI.png.
Pillow typesets the shipped Schueler fonts; Minecraft rasterization can differ.
"""
import json
from functools import lru_cache
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageEnhance, ImageOps
from zipfile import ZipFile
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/darkiridium'
DIRECTORY = ROOT / 'build/menu-previews'
OUTPUT_SCALE = 4
SUPERSAMPLE = 1
S = OUTPUT_SCALE * SUPERSAMPLE


def prepare_game_preview_assets():
    """Vanilla panorama/default skin are only preview inputs, never mod assets."""
    jar=Path.home()/'.gradle/caches/fabric-loom/1.21.11/minecraft-client.jar'
    with ZipFile(jar) as resources:
        for source,target in [('assets/minecraft/textures/gui/title/background/panorama_0.png','background.png'),
                              ('assets/minecraft/textures/entity/player/wide/steve.png','skin.png')]:
            (DIRECTORY/target).write_bytes(resources.read(source))
    cache=Path.home()/'.gradle/caches/fabric-loom/assets'
    index=json.loads((cache/'indexes/1.21.11-29.json').read_text(encoding='utf8'))
    entry=index['objects']['minecraft/textures/gui/title/background/panorama_0.png']
    source=cache/'objects'/entry['hash'][:2]/entry['hash']
    if source.exists(): (DIRECTORY/'background.png').write_bytes(source.read_bytes())


@lru_cache(maxsize=8)
def render_model(width,height):
    """Rasterize the exported vanilla player and production glasses geometry."""
    faces=json.loads((DIRECTORY/'cosmetics-model.json').read_text(encoding='utf8'))
    angle=np.radians(22); pitch=np.radians(-6)
    rotate_y=np.array([[np.cos(angle),0,np.sin(angle)],[0,1,0],[-np.sin(angle),0,np.cos(angle)]])
    rotate_x=np.array([[1,0,0],[0,np.cos(pitch),-np.sin(pitch)],[0,np.sin(pitch),np.cos(pitch)]])
    rotation=rotate_x@rotate_y
    all_points=np.array([[v['x'],v['y'],v['z']] for face in faces for v in face['vertices']])@rotation.T
    low,high=all_points[:,:2].min(axis=0),all_points[:,:2].max(axis=0)
    scale=min(width*.82/(high[0]-low[0]),height*.94/(high[1]-low[1]))
    center=(low+high)/2
    canvas=np.zeros((height,width,4),dtype=np.float32)
    skin=np.asarray(Image.open(DIRECTORY/'skin.png').convert('RGBA')).astype(float)/255
    polygons=[]
    for face in faces:
        points=np.array([[v['x'],v['y'],v['z']] for v in face['vertices']])@rotation.T
        uv=np.array([[v['u'],v['v']] for v in face['vertices']])
        tint=face.get('tint')
        texture=skin if tint is None else np.array([[tuple((tint >> shift) & 255 for shift in (16,8,0,24))]])/255
        polygons.append((points[:,2].mean(),points,uv,texture))
    for _,points,uv,texture in sorted(polygons,key=lambda polygon:-polygon[0]):
        xy=(points[:,:2]-center)*scale+[width/2,height/2]
        normal=np.cross(points[1]-points[0],points[2]-points[0]);normal/=max(1e-9,np.linalg.norm(normal))
        light=.65+.35*abs(normal[2])
        for indices in ((0,1,2),(0,2,3)):
            triangle=xy[list(indices)]; t_uv=uv[list(indices)]
            x0,y0=np.maximum(0,np.floor(triangle.min(axis=0)).astype(int))
            x1,y1=np.minimum([width,height],np.ceil(triangle.max(axis=0)).astype(int)+1)
            if x0>=x1 or y0>=y1:continue
            a,b,c=triangle;det=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1])
            if abs(det)<1e-8:continue
            yy,xx=np.mgrid[y0:y1,x0:x1];xx=xx+.5;yy=yy+.5
            wa=((b[1]-c[1])*(xx-c[0])+(c[0]-b[0])*(yy-c[1]))/det
            wb=((c[1]-a[1])*(xx-c[0])+(a[0]-c[0])*(yy-c[1]))/det;wc=1-wa-wb
            inside=(wa>=-1e-6)&(wb>=-1e-6)&(wc>=-1e-6)
            tex=wa[...,None]*t_uv[0]+wb[...,None]*t_uv[1]+wc[...,None]*t_uv[2]
            tu=np.clip((tex[:,:,0]*texture.shape[1]).astype(int),0,texture.shape[1]-1)
            tv=np.clip((tex[:,:,1]*texture.shape[0]).astype(int),0,texture.shape[0]-1)
            samples=texture[tv,tu];alpha=samples[:,:,3:4]*inside[...,None]
            previous=canvas[y0:y1,x0:x1];out_alpha=alpha+previous[:,:,3:4]*(1-alpha)
            previous[:,:,:3]=(samples[:,:,:3]*light*alpha+previous[:,:,:3]*previous[:,:,3:4]*(1-alpha))/np.maximum(out_alpha,1e-9)
            previous[:,:,3:4]=out_alpha
    return Image.fromarray(np.clip(canvas*255,0,255).astype('uint8'),'RGBA')


def rgb(color):
    return tuple((color >> shift) & 255 for shift in (16, 8, 0))


def blend(a, b, amount):
    channels = [round(x * (1 - amount) + y * amount) for x, y in zip(rgb(a), rgb(b))]
    return 0xff000000 | channels[0] << 16 | channels[1] << 8 | channels[2]


@lru_cache(maxsize=128)
def face(size, weight):
    name = 'schueler_bold.ttf' if weight == 'semibold' else 'schueler_regular.ttf'
    return ImageFont.truetype(str(ASSETS / 'font' / name), max(1, round(size * S)),
                              layout_engine=ImageFont.Layout.BASIC)


def render(data, locale):
    w, h, layout, theme = data['width'], data['height'], data['layout'], data['theme']
    geometry = data['geometry']
    unit = layout['scale'] / 4
    glass = data.get('style') == 'LIQUID_GLASS'
    panel = geometry['panel']
    image = ImageOps.fit(Image.open(DIRECTORY/'background.png').convert('RGBA'),(w*S,h*S),Image.Resampling.LANCZOS)
    world = image.copy().filter(ImageFilter.GaussianBlur(5*layout['scale']))
    if not glass:
        image=ImageEnhance.Brightness(image).enhance(.82)
    draw = ImageDraw.Draw(image)
    lang = json.loads((ASSETS / f'lang/{locale}.json').read_text(encoding='utf-8'))
    iridium = theme['id'] == 'iridium'
    outline = 0xff25233a if iridium else blend(theme['surface'], theme['text'], .12)
    frame = 0xff2a2740 if iridium else outline
    selection = 0xff2a2250 if iridium else blend(theme['surface'], theme['accent'], .18)
    hint = 0xff8e8bab if iridium else theme['secondary']
    key_surface = 0xff1a1826 if iridium else blend(theme['background'], theme['surface'], .7)
    key_text = 0xffd8d4ee if iridium else theme['text']

    def p(pixels):
        return pixels * unit

    def rx(pixels):
        return panel['x']+p(pixels)

    def ry(pixels):
        return panel['y']+p(pixels)

    def measure(value, size, weight='regular'):
        box = face(size, weight).getbbox(value)
        return (box[2] - box[0]) / S, (box[3] - box[1]) / S

    def advance(value, size, weight='regular'):
        return sum(face(size, weight).getlength(char) for char in value) / S

    def text(value, x, y, size, color, weight='regular', centered=False, limit=None):
        if limit is not None:
            size *= min(1, limit / max(1, measure(value, size, weight)[0]))
        font = face(size, weight)
        box = font.getbbox(value)
        if centered:
            x -= (box[2] - box[0]) / S / 2
        draw.text((x * S - box[0], y * S - box[1]), value, font=font, fill=rgb(color))

    def surface(rect, radius, fill, border=None):
        x, y, rw, rh = (rect[key] for key in ('x', 'y', 'width', 'height'))
        box = (round(x * S), round(y * S), round((x + rw) * S) - 1, round((y + rh) * S) - 1)
        if glass and radius!=22:
            patch=world.crop((box[0],box[1],box[2]+1,box[3]+1))
            patch=Image.blend(patch,Image.new('RGBA',patch.size,rgb(fill)),.52 if radius==40 else .60)
            mask=Image.new('L',patch.size);ImageDraw.Draw(mask).rounded_rectangle((0,0,patch.width-1,patch.height-1),
                          radius=round(p(radius)*S),fill=255)
            image.paste(patch,(box[0],box[1]),mask)
            if border is not None: draw.rounded_rectangle(box,radius=round(p(radius)*S),outline=rgb(blend(border,theme['text'],.16)),width=max(1,round(p(2)*S)))
        else:
            draw.rounded_rectangle(box, radius=round(p(radius) * S), fill=rgb(fill),
                                   outline=rgb(border) if border is not None else None, width=max(1, round(p(2) * S)))

    def line(y, color):
        draw.rectangle((round(panel['x']*S), round(y * S), round((panel['x']+panel['width'])*S)-1,
                        round((y + p(2)) * S) - 1), fill=rgb(color))

    def icon(name, x, y, size, color):
        path = ASSETS / f'textures/gui/clickgui/{name}.png'
        if not path.exists():
            path = ASSETS / f'textures/gui/icons/{name}.png'
        mask = Image.open(path).convert('RGBA').getchannel('A').resize((round(size * S), round(size * S)), Image.Resampling.LANCZOS)
        tint = Image.new('RGBA', mask.size, rgb(color))
        tint.putalpha(mask)
        image.alpha_composite(tint, (round(x * S), round(y * S)))

    def icon_button(rect, symbol):
        surface(rect, 24, theme['surface'], outline)
        size = p(36 if symbol == 'logout' else 32)
        icon(symbol, rect['x'] + (rect['width'] - size) / 2,
             rect['y'] + (rect['height'] - size) / 2, size, key_text)

    def in_line(value, x, y, height, size, color, weight='regular'):
        capitals = face(size, weight).getbbox('H')
        ink = face(size, weight).getbbox(value)
        text(value, x, y + (height - (capitals[3]-capitals[1])/S)/2 + (ink[1]-capitals[1])/S,
             size, color, weight)

    surface(geometry['panel'], 40, theme['background'], frame)
    logo = geometry['logo']
    logo_image = Image.open(ASSETS / 'textures/gui/logo.png').convert('RGBA')
    logo_image = logo_image.resize((round(logo['width'] * S), round(logo['height'] * S)), Image.Resampling.LANCZOS)
    image.alpha_composite(logo_image, (round(logo['x'] * S), round(logo['y'] * S)))
    text('Dark Iridium', rx(185), ry(62), p(36), theme['text'], 'semibold')
    surface(geometry['navigation'], 28, theme['surface'], outline)
    if iridium:
        strip = Image.open(ASSETS / 'textures/gui/clickgui/separator.png').convert('RGBA')
        strip = strip.resize((round(panel['width'] * S), max(1, round(p(2) * S))), Image.Resampling.LANCZOS)
        image.alpha_composite(strip, (round(panel['x']*S), round(ry(146) * S)))
    else:
        line(ry(146), outline)
    for label, symbol, rect in zip(data['tabs'], ('eye', 'sliders', 'layers', 'pin', 'droplet','glasses'), geometry['tabs']):
        selected = label == data['selected']
        color = theme['accent'] if selected else theme['secondary']
        if selected:
            surface(rect, 22, selection)
        icon(symbol, rect['x'] + p(28), rect['y'] + (rect['height'] - p(36)) / 2, p(36), color)
        font_size, weight = p(28), 'medium' if selected else 'regular'
        allowed = rect['width'] - p(104)
        font_size *= min(1, allowed / max(1, measure(label, font_size, weight)[0]))
        in_line(label, rect['x'] + p(80), rect['y'], rect['height'], font_size, color, weight)
    icon_button(geometry['close'], 'logout')
    icon_button(geometry['settings'],'settings')
    if data['selected'] in ('Configs', 'Markers', 'Themes'):
        icon_button(geometry['create'], 'add')
    search = geometry['search']
    surface(search, 24, theme['surface'], outline)
    icon('search', rx(86), ry(216), p(32), hint)
    search_label = lang['darkiridium.clickgui.search']
    in_line(search_label, rx(144), search['y'], search['height'], p(28), hint)

    total = 0
    if data['selected'] == 'Themes':
        total = len(data['themes'])
        for index, item in enumerate(data['themes']):
            selected = item['id'] == theme['id']
            rect = dict(x=rx(50), y=geometry['contentY'] + index * p(92), width=panel['width'] - p(100), height=p(80))
            surface(rect, 24, selection if selected else theme['surface'], outline)
            icon('check' if selected else 'settings', rect['x'] + p(28), rect['y'] + p(24), p(32), theme['text'])
            size, weight = p(28), 'medium' if selected else 'regular'
            in_line(item['name'], rect['x'] + p(80), rect['y'], rect['height'], size, theme['text'], weight)
    elif data['selected']=='Cosmetics':
        total=1
        details,preview=geometry['cosmeticDetails'],geometry['cosmeticPreview']
        surface(details,24,theme['surface'],outline);surface(preview,24,theme['surface'],outline)
        icon('glasses',details['x']+p(44),details['y']+p(48),p(96),theme['accent'])
        text(lang['darkiridium.cosmetics.glasses'],details['x']+p(44),details['y']+p(184),p(40),theme['text'],'medium')
        for i,key in enumerate(('frame','lenses','local','preview_hint')):
            text(lang['darkiridium.cosmetics.'+key],details['x']+p(44),details['y']+p(264+i*56),p(26),theme['secondary'])
        button=dict(x=details['x']+p(36),y=details['y']+details['height']-p(132),width=details['width']-p(72),height=p(80))
        surface(button,24,theme['surface'],outline); icon('glasses',button['x']+p(28),button['y']+p(24),p(32),theme['text'])
        in_line(lang['darkiridium.cosmetics.equip'],button['x']+p(80),button['y'],button['height'],p(28),theme['text'])
        text(lang['darkiridium.cosmetics.preview'],preview['x']+p(36),preview['y']+p(32),p(28),theme['text'],'medium')
        model=render_model(round((preview['width']-p(48))*S),round((preview['height']-p(120))*S))
        image.alpha_composite(model,(round((preview['x']+p(24))*S),round((preview['y']+p(96))*S)))
    else:
        title = lang['darkiridium.clickgui.empty.' + data['selected'].lower()]
        text(title, w / 2, geometry['emptyTitleY'], p(36), theme['text'], 'medium', True, panel['width'] - p(100))
        if data['selected'] in ('Visuals', 'Utility'):
            text(lang['darkiridium.clickgui.future'], w / 2, geometry['emptyTitleY'] + p(64), p(28),
                 theme['secondary'], centered=True, limit=panel['width'] - p(100))

    footer_y = geometry['footerY']
    line(footer_y, outline)
    prefix = lang['darkiridium.clickgui.count.prefix']
    text(prefix, rx(50), footer_y + p(44), p(26), theme['secondary'])
    text(str(total), rx(58) + advance(prefix, p(26)), footer_y + p(44), p(26), theme['text'], 'medium')
    escape = dict(x=rx(2270), y=footer_y + p(28), width=p(80), height=p(52))
    join = lang['darkiridium.clickgui.or']
    join_x = escape['x'] - p(16) - advance(join, p(26))
    key_name = 'Shift справа' if locale == 'ru_ru' else 'Right Shift'
    key_width = advance(key_name, p(25), 'mono') + p(36)
    key = dict(x=join_x - p(16) - key_width, y=escape['y'], width=key_width, height=p(52))
    for rect, label in ((key, key_name), (escape, 'Esc')):
        surface(rect, 12, key_surface, frame)
        text(label, rect['x'] + rect['width'] / 2, rect['y'] + (rect['height'] - measure(label, p(25), 'mono')[1]) / 2,
             p(25), key_text, 'mono', True)
    text(join, join_x, escape['y'] + p(15), p(26), theme['secondary'])
    return image.convert('RGB').resize((w * OUTPUT_SCALE, h * OUTPUT_SCALE), Image.Resampling.LANCZOS)


if __name__ == '__main__':
    sources = sorted(DIRECTORY.glob('clickgui*.json'))
    if not sources:
        raise SystemExit('Run exportMenuPreviews first')
    prepare_game_preview_assets()
    for source in sources:
        for locale in ('ru_ru', 'en_us'):
            output = source.with_name(source.stem + '-' + locale + '.png')
            render(json.loads(source.read_text(encoding='utf-8')), locale).save(output)
            print(output, flush=True)
