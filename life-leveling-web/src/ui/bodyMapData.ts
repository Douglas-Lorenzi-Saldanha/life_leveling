// GERADO por tools/gerar-mapa-muscular.py. Não editar à mão.
// Cada figura: caixa 100 x 200. back = costas.
import type { Muscle } from '../game/models'

export interface MuscleShape { muscle: Muscle; back: boolean; d: string }
export const BODY_SILHOUETTE = 'M50,4 L44,5 L41,10 L41,18 L44,24 L45,27 L37,30 L29,33 L25,38 L23,48 L22,60 L20,72 L19,86 L19,98 L18,104 L20,108 L23,104 L24,98 L28,84 L31,72 L34,62 L34,74 L33,90 L34,98 L34,118 L36,145 L36,160 L36,176 L37,190 L34,196 L45,196 L46,186 L46,168 L47,150 L48,128 L50,104 L50,104 L52,128 L53,150 L54,168 L54,186 L55,196 L66,196 L63,190 L64,176 L64,160 L64,145 L66,118 L66,98 L67,90 L66,74 L66,62 L69,72 L72,84 L76,98 L77,104 L80,108 L82,104 L81,98 L81,86 L80,72 L78,60 L77,48 L75,38 L71,33 L63,30 L55,27 L56,24 L59,18 L59,10 L56,5 L50,4 Z'
export const MUSCLE_SHAPES: MuscleShape[] = [
 {
  "muscle": "PESCOCO",
  "back": false,
  "d": "M45,23 L55,23 L56,29 L50,31 L44,29 Z"
 },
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
  "muscle": "SERRATIL",
  "back": false,
  "d": "M33,49 L38,49 L41,55 L36,56 L33,53 Z"
 },
 {
  "muscle": "SERRATIL",
  "back": false,
  "d": "M67,49 L62,49 L59,55 L64,56 L67,53 Z"
 },
 {
  "muscle": "OBLIQUOS",
  "back": false,
  "d": "M36,57 L42,58 L42,88 L38,87 L35,72 Z"
 },
 {
  "muscle": "OBLIQUOS",
  "back": false,
  "d": "M64,57 L58,58 L58,88 L62,87 L65,72 Z"
 },
 {
  "muscle": "FLEXORES_QUADRIL",
  "back": false,
  "d": "M36,89 L42,90 L46,97 L41,97 L35,96 Z"
 },
 {
  "muscle": "FLEXORES_QUADRIL",
  "back": false,
  "d": "M64,89 L58,90 L54,97 L59,97 L65,96 Z"
 },
 {
  "muscle": "QUADRICEPS",
  "back": false,
  "d": "M35,99 L42,98 L45,104 L45,128 L43,143 L38,143 L34,122 Z"
 },
 {
  "muscle": "QUADRICEPS",
  "back": false,
  "d": "M65,99 L58,98 L55,104 L55,128 L57,143 L62,143 L66,122 Z"
 },
 {
  "muscle": "ADUTORES",
  "back": false,
  "d": "M46,101 L49,104 L49,122 L47,126 L46,110 Z"
 },
 {
  "muscle": "ADUTORES",
  "back": false,
  "d": "M54,101 L51,104 L51,122 L53,126 L54,110 Z"
 },
 {
  "muscle": "PANTURRILHAS",
  "back": false,
  "d": "M36,152 L40,152 L40,170 L39,184 L37,184 L36,168 Z"
 },
 {
  "muscle": "PANTURRILHAS",
  "back": false,
  "d": "M64,152 L60,152 L60,170 L61,184 L63,184 L64,168 Z"
 },
 {
  "muscle": "TIBIAL",
  "back": false,
  "d": "M41,152 L46,152 L46,168 L44,186 L41,186 L41,168 Z"
 },
 {
  "muscle": "TIBIAL",
  "back": false,
  "d": "M59,152 L54,152 L54,168 L56,186 L59,186 L59,168 Z"
 },
 {
  "muscle": "PESCOCO",
  "back": true,
  "d": "M45,19 L55,19 L56,26 L44,26 Z"
 },
 {
  "muscle": "TRAPEZIO",
  "back": true,
  "d": "M43,27 L57,27 L63,35 L56,40 L50,48 L44,40 L37,35 Z"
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
  "muscle": "MEIO_COSTAS",
  "back": true,
  "d": "M40,39 L44,41 L49,49 L49,56 L44,53 L38,46 Z"
 },
 {
  "muscle": "MEIO_COSTAS",
  "back": true,
  "d": "M60,39 L56,41 L51,49 L51,56 L56,53 L62,46 Z"
 },
 {
  "muscle": "COSTAS",
  "back": true,
  "d": "M37,48 L44,55 L49,58 L49,72 L43,76 L37,64 L35,53 Z"
 },
 {
  "muscle": "COSTAS",
  "back": true,
  "d": "M63,48 L56,55 L51,58 L51,72 L57,76 L63,64 L65,53 Z"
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
  "muscle": "ABDUTORES",
  "back": true,
  "d": "M33,88 L38,89 L37,93 L35,101 L33,98 Z"
 },
 {
  "muscle": "ABDUTORES",
  "back": true,
  "d": "M67,88 L62,89 L63,93 L65,101 L67,98 Z"
 },
 {
  "muscle": "GLUTEOS",
  "back": true,
  "d": "M37,93 L49,93 L49,110 L43,114 L37,109 L35,101 Z"
 },
 {
  "muscle": "GLUTEOS",
  "back": true,
  "d": "M63,93 L51,93 L51,110 L57,114 L63,109 L65,101 Z"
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
