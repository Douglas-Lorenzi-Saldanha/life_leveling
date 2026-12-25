#!/usr/bin/env python3
"""
Gera o mapa muscular (frente e costas) usado no Android e no iPhone.
Cada figura ocupa uma caixa 100 x 200 (centro em x = 50). Os músculos são contornos
suavizados (Catmull-Rom). O lado direito é o espelho do esquerdo.
Saídas:
  life-leveling-android/.../ui/BodyMapData.kt
  life-leveling-web/src/ui/bodyMapData.ts
  /tmp/mapa.svg (prévia)
"""
import json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# (músculo, lado, espelhar, pontos do lado ESQUERDO da figura). Os pontos são suavizados
# (curva Catmull-Rom) na hora de gerar, então bastam poucos pontos por músculo.
SHAPES = [
    # ---------------- FRENTE
    ("PESCOCO",     "F", True,  [(45,22),(47.5,22),(49,28.5),(48,31),(46,28)]),
    ("TRAPEZIO",    "F", True,  [(44,25),(46,27.5),(41,30),(35,31.5),(39,28)]),
    ("OMBROS",      "F", True,  [(36,31.5),(31,32),(26.5,34.5),(23.5,40),(23,46),(25.5,50),(29,46),(32,40),(35.5,35)]),
    ("PEITO",       "F", True,  [(37,33.5),(43.5,32.5),(49,33.5),(49,43.5),(46,46.5),(40,47),(35,45),(32.5,41),(33.5,36.5)]),
    ("BICEPS",      "F", True,  [(24.5,49.5),(27.5,50.5),(29.3,55),(29.3,62),(27.5,68.5),(24.5,70),(22.5,64),(22.3,55)]),
    ("ANTEBRACO",   "F", True,  [(21.5,73),(25.5,72),(27.3,76.5),(26.3,84),(24.3,92.5),(22.3,96.5),(19.5,96.5),(18.3,88),(19.2,79)]),
    ("SERRATIL",    "F", True,  [(33,47.5),(36,48.5),(38,52),(36.5,56),(34,55),(33,51.5)]),
    ("ABDOMEN",     "F", False, [(44,49),(50,48),(56,49),(57,60),(57,75),(56,88),(53,94),(50,96),(47,94),(44,88),(43,75),(43,60)]),
    ("OBLIQUOS",    "F", True,  [(37,55.5),(42,51),(42.6,60),(42.6,75),(43.5,88),(40,90),(36.2,84),(35.2,74),(35.2,64)]),
    ("FLEXORES_QUADRIL", "F", True, [(37,90.5),(42,91.5),(45.8,97),(44,100.5),(39,99),(35.4,96)]),
    ("QUADRICEPS",  "F", True,  [(34.2,100.5),(38.5,99.5),(43,102.5),(44.8,110),(44.8,124),(43.8,135.5),(42,142),(38.5,143),(36.2,138),(34.2,125),(33.4,112)]),
    ("ADUTORES",    "F", True,  [(45.6,103),(48.3,104.5),(49.2,110),(48.5,119),(46.5,125),(45.6,115)]),
    ("TIBIAL",      "F", True,  [(37.4,152.5),(40.3,151.5),(41.2,158),(40.4,171),(39.4,183),(38.2,184.5),(37.2,172),(36.4,160)]),
    ("PANTURRILHAS","F", True,  [(42.2,151.5),(45.8,151.5),(46.2,160),(45.2,171),(44,179),(42.3,177),(41.6,165),(41.6,156)]),
    # ---------------- COSTAS
    ("PESCOCO",     "B", False, [(46,20),(54,20),(55,25.5),(45,25.5)]),
    ("TRAPEZIO",    "B", False, [(45,25.5),(55,25.5),(60,28.5),(66,32),(62,35.5),(56,38.5),(52.5,49),(50,54),(47.5,49),(44,38.5),(38,35.5),(34,32),(40,28.5)]),
    ("OMBROS",      "B", True,  [(35,33.5),(29.5,33.5),(25.5,36),(23.3,41.5),(23,47),(25.8,50.5),(30,46.5),(34,40.5),(37,36.5)]),
    ("MEIO_COSTAS", "B", True,  [(38.5,37.5),(43.6,39.5),(47.4,49),(46,53.5),(40,52),(35.6,46.5),(34.5,40.5)]),
    ("COSTAS",      "B", True,  [(34.5,47),(40,53.5),(46.5,56.5),(48.5,62),(47.5,72),(44,80),(40,78),(37,68),(35,58)]),
    ("TRICEPS",     "B", True,  [(24.5,49.5),(27.5,50.5),(29.3,55),(29.3,62),(28,68.5),(24.5,70.5),(22.5,64),(22.3,55)]),
    ("ANTEBRACO",   "B", True,  [(21.5,73),(25.5,72),(27.3,76.5),(26.3,84),(24.3,92.5),(22.3,96.5),(19.5,96.5),(18.3,88),(19.2,79)]),
    ("LOMBAR",      "B", False, [(46.5,64),(50,60),(53.5,64),(56.5,80),(56.5,89),(50,91),(43.5,89),(43.5,80)]),
    ("ABDUTORES",   "B", True,  [(36.2,88.5),(42,88),(43,93.5),(38,95.5),(34.4,95),(34.2,91)]),
    ("GLUTEOS",     "B", True,  [(36.2,95.5),(43,94.5),(49.2,96.5),(49.6,105.5),(48,111.5),(42,113.5),(36.2,111),(34.2,103)]),
    ("POSTERIORES", "B", True,  [(35.2,114.5),(42,116.5),(48.2,114.5),(47.2,126),(45.2,137.5),(43,143.5),(38.5,143.5),(36,137.5),(34.4,126)]),
    ("PANTURRILHAS","B", True,  [(37.2,151.5),(42,150.5),(45.8,151.5),(46.8,158),(46,168),(44,176),(41,178),(38.2,174),(36.4,164),(36.4,156)]),
]

