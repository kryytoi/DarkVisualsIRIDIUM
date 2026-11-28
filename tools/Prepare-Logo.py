"""Keep the supplied logo intact and prepare a square GUI texture without resampling."""

from argparse import ArgumentParser
from pathlib import Path
import shutil

from PIL import Image


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("source", nargs="?", type=Path, help="Original PNG; defaults to the bundled original")
    args = parser.parse_args()
    assets = Path(__file__).resolve().parents[1] / "src/main/resources/assets/darkiridium"
    original = assets / "textures/gui/logo_original.png"
    source = (args.source or original).resolve()
    image = Image.open(source).convert("RGBA")
    bounds = image.getbbox()
    if bounds is None:
        parser.error("The logo is empty")
    cropped = image.crop(bounds)
    if max(cropped.size) > 316:
        parser.error("The visible logo must fit in 316×316 pixels to preserve the original pixels")
    canvas = Image.new("RGBA", (320, 320))
    canvas.paste(cropped, ((320 - cropped.width) // 2, (320 - cropped.height) // 2))
    if source != original.resolve():
        shutil.copyfile(source, original)
    shutil.copyfile(original, assets / "icon.png")
    canvas.save(assets / "textures/gui/logo.png")
    (assets / "textures/gui/logo.png.mcmeta").write_text(
        '{"texture":{"blur":true,"clamp":true}}\n', encoding="utf-8"
    )
    print(f"Prepared 320×320 GUI logo; preserved {cropped.width}×{cropped.height} source pixels")


if __name__ == "__main__":
    main()
