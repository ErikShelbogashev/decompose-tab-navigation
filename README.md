# Decompose tab navigation

Generic tab navigation for Compose Multiplatform (Desktop) built on [Decompose](https://github.com/arkivanov/Decompose) `children(...)` API.

Write-up (in Russian): [Decompose: покоряем Generic-навигацию на примере навигации по вкладкам](https://habr.com/ru/articles/872164/)

![demo.gif](docs/demo.gif)

## Features

- Select a tab: the selected slot is `RESUMED`, the rest are `CREATED` (paused).
- Reorder tabs by dragging; the selection stays on the same tab.
- Close tabs; closed slots are destroyed and their resources released.
- Any `@Serializable` configuration type, including sealed hierarchies, so one container can host different slot types.
- Custom tab look, custom slot look and custom layout of the tab row and content.
- Navigation and slot state survive an app restart (saved to `saved_state.dat` on window close).

## Layout

| Path | What |
| --- | --- |
| `lib/component/ContainerComponent.kt` | `ContainerComponent` interface, `DefaultContainerComponent` and the navigation state |
| `lib/tab/ContainerContent.kt` | Composable that wires the container to a tab row and your layout |
| `lib/tab/TabDraggableRow.kt` | Draggable `LazyRow` used for the tab bar |
| `app/` | Demo: `Config`, a counter `DefaultSlotComponent`, tab and slot UI, `main` |

## Usage

```kotlin
val containerComponent = runOnUiThread {
    DefaultContainerComponent(
        componentContext = DefaultComponentContext(lifecycle, stateKeeper),
        configurations = listOf(Config("readme.txt"), Config("build.gradle.kts")),
        serializer = Config.serializer(),
        slotFactory = { componentContext, config -> DefaultSlotComponent(componentContext, config.filename) },
    )
}

ContainerContent(
    navigationComponent = containerComponent,
    tabContent = { index, slot, modifier, isSelected, isDragging, onClose -> /* tab UI */ },
    containerContent = { innerTabs, selectedSlot -> /* layout: innerTabs(...) + selected slot */ },
)
```

Configurations must be unique by `equals`: Decompose uses them as keys of child components.

## Run

```
./gradlew :composeApp:run
./gradlew :composeApp:desktopTest
```

Versions: Kotlin 2.1.0, Compose Multiplatform 1.7.0, Decompose 3.2.2, Essenty 2.4.0.
