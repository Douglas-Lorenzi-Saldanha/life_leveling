"""Síntese dos efeitos sonoros do Life Leveling (originais).
Estilo: sinos FM e arpejos de JRPG + camadas digitais modernas de 'janela do Sistema'."""
import numpy as np, wave, subprocess, os, sys
from scipy.signal import butter, sosfilt, fftconvolve

SR = 44100
rng = np.random.default_rng(7)
OUT = sys.argv[1]


def t_(dur): return np.arange(int(dur * SR)) / SR
def note(n): return 440.0 * 2 ** ((n - 69) / 12)  # MIDI -> Hz


def adsr(n, a=0.003, d=0.1, s=0.0, r=0.2, sus_time=0.0):
    a_n, d_n, s_n, r_n = int(a * SR), int(d * SR), int(max(sus_time, 0) * SR), int(r * SR)
    e = np.concatenate([np.linspace(0, 1, max(a_n, 1)), np.linspace(1, s, max(d_n, 1)),
                        np.full(s_n, s), np.linspace(s, 0, max(r_n, 1))])
    return np.pad(e, (0, max(0, n - len(e))))[:n]


def bell(freq, dur=1.2, ratio=3.5, index=2.2, decay=3.0, vol=0.5):
    """Sino FM (estilo cristal / JRPG)."""
    t = t_(dur)
    env = np.exp(-decay * t) * np.minimum(1, t / 0.002)
    ienv = index * np.exp(-decay * 2.2 * t)
    mod = np.sin(2 * np.pi * freq * ratio * t) * ienv
    s = np.sin(2 * np.pi * freq * t + mod)
    s += 0.25 * np.sin(2 * np.pi * freq * 2.0 * t) * np.exp(-decay * 1.5 * t)
    return vol * s * env


def pluck(freq, dur=0.5, vol=0.4, bright=0.6):
    t = t_(dur)
    s = sum((bright ** k) * np.sin(2 * np.pi * freq * (k + 1) * t) / (k + 1) for k in range(6))
    return vol * s * np.exp(-7 * t) * np.minimum(1, t / 0.002)


def pad(freqs, dur, vol=0.18, attack=0.15, release=0.6):
    t = t_(dur)
    s = np.zeros_like(t)
    for f in freqs:
        for det in (-0.004, 0, 0.004):  # chorus
            s += np.sin(2 * np.pi * f * (1 + det) * t + rng.uniform(0, 6.28))
    s /= (3 * len(freqs))
    return vol * s * adsr(len(t), attack, 0.2, 0.8, release, dur - attack - 0.2 - release)


def noise_sweep(dur, f0, f1, vol=0.3, bw=0.5):
    """Whoosh: ruído filtrado com a frequência subindo ou descendo."""
    n = int(dur * SR)
    x = rng.standard_normal(n + 4000)
    out = np.zeros(n)
    blocks = 64
    edges = np.linspace(0, n, blocks + 1).astype(int)
    for i in range(blocks):
        fc = f0 * (f1 / f0) ** (i / blocks)
        lo, hi = max(40, fc * (1 - bw)), min(SR / 2 - 200, fc * (1 + bw))
        sos = butter(2, [lo, hi], btype='band', fs=SR, output='sos')
        a, b = edges[i], edges[i + 1]
        out[a:b] = sosfilt(sos, x[a:b + 4000])[:b - a]
    env = np.sin(np.linspace(0, np.pi, n)) ** 1.5
    return vol * out / (np.max(np.abs(out)) + 1e-9) * env


def sub_boom(dur=0.8, f0=90, f1=38, vol=0.7):
    t = t_(dur)
    f = f1 + (f0 - f1) * np.exp(-6 * t)
    return vol * np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-4.5 * t) * np.minimum(1, t / 0.004)


def lowpass(x, fc): return sosfilt(butter(2, fc, 'low', fs=SR, output='sos'), x)
def highpass(x, fc): return sosfilt(butter(2, fc, 'high', fs=SR, output='sos'), x)


def blip(freq, dur=0.04, vol=0.25):
    t = t_(dur)
    s = np.sign(np.sin(2 * np.pi * freq * t)) * 0.5 + np.sin(2 * np.pi * freq * 2 * t) * 0.3
    return vol * lowpass(s, 6000) * adsr(len(t), 0.001, dur * 0.6, 0, dur * 0.4)


