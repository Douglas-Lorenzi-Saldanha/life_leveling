"""Efeitos sonoros do Life Leveling, versão 2: interface de sistema moderna (HUD futurista).
Sem sinos: blips digitais limpos, acordes de sintetizador filtrados, eco estéreo curto e graves.
Uso: python3 gerar-sons.py <pasta res/raw> <pasta de prévia>"""
import numpy as np, wave, subprocess, os, sys
from scipy.signal import butter, sosfilt, fftconvolve

SR = 44100
rng = np.random.default_rng(11)
OUT, PREVIEW = sys.argv[1], sys.argv[2]


def T(d): return np.arange(int(d * SR)) / SR
def hz(n): return 440.0 * 2 ** ((n - 69) / 12)


def env(n, a, r, hold=0.0, curve=4.0):
    a_n, h_n = max(1, int(a * SR)), int(hold * SR)
    e = np.ones(n)
    e[:a_n] = np.linspace(0, 1, a_n) ** 0.5
    rest = n - a_n - h_n
    if rest > 0:
        e[a_n + h_n:] = np.exp(-curve * np.linspace(0, 1, rest) * (1 / max(r, 1e-3)) * (rest / SR))
    return e


def lp(x, fc, order=2): return sosfilt(butter(order, min(fc, SR / 2 - 100), 'low', fs=SR, output='sos'), x)
def hp(x, fc, order=2): return sosfilt(butter(order, fc, 'high', fs=SR, output='sos'), x)
def bp(x, lo, hi): return sosfilt(butter(2, [lo, hi], 'band', fs=SR, output='sos'), x)


def blip(f0, f1, dur, vol=0.5, shape='sine'):
    """Tom digital limpo com deslize de frequência (a 'voz' do sistema)."""
    t = T(dur)
    f = f0 * (f1 / f0) ** (t / dur)
    ph = 2 * np.pi * np.cumsum(f) / SR
    if shape == 'sine':
        s = np.sin(ph) + 0.12 * np.sin(2 * ph)
    else:  # 'tri'
        s = 2 / np.pi * np.arcsin(np.sin(ph))
    return vol * s * env(len(t), 0.002, dur * 0.6, curve=5)


def saw(f, dur, partials=24):
    t = T(dur)
    s = np.zeros_like(t)
    for k in range(1, partials + 1):
        if f * k > SR / 2 - 500: break
        s += np.sin(2 * np.pi * f * k * t) / k
    return s


def synth_chord(notes, dur, vol=0.3, cutoff=(600, 5000), attack=0.01, release=0.5, detune=0.006):
    """Acorde de sintetizador (supersaw) com filtro abrindo: o 'brilho' moderno."""
    t = T(dur)
    s = np.zeros_like(t)
    for n in notes:
        for d in (-detune, 0.0, detune):
            s += saw(hz(n) * (1 + d), dur, 16)
    s /= (3 * len(notes))
    # filtro varrendo: processa em blocos
    out = np.zeros_like(s)
    blocks = 48
    edges = np.linspace(0, len(s), blocks + 1).astype(int)
    for i in range(blocks):
        fc = cutoff[0] * (cutoff[1] / cutoff[0]) ** min(1, (i / blocks) * 2.5)
        a, b = edges[i], edges[i + 1]
        out[a:b] = lp(s[max(0, a - 2000):b], fc)[-(b - a):]
    return vol * out * env(len(t), attack, release, hold=max(0, dur - attack - release) * 0.3, curve=3)


def noise_rise(dur, f0, f1, vol=0.2):
    n = int(dur * SR)
    x = rng.standard_normal(n + 3000)
    out = np.zeros(n)
    blocks = 48
    edges = np.linspace(0, n, blocks + 1).astype(int)
    for i in range(blocks):
        fc = f0 * (f1 / f0) ** (i / blocks)
        a, b = edges[i], edges[i + 1]
        out[a:b] = bp(x[a:b + 3000], max(60, fc * 0.6), min(SR / 2 - 300, fc * 1.4))[:b - a]
    shape = np.linspace(0, 1, n) ** 2
    return vol * out / (np.abs(out).max() + 1e-9) * shape


def sub(dur, f0, f1, vol=0.8):
    t = T(dur)
    f = f1 + (f0 - f1) * np.exp(-7 * t)
    return vol * np.sin(2 * np.pi * np.cumsum(f) / SR) * env(len(t), 0.003, dur * 0.5, curve=3)


def tick(vol=0.3):
    """Clique de interface: transiente curtíssimo."""
    n = int(0.012 * SR)
    x = hp(rng.standard_normal(n), 3500) * np.exp(-np.linspace(0, 12, n))
    return vol * x + blip(3200, 2600, 0.012, vol * 0.6)


