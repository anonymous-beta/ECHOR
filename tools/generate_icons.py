
#!/usr/bin/env python3

from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]

SOURCE = ROOT / "assets" / "echor_logo.png"
RES = ROOT / "app" / "src" / "main" / "res"

if not SOURCE.exists():
    raise FileNotFoundError(
        f"Logo not found: {SOURCE}\n"
        "Upload your image as assets/echor_logo.png"
    )

logo = Image.open(SOURCE).convert("RGBA")

if logo.width != logo.height:
    raise ValueError("ECHOR launcher logo must be square.")

DENSITIES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}

RES.mkdir(parents=True, exist_ok=True)

for folder, size in DENSITIES.items():
    destination = RES / folder
    destination.mkdir(parents=True, exist_ok=True)

    resized = logo.resize(
        (size, size),
        Image.Resampling.LANCZOS
    )

    resized.save(destination / "ic_launcher.png")
    resized.save(destination / "ic_launcher_round.png")

    print(f"Generated {folder}: {size}x{size}")

# Adaptive foreground with transparent outer padding.
foreground_size = 432
foreground = Image.new(
    "RGBA",
    (foreground_size, foreground_size),
    (0, 0, 0, 0)
)

inner = logo.resize(
    (344, 344),
    Image.Resampling.LANCZOS
)

foreground.alpha_composite(
    inner,
    ((foreground_size - 344) // 2,
     (foreground_size - 344) // 2)
)

drawable = RES / "drawable"
drawable.mkdir(parents=True, exist_ok=True)

foreground.save(
    drawable / "ic_launcher_foreground.png"
)

logo.resize(
    (1024, 1024),
    Image.Resampling.LANCZOS
).save(drawable / "echor_logo.png")

playstore = ROOT / "assets" / "echor_playstore.png"

logo.resize(
    (512, 512),
    Image.Resampling.LANCZOS
).save(playstore)

print("ECHOR icon generation completed.")
print("Android launcher assets generated.")
