#!/usr/bin/env python3
"""
Teste de fumaça do Life Leveling num celular Android virtual (GitHub Actions).

1. Instala o APK de release (o mesmo que vai para o celular).
2. Passa pelas boas-vindas como um jogador novo.
3. Abre cada aba e cada módulo, rola a tela e tira um print.
4. Faz centenas de toques aleatórios (monkey).
5. Se o app fechar por erro em qualquer momento, falha e mostra o motivo.

Uso: python3 smoke.py caminho/LifeLeveling.apk pasta_dos_prints
"""
import os
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "com.lorenziinfo.lifeleveling"


def adb(*args, timeout=120):
    return subprocess.run(["adb", *args], capture_output=True, text=True, timeout=timeout)


def log(msg):
    print(f"[smoke] {msg}", flush=True)


def crash_text():
    out = adb("logcat", "-d", "-b", "crash").stdout
    return out if PKG in out else ""


def fail(msg):
    log("FALHOU: " + msg)
    c = crash_text()
    if c:
        print("\n===== TRAVAMENTO =====\n" + c[-6000:], flush=True)
    sys.exit(1)


def check():
    if crash_text():
        fail("o app fechou por erro")


def screen_size():
    out = adb("shell", "wm", "size").stdout
    w, h = out.strip().split()[-1].split("x")
    return int(w), int(h)


def dump():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        raw = adb("shell", "cat", "/sdcard/ui.xml").stdout
        i = raw.find("<hierarchy")
        if i >= 0:
            try:
                return ET.fromstring(raw[i:raw.rfind("</hierarchy>") + len("</hierarchy>")])
            except ET.ParseError:
                pass
        time.sleep(1)
    return None


def center(bounds):
    # formato: [x1,y1][x2,y2]
    x1, y1, x2, y2 = (int(v) for v in bounds.replace("][", ",").strip("[]").split(","))
    return (x1 + x2) // 2, (y1 + y2) // 2


def find(text, exact=False):
    root = dump()
    if root is None:
        return None
    for n in root.iter("node"):
        label = (n.get("text") or "") + " " + (n.get("content-desc") or "")
        hit = (n.get("text") == text or n.get("content-desc") == text) if exact else (text in label)
        if hit and n.get("bounds"):
            return center(n.get("bounds"))
    return None


def visible_texts():
    root = dump()
    if root is None:
        return []
    return [t for n in root.iter("node") for t in [n.get("text") or n.get("content-desc") or ""] if t.strip()]


def hide_keyboard():
    out = adb("shell", "dumpsys", "input_method").stdout
    if "mInputShown=true" in out:
        adb("shell", "input", "keyevent", "4")
        time.sleep(1)


def tap(text, wait=15, exact=False, required=True):
    end = time.time() + wait
    tries = 0
    while time.time() < end:
        check()
        pos = find(text, exact)
        if pos:
            adb("shell", "input", "tap", str(pos[0]), str(pos[1]))
            time.sleep(1.5)
            return True
        tries += 1
        if tries % 2 == 0:  # pode estar abaixo da dobra: rola um pouco
            w, h = screen_size()
            adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.7)), str(w // 2), str(int(h * 0.35)), "300")
        time.sleep(1)
    if required:
        shot("erro_" + text[:20])
        print("Textos visíveis na tela:", visible_texts(), flush=True)
        fail(f'não achei "{text}" na tela')
    return False


SHOTS = "prints"


def shot(name):
    safe = "".join(c if c.isalnum() or c in "-_" else "_" for c in name)
    with open(os.path.join(SHOTS, safe + ".png"), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)


def scroll(times=3):
    w, h = screen_size()
    for _ in range(times):
        adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.75)), str(w // 2), str(int(h * 0.3)), "300")
        time.sleep(0.6)
        check()
    for _ in range(times):
        adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.3)), str(w // 2), str(int(h * 0.8)), "200")
        time.sleep(0.3)


def foreground():
    out = adb("shell", "dumpsys", "activity", "activities").stdout
    return any(PKG in line for line in out.splitlines() if "mResumedActivity" in line or "topResumedActivity" in line)


def launch():
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(4)


def main():
    global SHOTS
    apk = sys.argv[1]
    SHOTS = sys.argv[2] if len(sys.argv) > 2 else "prints"
    os.makedirs(SHOTS, exist_ok=True)

    adb("logcat", "-c")
    adb("logcat", "-b", "crash", "-c")
    r = adb("install", "-r", "-g", apk, timeout=300)
    log("instalação: " + (r.stdout.strip() or r.stderr.strip()))
    if "Success" not in r.stdout:
        fail("não instalou")

    launch()
    time.sleep(8)  # tela de abertura animada
    check()
    shot("00_abertura")

    # ---- boas-vindas
    log("boas-vindas")
    tap("Aceitar", wait=25)
    tap("Pular por agora")
    tap("Nome do Jogador")
    adb("shell", "input", "text", "Robo")
    time.sleep(1)
    hide_keyboard()
    shot("01_registro")
    tap("Próximo")
    tap("Próximo")
    tap("Próximo")
    shot("02_conclusao")
    tap("Entrar no Sistema")
    time.sleep(3)
    check()

    # ---- abas
    for tab in ["Status", "Quests", "Limpeza", "Treino"]:
        log("aba " + tab)
        tap(tab, exact=True)
        shot("10_" + tab)
        scroll()
        check()

    # ---- módulos dentro de "Mais"
    for mod in ["Loja", "Finanças", "Dieta", "Estudos", "Inventário", "Configurações"]:
        log("módulo " + mod)
        if not foreground():
            launch()
        tap("Mais", exact=True)
        tap(mod, exact=True, wait=45)
        time.sleep(1)
        shot("20_" + mod)
        scroll(4)
        check()
        adb("shell", "input", "keyevent", "4")  # voltar
        time.sleep(1)

    # ---- barra de atalhos: fixar Finanças e abrir pela barra
    log("barra de atalhos")
    if not foreground():
        launch()
    tap("Mais", exact=True)
    tap("Fixar Finanças na barra", exact=True, wait=45)
    time.sleep(1)
    tap("Finanças", exact=True)
    time.sleep(1)
    shot("25_barra_financas")
    check()

    # ---- quests: modelos prontos e objetivos
    log("modelos prontos de quest")
    if not foreground():
        launch()
    tap("Quests", exact=True)
    scroll(2)
    if tap("+ Nova quest", required=False):
        tap("Modelos prontos")
        shot("30_modelos_quest")
        adb("shell", "input", "keyevent", "4")
        time.sleep(1)
    check()

    # ---- toques aleatórios
    log("toques aleatórios (monkey)")
    if not foreground():
        launch()
    m = adb(
        "shell", "monkey", "-p", PKG,
        "--pct-syskeys", "0", "--pct-appswitch", "0", "--pct-anyevent", "0",
        "--throttle", "120", "-s", "4242", "-v", "2500",
        timeout=900,
    )
    tail = "\n".join(m.stdout.splitlines()[-15:])
    print(tail, flush=True)
    if "// CRASH" in m.stdout:
        fail("o app fechou durante os toques aleatórios")
    check()
    if not foreground():
        launch()
    shot("90_final")

    anr = adb("logcat", "-d").stdout
    if f"ANR in {PKG}" in anr:
        log("AVISO: o app demorou para responder (ANR) em algum momento. Emulador é lento; conferir.")

    log("OK: nenhum travamento")


if __name__ == "__main__":
    main()