def place(buf, sig, at):
    i = int(at * SR)
    need = i + len(sig)
    if need > len(buf):
        buf = np.pad(buf, (0, need - len(buf)))
    buf[i:i + len(sig)] += sig
    return buf


def reverb(x, size=1.6, mix=0.25, damp=5000):
    """Reverb estéreo por convolução com resposta de impulso sintética."""
    n = int(size * SR)
    t = np.arange(n) / SR
    irs = []
    for _ in range(2):
        ir = rng.standard_normal(n) * np.exp(-6.5 * t / size)
        ir = lowpass(ir, damp)
        k = int(0.012 * SR)
        ir[:k] *= np.linspace(0, 1, k)
        irs.append(ir / np.sqrt(np.sum(ir ** 2)))
    wet = np.stack([np.pad(fftconvolve(x, ir), (0, 1))[:len(x) + n] for ir in irs])
    dry = np.stack([np.pad(x, (0, n))] * 2)
    return dry * (1 - mix) + wet * mix * 1.8


def finish(name, st, gain_db=-1.0):
    if st.ndim == 1:
        st = np.stack([st, st])
    st = st - st.mean(axis=1, keepdims=True)
    mag = np.max(np.abs(st), axis=0)
    idx = np.where(mag > 4e-3 * mag.max())[0]
    st = st[:, :idx[-1] + int(0.02 * SR)]
    fade = int(0.015 * SR)
    st[:, -fade:] *= np.linspace(1, 0, fade)
    st = st / np.max(np.abs(st)) * (10 ** (gain_db / 20))
    st = np.tanh(st * 1.05) / np.tanh(1.05)  # saturação suave, sem estourar
    data = (st.T * 32767).astype('<i2')
    os.makedirs('/home/claude/sfx/preview', exist_ok=True)
    wav = f'/home/claude/sfx/preview/{name}.wav'
    with wave.open(wav, 'wb') as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(data.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '6',
                    os.path.join(OUT, name + '.ogg')], check=True)
    print(name, round(st.shape[1] / SR, 2), 's')


# ------------------------------------------------------------------ click
# Toque de vidro curto e suave (navegar, botões)
x = bell(note(96), 0.12, ratio=2.0, index=0.8, decay=40, vol=0.5)
x += 0.15 * highpass(rng.standard_normal(len(x)), 6000) * np.exp(-200 * t_(len(x) / SR))
finish('sfx_click', reverb(x, 0.4, 0.12), gain_db=-9)

# ------------------------------------------------------------------ check
# Marcar: dois sinos de cristal subindo (quinta justa), recompensa curta
x = np.zeros(1)
x = place(x, bell(note(88), 0.7, decay=6, vol=0.55), 0)        # E6
x = place(x, bell(note(95), 0.9, decay=5, vol=0.6), 0.075)     # B6
x = place(x, 0.12 * pluck(note(100), 0.4), 0.075)              # E7 brilho
finish('sfx_check', reverb(x, 1.0, 0.22), gain_db=-4)

# ---------------------------------------------------------------- uncheck
# Desmarcar: dois tons suaves descendo, abafados
x = np.zeros(1)
x = place(x, bell(note(83), 0.4, ratio=2.0, index=1.0, decay=9, vol=0.5), 0)
x = place(x, bell(note(76), 0.5, ratio=2.0, index=0.8, decay=8, vol=0.5), 0.07)
finish('sfx_uncheck', reverb(lowpass(x, 3500), 0.7, 0.15), gain_db=-7)

# --------------------------------------------------------------- complete
# Quest concluída: whoosh de janela do Sistema + cascata de cristal (Cmaj9) + pad
x = np.zeros(1)
x = place(x, noise_sweep(0.35, 800, 9000, vol=0.18), 0)
for i, n_ in enumerate([72, 76, 79, 83, 86, 91]):
    x = place(x, bell(note(n_ + 12), 1.4, decay=3.2, vol=0.42 - i * 0.03), 0.16 + i * 0.055)
x = place(x, pad([note(60), note(64), note(67), note(71), note(74)], 1.4, vol=0.16, attack=0.08, release=0.9), 0.16)
x = place(x, 0.35 * sub_boom(0.4, 120, 60, 1.0), 0.16)
finish('sfx_complete', reverb(x, 1.8, 0.3), gain_db=-2)

