"""Compiles and runs the library's shipped GLSL on a headless EGL/GLES 2 driver.

The shader text is read from Shaders.kt, so what is tested is what ships.

    python3 tools/shader_host.py        # compile check plus pixel assertions

Needs numpy, libEGL and libGLESv2 (Ubuntu: libegl1 libgles2 libgl1-mesa-dri).
"""
import ctypes as C
import math
import os
import re
import pathlib
import sys

import numpy as np

os.environ.setdefault("EGL_PLATFORM", "surfaceless")
SOURCE = pathlib.Path(__file__).resolve().parents[1] / (
    "liquidglass/src/main/kotlin/io/github/liquidglass/internal/Shaders.kt")


def shader(name):
    match = re.search(r'const val %s = """(.*?)"""' % name, SOURCE.read_text(), re.S)
    if not match:
        raise SystemExit("shader %s not found" % name)
    return match.group(1)


class Gles:
    def __init__(self):
        egl = C.CDLL("libEGL.so.1")
        self.gl = C.CDLL("libGLESv2.so.2")
        egl.eglGetDisplay.restype = C.c_void_p
        egl.eglCreateContext.restype = C.c_void_p
        display = C.c_void_p(egl.eglGetDisplay(None))
        assert egl.eglInitialize(display, None, None)
        attrs = (C.c_int * 5)(0x3040, 4, 0x3033, 0, 0x3038)
        config, count = C.c_void_p(), C.c_int()
        egl.eglChooseConfig(display, attrs, C.byref(config), 1, C.byref(count))
        context = C.c_void_p(egl.eglCreateContext(
            display, config, None, (C.c_int * 3)(0x3098, 2, 0x3038)))
        assert egl.eglMakeCurrent(display, None, None, context)
        vertex = shader("VERTEX")
        self.lens = self.program(vertex, shader("GLSL_PREAMBLE") + shader("OPTICS") + shader("GLSL_MAIN"))
        self.blur = self.program(vertex, shader("BLUR"))
        self.reduce = self.program(vertex, shader("REDUCE"))
        self.quad = (C.c_float * 8)(-1, -1, 1, -1, -1, 1, 1, 1)

    def program(self, vertex, fragment):
        gl = self.gl
        program = gl.glCreateProgram()
        for kind, text in ((0x8B31, vertex), (0x8B30, fragment)):
            handle = gl.glCreateShader(kind)
            source = C.c_char_p(text.encode())
            gl.glShaderSource(handle, 1, C.byref(source), None)
            gl.glCompileShader(handle)
            status = C.c_int()
            gl.glGetShaderiv(handle, 0x8B81, C.byref(status))
            if not status.value:
                log = C.create_string_buffer(4096)
                gl.glGetShaderInfoLog(handle, 4096, None, log)
                raise SystemExit(log.value.decode())
            gl.glAttachShader(program, handle)
        gl.glBindAttribLocation(program, 0, b"aPosition")
        gl.glLinkProgram(program)
        status = C.c_int()
        gl.glGetProgramiv(program, 0x8B82, C.byref(status))
        assert status.value, "link failed"
        return program

    def texture(self, width, height, data=None):
        gl = self.gl
        handle = C.c_uint()
        gl.glGenTextures(1, C.byref(handle))
        gl.glBindTexture(0x0DE1, handle)
        for key, value in ((0x2801, 0x2601), (0x2800, 0x2601), (0x2802, 0x812F), (0x2803, 0x812F)):
            gl.glTexParameteri(0x0DE1, key, value)
        pixels = data.ctypes.data_as(C.c_void_p) if data is not None else None
        gl.glTexImage2D(0x0DE1, 0, 0x1908, width, height, 0, 0x1908, 0x1401, pixels)
        return handle.value

    def target(self, width, height):
        gl = self.gl
        texture = self.texture(width, height)
        fbo = C.c_uint()
        gl.glGenFramebuffers(1, C.byref(fbo))
        gl.glBindFramebuffer(0x8D40, fbo)
        gl.glFramebufferTexture2D(0x8D40, 0x8CE0, 0x0DE1, texture, 0)
        assert gl.glCheckFramebufferStatus(0x8D40) == 0x8CD5
        return fbo.value, texture, width, height

    def draw(self, program, source, target, **uniforms):
        gl = self.gl
        fbo, _, width, height = target
        gl.glBindFramebuffer(0x8D40, fbo)
        gl.glViewport(0, 0, width, height)
        gl.glUseProgram(program)
        gl.glActiveTexture(0x84C0)
        gl.glBindTexture(0x0DE1, source)
        for name, value in uniforms.items():
            location = gl.glGetUniformLocation(program, name.encode())
            values = value if isinstance(value, (tuple, list)) else (value,)
            fn = getattr(gl, "glUniform%df" % len(values))
            fn(location, *[C.c_float(v) for v in values])
        gl.glVertexAttribPointer(0, 2, 0x1406, 0, 0, self.quad)
        gl.glEnableVertexAttribArray(0)
        gl.glDrawArrays(5, 0, 4)

    def read(self, target):
        fbo, _, width, height = target
        self.gl.glBindFramebuffer(0x8D40, fbo)
        out = np.zeros((height, width, 4), np.uint8)
        self.gl.glReadPixels(0, 0, width, height, 0x1908, 0x1401, out.ctypes.data_as(C.c_void_p))
        return out

    def blurred(self, texture, width, height, sigma):
        """Mirrors GlPipeline: reduce while sigma > 16 px, then two Gaussian passes."""
        owned = []
        factor = 1
        w, h = width, height
        while sigma / factor > 16 and factor < 4:
            factor *= 2
            out = self.target((width + factor - 1) // factor, (height + factor - 1) // factor)
            self.draw(self.reduce, texture, out, uOutSize=(out[2], out[3]), uStep=(0.5 / w, 0.5 / h))
            texture, w, h = out[1], out[2], out[3]
            owned.append(out)
        first, second = self.target(w, h), self.target(w, h)
        effective = max(sigma / factor, 0.1)
        self.draw(self.blur, texture, first, uOutSize=(w, h), uStep=(1 / w, 0), uSigma=effective)
        self.draw(self.blur, first[1], second, uOutSize=(w, h), uStep=(0, 1 / h), uSigma=effective)
        return second[1], owned + [first, second]

    def release(self, targets=(), textures=()):
        for fbo, texture, _, _ in targets:
            self.gl.glDeleteFramebuffers(1, C.byref(C.c_uint(fbo)))
            self.gl.glDeleteTextures(1, C.byref(C.c_uint(texture)))
        for texture in textures:
            self.gl.glDeleteTextures(1, C.byref(C.c_uint(texture)))


def render_glass(gles, backdrop, rect, density, style, touch=(0, 0, 0)):
    """Renders one glass pane over an RGBA uint8 backdrop. Returns premultiplied RGBA."""
    x, y, w, h = rect
    blur_px = style["blur"] * density
    sigma = 0.57735 * blur_px + 0.5 if blur_px > 0 else 0.0
    margin = int(math.ceil(sigma * 3))
    left, top = max(x - margin, 0), max(y - margin, 0)
    right = min(x + w + margin, backdrop.shape[1])
    bottom = min(y + h + margin, backdrop.shape[0])
    crop = np.ascontiguousarray(backdrop[top:bottom, left:right])
    source = gles.texture(right - left, bottom - top, crop)
    owned, texture = [], source
    if sigma > 0:
        texture, owned = gles.blurred(source, right - left, bottom - top, sigma)
    out = gles.target(w, h)
    gles.draw(gles.lens, texture, out, uViewHeight=h, uOrigin=(x - left, y - top),
              uTexSize=(right - left, bottom - top), **lens_uniforms(w, h, density, style, touch))
    # The pane is rendered bottom-up in GL; flip back to image order.
    image = gles.read(out)[::-1].copy()
    gles.release(owned + [out], [source])
    return image


def lens_uniforms(w, h, density, style, touch=(0, 0, 0)):
    half = min(w, h) / 2
    angle = math.radians(style["light"])
    return dict(
        uSize=(w, h), uRadius=min(style["radius"] * density, half),
        uCorner=2.0 if style["radius"] * density >= half else style["corner"],
        uBezel=min(style["bezel"] * density, half), uThickness=min(style["thickness"] * density, half * 1.5),
        uIor=style["ior"], uDispersion=style["dispersion"], uSaturation=style["saturation"],
        uBrightness=style["brightness"], uTint=style["tint"],
        uLight=(math.cos(angle), math.sin(angle)), uRim=style["rim"],
        uRimWidth=style["rimWidth"] * density, uTouch=touch)


REGULAR = dict(radius=28, corner=2.6, blur=6, bezel=24, thickness=36, ior=1.5, dispersion=0.06,
               saturation=1.35, brightness=0.02, tint=(1, 1, 1, 0.12), light=-120, rim=0.55,
               rimWidth=1.4)


def self_test():
    gles = Gles()
    # Vertical red/green stripes make refraction and blur measurable.
    board = np.zeros((300, 400, 4), np.uint8)
    board[..., 3] = 255
    board[:, (np.arange(400) // 10) % 2 == 0, 0] = 255
    board[:, (np.arange(400) // 10) % 2 == 1, 1] = 255
    clear = dict(REGULAR, blur=0, tint=(0, 0, 0, 0), saturation=1, brightness=0, rim=0, dispersion=0)
    pane = render_glass(gles, board, (50, 50, 300, 160), 1.0, clear)
    assert pane[0, 0, 3] == 0, "outside the rounded corner must be transparent"
    assert pane[80, 150, 3] == 255, "centre must be opaque"
    centre = np.abs(pane[80, 60:240, :3].astype(int) - board[130, 110:290, :3].astype(int)).max()
    assert centre <= 2, "flat centre must show the backdrop unchanged at full resolution (%d)" % centre
    band = np.abs(pane[80, 2:20, :3].astype(int) - board[130, 52:70, :3].astype(int)).mean()
    assert band > 20, "edge band must refract (%.1f)" % band
    frosted = render_glass(gles, board, (50, 50, 300, 160), 1.0, dict(clear, blur=30))
    assert frosted[80, 60:240, 0].std() < pane[80, 60:240, 0].std() * 0.25, "blur must soften stripes"
    lit = render_glass(gles, board, (50, 50, 300, 160), 1.0, dict(clear, rim=0.8))
    assert int(lit[0, 150, :3].sum()) > int(pane[0, 150, :3].sum()), "rim light missing"
    wide = render_glass(gles, board, (0, 0, 400, 300), 3.0, dict(REGULAR, blur=24))
    assert wide[150, 200, 3] == 255, "large blur at screen edges must render"
    assert gles.gl.glGetError() == 0, "GL error"
    print("shader host tests passed: compile, transparency, full-res centre, refraction, blur, rim")


if __name__ == "__main__":
    sys.exit(self_test())