# Silhueta (contorno do corpo), lado esquerdo de cima para baixo; o direito é espelhado.
SIL = [(50,3),(45.5,3.8),(42.6,7),(41.6,12),(42.4,17),(44.2,21),(46,24),(46,26.5),(40,28.6),(33,30.6),(28,32.6),(24.6,35.8),
       (22.6,41),(21.6,48),(20.8,56),(19.9,64),(19,72),(17.8,80),(17,88),(16.8,96),(15.8,100.5),(14.8,106),(16.6,112),
       (19.6,110.5),(21,104.5),(22.2,99),(24.2,90),(26.2,80),(27.4,73),(28.4,64),(29.4,56),(31,50),(32.4,48),(33.2,56),
       (34.2,66),(35.2,76),(35.4,84),(33.6,93),(33,102),(33.2,112),(34,125),(35,138),(36,146),(36,152),(35.2,160),
       (36,170),(37,180),(38,187.5),(35.8,192.5),(36.6,196),(44,196.2),(45.2,192),(44.6,187.5),(45.2,182),(46.2,170),
       (46.4,158),(46.2,150),(46.8,142),(48,125),(49,112),(50,104.5)]

# Marcas das lesões nas articulações: (região, costas?, centro x, centro y, raio x, raio y, espelhar).
# O centro é do lado ESQUERDO da figura. Na frente, o lado esquerdo da figura é o lado DIREITO da pessoa;
# nas costas, é o lado esquerdo da pessoa.
AREAS = [
    ("PESCOCO",   False, 50,   26,   3.6, 3.2, False),
    ("PESCOCO",   True,  50,   23,   3.6, 3.2, False),
    ("OMBRO",     False, 28.5, 37.5, 4,   4,   True),
    ("OMBRO",     True,  28.5, 37.5, 4,   4,   True),
    ("COTOVELO",  False, 24,   71,   3.2, 3,   True),
    ("COTOVELO",  True,  24.5, 71,   3.2, 3,   True),
    ("PUNHO",     False, 19.5, 99,   2.8, 2.6, True),
    ("PUNHO",     True,  19.5, 99,   2.8, 2.6, True),
    ("COLUNA",    True,  50,   66,   2.6, 24,  False),
    ("QUADRIL",   False, 36,   95,   3.6, 3.6, True),
    ("QUADRIL",   True,  37,   91.5, 3.6, 3.6, True),
    ("JOELHO",    False, 40,   147.5, 3.8, 4.2, True),
    ("JOELHO",    True,  40.5, 147.5, 3.8, 4.2, True),
    ("TORNOZELO", False, 41,   188.5, 3,   2.6, True),
    ("TORNOZELO", True,  41,   188.5, 3,   2.6, True),
]

def mirror(pts):
    return [(round(100 - x, 2), y) for x, y in pts]

def smooth(pts, steps=6, closed=True):
    """Curva Catmull-Rom passando pelos pontos (vira um polígono com muitos pontos, fácil de tocar e desenhar)."""
    n = len(pts)
    out = []
    rng = range(n) if closed else range(n - 1)
    for i in rng:
        p0, p1, p2, p3 = pts[(i - 1) % n], pts[i], pts[(i + 1) % n], pts[(i + 2) % n]
        for k in range(steps):
            t = k / steps
            t2, t3 = t * t, t * t * t
            x = 0.5 * ((2 * p1[0]) + (-p0[0] + p2[0]) * t + (2 * p0[0] - 5 * p1[0] + 4 * p2[0] - p3[0]) * t2 + (-p0[0] + 3 * p1[0] - 3 * p2[0] + p3[0]) * t3)
            y = 0.5 * ((2 * p1[1]) + (-p0[1] + p2[1]) * t + (2 * p0[1] - 5 * p1[1] + 4 * p2[1] - p3[1]) * t2 + (-p0[1] + 3 * p1[1] - 3 * p2[1] + p3[1]) * t3)
            out.append((round(x, 2), round(y, 2)))
    return out

