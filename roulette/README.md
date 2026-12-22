# TIEXS Roulette AI (module)

A separate Android app module inside the Fish Hunter repository. It provides a draggable floating bubble, manual live-result entry, locally saved history, and simple frequency summaries.

## Build
Run `gradle :roulette:assembleDebug` from the repository root. APK: `roulette/build/outputs/apk/debug/roulette-debug.apk`.

## Notes
- Overlay permission is required for the floating bubble.
- Results are entered manually; this version does not read the dealer screen.
- Roulette spins are random. Frequency summaries describe past entries and do not predict or guarantee future outcomes.
