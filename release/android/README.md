# android/ — the icon package

| path | what it is | API |
|---|---|---|
| `res/drawable/ic_launcher_foreground.xml` | the mark, 108 dp viewport, ink 66 dp, intrinsic 108 dp | 21+ |
| `res/drawable/ic_launcher_background.xml` | ground, `@color/gtc_icon_ground` (overridable) | 21+ |
| `res/drawable/ic_launcher_monochrome.xml` | themed layer, alpha-only, level preserved | 33+ |
| `res/drawable/ic_notification.xml` | 24 dp, alpha-only, system-tinted | 21+ |
| `res/mipmap-anydpi-v26/ic_launcher{,_round}.xml` | adaptive icon | 26+ |
| `res/mipmap-anydpi-v33/ic_launcher{,_round}.xml` | adaptive icon + monochrome layer | 33+ |
| `res/mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher{,_round}.png` | legacy bitmaps, 48 dp | ≤25 |
| `res/values/{colors,dimens,themes}.xml` | resources the vectors reference | 21+ |
| `res/values-night/themes.xml` | night ground | 29+ |

Both `mipmap-anydpi-v26` and `mipmap-anydpi-v33` are shipped on purpose: a device reads the
highest `-vNN` it satisfies, so a 26–32 device gets the icon without the `<monochrome>` child
(it ignores unknown children only from v33), and a 33+ device gets the themed layer.

`play-store-*.png` are marketing assets, not launcher assets.

**The monochrome layer keeps the level.** The liquid is a solid fill whose top edge is the
waterline; the ring and bar are drawn over it in the same white. What survives a single-colour
tint is the silhouette's own horizon — see `tools/engine/android7.py:monochrome()`.
