# Integration and configuration

## Requirements

- `minSdk` 24 or higher
- `compileSdk` 37.1 or higher (required by Haze 2.3)
- Jetpack Compose 1.13, Kotlin 2.5, Android Gradle Plugin 9.5

## Installation

GitHub Packages requires authentication **even for public packages**. Create a personal access
token (classic) with the `read:packages` scope and put it in `~/.gradle/gradle.properties`:

```properties
gpr.user=YOUR_GITHUB_USERNAME
gpr.key=YOUR_TOKEN
```

`settings.gradle.kts` (replace `OWNER/REPOSITORY`):

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://maven.pkg.github.com/OWNER/REPOSITORY") {
            credentials {
                username = providers.gradleProperty("gpr.user").orNull
                password = providers.gradleProperty("gpr.key").orNull
            }
        }
    }
}
```

Module `build.gradle.kts` (the group is the repository owner in lowercase):

```kotlin
dependencies {
    implementation("io.github.owner:liquidglass:1.0.0")
}
```

No ProGuard or R8 rules are needed.

## The two building blocks

1. `rememberLiquidGlassState()` connects a source to its glass.
2. `Modifier.liquidGlassSource(state)` marks the backdrop.

Rules:

- The source is drawn **before** and **beside** the glass. Never put a glass surface inside its
  own source.
- Give the source an opaque background.
- Scrolling content belongs inside the source.

```kotlin
Box {
    LazyColumn(Modifier.fillMaxSize().background(Color.Black).liquidGlassSource(glass)) { /* … */ }
    LiquidGlassNavigationBar(glass, items, selected, onSelect = { selected = it },
        modifier = Modifier.align(Alignment.BottomCenter))
}
```

## `LiquidGlass`

| Parameter | Default | Meaning |
|---|---|---|
| `style` | `Regular` | Material, see below |
| `cornerRadius` | `28.dp` | Use `LiquidGlassDefaults.Capsule` for capsules and circles |
| `interactive` | `false` | Grow and glow under the finger |
| `onClick` | `null` | Makes the surface a button |
| `contentAlignment` | `Center` | Placement of the content |

## `LiquidGlassStyle`

| Property | Regular | Effect |
|---|---|---|
| `blurRadius` | 6 dp | Frosting; 0 is clear |
| `refractionWidth` | 24 dp | Bevel width |
| `refractionStrength` | 36 dp | How far light bends |
| `refractiveIndex` | 1.5 | 1 disables bending |
| `dispersion` | 0.06 | Colour fringe |
| `tint` | white 12% | Colour and amount |
| `saturation` / `brightness` | 1.35 / 0.02 | Backdrop grading |
| `rimIntensity` / `rimWidth` / `lightAngle` | 0.55 / 1.4 dp / -120° | Edge light |
| `cornerSmoothness` | 2.6 | 2 circular, higher squarer (ignored for capsules) |
| `shadowRadius` / `shadowColor` | 18 dp / black 18% | Depth |
| `contentColor` | white | Suggested foreground, used by the navigation bar |

```kotlin
val frosted = LiquidGlassStyle.Regular.copy(blurRadius = 16.dp)
```

## Controls

```kotlin
LiquidGlassButton(glass, onClick = ::save) { BasicText("Save") }
LiquidGlassSwitch(glass, checked, onCheckedChange = { checked = it })
LiquidGlassSlider(glass, value, onValueChange = { value = it }, valueRange = 0f..100f)
LiquidGlassNavigationBar(
    state = glass,
    items = listOf(LiquidGlassNavigationItem("Home") { tint -> HomeIcon(tint) }),
    selectedIndex = selected,
    onSelect = { selected = it },
)
```

## Engines

```kotlin
val glass = rememberLiquidGlassState(LiquidGlassEngine.OpenGl) // test the legacy path anywhere
```

| Engine | Behaviour |
|---|---|
| `Auto` | Haze on API 33+, OpenGL below |
| `Haze` | As `Auto`; falls back to OpenGL below API 33 |
| `OpenGl` | Own capture, blur and lens on any API |
| `Tint` | No sampling; use for a "reduce transparency" setting or very weak devices |

If OpenGL setup or capture fails, the surface switches to the tint appearance and logs under the
`LiquidGlass` tag.

## Resolution and performance

- The visible backdrop is never rescaled; only pixels seen *through* glass are processed.
- The lens always renders at native resolution.
- The OpenGL blur samples at full resolution up to a Gaussian sigma of 16 px. Wider blurs are
  computed at 1/2 or 1/4 resolution, where the lost detail is already removed by the blur.
- Below Android 13 the screen goes idle when nothing changes. Press animations reuse the cached
  blur and do not recapture.
- Cost grows with pane area. While content scrolls, every OpenGL pane copies its backdrop each
  frame. Profile on your lowest target device and switch to `Tint` there if needed.
- No frame-rate figures are published: none have been measured on physical devices yet.

## Troubleshooting

| Symptom | Cause |
|---|---|
| Flat translucent panel | `Tint` engine, or an OpenGL failure (check logcat) |
| Black or empty glass | Source is missing an opaque background, or is a `SurfaceView` |
| Nothing behind the glass changes | The glass uses a different `state` from the source |
| 401 during sync | Token missing `read:packages` |
