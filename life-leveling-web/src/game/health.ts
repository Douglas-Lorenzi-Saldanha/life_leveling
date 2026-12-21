// Saúde: tipos de dieta, condições (diabetes etc.), avisos e lesões. Mesmas regras do Android.
// O app NÃO substitui médico, nutricionista ou fisioterapeuta: são travas de segurança e orientações gerais.
import type { BodyArea, Exercise, GameData, HealthCondition, Injury, Muscle } from './models'
import { AREA_INFO, MUSCLE_LABEL } from './models'
import { S, act, nextId, notify, today, update } from './game'
import { age } from './diet'

export const hasCondition = (c: HealthCondition, d: GameData = S.data) => d.dietProfile.conditions.includes(c)
export const hasDiabetes = (d: GameData = S.data) =>
  d.dietProfile.conditions.some(c => c === 'DIABETES_1' || c === 'DIABETES_2' || c === 'PRE_DIABETES')

/** Quando o jejum fica bloqueado no app (motivo), ou null. */
export function fastingBlockReason(d: GameData = S.data): string | null {
  const c = d.dietProfile.conditions
  const a = age(d.dietProfile)
  if (c.includes('GESTANTE')) return 'Jejum não é indicado na gestação. Converse com quem faz seu pré-natal.'
  if (c.includes('LACTANTE')) return 'Jejum não é indicado amamentando. Converse com seu médico ou nutricionista.'
  if (c.includes('TRANSTORNO_ALIMENTAR')) return 'Com histórico de transtorno alimentar, o jejum fica desligado no app. Converse com seu médico ou terapeuta.'
  if (a !== null && a < 18) return 'Jejum não é indicado para menores de 18 anos.'
  return null
}

export const fastingNeedsDoctor = (d: GameData = S.data) =>
  d.dietProfile.conditions.some(c => c === 'DIABETES_1' || c === 'DIABETES_2' || c === 'DOENCA_RENAL')

/** Sem déficit calórico nessas situações: a meta vira "manter". */
export const deficitBlocked = (d: GameData = S.data) =>
  d.dietProfile.conditions.some(c => c === 'GESTANTE' || c === 'LACTANTE' || c === 'TRANSTORNO_ALIMENTAR')

export const carbsToday = (d: GameData = S.data) => d.meals.filter(m => m.date === today()).reduce((a, m) => a + (m.carbs || 0), 0)
export const tracksCarbs = (d: GameData = S.data) => hasDiabetes(d) || d.dietProfile.style === 'LOW_CARB'

export const HEALTH_DISCLAIMER =
  'O Life Leveling não substitui médico ou nutricionista. Antes de começar uma dieta restritiva ou jejum, ' +
  'procure um profissional de saúde, principalmente se você tem alguma condição, usa remédios contínuos, está gestante ou amamentando.'

export const FAST_STOP_SIGNS =
  'Pare o jejum e coma se sentir tontura, tremor, suor frio, fraqueza forte, confusão, palpitação ou visão turva. ' +
  'Se os sintomas não passarem, procure atendimento.'

export const INJURY_ALERT =
  'Dor forte, inchaço, estalo com dor, formigamento ou dor que piora com o treino: pare e procure um ortopedista ou fisioterapeuta. ' +
  'O aviso do app só lembra de ter cuidado, não diz o que é seguro fazer.'

