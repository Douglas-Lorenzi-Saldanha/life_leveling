// GERADO por tools/gerar-mapa-muscular.py. Não editar à mão.
// Cada figura: caixa 100 x 200. back = costas.
import type { Muscle } from '../game/models'

export interface MuscleShape { muscle: Muscle; back: boolean; d: string }
export const BODY_SILHOUETTE = 'M50,4 L44,5 L41,10 L41,18 L44,24 L45,27 L37,30 L29,33 L25,38 L23,48 L22,60 L20,72 L19,86 L19,98 L18,104 L20,108 L23,104 L24,98 L28,84 L31,72 L34,62 L34,74 L33,90 L34,98 L34,118 L36,145 L36,160 L36,176 L37,190 L34,196 L45,196 L46,186 L46,168 L47,150 L48,128 L50,104 L50,104 L52,128 L53,150 L54,168 L54,186 L55,196 L66,196 L63,190 L64,176 L64,160 L64,145 L66,118 L66,98 L67,90 L66,74 L66,62 L69,72 L72,84 L76,98 L77,104 L80,108 L82,104 L81,98 L81,86 L80,72 L78,60 L77,48 L75,38 L71,33 L63,30 L55,27 L56,24 L59,18 L59,10 L56,5 L50,4 Z'
export const MUSCLE_SHAPES: MuscleShape[] = [
 {
  "muscle": "OMBROS",
  "back": false,
  "d": "M29,35 L37,31 L40,36 L38,46 L31,51 L26,45 Z"
 },
 {
  "muscle": "OMBROS",
  "back": false,
  "d": "M71,35 L63,31 L60,36 L62,46 L69,51 L74,45 Z"
 },
 {
  "muscle": "PEITO",
  "back": false,
  "d": "M40,36 L49,35 L49,51 L43,54 L38,48 Z"
 },
 {
  "muscle": "PEITO",
  "back": false,
  "d": "M60,36 L51,35 L51,51 L57,54 L62,48 Z"
 },
 {
  "muscle": "BICEPS",
  "back": false,
  "d": "M26,48 L31,52 L32,62 L30,71 L25,69 L24,58 Z"
 },
 {
  "muscle": "BICEPS",
  "back": false,
  "d": "M74,48 L69,52 L68,62 L70,71 L75,69 L76,58 Z"
 },
 {
  "muscle": "ANTEBRACO",
  "back": false,
  "d": "M24,72 L30,73 L29,84 L27,97 L22,96 L21,84 Z"
 },
 {
  "muscle": "ANTEBRACO",
  "back": false,
  "d": "M76,72 L70,73 L71,84 L73,97 L78,96 L79,84 Z"
 },
 {
  "muscle": "ABDOMEN",
  "back": false,
  "d": "M43,57 L57,57 L57,90 L50,95 L43,90 Z"
 },
 {
  "muscle": "OBLIQUOS",
  "back": false,
  "d": "M36,55 L42,57 L42,90 L38,88 L35,72 Z"
 },
 {
  "muscle": "OBLIQUOS",
  "back": false,
  "d": "M64,55 L58,57 L58,90 L62,88 L65,72 Z"
 },
 {
  "muscle": "QUADRICEPS",
  "back": false,
  "d": "M36,99 L43,97 L49,103 L48,128 L45,143 L39,143 L35,122 Z"
 },
 {
  "muscle": "QUADRICEPS",
  "back": false,
  "d": "M64,99 L57,97 L51,103 L52,128 L55,143 L61,143 L65,122 Z"
 },
 {
  "muscle": "PANTURRILHAS",
  "back": false,
  "d": "M38,152 L45,152 L46,168 L43,186 L39,186 L37,168 Z"
 },
 {
  "muscle": "PANTURRILHAS",
  "back": false,
  "d": "M62,152 L55,152 L54,168 L57,186 L61,186 L63,168 Z"
 },
 {
  "muscle": "TRAPEZIO",
  "back": true,
  "d": "M43,27 L57,27 L63,35 L56,40 L50,52 L44,40 L37,35 Z"
 },
 {
  "muscle": "OMBROS",
  "back": true,
  "d": "M29,35 L37,34 L39,40 L36,47 L30,51 L26,45 Z"
 },
 {
  "muscle": "OMBROS",
  "back": true,
  "d": "M71,35 L63,34 L61,40 L64,47 L70,51 L74,45 Z"
 },
 {
  "muscle": "COSTAS",
  "back": true,
  "d": "M40,40 L49,52 L49,72 L43,76 L37,64 L36,50 Z"
 },
 {
  "muscle": "COSTAS",
  "back": true,
  "d": "M60,40 L51,52 L51,72 L57,76 L63,64 L64,50 Z"
 },
 {
  "muscle": "TRICEPS",
  "back": true,
  "d": "M26,48 L31,52 L32,62 L30,71 L25,69 L24,58 Z"
 },
 {
  "muscle": "TRICEPS",
  "back": true,
  "d": "M74,48 L69,52 L68,62 L70,71 L75,69 L76,58 Z"
 },
 {
  "muscle": "ANTEBRACO",
  "back": true,
  "d": "M24,72 L30,73 L29,84 L27,97 L22,96 L21,84 Z"
 },
 {
  "muscle": "ANTEBRACO",
  "back": true,
  "d": "M76,72 L70,73 L71,84 L73,97 L78,96 L79,84 Z"
 },
 {
  "muscle": "LOMBAR",
  "back": true,
  "d": "M44,76 L50,73 L56,76 L57,91 L43,91 Z"
 },
 {
  "muscle": "GLUTEOS",
  "back": true,
  "d": "M37,92 L49,93 L49,110 L43,114 L37,109 L35,100 Z"
 },
 {
  "muscle": "GLUTEOS",
  "back": true,
  "d": "M63,92 L51,93 L51,110 L57,114 L63,109 L65,100 Z"
 },
 {
  "muscle": "POSTERIORES",
  "back": true,
  "d": "M36,113 L43,116 L48,114 L47,135 L44,145 L39,145 L35,128 Z"
 },
 {
  "muscle": "POSTERIORES",
  "back": true,
  "d": "M64,113 L57,116 L52,114 L53,135 L56,145 L61,145 L65,128 Z"
 },
 {
  "muscle": "PANTURRILHAS",
  "back": true,
  "d": "M37,150 L46,150 L47,164 L44,182 L39,184 L36,166 Z"
 },
 {
  "muscle": "PANTURRILHAS",
  "back": true,
  "d": "M63,150 L54,150 L53,164 L56,182 L61,184 L64,166 Z"
 }
]
