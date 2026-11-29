# Rhythm Clicker

Android test tool. It watches a screen region for a visual pulse, fits the beat
grid (period **T** and phase **φ**) from the first few flashes, and keeps tapping
a chosen point on the beat after the pulse fades out.

**Download:** [latest APK](../../releases/download/latest/rhythm-clicker.apk) (built by GitHub Actions on every push to `main`).

## Setup on the phone
1. Install the APK (allow installs from your browser if asked).
2. Open Rhythm Clicker → **1 · Allow display over other apps**.
3. **2 · Enable accessibility service** → Rhythm Clicker → on.
   If Android says it's a *restricted setting*: Settings → Apps → Rhythm Clicker → ⋮ → *Allow restricted settings*, then retry.
4. **3 · Start** → choose **Entire screen**.
5. In your app: drag the magenta box over the pulse and the cyan crosshair over the tap area, then press **Arm** and start the rhythm.

The status panel shows the state (Listening → LOCKED → FREE-RUNNING), BPM, residual σ and predicted drift.
Use **±10 / ±1 ms** to compensate for the fixed capture and input latency.
**Refine** controls whether on-grid flashes keep updating the fit while the pulse is visible. Turn it off if your app flashes hit feedback inside the box.

## How it works
| Module | Role |
|---|---|
| `beat/OnsetDetector` | k-σ colour-distance change detector with an adaptive EMA baseline and hysteresis |
| `beat/BeatFitter` | OLS fit of `o_i = φ + n_i·T` with latent integer labels, median init, and outlier rejection |
| `beat/BeatTracker` | State machine plus half-frame bias correction; gives the next tap time |
| `tap/TapScheduler` | Coarse sleep plus a final ~2 ms spin, giving sub-ms tap release |
| `tap/TapAccessibilityService` | `dispatchGesture` tap injection |
| `RhythmService` | MediaProjection capture at ½ resolution, overlay UI |

`tools/beat_proto.py` is the numpy reference prototype (seeded Monte Carlo). On 200 seeds it measured |ΔT| < 1 ms at 60–174 BPM and a phase s.d. of about 3–4 ms at 60 Hz capture.

Limitations: portrait orientation fixed while armed; assumes a steady (isochronous) beat.
