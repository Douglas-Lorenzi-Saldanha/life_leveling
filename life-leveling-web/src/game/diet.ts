// Dieta, peso, água, jejum, estudos e inventário. Mesmas regras do Android.
import type { DietProfile, ExpenseCategory, GameData, Item, MealType, ShoppingItem } from './models'
import { ACTIVITY_INFO, GOAL_INFO, MEAL_LABEL } from './models'
import { S, act, addLog, clamp, fmtKg, gainXp, gainXpSplit, nextId, notify, today, update, hooks } from './game'
import { daysBetween, weekId, yearsBetween } from './dates'
import { deficitBlocked, fastingBlockReason } from './health'

// ------------------------------------------------------------------- peso

export function logWeight(kg: number) {
  act('peso', d0 => {
    if (!(kg > 20) || kg > 400) return d0
    const t = today()
    const first = !d0.weights.some(w => w.date === t)
    const d = { ...d0, weights: [...d0.weights.filter(w => w.date !== t), { date: t, kg }].sort((a, b) => a.date.localeCompare(b.date)) }
    const bb = bmi(d0), ba = bmi(d)
    const before = bb === null ? null : bmiClass(bb), after = ba === null ? null : bmiClass(ba)
    if (after && after !== before) notify(after === 'ADEQUADO' ? '[SISTEMA] Seu IMC entrou na faixa de peso adequado! 🎯' : `[SISTEMA] IMC: ${BMI_INFO[after].label}. Veja o painel IMC na Dieta.`)
    return first ? gainXp(d, 10, 'VITALIDADE', `Pesagem registrada: ${fmtKg(kg)}`) : addLog(d, `Pesagem corrigida: ${fmtKg(kg)}`)
  })
}

export const setWeightGoal = (kg: number) => update(d => ({ ...d, weightGoal: Math.max(0, kg) }))

// ------------------------------------------------------------------- água

export const waterToday = (d: GameData = S.data) => (d.waterDate === today() ? d.waterMl : 0)

/** Soma água em ml (negativo corrige). Bater a meta do dia dá XP uma vez. */
export function addWaterMl(delta: number) {
  update(d0 => {
    const t = today()
    const ml = clamp((d0.waterDate === t ? d0.waterMl : 0) + delta, 0, 10_000)
    let d = { ...d0, waterDate: t, waterMl: ml, waterCups: Math.floor(ml / Math.max(1, d0.settings.cupMl)) }
    if (ml >= d.waterGoalMl && d.waterRewardDate !== t) {
      d = gainXp({ ...d, waterRewardDate: t }, 15, 'VITALIDADE', 'Meta de água do dia')
    } else if (delta > 0) hooks.play('check', 0.6)
    return d
  })
}

/** Copos inteiros (tamanho do copo nas configurações). */
export const addWater = (cups: number) => addWaterMl(cups * S.data.settings.cupMl)

export const setWaterGoalMl = (ml: number) => update(d => ({ ...d, waterGoalMl: clamp(ml, 500, 6000) }))
export const setCupMl = (ml: number) => update(d => ({ ...d, settings: { ...d.settings, cupMl: clamp(ml, 50, 1000) } }))

/** 750 ml / 1,5 L */
export const fmtMl = (ml: number) => (ml >= 1000 ? `${(ml / 1000).toFixed(1).replace('.', ',').replace(',0', '')} L` : `${ml} ml`)

// ------------------------------------------------------------------- IMC

export type BmiClass = 'ABAIXO' | 'ADEQUADO' | 'SOBREPESO' | 'OBESIDADE_1' | 'OBESIDADE_2' | 'OBESIDADE_3'
export const BMI_INFO: Record<BmiClass, { label: string; alert: string | null }> = {
  ABAIXO: { label: 'Abaixo do peso', alert: 'Seu IMC está abaixo do adequado. Vale conversar com um médico ou nutricionista para ganhar peso com saúde.' },
  ADEQUADO: { label: 'Peso adequado', alert: null },
  SOBREPESO: { label: 'Sobrepeso', alert: 'Seu IMC indica sobrepeso. Pequenas mudanças constantes (comida de verdade, água, treino) fazem diferença.' },
  OBESIDADE_1: { label: 'Obesidade grau I', alert: 'Seu IMC indica obesidade grau I. O acompanhamento de um médico ou nutricionista ajuda muito.' },
  OBESIDADE_2: { label: 'Obesidade grau II', alert: 'Seu IMC indica obesidade grau II. Procure acompanhamento médico para emagrecer com segurança.' },
  OBESIDADE_3: { label: 'Obesidade grau III', alert: 'Seu IMC indica obesidade grau III. Procure acompanhamento médico: é a forma mais segura de mudar esse quadro.' }
}