def place(buf, sig, at):
    i = int(at * SR)
    if sig.ndim == 1:
        sig = np.stack([sig, sig])
    if buf.ndim == 1:
        buf = np.stack([buf, buf])
    need = i + sig.shape[1]
    if need > buf.shape[1]:
        buf = np.pad(buf, ((0, 0), (0, need - buf.shape[1])))
    buf[:, i:i + sig.shape[1]] += sig
    return buf


def pan(x, p):  # p de -1 (esq) a 1 (dir)
    return np.stack([x * np.sqrt((1 - p) / 2), x * np.sqrt((1 + p) / 2)]) * 1.4


def pingpong(st, ms=110, fb=0.35, taps=4, tone=6000):
    """Eco estéreo curto alternando lados: a assinatura de 'interface'."""
    d = int(ms / 1000 * SR)
    out = np.pad(st, ((0, 0), (0, d * taps)))
    src = lp(st.mean(axis=0), tone)
    for k in range(1, taps + 1):
        side = (k % 2)
        g = fb ** k
        out[side, d * k:d * k + st.shape[1]] += src * g
        out[1 - side, d * k:d * k + st.shape[1]] += src * g * 0.25
    return out


def room(st, size=0.6, mix=0.12):
    n = int(size * SR)
    t = np.arange(n) / SR
    outs = []
    for ch in range(2):
        ir = lp(rng.standard_normal(n), 7000) * np.exp(-8 * t / size)
        ir /= np.sqrt(np.sum(ir ** 2))
        wet = np.pad(fftconvolve(st[ch], ir), (0, 1))[:st.shape[1] + n]
        outs.append(np.pad(st[ch], (0, n)) * (1 - mix) + wet * mix * 1.5)
    return np.stack(outs)


def finish(name, st, gain_db=-1.0):
    if st.ndim == 1:
        st = np.stack([st, st])
    st = st - st.mean(axis=1, keepdims=True)
    mag = np.abs(st).max(axis=0)
    idx = np.where(mag > 5e-3 * mag.max())[0]
    st = st[:, :idx[-1] + int(0.01 * SR)]
    f = int(0.01 * SR)
    st[:, -f:] *= np.linspace(1, 0, f)
    st = st / np.abs(st).max() * 10 ** (gain_db / 20)
    st = np.tanh(st * 1.1) / np.tanh(1.1)
    data = (st.T * 32767).astype('<i2')
    os.makedirs(PREVIEW, exist_ok=True)
    wav = os.path.join(PREVIEW, name + '.wav')
    with wave.open(wav, 'wb') as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(data.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '6',
                    os.path.join(OUT, name + '.ogg')], check=True)
    print(name, round(st.shape[1] / SR, 2), 's')


# --------------------------------------------------------------------- click
# Toque seco de interface (botões, abas)
finish('sfx_click', tick(0.5), gain_db=-10)

# --------------------------------------------------------------------- check
# Marcar: dois blips digitais subindo (oitava), com eco estéreo curto
x = np.zeros((2, 1))
x = place(x, pan(blip(hz(84), hz(86), 0.06, 0.5), -0.3), 0)
x = place(x, pan(blip(hz(91), hz(96), 0.09, 0.55), 0.3), 0.06)
x = place(x, tick(0.15), 0)
finish('sfx_check', pingpong(x, 85, 0.3, 3), gain_db=-5)

# ------------------------------------------------------------------- uncheck
# Desmarcar: blip descendo, abafado
x = np.zeros((2, 1))
x = place(x, blip(hz(88), hz(79), 0.07, 0.5, 'tri'), 0)
x = place(x, blip(hz(79), hz(72), 0.09, 0.45, 'tri'), 0.065)
finish('sfx_uncheck', lp(x.mean(axis=0), 3500), gain_db=-8)

# ------------------------------------------------------------------ complete
# Quest concluída: "janela abrindo" (whoosh curto) + acorde de sintetizador brilhante + blips
x = np.zeros((2, 1))
x = place(x, noise_rise(0.18, 1500, 10000, 0.22), 0)
x = place(x, sub(0.35, 110, 55, 0.45), 0.18)
x = place(x, synth_chord([60, 67, 71, 74, 79], 0.9, 0.35, cutoff=(900, 7000), attack=0.005, release=0.6), 0.18)
for i, n in enumerate([86, 91, 95, 98]):
    x = place(x, pan(blip(hz(n), hz(n), 0.05, 0.3), -0.6 + i * 0.4), 0.18 + i * 0.045)
