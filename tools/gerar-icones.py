#!/usr/bin/env python3
"""Gera os ícones do Sistema (preenchidos, estilo das janelas do anime) para o Android e a web.
Uso: python3 tools/gerar-icones.py <pasta do pacote @material-symbols/svg-400>
Os caminhos ficam na grade do Material Symbols (viewBox 0 -960 960 960)."""
import json, pathlib, re, sys
root = pathlib.Path(__file__).resolve().parent.parent
src = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '/tmp/ms/package') / 'rounded'
names = {k: v for k, v in json.loads((root / 'tools/icones.json').read_text()).items() if not k.startswith('_')}
icons = {}
for k, v in names.items():
    f = src / f'{v}-fill.svg'
    if not f.exists(): f = src / f'{v}.svg'
    paths = re.findall(r' d="([^"]+)"', f.read_text())
    assert paths, k
    icons[k] = ''.join(paths)
kt = ['package com.lorenziinfo.lifeleveling.ui', '', '// Gerado por tools/gerar-icones.py (Material Symbols Rounded, Apache 2.0). Não editar à mão.', '',
      '/** Ícones do Sistema: caminhos SVG na grade 0 -960 960 960. */', 'val SYS_ICONS: Map<String, String> = mapOf(']
kt += [f'    "{k}" to "{v}",' for k, v in icons.items()]
kt[-1] = kt[-1].rstrip(',')
kt += [')', '']
(root / 'life-leveling-android/app/src/main/java/com/lorenziinfo/lifeleveling/ui/SysIconsData.kt').write_text('\n'.join(kt))
ts = ['// Gerado por tools/gerar-icones.py (Material Symbols Rounded, Apache 2.0). Não editar à mão.', '',
      '/** Ícones do Sistema: caminhos SVG na grade 0 -960 960 960. */', 'export const SYS_ICONS: Record<string, string> = {']
ts += [f"  {k}: '{v}'," for k, v in icons.items()]
ts[-1] = ts[-1].rstrip(',')
ts += ['}', '']
(root / 'life-leveling-web/src/ui/sysIcons.ts').write_text('\n'.join(ts))
print(len(icons), 'ícones')
