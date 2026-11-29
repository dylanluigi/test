"""Reference prototype of the on-device beat estimator (ported 1:1 to Kotlin).

Model
-----
Visual pulses occur at t_n = phi + n*T (n = 0,1,2,...). The screen is sampled
at frame times f_j (~60 Hz, jittered). We observe the mean RGB colour of a
region c_j in R^3 and detect onsets as the first frame whose colour deviates
from an adaptive baseline by more than k*sigma (polarity/colour agnostic).

Estimation: given onsets o_i with integer beat labels n_i, fit by OLS
    min_{phi,T} sum_i (o_i - phi - n_i T)^2
    T   = S_nt / S_nn,  phi = o_bar - T n_bar
Var[phi + k T] = s^2 (1/N + (k - n_bar)^2 / S_nn)   (prediction variance)
Labels come from rounding (o_i - o_0)/T with T refined iteratively.
"""
import numpy as np


class OnsetDetector:
    """Streaming change detector on mean-colour vectors.

    State: baseline b in R^3 (EMA while idle), noise scale s (EMA of ||c-b||).
    Onset when d = ||c - b||_2 > max(k*s, d_min) while idle; release when
    d < release_frac * peak. Refractory period suppresses double triggers.
    """

    def __init__(self, k=6.0, d_min=6.0, alpha_b=0.05, alpha_s=0.05,
                 release_frac=0.5, refractory_s=0.08):
        self.k, self.d_min = k, d_min
        self.alpha_b, self.alpha_s = alpha_b, alpha_s
        self.release_frac, self.refractory_s = release_frac, refractory_s
        self.b = None          # (3,)
        self.s = 1.0
        self.active = False
        self.peak = 0.0
        self.last_onset = -np.inf
        self.t0 = None
        self.warmup_s = 0.3    # learn baseline/noise before detecting

    def update(self, t: float, c: np.ndarray):
        """c: (3,) mean RGB in [0,255]. Returns onset time or None."""
        if self.b is None:
            self.b, self.t0 = c.astype(float).copy(), t
            return None
        d = float(np.linalg.norm(c - self.b))
        if t - self.t0 < self.warmup_s:
            self.b += 0.2 * (c - self.b)
            self.s += 0.2 * (d - self.s)
            return None
        if not self.active:
            thr = max(self.k * self.s, self.d_min)
            if d > thr and (t - self.last_onset) > self.refractory_s:
                self.active, self.peak, self.last_onset = True, d, t
                return t
            # idle: adapt baseline and noise scale
            self.b += self.alpha_b * (c - self.b)
            self.s += self.alpha_s * (d - self.s)
            self.s = max(self.s, 0.5)
        else:
            self.peak = max(self.peak, d)
            if d < self.release_frac * self.peak:
                self.active = False
        return None


def fit_beat(onsets: np.ndarray, iters: int = 3, outlier_frac: float = 0.25):
    """onsets: (N,) seconds. Returns (phi, T, resid_std, labels (N,), mask (N,))."""
    o = np.asarray(onsets, float)                       # (N,)
    T = float(np.median(np.diff(o)))                    # robust init
    mask = np.ones_like(o, bool)                        # (N,)
    for _ in range(iters):
        if mask.sum() < 3:
            return None
        ref = o[mask][0]                                # anchor on first inlier
        n = np.round((o - ref) / T)                     # (N,) integer labels
        nm, om = n[mask], o[mask]                       # (M,)
        n_bar, o_bar = nm.mean(), om.mean()
        S_nn = np.sum((nm - n_bar) ** 2)
        T = float(np.sum((nm - n_bar) * (om - o_bar)) / S_nn)
        phi = float(o_bar - T * n_bar)
        r = o - (phi + n * T)                           # (N,)
        mask = np.abs(r) < outlier_frac * T
    s = float(np.std(r[mask], ddof=2)) if mask.sum() > 2 else np.nan
    return phi, T, s, n, mask


def simulate(seed: int, bpm=120.0, fps=60.0, n_visible=8, dur=12.0,
             noise=2.0, fade=0.75, frame_jitter=0.002):
    rng = np.random.default_rng(seed)
    T = 60.0 / bpm
    phi = rng.uniform(0.3, 0.3 + T)
    f = np.arange(0, dur, 1 / fps) + rng.normal(0, frame_jitter, int(dur * fps))  # (F,)
    f = np.sort(f)
    beats = phi + T * np.arange(n_visible)              # (B,)
    amp = 120.0 * fade ** np.arange(n_visible)          # (B,) fading amplitude
    flash_len = 0.1
    base = np.array([30.0, 30.0, 40.0])                 # (3,)
    col = np.array([1.0, 0.9, 0.2])                     # (3,) flash colour dir
    on = (f[:, None] >= beats[None]) & (f[:, None] < beats[None] + flash_len)   # (F,B)
    lvl = on.astype(float) @ amp                        # (F,)
    c = base[None] + lvl[:, None] * col[None] + rng.normal(0, noise, (f.size, 3))  # (F,3)
    return f, c, phi, T


def run(seed, **kw):
    f, c, phi, T = simulate(seed, **kw)
    det = OnsetDetector()
    onsets = [t for t, ci in zip(f, c) if (t_ := det.update(t, ci)) is not None]
    out = fit_beat(np.array(onsets))
    if out is None:
        return len(onsets), np.nan, np.nan, np.nan, np.nan
    phi_h, T_h, s, n, mask = out
    # align phi_h to the true phi index (both refer to the first detected beat)
    k0 = np.round((phi_h - phi) / T)
    phase_err = (phi_h - (phi + k0 * T))
    drift_30 = (phi_h + 30 * T_h) - (phi + (k0 + 30) * T)  # error 30 beats later
    return len(onsets), T_h - T, phase_err, drift_30, s


if __name__ == "__main__":
    for bpm in (60, 100, 128, 174):
        res = np.array([run(seed, bpm=bpm) for seed in range(200)])  # (200,5)
        fail = np.isnan(res[:,1]).sum(); res = res[~np.isnan(res[:,1])]
        print(f"bpm={bpm:3d} onsets={res[:,0].mean():.1f}  "
              f"|dT|={1e3*np.abs(res[:,1]).mean():.2f}ms  "
              f"phase bias={1e3*res[:,2].mean():.1f}ms sd={1e3*res[:,2].std():.1f}ms  "
              f"err@+30 beats sd={1e3*res[:,3].std():.1f}ms fails={fail}")
