#!/usr/bin/env python3
"""
Gera o mapa muscular (frente e costas) usado no Android e no iPhone.
Cada figura ocupa uma caixa 100 x 200 (centro em x = 50). Os músculos são polígonos
em estilo "low-poly" (visual de HUD). O lado direito é o espelho do esquerdo.
Saídas:
  life-leveling-android/.../ui/BodyMapData.kt
  life-leveling-web/src/ui/bodyMapData.ts
  /tmp/mapa.svg (prévia)
"""
import json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# (músculo, lado, espelhar, pontos do lado ESQUERDO da figura)
SHAPES = [
    # ---------------- FRENTE
    ("PESCOCO",     "F", False, [(45,23),(55,23),(56,29),(50,31),(44,29)]),
    ("OMBROS",      "F", True,  [(29,35),(37,31),(40,36),(38,46),(31,51),(26,45)]),
    ("PEITO",       "F", True,  [(40,36),(49,35),(49,51),(43,54),(38,48)]),
    ("BICEPS",      "F", True,  [(26,48),(31,52),(32,62),(30,71),(25,69),(24,58)]),
    ("ANTEBRACO",   "F", True,  [(24,72),(30,73),(29,84),(27,97),(22,96),(21,84)]),
    ("ABDOMEN",     "F", False, [(43,57),(57,57),(57,90),(50,95),(43,90)]),
    ("SERRATIL",    "F", True,  [(33,49),(38,49),(41,55),(36,56),(33,53)]),
    ("OBLIQUOS",    "F", True,  [(36,57),(42,58),(42,88),(38,87),(35,72)]),
    ("FLEXORES_QUADRIL", "F", True, [(36,89),(42,90),(46,97),(41,97),(35,96)]),
    ("QUADRICEPS",  "F", True,  [(35,99),(42,98),(45,104),(45,128),(43,143),(38,143),(34,122)]),
    ("ADUTORES",    "F", True,  [(46,101),(49,104),(49,122),(47,126),(46,110)]),
    ("PANTURRILHAS","F", True,  [(36,152),(40,152),(40,170),(39,184),(37,184),(36,168)]),
    ("TIBIAL",      "F", True,  [(41,152),(46,152),(46,168),(44,186),(41,186),(41,168)]),
    # ---------------- COSTAS
    ("PESCOCO",     "B", False, [(45,19),(55,19),(56,26),(44,26)]),
    ("TRAPEZIO",    "B", False, [(43,27),(57,27),(63,35),(56,40),(50,48),(44,40),(37,35)]),
    ("OMBROS",      "B", True,  [(29,35),(37,34),(39,40),(36,47),(30,51),(26,45)]),
    ("MEIO_COSTAS", "B", True,  [(40,39),(44,41),(49,49),(49,56),(44,53),(38,46)]),
    ("COSTAS",      "B", True,  [(37,48),(44,55),(49,58),(49,72),(43,76),(37,64),(35,53)]),
    ("TRICEPS",     "B", True,  [(26,48),(31,52),(32,62),(30,71),(25,69),(24,58)]),
    ("ANTEBRACO",   "B", True,  [(24,72),(30,73),(29,84),(27,97),(22,96),(21,84)]),
    ("LOMBAR",      "B", False, [(44,76),(50,73),(56,76),(57,91),(43,91)]),
    ("ABDUTORES",   "B", True,  [(33,88),(38,89),(37,93),(35,101),(33,98)]),
    ("GLUTEOS",     "B", True,  [(37,93),(49,93),(49,110),(43,114),(37,109),(35,101)]),
    ("POSTERIORES", "B", True,  [(36,113),(43,116),(48,114),(47,135),(44,145),(39,145),(35,128)]),
    ("PANTURRILHAS","B", True,  [(37,150),(46,150),(47,164),(44,182),(39,184),(36,166)]),
]

# Silhueta (contorno do corpo), lado esquerdo de cima para baixo; o direito é espelhado.
SIL = [(50,4),(44,5),(41,10),(41,18),(44,24),(45,27),(37,30),(29,33),(25,38),(23,48),(22,60),(20,72),(19,86),(19,98),
       (18,104),(20,108),(23,104),(24,98),(28,84),(31,72),(34,62),(34,74),(33,90),(34,98),(34,118),(36,145),(36,160),
       (36,176),(37,190),(34,196),(45,196),(46,186),(46,168),(47,150),(48,128),(50,104)]

def mirror(pts):
    return [(round(100 - x, 1), y) for x, y in pts]

def path(pts):
    return "M" + " L".join(f"{x:g},{y:g}" for x, y in pts) + " Z"

shapes = []
for muscle, side, mir, pts in SHAPES:
    shapes.append({"muscle": muscle, "back": side == "B", "d": path(pts)})
    if mir:
        shapes.append({"muscle": muscle, "back": side == "B", "d": path(mirror(pts))})

sil_full = SIL + list(reversed(mirror(SIL)))
silhouette = "M" + " L".join(f"{x:g},{y:g}" for x, y in sil_full) + " Z"

# ---- Kotlin
kt = [
    "package com.lorenziinfo.lifeleveling.ui",
    "",
    "import com.lorenziinfo.lifeleveling.data.Muscle",
    "",
    "// GERADO por tools/gerar-mapa-muscular.py. Não editar à mão.",
    "// Cada figura: caixa 100 x 200. back = costas.",
    "data class MuscleShape(val muscle: Muscle, val back: Boolean, val d: String)",
    "",
    f'const val BODY_SILHOUETTE = "{silhouette}"',
    "",
    "val MUSCLE_SHAPES = listOf(",
]
kt += [f'    MuscleShape(Muscle.{s["muscle"]}, {str(s["back"]).lower()}, "{s["d"]}"),' for s in shapes]
kt += [")", ""]
kt_path = os.path.join(ROOT, "life-leveling-android/app/src/main/java/com/lorenziinfo/lifeleveling/ui/BodyMapData.kt")
open(kt_path, "w").write("\n".join(kt))

# ---- TypeScript
ts = [
    "// GERADO por tools/gerar-mapa-muscular.py. Não editar à mão.",
    "// Cada figura: caixa 100 x 200. back = costas.",
    "import type { Muscle } from '../game/models'",
    "",
    "export interface MuscleShape { muscle: Muscle; back: boolean; d: string }",
    f"export const BODY_SILHOUETTE = '{silhouette}'",
    "export const MUSCLE_SHAPES: MuscleShape[] = " + json.dumps(shapes, ensure_ascii=False, indent=1),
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
    svg.append(f'<path transform="translate({off},0)" d="{s["d"]}" fill="#3DA9FC55" stroke="#3DA9FC" stroke-width="0.7" stroke-linejoin="round"/>')
svg.append("</svg>")
open("/tmp/mapa.svg", "w").write("\n".join(svg))
print(f"{len(shapes)} formas")
