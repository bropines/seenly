# motion

Small motion pieces for Compose Multiplatform (Android and desktop JVM), made for Seenly and kept
free of it: no Material, no app code, so another app can take the module as it is. Colours,
icons and springs come from the app; to move the way a Material 3 Expressive app does, pass its
`MaterialTheme.motionScheme` springs (`fastSpatialSpec()`, `defaultSpatialSpec()`,
`fastEffectsSpec()`) where a piece takes a spec.

| Piece | What it does |
|---|---|
| `rememberFlash` + `PopSwap` | A "done" moment for a button: an icon pops into a tick, with a haptic tap, and back. |
| `rememberScrambledText` | New text settles out of a shuffle of its own letters, left to right. Feed it to any `Text`. |
| `DustSwipeToDelete` | Pull a row left past a threshold: it crumbles to dust that blows away, then `onDelete`. |
| `rememberLoupeAppearance` + `loupeCenter` + `drawLoupe` | A round magnifier above the finger, for precise dragging. |
| `LockOnBrackets` | Corner brackets that snap on to a target with a ping, glide after it and fade when it goes. |
| `ScanSweep` | A band of light running down an area while it is being read. |
| `drawWashIn` | A result washing in from the top over what it replaces, with a soft edge and a glint. |

```kotlin
// A copy button
val copy = rememberFlash()
IconButton(onClick = { clipboard.set(text); copy.flash() }) {
    PopSwap(copy.on, pop = MaterialTheme.motionScheme.fastSpatialSpec(),
        idle = { Icon(Icons.Rounded.ContentCopy, "Copy") },
        done = { Icon(Icons.Rounded.Check, "Copy") })
}

// A translation arriving
Text(rememberScrambledText(translation))

// A list row
DustSwipeToDelete(onDelete = { remove(item) }, background = { swipe -> BinOnRed(swipe.armed) }) {
    Row(item)
}
```

Seenly uses every piece: the copy buttons, the text translator, the history list, the frame editor's
loupe, the camera's code brackets, the viewer's scan band and the translation washing over a page.
Frames of each, caught half way, come out of `app/shared`'s `MotionShotsTest` into
`app/shared/build/viewer-shots/motion-*.png`.

To use it elsewhere, copy the `motion` directory into the other build and `include(":motion")`;
it needs only the Compose runtime, foundation and UI libraries.