x = place(x, tick(0.2), 0.18)
finish('sfx_complete', room(pingpong(x, 120, 0.3, 3), 0.7, 0.12), gain_db=-2)

# ------------------------------------------------------------------- levelup
# Level up: subida eletrônica, impacto grave, acorde largo que abre e arpejo digital rápido
x = np.zeros((2, 1))
x = place(x, noise_rise(0.55, 300, 14000, 0.3), 0)
x = place(x, blip(hz(48), hz(72), 0.55, 0.25, 'tri'), 0)          # tom subindo junto
x = place(x, sub(1.1, 120, 38, 0.9), 0.55)
x = place(x, tick(0.4), 0.55)
x = place(x, synth_chord([48, 60, 64, 67, 71, 74], 2.0, 0.45, cutoff=(400, 9000), attack=0.01, release=1.3), 0.55)
arp = [72, 76, 79, 83, 84, 88, 91, 95, 96, 100]
for i, n in enumerate(arp):
    x = place(x, pan(blip(hz(n), hz(n), 0.06, 0.28), -0.7 + 1.4 * (i % 2)), 0.6 + i * 0.055)
x = place(x, pan(blip(hz(100), hz(103), 0.35, 0.22), 0.0), 1.18)
finish('sfx_levelup', room(pingpong(x, 140, 0.3, 4), 0.9, 0.14), gain_db=-1)

# -------------------------------------------------------------------- notice
# Aviso do Sistema: dois pulsos curtos + tom limpo, como um alerta de HUD
x = np.zeros((2, 1))
x = place(x, blip(hz(93), hz(93), 0.035, 0.4), 0)
x = place(x, blip(hz(93), hz(93), 0.035, 0.4), 0.07)
x = place(x, blip(hz(88), hz(100), 0.16, 0.4), 0.15)
finish('sfx_notice', pingpong(x, 100, 0.3, 3), gain_db=-5)

# ------------------------------------------------------------------- penalty
# Penalidade: alarme grave de dois tons, impacto e distorção (ameaçador)
x = np.zeros((2, 1))
x = place(x, sub(0.8, 80, 32, 1.0), 0)
for k in range(3):
    f = hz(45) if k % 2 == 0 else hz(44)
    s = saw(f, 0.28, 30)
    s = np.tanh(bp(s, 150, 2200) * 4) * env(len(s), 0.005, 0.2, hold=0.15, curve=3) * 0.45
    x = place(x, s, k * 0.3)
x = place(x, noise_rise(0.5, 4000, 300, 0.12), 0.05)
finish('sfx_penalty', room(x, 0.9, 0.15), gain_db=-2)

# --------------------------------------------------------------------- timer
# Fim do bloco: três tons de "missão concluída" subindo, claros e audíveis
x = np.zeros((2, 1))
for i, n in enumerate([79, 84, 91]):
    x = place(x, pan(blip(hz(n), hz(n), 0.16, 0.5), -0.4 + i * 0.4), i * 0.14)
x = place(x, synth_chord([67, 72, 76, 79], 0.9, 0.22, cutoff=(1200, 6000), attack=0.02, release=0.6), 0.42)
finish('sfx_timer', room(pingpong(x, 130, 0.3, 3), 0.8, 0.12), gain_db=-1)

# ---------------------------------------------------------------------- boot
# Abertura: grave crescendo, "dados" piscando, subida e o sinal de sistema online
x = np.zeros((2, 1))
t = T(1.9)
swell = np.sin(2 * np.pi * np.cumsum(40 + 30 * t / 1.9) / SR) * (t / 1.9) ** 2 * 0.55
x = place(x, swell, 0)
for k in range(12):
    f = float(rng.choice([1800, 2400, 3000, 3600, 4200]))
    x = place(x, pan(blip(f, f * 0.9, 0.018, 0.12), float(rng.uniform(-0.9, 0.9))), 0.5 + k * 0.08 + rng.uniform(0, 0.02))
x = place(x, noise_rise(0.7, 400, 9000, 0.2), 1.2)
x = place(x, sub(0.9, 110, 36, 0.8), 1.9)
x = place(x, synth_chord([45, 57, 64, 69, 72], 1.6, 0.35, cutoff=(300, 6000), attack=0.01, release=1.1), 1.9)
x = place(x, pan(blip(hz(81), hz(81), 0.12, 0.4), -0.3), 1.95)
x = place(x, pan(blip(hz(88), hz(88), 0.25, 0.4), 0.3), 2.08)
finish('sfx_boot', room(pingpong(x, 150, 0.28, 3), 1.0, 0.15), gain_db=-1)
