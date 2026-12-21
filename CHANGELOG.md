# Changelog

## 1.1.0

- `liquidGlassSource(state, background)`: paint an opaque backdrop inside the recording. A source that leaves
  pixels transparent used to be blurred as black, which made glass look dark on light screens.
- OpenGL pipeline measures the glass and the source in screen coordinates, so glass inside a popup or dialog window
  can refract the activity's source.
- `LiquidGlassInlineSwitch` and `LiquidGlassInlineSlider`: controls for content that sits inside the screen's own
  source. Each owns a small local source (its track); the thumb refracts it while held.

## 1.0.0

- First release: Haze + AGSL pipeline (API 33+), OpenGL ES pipeline (API 24–32), five components.
