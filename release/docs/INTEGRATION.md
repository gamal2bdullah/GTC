# Integration — how the app consumes this

The system is not a folder of pictures; it is four artefacts an app imports.

## 1 · Tokens

```swift
// iOS
import GTC
Text("42,500 L").font(.system(size: GTC.Text.t3)).foregroundStyle(GTC.Colour.brandWhite)
```

```kotlin
// Android
import com.gtc.tokens.GTCTokens
Text("42,500 L".uppercase(), fontSize = GTCTokens.textT3.sp,
     color = GTCTokens.brandWhite)
```

```css
/* web */
.level { color: var(--gtc-brand-mint); transition: fill var(--gtc-motion-pour) ...; }
```

One canonical `tokens.json` produces all seven dialects in one run, so a colour changed for the
app changes in the deck, the Android resources and the print master in the same build.

## 2 · The icon package

`android/res/` is copied into an app's `res/` verbatim. The ground is a `@color`, so a themed
build overrides it without editing a vector.

## 3 · The gauge itself

The mark's level is not decoration; it is `chord(fraction)`:

```python
from engine.mark3 import chord, RI      # shipped in tools/engine/mark3.py
x = chord(volume_fraction_percent)      # the half-chord at that fill level
```

An app that draws a tank, a gauge or a progress arc should use `chord()`, not a linear
interpolation, or its picture will disagree with its number by up to 5.77 pp.

## 4 · Documents

The deck and the handbook are generated, so a token change regenerates them. They are never
edited by hand; if a slide is wrong, the generator is wrong.

## What this does not include

The application code itself. This is a brand system, not a product: it ships the tokens, the
assets, the geometry and the documents — and the tools that produce them — but not a screen.
That boundary is deliberate, and it is what keeps the system honest: every claim here is about
the system, not about an app that was never built.