export function bmi(d: GameData = S.data): number | null {
  const kg = d.weights[d.weights.length - 1]?.kg
  const h = d.dietProfile.heightCm / 100
  return kg === undefined || h < 1 ? null : kg / (h * h)
}

/** Faixas da Organização Mundial da Saúde para adultos. */
export function bmiClass(v: number): BmiClass {
  if (v < 18.5) return 'ABAIXO'
  if (v < 25) return 'ADEQUADO'
  if (v < 30) return 'SOBREPESO'
  if (v < 35) return 'OBESIDADE_1'
  if (v < 40) return 'OBESIDADE_2'
  return 'OBESIDADE_3'
}

export function healthyWeightRange(heightCm: number = S.data.dietProfile.heightCm): [number, number] | null {
  const h = heightCm / 100
  return h < 1 ? null : [18.5 * h * h, 24.9 * h * h]
}

// --------------------------------------------------------------- calorias

export function age(p: DietProfile = S.data.dietProfile): number | null {
  const a = yearsBetween(p.birthDate, today())
  return a !== null && a >= 12 && a <= 110 ? a : null
}

export const currentWeight = (d: GameData = S.data) => d.weights[d.weights.length - 1]?.kg ?? null

/** Taxa metabólica basal (Mifflin-St Jeor). */
export function bmr(d: GameData = S.data): number | null {
  const p = d.dietProfile
  const w = currentWeight(d)
  const a = age(p)
  if (w === null || a === null || p.heightCm < 100) return null
  return Math.trunc(10 * w + 6.25 * p.heightCm - 5 * a + (p.sex === 'MASCULINO' ? 5 : -161))
}

export function tdee(d: GameData = S.data): number | null {
  const b = bmr(d)
  return b === null ? null : Math.trunc(b * ACTIVITY_INFO[d.dietProfile.activity].factor)
}

export function calorieFloor(d: GameData = S.data): number {
  const minimum = d.dietProfile.sex === 'MASCULINO' ? 1500 : 1200
  return Math.max(minimum, bmr(d) ?? minimum)
}

export const exerciseKcalToday = (d: GameData = S.data) => (d.hcDate === today() ? d.hcActiveKcal : 0)

export function calorieTarget(d: GameData = S.data): number | null {
  const t = tdee(d)
  if (t === null) return null
  // Gestação, amamentação ou histórico de transtorno alimentar: sem déficit (meta = manter).
  const noDeficit = deficitBlocked(d) && d.dietProfile.goal === 'EMAGRECER'
  let target = t + (noDeficit ? 0 : GOAL_INFO[d.dietProfile.goal].delta)
  if (d.dietProfile.goal === 'EMAGRECER') target = Math.max(target, calorieFloor(d))
  if (d.dietProfile.addExerciseKcal) target += exerciseKcalToday(d)
  return target
}

export const kcalToday = (d: GameData = S.data) => d.meals.filter(m => m.date === today()).reduce((a, m) => a + m.kcal, 0)
export const proteinToday = (d: GameData = S.data) => d.meals.filter(m => m.date === today()).reduce((a, m) => a + m.protein, 0)

/** Meta de proteína (g/dia), sem superestimar com sobrepeso. */
export function proteinTarget(d: GameData = S.data): number | null {
  // Doença nos rins: a proteína precisa ser definida pelo médico/nutricionista.
  if (d.dietProfile.conditions.includes('DOENCA_RENAL')) return null
  const current = currentWeight(d)
  if (current === null) return null
  const h = d.dietProfile.heightCm / 100
  const base = d.weightGoal > 0 ? d.weightGoal : h > 1 ? Math.min(current, 25 * h * h) : current
  const factor = d.dietProfile.goal === 'EMAGRECER' ? 1.6 : d.dietProfile.goal === 'MANTER' ? 1.2 : 1.8
  return Math.round(base * factor)
}

// altura fora de 54 a 280 cm não é aceita (evita IMC e calorias absurdos)
export const saveDietProfile = (p: DietProfile) => update(d => ({ ...d, dietProfile: { ...p, heightCm: p.heightCm >= 54 && p.heightCm <= 280 ? p.heightCm : 0 } }))