# ---------------------------------------------------------------- levelup
# Level up: subida + grave + arpejo em duas oitavas + acorde brilhante sustentado
x = np.zeros(1)
x = place(x, noise_sweep(0.7, 300, 12000, vol=0.25), 0)
x = place(x, sub_boom(1.2, 110, 40, 0.9), 0.62)
for i, n_ in enumerate([67, 71, 74, 79, 83, 86, 91, 95]):
    x = place(x, bell(note(n_ + 5), 1.0, decay=3.5, vol=0.38), 0.1 + i * 0.065)
x = place(x, pad([note(n) for n in (60, 67, 72, 76, 79, 83, 86)], 2.4, vol=0.28, attack=0.05, release=1.6), 0.62)
for n_ in (84, 88, 91, 96):
    x = place(x, bell(note(n_), 2.2, ratio=3.0, index=1.6, decay=1.6, vol=0.3), 0.62)
for k in range(10):
    x = place(x, bell(note(int(rng.choice([96, 98, 100, 103, 105]))), 0.5, decay=8, vol=0.12), 0.7 + k * 0.09)
finish('sfx_levelup', reverb(x, 2.6, 0.35), gain_db=-1)

# ----------------------------------------------------------------- notice
# Aviso do Sistema (estilo moderno): dois blips digitais + ping de vidro
x = np.zeros(1)
x = place(x, blip(1760, 0.035, 0.25), 0)
x = place(x, blip(2349, 0.035, 0.25), 0.055)
x = place(x, bell(note(93), 0.8, ratio=1.5, index=1.2, decay=5, vol=0.4), 0.11)
finish('sfx_notice', reverb(x, 1.0, 0.25), gain_db=-6)

# ---------------------------------------------------------------- penalty
# Penalidade: impacto grave, acorde dissonante escuro e zumbido descendo
t = t_(1.6)
drone = np.zeros_like(t)
for f, det in ((55, 0), (58.27, 0.003), (82.4, -0.002)):
    ph = 2 * np.pi * np.cumsum(f * (1 + det) * (1 - 0.08 * t / 1.6)) / SR
    drone += np.sign(np.sin(ph)) * 0.3 + np.sin(ph) * 0.5
x = lowpass(drone, 900) * adsr(len(t), 0.01, 0.3, 0.6, 0.9, 0.3) * 0.35
x = place(x, sub_boom(0.9, 70, 30, 1.0), 0)
x = place(x, noise_sweep(0.6, 3000, 200, vol=0.2), 0)
x = place(x, bell(note(70), 1.2, ratio=1.41, index=3.5, decay=3, vol=0.25), 0.02)
finish('sfx_penalty', reverb(x, 2.0, 0.3, damp=2500), gain_db=-2)

# ------------------------------------------------------------------ timer
# Fim do bloco: carrilhão alegre e bem audível
x = np.zeros(1)
for i, n_ in enumerate([79, 84, 88, 91]):
    x = place(x, bell(note(n_), 1.6, ratio=3.5, index=1.8, decay=2.6, vol=0.5), i * 0.17)
x = place(x, pad([note(72), note(76), note(79)], 1.6, vol=0.15, attack=0.1, release=1.0), 0.51)
finish('sfx_timer', reverb(x, 1.8, 0.28), gain_db=-1)

# ------------------------------------------------------------------- boot
# Abertura: grave crescendo, glitches digitais, subida e um "ding" de cristal
dur = 2.8
t = t_(dur)
x = np.sin(2 * np.pi * np.cumsum(45 + 25 * t / dur) / SR) * (t / dur) ** 2 * 0.6
x = place(x, noise_sweep(1.6, 200, 8000, vol=0.18), 0.4)
for k in range(7):
    x = place(x, blip(float(rng.choice([1200, 1600, 2000, 2400, 3200])), 0.025, 0.12), 0.7 + k * 0.11 + rng.uniform(0, 0.03))
x = place(x, sub_boom(1.0, 100, 35, 0.8), 1.95)
x = place(x, pad([note(n) for n in (57, 64, 69, 72, 76)], 1.6, vol=0.22, attack=0.03, release=1.1), 1.95)
x = place(x, bell(note(93), 2.0, ratio=2.0, index=1.5, decay=1.8, vol=0.45), 1.97)
x = place(x, bell(note(100), 2.0, ratio=3.5, index=1.2, decay=2.0, vol=0.25), 2.05)
finish('sfx_boot', reverb(x, 2.4, 0.32), gain_db=-1)
