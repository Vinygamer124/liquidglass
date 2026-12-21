"""Renders docs/media/showcase.{mp4,gif} from the library's shipped shaders.

This is a desktop render, not a device recording. The optics are the GLSL build of Shaders.OPTICS.
Left panel (Android 13+): the Haze blur stage is stood in for by a full-resolution Gaussian with
Android's sigma formula. Right panel (Android 12 and below): the library's own GLSL blur passes.
Record real devices with tools/record_showcase.sh or the showcase workflow.
"""
import math
import pathlib
import subprocess

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

from shader_host import Gles, REGULAR, lens_uniforms, render_glass

ROOT = pathlib.Path(__file__).resolve().parents[1]
W, H, D, FPS, SECONDS = 540, 960, 1.5, 30, 8
CLEAR = dict(REGULAR, blur=1.5, tint=(1, 1, 1, 0.04), saturation=1.15, brightness=0)
DARK = dict(REGULAR, blur=10, tint=(0.043, 0.051, 0.078, 0.42), brightness=-0.02, rim=0.4)


def font(size, bold=True):
    name = "DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf"
    return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/" + name, size)


def wallpaper():
    height = 1900
    y = np.linspace(0, 1, height)[:, None]
    stops = np.array([[16, 20, 54], [58, 28, 113], [15, 94, 110], [120, 40, 90]], float)
    base = np.stack([np.interp(y[:, 0], [0, 0.35, 0.7, 1], stops[:, c]) for c in range(3)], 1)
    image = Image.fromarray(np.repeat(base[:, None, :], W, 1).astype(np.uint8)).convert("RGBA")
    draw = ImageDraw.Draw(image)
    colors = ["#ff375f", "#ff9f0a", "#ffd60a", "#30d158", "#64d2ff", "#bf5af2"]
    unit = W / 8
    for i in range(40):
        cy = i * unit * 0.72
        color = colors[i % 6]
        if i % 3 == 0:
            draw.rectangle([0, cy, W, cy + unit * 0.16], fill=color)
        else:
            cx = (i * 3 % 8) * unit + unit / 2
            r = unit * (0.7 + i % 4 * 0.25)
            draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)
    for i in range(14):
        draw.text((24 + i % 3 * 40, 140 + i * 128), "REFRACTION  0123456789", font=font(28), fill="white")
    return np.array(image)


def shadow(canvas, rect, radius):
    x, y, w, h = rect
    mask = Image.new("L", (W, H), 0)
    draw = ImageDraw.Draw(mask)
    draw.rounded_rectangle([x, y + 9, x + w, y + h + 9], radius, fill=70)
    soft = cv2.GaussianBlur(np.array(mask), (0, 0), 12).astype(float)
    cut = Image.new("L", (W, H), 0)
    ImageDraw.Draw(cut).rounded_rectangle([x, y, x + w, y + h], radius, fill=255)
    soft *= 1 - np.array(cut) / 255.0
    canvas[..., :3] = (canvas[..., :3] * (1 - soft[..., None] / 255.0)).astype(np.uint8)


def composite(canvas, pane, x, y):
    h, w = pane.shape[:2]
    x0, y0, x1, y1 = max(x, 0), max(y, 0), min(x + w, W), min(y + h, H)
    part = pane[y0 - y:y1 - y, x0 - x:x1 - x].astype(float)
    target = canvas[y0:y1, x0:x1, :3].astype(float)
    canvas[y0:y1, x0:x1, :3] = np.clip(part[..., :3] + target * (1 - part[..., 3:] / 255.0), 0, 255)


def haze_glass(gles, backdrop, rect, style, touch):
    """Android 13+ path: blur first (Haze on device), then the lens with no further blur."""
    x, y, w, h = rect
    sigma = 0.57735 * style["blur"] * D + 0.5
    blurred = cv2.GaussianBlur(backdrop, (0, 0), sigma, borderType=cv2.BORDER_REPLICATE)
    crop = np.zeros((h, w, 4), np.uint8)
    crop[...] = blurred[np.clip(np.arange(y, y + h), 0, H - 1)][:, np.clip(np.arange(x, x + w), 0, W - 1)]
    source = gles.texture(w, h, np.ascontiguousarray(crop))
    out = gles.target(w, h)
    gles.draw(gles.lens, source, out, uViewHeight=h, uOrigin=(0, 0), uTexSize=(w, h),
              **lens_uniforms(w, h, D, style, touch))
    image = gles.read(out)[::-1].copy()
    gles.release([out], [source])
    return image


