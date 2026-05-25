# MetroNavLab

A personal exploration of [Metro DI](https://github.com/ZacSweers/metro) (a Hilt alternative) and [Jetpack Navigation 3](https://developer.android.com/jetpack/androidx/releases/navigation3) — testing how these frameworks compose in a real-world Android app.

The architecture mirrors the patterns I apply professionally on the [Day One](https://dayoneapp.com/) and [Tumblr](https://www.tumblr.com/) Android apps:

- Single-Activity, no Fragments, Kotlin only
- Per-feature Gradle modules split into `:api` (public types) + `:impl` (implementation)
- MVI ViewModels with pure reducers and effect-driven side effects
- Adaptive UI for phone and tablet form factors (NavigationBar / NavigationRail, list-detail two-pane)
- Jetpack Compose throughout

Built around a Pokédex powered by the public [PokéAPI](https://pokeapi.co/).
