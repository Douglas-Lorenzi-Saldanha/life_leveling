#!/usr/bin/env python3
"""Gera os ícones de linha do Sistema (24x24) para o Android e para a versão web, a partir de tools/icones.json."""
import json, pathlib
root = pathlib.Path(__file__).resolve().parent.parent
icons = json.loads((root / 'tools/icones.json').read_text())
kt = ['package com.lorenziinfo.lifeleveling.ui', '', '// Gerado por tools/gerar-icones.py a partir de tools/icones.json. Não editar à mão.', '',
      '/** Ícones de linha do Sistema: caminhos SVG numa grade 24x24. */', 'val SYS_ICONS: Map<String, String> = mapOf(']
kt += [f'    "{k}" to "{v}",' for k, v in icons.items()]
kt[-1] = kt[-1].rstrip(',')
kt += [')', '']
(root / 'life-leveling-android/app/src/main/java/com/lorenziinfo/lifeleveling/ui/SysIconsData.kt').write_text('\n'.join(kt))
ts = ['// Gerado por tools/gerar-icones.py a partir de tools/icones.json. Não editar à mão.', '',
      '/** Ícones de linha do Sistema: caminhos SVG numa grade 24x24. */', 'export const SYS_ICONS: Record<string, string> = {']
ts += [f"  {k}: '{v}'," for k, v in icons.items()]
ts[-1] = ts[-1].rstrip(',')
ts += ['}', '']
(root / 'life-leveling-web/src/ui/sysIcons.ts').write_text('\n'.join(ts))
print(len(icons), 'ícones')