export function saveFood(name: string, kcal: number, protein = 0) {
  update(d => (!name.trim() || d.savedFoods.some(f => f.name.toLowerCase() === name.trim().toLowerCase())
    ? d : { ...d, savedFoods: [...d.savedFoods, { id: nextId(), name: name.trim(), kcal, protein }] }))
}

export const deleteFood = (id: number) => update(d => ({ ...d, savedFoods: d.savedFoods.filter(f => f.id !== id) }))

export function closeCalorieDay() {
  act('dia de calorias', d0 => {
    const target = calorieTarget(d0)
    if (target === null || d0.calorieDayClosed === today()) return d0
    const kcal = kcalToday(d0)
    if (kcal === 0) { notify('Registre suas refeições com as calorias antes de fechar o dia.'); return d0 }
    if (kcal < target * 0.7) {
      notify('Você comeu bem menos que a meta. Comer muito pouco também atrapalha: dá fome, cansaço e efeito sanfona.')
      return addLog({ ...d0, calorieDayClosed: today() }, `Dia fechado abaixo da meta (${kcal} de ${target} kcal)`)
    }
    if (kcal <= target + 100) return gainXp({ ...d0, calorieDayClosed: today() }, 30, 'VITALIDADE', `Dia dentro da meta (${kcal} de ${target} kcal)`)
    notify(`Passou ${kcal - target} kcal da meta hoje. Sem drama: amanhã é outro dia.`)
    return addLog({ ...d0, calorieDayClosed: today() }, `Dia acima da meta (${kcal} de ${target} kcal)`)
  })
}

/** pantryIds: itens da despensa usados (1 unidade de cada sai do inventário). */
export function addMeal(type: MealType, description: string, healthy: boolean, kcal = 0, protein = 0, carbs = 0, pantryIds: number[] = []) {
  act('refeição', d0 => {
    const used = pantryIds.map(id => d0.items.find(i => i.id === id)).filter((i): i is Item => !!i)
    const desc = description.trim() || used.map(i => i.name).join(', ')
    const m = { id: nextId(), date: today(), type, description: desc, healthy, kcal: Math.max(0, kcal), protein: Math.max(0, protein), carbs: Math.max(0, carbs) }
    let d: GameData = { ...d0, meals: [m, ...d0.meals] }
    for (const i of used) d = useItem(d, i.id)
    return healthy
      ? gainXp(d, 10, 'VITALIDADE', `Refeição de verdade: ${MEAL_LABEL[type]}`)
      : gainXp(d, 2, 'DISCIPLINA', `Registro honesto: ${MEAL_LABEL[type]}`)
  })
}

export const deleteMeal = (id: number) => update(d => ({ ...d, meals: d.meals.filter(m => m.id !== id) }))

export function mealPrepDone() {
  act('marmita', d0 => {
    const w = weekId()
    return d0.mealPrepWeek === w ? d0 : gainXp({ ...d0, mealPrepWeek: w }, 50, 'DISCIPLINA', 'Comida da semana preparada')
  })
}

// ------------------------------------------------------------------ jejum

export function startFast(hours: number) {
  update(d => {
    if (d.activeFast) return d
    const block = fastingBlockReason(d)
    if (block) { notify(block); return d }
    const h = clamp(hours, 12, 18)
    notify(`Jejum de ${h}h iniciado.`)
    return { ...d, activeFast: { id: nextId(), start: Date.now(), end: null, targetHours: h } }
  })
}

export function endFast() {
  act('jejum', d0 => {
    const f = d0.activeFast
    if (!f) return d0
    const end = Date.now()
    const hours = (end - f.start) / 3_600_000
    const d = { ...d0, activeFast: null, fasts: [{ ...f, end }, ...d0.fasts].slice(0, 60) }
    return hours >= f.targetHours
      ? gainXpSplit(d, 30, { DISCIPLINA: 50, VITALIDADE: 50 }, `Jejum de ${f.targetHours}h concluído`)
      : addLog(d, `Jejum encerrado com ${hours.toFixed(1).replace('.', ',')}h (meta ${f.targetHours}h)`)
  })
}

export const cancelFast = () => update(d => ({ ...d, activeFast: null }))

// ---------------------------------------------------------------- estudos

