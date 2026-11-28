"""Rasterize exported production vertices; compose UI for visual QA without OpenGL.

These are software previews, not game screenshots. Font rasterization and widget
composition use Pillow; crystal geometry, colors, draw order and clip are exported
directly from CrystalScene and GuiMesh.
"""
import argparse
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/darkiridium'
SCALE = 3


def render_scene(preview):
    width, height = preview['width'], preview['height']
    top, bottom = [np.array([(color >> shift) & 255 for shift in (16, 8, 0)])
                   for color in preview['background']]
    ramp = np.linspace(top, bottom, height * SCALE, dtype=np.float32)
    canvas = np.broadcast_to(ramp[:, None, :], (height * SCALE, width * SCALE, 3)).copy()
    bounds = preview['bounds']
    clip = (bounds['x'] * SCALE, bounds['y'] * SCALE,
            (bounds['x'] + bounds['width']) * SCALE,
            (bounds['y'] + bounds['height']) * SCALE)
    vertices = preview['vertices']
    for offset in range(0, len(vertices), 4):
        quad = vertices[offset:offset + 4]
        for indices in ((0, 1, 2), (2, 3, 0)):
            points = np.array([(quad[i]['x'] * SCALE, quad[i]['y'] * SCALE) for i in indices])
            colors = np.array([[(quad[i]['color'] >> shift) & 255 for shift in (16, 8, 0, 24)]
                               for i in indices], dtype=np.float32)
            left = max(clip[0], math.floor(points[:, 0].min()))
            right = min(clip[2], math.ceil(points[:, 0].max()))
            top = max(clip[1], math.floor(points[:, 1].min()))
            bottom = min(clip[3], math.ceil(points[:, 1].max()))
            if left >= right or top >= bottom:
                continue
            a, b, c = points
            denominator = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(denominator) < 1e-7:
                continue
            yy, xx = np.mgrid[top:bottom, left:right]
            xx = xx + 0.5
            yy = yy + 0.5
            u = ((b[1] - c[1]) * (xx - c[0]) + (c[0] - b[0]) * (yy - c[1])) / denominator
            v = ((c[1] - a[1]) * (xx - c[0]) + (a[0] - c[0]) * (yy - c[1])) / denominator
            w = 1 - u - v
            mask = (u >= 0) & (v >= 0) & (w > 0)
            if not mask.any():
                continue
            color = u[..., None] * colors[0] + v[..., None] * colors[1] + w[..., None] * colors[2]
            alpha = color[..., 3:4] / 255
            section = canvas[top:bottom, left:right]
            mixed = color[..., :3] * alpha + section * (1 - alpha)
            section[mask] = mixed[mask]
    return Image.fromarray(np.clip(canvas, 0, 255).astype(np.uint8)).convert('RGBA')


