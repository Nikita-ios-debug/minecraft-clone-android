import math, random, struct, wave, os

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(BASE, "app/src/main/res/raw")
RATE = 22050


# ---------- helpers ----------

def write_wav(name, samples):
    data = b"".join(struct.pack("<h", max(-32767, min(32767, int(s * 32767)))) for s in samples)
    with wave.open(os.path.join(RAW, name + ".wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data)


def norm(x, peak=0.85):
    m = max(1e-9, max(abs(v) for v in x))
    return [v * peak / m for v in x]


def fade(x, fin=0.002, fout=0.015):
    n = len(x)
    a = max(1, int(fin * RATE))
    b = max(1, int(fout * RATE))
    for i in range(min(a, n)):
        x[i] *= i / a
    for i in range(min(b, n)):
        x[n - 1 - i] *= i / b
    return x


def noise(n, seed):
    r = random.Random(seed)
    return [r.random() * 2 - 1 for _ in range(n)]


class Biquad:
    """RBJ biquad: lowpass, highpass or bandpass."""

    def __init__(self, kind, freq, q=0.7):
        w = 2 * math.pi * freq / RATE
        alpha = math.sin(w) / (2 * q)
        cw = math.cos(w)
        if kind == "lp":
            b0 = (1 - cw) / 2; b1 = 1 - cw; b2 = b0
        elif kind == "hp":
            b0 = (1 + cw) / 2; b1 = -(1 + cw); b2 = b0
        else:  # bp
            b0 = alpha; b1 = 0; b2 = -alpha
        a0 = 1 + alpha
        self.b0 = b0 / a0; self.b1 = b1 / a0; self.b2 = b2 / a0
        self.a1 = -2 * cw / a0; self.a2 = (1 - alpha) / a0
        self.x1 = self.x2 = self.y1 = self.y2 = 0.0

    def __call__(self, x):
        out = []
        for v in x:
            y = (self.b0 * v + self.b1 * self.x1 + self.b2 * self.x2
                 - self.a1 * self.y1 - self.a2 * self.y2)
            self.x2, self.x1 = self.x1, v
            self.y2, self.y1 = self.y1, y
            out.append(y)
        return out


def lowpass(x, freq, q=0.7):
    return Biquad("lp", freq, q)(x)


def highpass(x, freq, q=0.7):
    return Biquad("hp", freq, q)(x)


def bandpass(x, freq, q=0.9):
    return Biquad("bp", freq, q)(x)


def mix(*parts):
    n = max(len(p) for p in parts)
    out = [0.0] * n
    for p in parts:
        for i, v in enumerate(p):
            out[i] += v
    return out


def delay(x, seconds):
    return [0.0] * int(seconds * RATE) + x


def gain(x, g):
    return [v * g for v in x]


def env_exp(n, decay, attack=0.002):
    a = max(1, int(attack * RATE))
    out = []
    for i in range(n):
        e = math.exp(-decay * i / RATE)
        if i < a:
            e *= i / a
        out.append(e)
    return out


def apply_env(x, env):
    return [x[i] * env[i] for i in range(min(len(x), len(env)))]


def reverb(x, mixv=0.2, tail=0.25):
    """Small Schroeder room: 4 combs and 1 allpass."""
    n = len(x) + int(tail * RATE)
    out = list(x) + [0.0] * (n - len(x))
    wet = [0.0] * n
    for ms, g in ((31.0, 0.72), (37.0, 0.68), (41.0, 0.64), (43.0, 0.60)):
        d = int(ms * RATE / 1000)
        buf = [0.0] * d
        idx = 0
        for i in range(n):
            v = buf[idx]
            buf[idx] = (out[i] if i < len(x) else 0.0) + v * g
            wet[i] += v
            idx = (idx + 1) % d
    wet = gain(wet, 0.25)
    # one allpass
    d = int(5.0 * RATE / 1000)
    buf = [0.0] * d
    idx = 0
    g = 0.5
    ap = []
    for i in range(n):
        buffered = buf[idx]
        v = wet[i] + buffered * g
        buf[idx] = v
        ap.append(-v * g + buffered)
        idx = (idx + 1) % d
    res = [out[i] + ap[i] * mixv for i in range(n)]
    return fade(res, 0.0, 0.02)


# ---------- blocks ----------

def gravel_burst(dur, seed, f_lo, f_hi, decay, grains=0.0):
    """Short filtered-noise impact with a band at the start."""
    n = int(dur * RATE)
    x = noise(n, seed)
    band = bandpass(x, (f_lo + f_hi) / 2, 0.8)
    hi = highpass(x, f_lo)
    lo = lowpass(hi, f_hi)
    body = [band[i] * 1.0 + lo[i] * 0.6 for i in range(n)]
    body = apply_env(body, env_exp(n, decay))
    if grains > 0:
        r = random.Random(seed * 3 + 1)
        for _ in range(int(grains * dur * 100)):
            p = r.randint(0, n - 60)
            for k in range(60):
                body[p + k] += (r.random() * 2 - 1) * 0.08 * math.exp(-k / 12.0)
    return body


def tone_burst(dur, f0, f1, decay, seed=0):
    n = int(dur * RATE)
    return apply_env(
        [math.sin(2 * math.pi * (f0 + (f1 - f0) * i / n) * i / RATE) for i in range(n)],
        env_exp(n, decay))


def saw_voice(dur, f_start, f_end, vibrato_hz=0.0, vibrato_amt=0.0, seed=0,
              breath=0.08, formants=((700, 1.0, 1.5),)):
    """Animal/call voice: band-limited saw through formant filters."""
    n = int(dur * RATE)
    r = random.Random(seed)
    out = []
    phase = 0.0
    nz = noise(n, seed + 5)
    for i in range(n):
        t = i / RATE
        u = i / n
        f = f_start + (f_end - f_start) * u
        if vibrato_amt:
            f *= 1.0 + vibrato_amt * math.sin(2 * math.pi * vibrato_hz * t)
        phase += 2 * math.pi * f / RATE
        s = 0.0
        k = 1
        while k * f < 4000 and k <= 12:
            s += math.sin(phase * k) / k
            k += 1
        s = s * 0.5 + nz[i] * breath
        out.append(s)
    layers = []
    for freq, g, q in formants:
        layers.append(gain(bandpass(out, freq, q), g))
    return sum_layers(layers, n)


def sum_layers(layers, n):
    out = [0.0] * n
    for l in layers:
        for i in range(min(n, len(l))):
            out[i] += l[i]
    return out


# ---------- block sounds ----------

def dig_stone():
    return reverb(norm(gravel_burst(0.22, 1, 400, 3200, 26, grains=1.2), 0.8), 0.12)


def dig_wood():
    n = int(0.2 * RATE)
    knock = mix(
        tone_burst(0.2, 190, 150, 34),
        gain(tone_burst(0.2, 430, 380, 48), 0.5),
        gain(gravel_burst(0.2, 2, 600, 2600, 40), 0.5),
    )
    return reverb(norm(knock, 0.8), 0.1)


def dig_grass():
    x = gravel_burst(0.24, 3, 1200, 6500, 22, grains=2.5)
    # soft rustle: slow amplitude wobble
    r = random.Random(31)
    for i in range(len(x)):
        x[i] *= 0.55 + 0.45 * math.sin(i / RATE * 70 + r.random() * 0.1)
    return reverb(norm(x, 0.75), 0.08)


def dig_sand():
    x = gravel_burst(0.28, 4, 700, 4500, 17, grains=1.0)
    return reverb(norm(x, 0.75), 0.06)


def dig_glass():
    n = int(0.3 * RATE)
    crack = gravel_burst(0.3, 5, 2500, 9000, 34, grains=3)
    ring = mix(
        tone_burst(0.3, 2650, 2600, 30),
        gain(tone_burst(0.3, 3920, 3900, 42), 0.6),
        gain(tone_burst(0.3, 5300, 5200, 55), 0.4),
    )
    return reverb(norm(mix(gain(crack, 0.9), gain(ring, 0.35)), 0.8), 0.15)


def place():
    n = int(0.16 * RATE)
    thud = mix(
        tone_burst(0.16, 120, 82, 38),
        gain(tone_burst(0.16, 240, 200, 55), 0.35),
        gain(gravel_burst(0.16, 6, 300, 1500, 70), 0.5),
    )
    return reverb(norm(thud, 0.75), 0.08)


def hit():
    x = mix(tone_burst(0.1, 150, 110, 70),
            gain(gravel_burst(0.1, 7, 500, 2400, 85), 0.7))
    return norm(x, 0.6)


def jump():
    n = int(0.15 * RATE)
    x = noise(n, 8)
    # falling band: cloth-like whoosh
    out = []
    f_cut = 1800.0
    lp1 = lp2 = 0.0
    for i in range(n):
        u = i / n
        cutoff = 1600 - 900 * u
        a = 1 - math.exp(-2 * math.pi * cutoff / RATE)
        lp1 += a * (x[i] - lp1)
        lp2 += a * (lp1 - lp2)
        out.append(lp2 * math.sin(math.pi * u) ** 0.8)
    return norm(out, 0.5)


def step_stone():
    x = gravel_burst(0.11, 9, 500, 2800, 55, grains=0.4)
    return norm(x, 0.55)


def step_wood():
    x = mix(tone_burst(0.1, 175, 150, 60), gain(gravel_burst(0.1, 10, 500, 2200, 70), 0.5))
    return norm(x, 0.55)


def step_grass():
    x = gravel_burst(0.13, 11, 1100, 5500, 42, grains=1.5)
    return norm(x, 0.5)


def step_sand():
    x = gravel_burst(0.14, 12, 700, 4200, 32, grains=0.7)
    return norm(x, 0.5)


def step_snow():
    x = gravel_burst(0.15, 13, 900, 5200, 26, grains=0.5)
    # crunch: dense soft crackle
    r = random.Random(131)
    for i in range(len(x)):
        x[i] *= 0.7 + 0.3 * r.random()
    return norm(x, 0.5)


def splash():
    n = int(0.5 * RATE)
    base = noise(n, 14)
    out = []
    lp1 = lp2 = 0.0
    for i in range(n):
        u = i / n
        cutoff = 4200 - 3200 * u
        a = 1 - math.exp(-2 * math.pi * cutoff / RATE)
        lp1 += a * (base[i] - lp1)
        lp2 += a * (lp1 - lp2)
        out.append(lp2 * (1 - u) ** 1.4)
    # bubbles
    r = random.Random(141)
    for _ in range(10):
        p = r.randint(0, n - int(0.05 * RATE))
        f = r.uniform(500, 1400)
        for k in range(int(0.05 * RATE)):
            tt = k / RATE
            out[p + k] += (math.sin(2 * math.pi * (f * (1 + 0.6 * tt / 0.05)) * tt)
                           * math.exp(-55 * tt) * 0.35)
    return reverb(norm(out, 0.8), 0.12)


def craft():
    n = int(0.3 * RATE)
    a = mix(tone_burst(0.12, 520, 480, 55), gain(gravel_burst(0.12, 15, 900, 3500, 70), 0.7))
    b = mix(tone_burst(0.12, 430, 400, 50), gain(gravel_burst(0.12, 16, 800, 3200, 65), 0.6))
    x = mix(a, delay(gain(b, 0.8), 0.12))
    return reverb(norm(x, 0.7), 0.12)


def click():
    x = gravel_burst(0.045, 17, 1200, 5000, 130, grains=0.5)
    return norm(x, 0.5)


# ---------- ambience ----------

def birds():
    total = int(RATE * 4.0)
    out = noise(total, 3)
    out = gain(lowpass(out, 900), 0.03)
    r = random.Random(33)
    for _ in range(9):
        start = r.randint(0, total - int(0.3 * RATE))
        f0 = r.uniform(2000, 3800)
        length = r.randint(int(0.06 * RATE), int(0.16 * RATE))
        for k in range(length):
            u = k / length
            tt = k / RATE
            f = f0 * (1.0 + 0.35 * math.sin(2 * math.pi * 11 * tt) + 0.15 * u)
            env = math.sin(math.pi * u) ** 2
            s = (math.sin(2 * math.pi * f * tt)
                 + 0.35 * math.sin(2 * math.pi * f * 2 * tt)
                 + 0.15 * math.sin(2 * math.pi * f * 3 * tt))
            out[start + k] += s * env * 0.09
    return norm(reverb(out, 0.1), 0.6)


def crickets():
    total = int(RATE * 4.0)
    out = gain(bandpass(noise(total, 5), 4200, 2.0), 0.02)
    r = random.Random(55)
    for start in range(0, total - int(0.05 * RATE), int(0.11 * RATE)):
        length = int(0.05 * RATE)
        f = 4300 + r.uniform(-120, 120)
        g = r.uniform(0.06, 0.16)
        for k in range(length):
            u = k / length
            tt = k / RATE
            out[start + k] += math.sin(2 * math.pi * f * tt) * math.sin(math.pi * u) ** 2 * g
    return norm(out, 0.5)


def drip():
    n = int(RATE * 1.2)
    out = [0.0] * n
    for dly, g in ((0.0, 1.0), (0.27, 0.4), (0.5, 0.18)):
        start = int(dly * RATE)
        length = int(0.2 * RATE)
        for k in range(length):
            tt = k / RATE
            f = 1050 - 650 * tt / 0.2
            out[start + k] += (math.sin(2 * math.pi * f * tt)
                               + 0.3 * math.sin(2 * math.pi * f * 2.2 * tt)) \
                              * math.exp(-22 * tt) * g
    # cave noise bed
    bed = gain(lowpass(noise(n, 41), 300), 0.04)
    for i in range(n):
        out[i] += bed[i]
    return norm(reverb(out, 0.25, 0.4), 0.65)


def wind():
    n = int(RATE * 4.0)
    src = noise(n, 9)
    out = [0.0] * n
    lp1 = lp2 = 0.0
    poly = random.Random(91)
    gust = 0.0
    for i in range(n):
        t = i / RATE
        gust = gust * 0.9995 + (poly.random() - 0.5) * 0.02
        cutoff = 420 + 260 * math.sin(2 * math.pi * 0.13 * t) + 180 * gust
        cutoff = max(150, min(1200, cutoff))
        a = 1 - math.exp(-2 * math.pi * cutoff / RATE)
        lp1 += a * (src[i] - lp1)
        lp2 += a * (lp1 - lp2)
        out.append(0.0)
        out[i] = lp2 * (0.55 + 0.45 * math.sin(2 * math.pi * 0.11 * t))
    return norm(reverb(out, 0.1), 0.65)


def ambient_day():
    # Wind bed with a few soft birds.
    n = int(RATE * 4.0)
    bed = gain(lowpass(noise(n, 61), 500), 0.5)
    for i in range(n):
        bed[i] *= 0.6 + 0.4 * math.sin(2 * math.pi * 0.09 * i / RATE)
    b = birds()
    out = list(bed)
    for i in range(min(len(out), len(b))):
        out[i] += b[i] * 0.45
    return norm(fade(out, 0.05, 0.1), 0.55)


def ambient_night():
    n = int(RATE * 4.0)
    bed = gain(lowpass(noise(n, 71), 220), 0.35)
    c = crickets()
    out = [bed[i] * 0.5 for i in range(n)]
    for i in range(min(n, len(c))):
        out[i] += c[i] * 0.5
    return norm(fade(out, 0.05, 0.1), 0.5)


# ---------- mobs ----------

def mob_pig():
    n = int(RATE * 0.5)
    out = [0.0] * n
    r = random.Random(101)
    for start, dur, f0 in ((0.0, 0.18, 115), (0.2, 0.2, 100)):
        v = saw_voice(dur, f0, f0 * 0.75, breath=0.25, seed=r.randint(1, 99),
                      formants=((450, 1.0, 2.5), (1100, 0.5, 3.0)))
        v = apply_env(v, [math.sin(math.pi * i / len(v)) ** 0.8 for i in range(len(v))])
        s = int(start * RATE)
        for i in range(min(len(v), n - s)):
            out[s + i] += v[i]
    # snort noise
    sn = gain(bandpass(noise(int(0.08 * RATE), 102), 700, 1.2), 0.5)
    for i in range(len(sn)):
        if int(0.4 * RATE) + i < n:
            out[int(0.4 * RATE) + i] += sn[i] * math.exp(-30 * i / RATE)
    return norm(out, 0.7)


def mob_cow():
    v = saw_voice(1.1, 155, 105, vibrato_hz=5.5, vibrato_amt=0.025, breath=0.12,
                  seed=103, formants=((350, 1.0, 2.0), (750, 0.55, 3.0), (1300, 0.2, 3.0)))
    v = apply_env(v, [math.sin(math.pi * i / len(v)) ** 0.6 for i in range(len(v))])
    return norm(reverb(v, 0.08), 0.75)


def mob_sheep():
    v = saw_voice(0.65, 340, 300, vibrato_hz=13, vibrato_amt=0.09, breath=0.15,
                  seed=104, formants=((900, 1.0, 2.0), (1900, 0.5, 3.0)))
    v = apply_env(v, [math.sin(math.pi * i / len(v)) ** 0.5 for i in range(len(v))])
    return norm(v, 0.7)


def mob_chicken():
    n = int(RATE * 0.45)
    out = [0.0] * n
    for start, f0, f1, dur in ((0.0, 1100, 750, 0.09), (0.14, 950, 620, 0.1), (0.26, 1250, 820, 0.08)):
        v = saw_voice(dur, f0, f1, breath=0.2, seed=105,
                      formants=((1500, 1.0, 2.5), (2800, 0.5, 3.0)))
        v = apply_env(v, [math.sin(math.pi * i / len(v)) ** 0.7 for i in range(len(v))])
        s = int(start * RATE)
        for i in range(min(len(v), n - s)):
            out[s + i] += v[i]
    return norm(out, 0.65)


def mob_horse():
    v = saw_voice(0.9, 780, 280, vibrato_hz=9, vibrato_amt=0.12, breath=0.25,
                  seed=106, formants=((700, 1.0, 2.0), (1500, 0.6, 2.5), (2600, 0.25, 3.0)))
    env = [min(1.0, i / (0.03 * RATE)) * (1 - i / len(v)) ** 0.7 for i in range(len(v))]
    return norm(reverb(apply_env(v, env), 0.08), 0.7)


def mob_wolf():
    v = saw_voice(0.95, 340, 430, vibrato_hz=5, vibrato_amt=0.015, breath=0.06,
                  seed=107, formants=((500, 1.0, 2.0), (1100, 0.45, 3.0)))
    env = [min(1.0, i / (0.15 * RATE)) * min(1.0, (len(v) - i) / (0.35 * RATE))
           for i in range(len(v))]
    x = apply_env(v, env)
    # fall at the end of the howl
    n = len(x)
    for i in range(n):
        u = i / n
        if u > 0.6:
            x[i] *= 1.0 - 0.6 * (u - 0.6) / 0.4
    return norm(reverb(x, 0.15, 0.35), 0.65)


def mob_rabbit():
    v = saw_voice(0.16, 1200, 2200, breath=0.15, seed=108,
                  formants=((1800, 1.0, 2.5), (3200, 0.4, 3.0)))
    v = apply_env(v, [math.sin(math.pi * i / len(v)) ** 0.7 for i in range(len(v))])
    return norm(v, 0.55)


def mob_zombie():
    v = saw_voice(0.9, 115, 100, vibrato_hz=3.2, vibrato_amt=0.04, breath=0.3,
                  seed=109, formants=((320, 1.0, 2.5), (700, 0.4, 3.0)))
    v = apply_env(v, [math.sin(math.pi * i / len(v)) ** 1.3 for i in range(len(v))])
    return norm(reverb(v, 0.1), 0.7)


def player_hurt():
    v = saw_voice(0.24, 360, 220, breath=0.25, seed=110,
                  formants=((550, 1.0, 2.5), (1100, 0.5, 3.0)))
    v = apply_env(v, env_exp(len(v), 11))
    return norm(v, 0.7)


# ---------- music ----------

def soft_note(freq, dur, gainv, detune=0.002):
    n = int(dur * RATE)
    out = [0.0] * n
    for i in range(n):
        t = i / RATE
        env = min(1.0, t / 0.03) * math.exp(-1.6 * t)
        s = (math.sin(2 * math.pi * freq * t)
             + 0.35 * math.sin(2 * math.pi * freq * 2.001 * t)
             + 0.15 * math.sin(2 * math.pi * freq * 3.0 * t)
             + 0.3 * math.sin(2 * math.pi * freq * (1 + detune) * t))
        out[i] = s * env * gainv
    return out


def make_music(notes, length, gainv, pad_freqs):
    n = int(length * RATE)
    out = [0.0] * n
    # soft pad chord bed
    r = random.Random(201)
    for pf in pad_freqs:
        for i in range(n):
            t = i / RATE
            env = min(1.0, t / 1.2) * min(1.0, (length - t) / 1.2)
            out[i] += (math.sin(2 * math.pi * pf * t)
                       + 0.3 * math.sin(2 * math.pi * pf * 2 * t)
                       + 0.1 * math.sin(2 * math.pi * pf * 3 * t)) * 0.012 * env
    step = length / len(notes)
    for k, note in enumerate(notes):
        if note <= 0:
            continue
        v = soft_note(note, min(step * 2.2, length - k * step), gainv)
        s = int(k * step * RATE)
        for i in range(min(len(v), n - s)):
            out[s + i] += v[i]
    return fade(out, 0.1, 0.3)


def music_day():
    notes = [392, 0, 440, 523, 587, 0, 523, 440, 392, 349, 330, 0, 392, 440, 523, 587]
    return norm(reverb(make_music(notes, 14.0, 0.14, (196, 261.6, 329.6)), 0.2, 0.4), 0.8)


def music_night():
    notes = [262, 294, 0, 330, 262, 0, 220, 247, 262, 196, 0, 220, 247, 262, 0, 196]
    return norm(reverb(make_music(notes, 16.0, 0.12, (130.8, 196, 261.6)), 0.25, 0.5), 0.8)


# ---------- write all ----------

def main():
    sounds = {
        "dig_stone": dig_stone(), "dig_wood": dig_wood(), "dig_grass": dig_grass(),
        "dig_sand": dig_sand(), "dig_glass": dig_glass(),
        "place": place(), "hit": hit(), "jump": jump(),
        "step_stone": step_stone(), "step_wood": step_wood(), "step_grass": step_grass(),
        "step_sand": step_sand(), "step_snow": step_snow(),
        "splash": splash(), "craft": craft(), "click": click(),
        "ambient_birds": birds(), "ambient_crickets": crickets(),
        "ambient_drip": drip(), "ambient_wind": wind(),
        "ambient_day": ambient_day(), "ambient_night": ambient_night(),
        "mob_pig": mob_pig(), "mob_cow": mob_cow(), "mob_sheep": mob_sheep(),
        "mob_chicken": mob_chicken(), "mob_horse": mob_horse(),
        "mob_wolf": mob_wolf(), "mob_rabbit": mob_rabbit(),
        "mob_zombie": mob_zombie(), "player_hurt": player_hurt(),
        "music_day": music_day(), "music_night": music_night(),
    }
    for name, samples in sounds.items():
        write_wav(name, samples)
    print("sounds:", len(sounds))


if __name__ == "__main__":
    main()