export const studyXp = (minutes: number, questions: number) => clamp(minutes, 5, 120) + clamp(questions, 0, 100) * 2

export function addSubject(name: string) {
  update(d => {
    const n = name.trim()
    return !n || d.subjects.some(s => s.toLowerCase() === n.toLowerCase()) ? d : { ...d, subjects: [...d.subjects, n] }
  })
}

export const deleteSubject = (name: string) => update(d => ({ ...d, subjects: d.subjects.filter(s => s !== name) }))

export function logStudy(subject: string, minutes: number, questions: number) {
  act('estudo', d0 => {
    const s = { id: nextId(), date: today(), subject, minutes, questions }
    const extra = questions > 0 ? `, ${questions} questões` : ''
    return gainXp({ ...d0, studySessions: [s, ...d0.studySessions] }, studyXp(minutes, questions), 'INTELIGENCIA', `Estudo: ${subject} (${minutes} min${extra})`)
  })
}

export const deleteStudy = (id: number) => update(d => ({ ...d, studySessions: d.studySessions.filter(s => s.id !== id) }))

export function addExam(subject: string, title: string, date: string) {
  update(d => (!title.trim() ? d : { ...d, exams: [...d.exams, { id: nextId(), subject, title: title.trim(), date, done: false }].sort((a, b) => a.date.localeCompare(b.date)) }))
}

export function completeExam(id: number) {
  act('prova', d0 => {
    const e = d0.exams.find(x => x.id === id)
    if (!e || e.done) return d0
    return gainXp({ ...d0, exams: d0.exams.map(x => (x.id === id ? { ...x, done: true } : x)) }, 50, 'INTELIGENCIA', `Prova/entrega concluída: ${e.title}`)
  })
}

export const deleteExam = (id: number) => update(d => ({ ...d, exams: d.exams.filter(e => e.id !== id) }))
export const daysUntil = (iso: string) => daysBetween(today(), iso) ?? 0

// ------------------------------------------------------------- inventário

export function saveItem(item: Item) {
  act('item', d0 => {
    if (!item.name.trim()) return d0
    if (d0.items.some(i => i.id === item.id)) return { ...d0, items: d0.items.map(i => (i.id === item.id ? item : i)) }
    const newItem = { ...item, id: nextId(), addedAt: today() }
    const d = { ...d0, items: [newItem, ...d0.items] }
    const addedToday = d0.items.filter(i => i.addedAt === today()).length
    return addedToday < 10 ? gainXp(d, 3, 'DISCIPLINA', `Item catalogado: ${item.name.trim()}`) : addLog(d, `Item catalogado: ${item.name.trim()}`)
  })
}

export const deleteItem = (id: number) => update(d => ({ ...d, items: d.items.filter(i => i.id !== id) }))

export const daysToExpiry = (item: Item): number | null => (item.expiry ? daysBetween(today(), item.expiry) : null)
export const isExpired = (item: Item) => (daysToExpiry(item) ?? 1) < 0

export function expiringItems(days = 3, d: GameData = S.data): Item[] {
  return d.items.filter(i => (daysToExpiry(i) ?? Infinity) <= days).sort((a, b) => (daysToExpiry(a) ?? 0) - (daysToExpiry(b) ?? 0))
}

export function discardItem(id: number) {
  act('jogar fora', d => {
    const item = d.items.find(i => i.id === id)
    if (!item) return d
    const why = isExpired(item) ? ' (vencido)' : ''
    notify(`${item.name} foi para o lixo.${why}`)
    return addLog({ ...d, items: d.items.filter(i => i.id !== id) }, `Jogado fora: ${item.name}${why}`)
  })
}

export function consumeItem(id: number) {
  act('consumir', d => useItem(d, id))
}

/**
 * Usa 1 unidade do item. Alimento que acaba vai sozinho para a lista de compras.
 * Usado também pela refeição da Dieta que pega itens da despensa. Igual ao Android.
 */
export function useItem(d: GameData, id: number): GameData {
  const item = d.items.find(i => i.id === id)
  if (!item) return d
  const items = item.quantity > 1 ? d.items.map(i => (i.id === id ? { ...i, quantity: i.quantity - 1 } : i)) : d.items.filter(i => i.id !== id)
  let out = addLog({ ...d, items }, `Consumido: ${item.name}`)
  if (item.quantity <= 1 && item.category === 'ALIMENTOS' && !out.shopping.some(s => s.name.toLowerCase() === item.name.toLowerCase())) {
    out = { ...out, shopping: [...out.shopping, { id: nextId(), name: item.name, category: item.category, quantity: 1, notes: '', addedAt: today() }] }
    notify(`Acabou ${item.name}: foi para a lista de compras.`)
  }
  return out
}

