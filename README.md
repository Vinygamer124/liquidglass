# Liquid Glass for Android

Liquid Glass surfaces and controls for Jetpack Compose: refraction, dispersion, backdrop blur,
tint, rim light, depth shadow and touch response, on **Android 7.0 (API 24) and newer**.

![Showcase: Android 13+ and Android 12 and below](docs/media/showcase.gif)

[Full-quality MP4](docs/media/showcase.mp4). The video is a desktop render of the library's
shaders, **not a device recording**. To record real devices, run the
*Record showcase on emulators* workflow or `tools/record_showcase.sh`.

## How it renders

| | Android 13+ | Android 7.0 – 12L |
|---|---|---|
| Backdrop | [Haze](https://github.com/chrisbanes/haze) source | Library capture of a `GraphicsLayer`, cropped per surface |
| Blur | Haze, `Quality` mode | Separable Gaussian, OpenGL ES 2.0 |
| Optics | AGSL `RuntimeShader` | The same shader source built as GLSL |
| Latency | Same frame | Usually one or two frames behind fast-moving content |

## Quick start

Add the repository (see [Installation](docs/INTEGRATION.md#installation) for the token):

```kotlin
implementation("io.github.<owner>:liquidglass:1.0.0")
```

```kotlin
val glass = rememberLiquidGlassState()

Box {
    Wallpaper(Modifier.fillMaxSize().liquidGlassSource(glass))   // behind the glass

    LiquidGlass(glass, Modifier.size(280.dp, 120.dp)) {          // sibling, never a child
        BasicText("Hello, glass")
    }
}
```

## Components

`LiquidGlass`, `LiquidGlassButton`, `LiquidGlassSwitch`, `LiquidGlassSlider`,
`LiquidGlassNavigationBar`. Presets: `Regular`, `Clear`, `Dark`, `tinted(color)`.

See the [integration and configuration guide](docs/INTEGRATION.md).

## Building

Push the project with `git` so that the hidden `.github` folder is included.

Requires JDK 21 and the Android SDK (compile SDK 37.1).

```bash
bash gradlew :liquidglass:testReleaseUnitTest :liquidglass:assembleRelease :sample:assembleDebug
bash gradlew :liquidglass:connectedDebugAndroidTest   # needs a device or emulator
python3 tools/shader_host.py                       # shader tests on a desktop GLES driver
python3 tools/render_showcase.py                   # regenerate the showcase
```

## Releasing

Push a tag such as `v1.0.0`. The *Publish* workflow runs the full CI (including emulator tests),
publishes `io.github.<owner>:liquidglass` to GitHub Packages and attaches the AAR to a release.

## Limitations

- Jetpack Compose only. View-based apps can host it in a `ComposeView` if both the background and
  the glass are composables.
- Glass refracts only the content marked as its source, not other glass surfaces.
- Source and glass must be in the same window (not across dialogs or popups).
- `SurfaceView` content (most video players, maps, camera previews) cannot be captured.
- Below Android 13, each pane owns a `TextureView` and reads back its backdrop when content
  changes. Prefer a few large panes over many small ones, especially in scrolling lists.

## License

Apache 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