def tab_motion(t):
    """Mirrors the navigation bar: (position, swell, stretch) for a tap every 2 seconds."""
    def state(u):
        k = int(u // 2)
        a, b, x = max(k - 1, 0) % 4, k % 4, u - 2 * k
        w, z = math.sqrt(380), 0.72
        wd = w * math.sqrt(1 - z * z)
        return a + (b - a) * (1 - math.exp(-z * w * x) * (math.cos(wd * x) + z * w / wd * math.sin(wd * x))), a != b, x

    pos, moving, x = state(t)
    speed = abs(pos - state(max(t - 1 / 120, 0))[0]) * 120
    swell = 0.0
    if moving:
        swell = min(x / 0.08, 1.0) if x < 0.3 else math.exp(-(x - 0.3) * 9) * math.cos((x - 0.3) * 14)
    return pos, max(swell, 0.0), min(speed / 8, 1.0)


def frame(gles, wall, t, modern):
    scroll = int(430 * (0.5 - 0.5 * math.cos(t / SECONDS * 2 * math.pi)))
    backdrop = np.ascontiguousarray(wall[scroll:scroll + H])
    canvas = backdrop.copy()
    press = max(0.0, math.sin((t - 3.0) / 1.2 * math.pi)) if 3.0 < t < 4.2 else 0.0
    lens_x = int(270 + 150 * math.sin(t * 2 * math.pi / SECONDS) - 105)
    lens_y = int(520 + 110 * math.sin(t * 4 * math.pi / SECONDS) - 105)
    knob_on = 1 < t < 5.5
    panes = [
        ((24, 72, 492, 144), dict(REGULAR, radius=28), (0, 0, 0)),
        ((24, 240, 492, 96), dict(CLEAR if not knob_on else REGULAR, radius=1000,
                                  tint=(0.04, 0.52, 1, 0.55) if knob_on else (1, 1, 1, 0.08)),
         (250, 48, press)),
        ((lens_x, lens_y, 210, 210), dict(CLEAR, radius=1000, bezel=34, thickness=48), (0, 0, 0)),
        ((24, 750, 492, 102), dict(DARK, radius=1000), (0, 0, 0)),
    ]
    pos, swell, stretch = tab_motion(t)
    lw = int(119 * (1 + 0.14 * swell + 0.4 * stretch))
    lh = int(87 + 36 * swell - 12 * stretch)
    cx = 91.5 + 119 * pos
    panes.append(((int(cx - lw / 2), int(801 - lh / 2), lw, lh),
                  dict(CLEAR, radius=1000, blur=0, bezel=18, thickness=48, dispersion=0.18,
                       tint=(1, 1, 1, 0.14), rim=0.9), (0, 0, 0)))
    for rect, style, touch in panes:
        half = min(rect[2], rect[3]) / 2
        shadow(canvas, rect, min(style["radius"] * D, half))
        pane = (haze_glass(gles, backdrop, rect, style, touch) if modern
                else render_glass(gles, backdrop, rect, D, style, touch))
        composite(canvas, pane, rect[0], rect[1])
    image = Image.fromarray(canvas[..., :3])
    draw = ImageDraw.Draw(image)
    draw.text((270, 122), "Liquid Glass", font=font(38), fill="white", anchor="mm")
    draw.text((270, 170), "Android 13+ · Haze + AGSL" if modern else "Android 12 and below · OpenGL ES",
              font=font(20, False), fill="white", anchor="mm")
    draw.text((270, 288), "Tinted button" if knob_on else "Clear button", font=font(24), fill="white", anchor="mm")
    draw.text((lens_x + 105, lens_y + 105), "Lens", font=font(24), fill="white", anchor="mm")
    tab = int(t / 2) % 4
    for i, name in enumerate(["Home", "Search", "Library", "Profile"]):
        near = max(0.0, 1 - abs(pos - i))
        draw.text((91 + i * 119, 801), name, font=font(round(19 * (1 + 0.22 * near * swell))), anchor="mm",
                  fill=(100, 210, 255) if i == tab else (255, 255, 255))
    return image


def main():
    gles = Gles()
    wall = wallpaper()
    out = ROOT / "docs/media"
    out.mkdir(parents=True, exist_ok=True)
    video = subprocess.Popen(
        ["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "1096x1040",
         "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-crf", "20", "-pix_fmt", "yuv420p",
         "-movflags", "+faststart", str(out / "showcase.mp4")], stdin=subprocess.PIPE)
    for index in range(FPS * SECONDS):
        t = index / FPS
        sheet = Image.new("RGB", (1096, 1040), (10, 10, 14))
        draw = ImageDraw.Draw(sheet)
        for column, (modern, title) in enumerate([(True, "Android 13+"), (False, "Android 12 and below")]):
            x = column * 556
            sheet.paste(frame(gles, wall, t, modern), (x, 50))
            draw.text((x + 270, 26), title, font=font(26), fill="white", anchor="mm")
        draw.text((548, 1025), "Desktop render of the library shaders - not a device recording",
                  font=font(17, False), fill=(190, 190, 200), anchor="mm")
        if index == 105:
            sheet.save(out / "showcase-still.png")
        video.stdin.write(sheet.tobytes())
    video.stdin.close()
    assert video.wait() == 0
    subprocess.check_call(
        ["ffmpeg", "-y", "-loglevel", "error", "-i", str(out / "showcase.mp4"), "-vf",
         "fps=10,scale=480:-1:flags=lanczos,split[a][b];[a]palettegen[p];[b][p]paletteuse=dither=bayer",
         str(out / "showcase.gif")])


if __name__ == "__main__":
    main()