// ------------------------------------------------- lista de compras

export function saveShopping(s: ShoppingItem) {
  update(d => {
    if (!s.name.trim()) return d
    const c = { ...s, name: s.name.trim(), quantity: Math.min(999, Math.max(1, Math.round(s.quantity))), notes: s.notes.trim() }
    return d.shopping.some(x => x.id === s.id)
      ? { ...d, shopping: d.shopping.map(x => (x.id === s.id ? c : x)) }
      : { ...d, shopping: [...d.shopping, { ...c, id: nextId(), addedAt: today() }] }
  })
}

export const deleteShopping = (id: number) => update(d => ({ ...d, shopping: d.shopping.filter(s => s.id !== id) }))

/** Põe um item do inventário na lista de compras (se ainda não estiver). */
export function addToShopping(item: Item) {
  update(d => {
    if (d.shopping.some(s => s.name.toLowerCase() === item.name.toLowerCase())) {
      notify(`${item.name} já está na lista de compras.`)
      return d
    }
    notify(`🛒 ${item.name} foi para a lista de compras.`)
    return { ...d, shopping: [...d.shopping, { id: nextId(), name: item.name, category: item.category, quantity: 1, notes: '', addedAt: today() }] }
  })
}

/**
 * Comprou: sai da lista e entra no inventário. Se já existe um item com o mesmo nome e categoria,
 * soma a quantidade (e atualiza a validade, se informada).
 */
export function buyShopping(id: number, expiry: string | null = null) {
  act('compra', d0 => {
    const s = d0.shopping.find(x => x.id === id)
    if (!s) return d0
    const same = d0.items.find(i => i.name.toLowerCase() === s.name.toLowerCase() && i.category === s.category)
    const items = same
      ? d0.items.map(i => (i.id === same.id ? { ...i, quantity: i.quantity + s.quantity, expiry: expiry ?? i.expiry } : i))
      : [{ id: nextId(), name: s.name, category: s.category, quantity: s.quantity, value: 0, location: '', notes: s.notes, addedAt: today(), expiry, kcal: 0, protein: 0 }, ...d0.items]
    notify(`🛒 ${s.name} foi para o inventário.`)
    return addLog({ ...d0, items, shopping: d0.shopping.filter(x => x.id !== id) }, `Comprado: ${s.name} (${s.quantity})`)
  })
}

/** Alimentos do inventário que dá para usar numa refeição. */
export const pantry = (d: GameData = S.data) =>
  d.items.filter(i => i.category === 'ALIMENTOS' && i.quantity > 0 && !isExpired(i)).sort((a, b) => a.name.toLowerCase().localeCompare(b.name.toLowerCase()))

// ------------------------------------------------- comida pelo código de barras

export interface FoodInfo { name: string; kcalPer100: number | null; proteinPer100: number | null; servingG: number | null }

/** Busca o produto no Open Food Facts (base aberta e gratuita). */
export async function lookupFood(code: string): Promise<FoodInfo | null> {
  const url = `https://world.openfoodfacts.org/api/v2/product/${encodeURIComponent(code)}.json?fields=product_name,product_name_pt,brands,nutriments,serving_quantity`
  const r = await fetch(url)
  if (!r.ok) return null
  const j = await r.json()
  if (j.status !== 1 || !j.product) return null
  const p = j.product
  const n = p.nutriments ?? {}
  const kcal = typeof n['energy-kcal_100g'] === 'number' ? n['energy-kcal_100g'] : typeof n.energy_100g === 'number' ? n.energy_100g / 4.184 : null
  const name = [p.product_name_pt || p.product_name, p.brands?.split(',')[0]].filter(Boolean).join(' · ')
  return {
    name: name || `Produto ${code}`,
    kcalPer100: kcal !== null ? Math.round(kcal) : null,
    proteinPer100: typeof n.proteins_100g === 'number' ? n.proteins_100g : null,
    servingG: typeof p.serving_quantity === 'number' ? p.serving_quantity : Number(p.serving_quantity) || null
  }
}

export type { ExpenseCategory }