def compose(preview, locale):
    image = render_scene(preview)
    width, height = preview['width'], preview['height']

    def font(value, scale=1, heading=False):
        name = 'poppins_semibold.ttf' if heading else 'poppins_regular.ttf'
        if any('\u0400' <= character <= '\u052f' for character in value):
            name = 'noto_sans.ttf'
        return ImageFont.truetype(str(ASSETS / 'font' / name), max(1, round(11 * SCALE * scale)))

    def measure(value, scale=1, heading=False):
        box = font(value, scale, heading).getbbox(value)
        return (box[2] - box[0]) / SCALE, (box[3] - box[1]) / SCALE

    def text(value, x, y, scale=1, color='#f2eefa', heading=False):
        face = font(value, scale, heading)
        box = face.getbbox(value)
        ImageDraw.Draw(image).text((round(x * SCALE - box[0]), round(y * SCALE - box[1])),
                                  value, font=face, fill=color)

    def tint_asset(path, x, y, w, h, color):
        mask = Image.open(ASSETS / path).convert('RGBA').getchannel('A')
        mask = mask.resize((w * SCALE, h * SCALE), Image.Resampling.LANCZOS)
        tint = Image.new('RGBA', mask.size, color)
        tint.putalpha(mask)
        image.alpha_composite(tint, (round(x * SCALE), round(y * SCALE)))

    layout = preview['layout']
    left, top, menu_width = (layout[key] for key in ('left', 'top', 'width'))
    row, gap, group, header, logo, footer = (layout[key] for key in ('row', 'gap', 'group', 'header', 'logo', 'footer'))
    tint_asset('textures/gui/menu_logo.png', left, top, logo, logo, '#b397f5')
    title_offset = logo + 10
    title_scale = min(1.86 if height >= 300 else 1.43, (menu_width - title_offset) / measure('Dark Iridium', heading=True)[0])
    title_y = top + (logo - measure('Dark Iridium', title_scale, True)[1]) / 2
    text('Dark Iridium', left + title_offset, title_y, title_scale, heading=True)
    text('Minecraft 1.21.11 / Fabric', left, top + logo + 8, .85 if height >= 300 else .73, '#b9aec9')
    translations = json.loads((ASSETS / f'lang/{locale}.json').read_text(encoding='utf-8'))
    if locale == 'ru_ru':
        captions = ('Одиночная игра', 'Сетевая игра', 'Смена аккаунта', 'Настройки…', translations['darkiridium.font.title'], 'Выйти из игры')
    else:
        captions = ('Singleplayer', 'Multiplayer', 'Switch account', 'Options…', translations['darkiridium.font.title'], 'Quit Game')
    for i, (caption, icon) in enumerate(zip(captions, ('world', 'servers', 'account', 'settings', 'type', 'quit'))):
        y = top + header + i * (row + gap) + (group if i >= 3 else 0)
        foreground = '#121019' if i == 0 else '#f2eefa' if i < 3 else '#b9aec9'
        ImageDraw.Draw(image).rounded_rectangle(
            (left * SCALE, y * SCALE, (left + menu_width) * SCALE, (y + row) * SCALE),
            radius=6 * SCALE, fill='#8d77c1' if i == 0 else '#282136' if i < 3 else '#1c1826')
        icon_size, padding = min(14, row - 3), 8 if row < 22 else 12
        tint_asset(f'textures/gui/icons/{icon}.png', left + padding, y + (row - icon_size) / 2,
                   icon_size, icon_size, foreground)
        offset = padding + icon_size + 10
        label_scale = min(1.03 if row >= 26 else .91, (menu_width - offset - padding) / max(1, measure(caption)[0]))
        text(caption, left + offset, y + (row - measure(caption, label_scale, i == 0)[1]) / 2,
             label_scale, foreground, heading=i == 0)
    tint_asset('textures/gui/icons/account.png', left, footer - 1, 10, 10, '#b9aec9')
    profile = 'Launcher_Test'
    status = translations['darkiridium.menu.profile.launcher']
    version = 'Dark Iridium 1.0.0'
    size = .75 if height >= 300 else .66
    text(profile, left + 16, footer, size)
    text(status, left + 24 + measure(profile, size)[0], footer, size, '#b9aec9')
    text(version, width - left - measure(version, size)[0], footer, size, '#b9aec9')
    return image.convert('RGB').resize((width * 2, height * 2), Image.Resampling.LANCZOS)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--directory', type=Path, default=ROOT / 'build/menu-previews')
    args = parser.parse_args()
    sources = sorted(args.directory.glob('menu-*.json'))
    if not sources:
        parser.error('No meshes found; run the exportMenuPreviews Gradle task first')
    for source in sources:
        preview = json.loads(source.read_text(encoding='utf-8'))
        assert preview['primitives'] <= 640
        assert len(preview['vertices']) == preview['primitives'] * 4
        for locale in ('ru_ru', 'en_us'):
            output = source.with_name(f'{source.stem}-{locale}.png')
            compose(preview, locale).save(output)
            print(output)


if __name__ == '__main__':
    main()