/** Orientações gerais pela condição e pelo tipo de alimentação. */
export function healthTips(d: GameData = S.data): [string, string][] {
  const p = d.dietProfile
  const c = p.conditions
  const t: [string, string][] = []
  if (hasDiabetes(d)) t.push(['Diabetes',
    'Prefira carboidratos integrais e com fibras, divididos ao longo do dia e junto com proteína. Registre os carboidratos das refeições. ' +
    'Siga as metas de glicemia e os horários de remédio do seu médico. Jejum só com liberação médica: há risco de hipoglicemia, principalmente com insulina.'])
  if (c.includes('HIPERTENSAO')) t.push(['Pressão alta',
    'Menos sal e ultraprocessados (embutidos, salgadinhos, temperos prontos, miojo). Mais frutas, verduras e legumes. Acompanhe a pressão com seu médico.'])
  if (c.includes('COLESTEROL')) t.push(['Colesterol',
    'Menos frituras e gordura de carne processada. Mais fibras (aveia, feijão, frutas), peixes e azeite. Os exames dizem se está funcionando.'])
  if (c.includes('DOENCA_RENAL')) t.push(['Rins',
    'Proteína, sal, potássio e líquidos podem precisar de limite. Por isso a meta de proteína fica desligada. Siga o nefrologista e o nutricionista.'])
  if (c.includes('GESTANTE') || c.includes('LACTANTE')) t.push(['Gestação / amamentação',
    'Nada de dieta restritiva ou jejum: o app não calcula déficit de calorias. Coma comida de verdade e siga o acompanhamento médico.'])
  if (c.includes('CELIACO')) t.push(['Doença celíaca',
    'Zero glúten (trigo, cevada, centeio e derivados). Cuidado com contaminação na cozinha e confira sempre o rótulo.'])
  if (c.includes('INTOLERANCIA_LACTOSE')) t.push(['Lactose',
    'Prefira versões sem lactose. Fique de olho no cálcio (vegetais verde-escuros, bebidas vegetais enriquecidas).'])
  if (c.includes('TRANSTORNO_ALIMENTAR')) t.push(['Cuidado com você',
    'O jejum e a meta de déficit ficam desligados. Se contar calorias ou se pesar te fizer mal, pare e converse com seu médico ou terapeuta.'])
  const style: Record<string, [string, string] | null> = {
    LOW_CARB: ['Low carb', 'Menos pães, massas e açúcar; mais proteína, vegetais e gorduras boas. Quem tem diabetes e usa remédio deve ajustar isso com o médico.'],
    VEGETARIANA: ['Vegetariana', 'Combine leguminosas (feijão, lentilha, grão-de-bico) com cereais, e inclua ovos e laticínios para bater a proteína. Vale checar ferro e B12.'],
    VEGANA: ['Vegana', 'Leguminosas, tofu e grãos em todas as refeições. A vitamina B12 precisa de suplemento: combine com um profissional.'],
    MEDITERRANEA: ['Mediterrânea', 'Base de vegetais, frutas, grãos integrais, leguminosas, peixe e azeite; pouca carne vermelha e ultraprocessados.'],
    SEM_GLUTEN: ['Sem glúten', 'Arroz, batata, mandioca, milho e aveia certificada. Confira rótulos: "contém glúten" é obrigatório na embalagem.'],
    SEM_LACTOSE: ['Sem lactose', 'Laticínios sem lactose ou bebidas vegetais enriquecidas com cálcio.'],
    EQUILIBRADA: null
  }
  const s = style[p.style]
  if (s) t.push(s)
  return t
}

// ------------------------------------------------------------- lesões

export const activeInjuries = (d: GameData = S.data) => d.injuries.filter(i => i.healedOn === null)
const injuryMuscles = (i: Injury): Muscle[] => [...AREA_INFO[i.area].muscles, ...(i.muscle ? [i.muscle] : [])]
export const injuredMuscles = (d: GameData = S.data) => new Set(activeInjuries(d).flatMap(injuryMuscles))
export const injuriesFor = (e: Exercise, d: GameData = S.data) =>
  activeInjuries(d).filter(i => injuryMuscles(i).some(m => e.muscles.includes(m)))

export const injuryLabel = (i: Injury) =>
  (i.area === 'MUSCULO' && i.muscle ? MUSCLE_LABEL[i.muscle] : AREA_INFO[i.area].label) + (i.side ? ` (${i.side.toLowerCase()})` : '')

export function addInjury(area: BodyArea, muscle: Muscle | null, side: string, note: string) {
  update(d => {
    if (area === 'MUSCULO' && !muscle) return d
    const i: Injury = { id: nextId(), area, muscle: area === 'MUSCULO' ? muscle : null, side, note: note.trim(), since: today(), healedOn: null }
    notify(`Lesão registrada: ${injuryLabel(i)}. Os treinos que usam essa região vão mostrar um aviso.`)
    return { ...d, injuries: [...d.injuries, i] }
  })
}

export const healInjury = (id: number) =>
  act('lesão', d => ({ ...d, injuries: d.injuries.map(i => (i.id === id ? { ...i, healedOn: today() } : i)) }))
export const deleteInjury = (id: number) => update(d => ({ ...d, injuries: d.injuries.filter(i => i.id !== id) }))
