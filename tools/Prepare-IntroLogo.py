"""Derive a fine contour from the supplied logo; preserve its shape and original texture."""
from pathlib import Path
from PIL import Image, ImageChops, ImageFilter

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/darkiridium/textures/gui"
alpha = Image.open(root / "logo.png").convert("RGBA").getchannel("A")
outline = ImageChops.subtract(alpha.filter(ImageFilter.MaxFilter(5)), alpha.filter(ImageFilter.MinFilter(3)))
image = Image.new("RGBA", alpha.size, "white")
image.putalpha(outline)
image.save(root / "logo_outline.png")
(root / "logo_outline.png.mcmeta").write_text('{"texture":{"blur":true,"clamp":true}}\n', encoding="utf-8")
print("Prepared logo contour for the startup reveal")