def ellipse(cx, cy, rx, ry, n=20):
    import math
    return [(round(cx + rx * math.cos(2 * math.pi * k / n), 2), round(cy + ry * math.sin(2 * math.pi * k / n), 2)) for k in range(n)]

def path(pts):
    return "M" + " L".join(f"{x:g},{y:g}" for x, y in pts) + " Z"

# side: "L" = lado esquerdo da figura, "R" = direito, "C" = centro (não espelhado)
shapes = []
for muscle, side, mir, pts in SHAPES:
    sm = smooth(pts)
    shapes.append({"muscle": muscle, "back": side == "B", "side": "L" if mir else "C", "d": path(sm)})
    if mir:
        shapes.append({"muscle": muscle, "back": side == "B", "side": "R", "d": path(mirror(sm))})

areas = []
for area, back, cx, cy, rx, ry, mir in AREAS:
    e = ellipse(cx, cy, rx, ry)
    areas.append({"area": area, "back": back, "side": "L" if mir else "C", "d": path(e)})
    if mir:
        areas.append({"area": area, "back": back, "side": "R", "d": path(mirror(e))})

sil_poly = SIL + list(reversed(mirror(SIL)))[1:-1]
silhouette = path(smooth(sil_poly, steps=4))

# ---- Kotlin
kt = [
    "package com.lorenziinfo.lifeleveling.ui",
    "",
    "import com.lorenziinfo.lifeleveling.data.BodyArea",
    "import com.lorenziinfo.lifeleveling.data.Muscle",
    "",
    "// GERADO por tools/gerar-mapa-muscular.py. Não editar à mão.",
    "// Cada figura: caixa 100 x 200. back = costas.",
    "// side: L = lado esquerdo da figura, R = direito, C = centro.",
    "data class MuscleShape(val muscle: Muscle, val back: Boolean, val side: Char, val d: String)",
    "data class AreaShape(val area: BodyArea, val back: Boolean, val side: Char, val d: String)",
    "",
    f'const val BODY_SILHOUETTE = "{silhouette}"',
    "",
    "val MUSCLE_SHAPES = listOf(",
]
kt += [f'    MuscleShape(Muscle.{s["muscle"]}, {str(s["back"]).lower()}, \'{s["side"]}\', "{s["d"]}"),' for s in shapes]
kt += [")", "", "val AREA_SHAPES = listOf("]
kt += [f'    AreaShape(BodyArea.{a["area"]}, {str(a["back"]).lower()}, \'{a["side"]}\', "{a["d"]}"),' for a in areas]
kt += [")", ""]
kt_path = os.path.join(ROOT, "life-leveling-android/app/src/main/java/com/lorenziinfo/lifeleveling/ui/BodyMapData.kt")
open(kt_path, "w").write("\n".join(kt))

# ---- TypeScript
ts = [
    "// GERADO por tools/gerar-mapa-muscular.py. Não editar à mão.",
    "// Cada figura: caixa 100 x 200. back = costas.",
    "import type { BodyArea, Muscle } from '../game/models'",
    "",
    "/** side: L = lado esquerdo da figura, R = direito, C = centro. */",
    "export interface MuscleShape { muscle: Muscle; back: boolean; side: 'L' | 'R' | 'C'; d: string }",
    "export interface AreaShape { area: BodyArea; back: boolean; side: 'L' | 'R' | 'C'; d: string }",
    f"export const BODY_SILHOUETTE = '{silhouette}'",
    "export const MUSCLE_SHAPES: MuscleShape[] = " + json.dumps(shapes, ensure_ascii=False, indent=1),
    "export const AREA_SHAPES: AreaShape[] = " + json.dumps(areas, ensure_ascii=False, indent=1),
    "",
]
ts_path = os.path.join(ROOT, "life-leveling-web/src/ui/bodyMapData.ts")
open(ts_path, "w").write("\n".join(ts))

# ---- prévia
cols = {"F": 0, "B": 110}
svg = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="-5 -5 220 210" width="660" height="630" style="background:#05070F">']
for off in (0, 110):
    svg.append(f'<path transform="translate({off},0)" d="{silhouette}" fill="#0B1324" stroke="#1C4E7A" stroke-width="0.8"/>')
for s in shapes:
    off = 110 if s["back"] else 0
    svg.append(f'<path transform="translate({off},0)" d="{s["d"]}" fill="#3DA9FC" fill-opacity="0.22" stroke="#1C4E7A" stroke-width="0.8" stroke-linejoin="round"/>')
for a in areas:
    off = 110 if a["back"] else 0
    svg.append(f'<path transform="translate({off},0)" d="{a["d"]}" fill="#FF5C7A55" stroke="#FF5C7A" stroke-width="0.6"/>')
svg.append("</svg>")
open("/tmp/mapa.svg", "w").write("\n".join(svg))
print(f"{len(shapes)} formas")
