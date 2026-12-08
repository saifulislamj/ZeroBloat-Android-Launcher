import os, math
from PIL import Image, ImageDraw, ImageFont

base = r"C:\Users\John\Desktop\Testing\SAIF_Fast_Launcher\res"
densities = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}

# Draw high-res 512x512 master icon then downsample cleanly with LANCZOS
S = 512
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
draw = ImageDraw.Draw(img)

# 1. Rounded obsidian-cyan octagonal badge background
margin = 24
cx, cy = S // 2, S // 2
r = S // 2 - margin
pts = []
for i in range(8):
    ang = math.radians(22.5 + i * 45)
    pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
draw.polygon(pts, fill=(11, 18, 28, 255))

# Inner glowing cyan-emerald octagon ring
r2 = r - 18
pts2 = [(cx + r2 * math.cos(math.radians(22.5 + i * 45)), cy + r2 * math.sin(math.radians(22.5 + i * 45))) for i in range(8)]
draw.polygon(pts2, outline=(0, 230, 195, 255), fill=(15, 27, 42, 255))
for w in range(1, 7):
    rw = r2 - w
    ptsw = [(cx + rw * math.cos(math.radians(22.5 + i * 45)), cy + rw * math.sin(math.radians(22.5 + i * 45))) for i in range(8)]
    draw.polygon(ptsw, outline=(0, 225 - w*12, 190, 220))

# 2. Stylized Electric Lightning Bolt emblem (top-center)
bolt = [
    (278, 86),
    (184, 232),
    (246, 232),
    (222, 326),
    (328, 186),
    (264, 186),
]
draw.polygon(bolt, fill=(0, 245, 200, 255))

# 3. Crisp "SAIF" and "FAST" text
def load_font(size):
    for p in [r"C:\Windows\Fonts\segoeuib.ttf", r"C:\Windows\Fonts\arialbd.ttf"]:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

f_main = load_font(94)
f_sub = load_font(40)

t1 = "SAIF"
b1 = draw.textbbox((0, 0), t1, font=f_main)
w1 = b1[2] - b1[0]
draw.text(((S - w1) / 2, 322), t1, font=f_main, fill=(240, 252, 255, 255))

t2 = "FAST LAUNCHER"
b2 = draw.textbbox((0, 0), t2, font=f_sub)
w2 = b2[2] - b2[0]
draw.text(((S - w2) / 2, 424), t2, font=f_sub, fill=(0, 230, 195, 255))

for folder, px in densities.items():
    dpath = os.path.join(base, folder)
    os.makedirs(dpath, exist_ok=True)
    resized = img.resize((px, px), Image.LANCZOS)
    resized.save(os.path.join(dpath, "ic_launcher.png"), "PNG")
    print(f"Generated {folder}/ic_launcher.png ({px}x{px})")
