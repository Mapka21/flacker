"""Arma desktop/icon.ico con los PNG que exporta IconExportTest (el vinilo con la calavera).

Uso: MARCO_EXPORT_ICONS=1 gradlew :desktop:test --tests *IconExportTest  y luego  python tools/brand/make_ico.py
"""
import os

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ICONS = os.path.join(ROOT, "desktop/src/main/resources/icons")
SIZES = [16, 20, 24, 32, 40, 48, 64, 128, 256]

imgs = [Image.open(os.path.join(ICONS, f"flacker-{s}.png")).convert("RGBA") for s in SIZES]
imgs[-1].save(os.path.join(ROOT, "desktop/icon.ico"), format="ICO", sizes=[(s, s) for s in SIZES], append_images=imgs[:-1])
print("desktop/icon.ico listo:", ", ".join(map(str, SIZES)))
