// Pets: companheiros do Jogador. Ficha, foto, vacinas, plano de saúde e quests de cuidado que aumentam o vínculo.
// Mesmas regras do Android (GamePets.kt).
import type { Difficulty, Pet, PetSpecies, PetVaccine, Stat } from './models'
import { PET_SPECIES } from './models'
import { S, addQuest, nextId, notify, today, update } from './game'
import { daysBetween } from './dates'

const PHOTO_KEY = (id: number) => `ll_pet_${id}`
export const getPetPhoto = (id: number): string | null => { try { return localStorage.getItem(PHOTO_KEY(id)) } catch { return null } }
const ORIG_KEY = (id: number) => `ll_pet_orig_${id}`
export const getPetPhotoOriginal = (id: number): string | null => { try { return localStorage.getItem(ORIG_KEY(id)) } catch { return null } }
/** Grava a foto (e a original sem estilo, se vier). null apaga as duas. */
export function setPetPhoto(id: number, dataUrl: string | null, original?: string | null) {
  try {
    if (dataUrl) localStorage.setItem(PHOTO_KEY(id), dataUrl); else { localStorage.removeItem(PHOTO_KEY(id)); localStorage.removeItem(ORIG_KEY(id)) }
    if (dataUrl && original) localStorage.setItem(ORIG_KEY(id), original)
  } catch { notify('Sem espaço para guardar a foto neste navegador.') }
  update(d => ({ ...d, pets: d.pets.map(p => (p.id === id ? { ...p, photoVersion: Date.now() } : p)) }))
}

export const emptyPet = (): Pet => ({
  id: 0, name: '', species: 'GATO', breed: '', sex: '', birthDate: '', weightKg: 0, neutered: false, microchip: '', insurance: '',
  insuranceNotes: '', vet: '', vetPhone: '', vaccines: [], notes: '', bond: 0, photoVersion: 0
})

/** Salva a ficha. Devolve o id (novo ou o mesmo). */
export function savePet(p: Pet): number {
  if (!p.name.trim()) return 0
  const pet = { ...p, name: p.name.trim(), weightKg: Math.min(150, Math.max(0, p.weightKg)) }
  if (p.id === 0) {
    const id = nextId()
    update(d => ({ ...d, pets: [...d.pets, { ...pet, id }] }))
    notify(`${pet.name} entrou para a party! Agora é seu companheiro.`)
    return id
  }
  update(d => ({ ...d, pets: d.pets.map(x => (x.id === p.id ? pet : x)) }))
  return p.id
}

export function deletePet(id: number) {
  try { localStorage.removeItem(PHOTO_KEY(id)); localStorage.removeItem(ORIG_KEY(id)) } catch { /* nada */ }
  update(d => ({ ...d, pets: d.pets.filter(p => p.id !== id), quests: d.quests.filter(q => q.petId !== id) }))
}

/** Nível do vínculo: a cada 10 cuidados, +1. */
export const petBondLevel = (p: Pet) => Math.floor(p.bond / 10) + 1
export function petBondTitle(p: Pet): string {
  return ['Conhecido', 'Colega', 'Amigo', 'Parceiro', 'Fiel escudeiro'][petBondLevel(p) - 1] ?? 'Companheiro lendário'
}

export function petAgeText(p: Pet): string {
  if (!p.birthDate) return ''
  const days = daysBetween(p.birthDate, today())
  if (days === null || days < 0) return ''
  const months = Math.floor(days / 30.44)
  if (months < 1) return 'menos de 1 mês'
  if (months < 12) return `${months} mes(es)`
  return `${Math.floor(months / 12)} ano(s)${months % 12 > 0 ? ` e ${months % 12} mes(es)` : ''}`
}

export function addVaccine(petId: number, name: string, date: string, nextDate: string | null) {
  if (!name.trim()) return
  const v: PetVaccine = { id: nextId(), name: name.trim(), date, nextDate }
  update(d => ({ ...d, pets: d.pets.map(p => (p.id === petId ? { ...p, vaccines: [...p.vaccines, v].sort((a, b) => b.date.localeCompare(a.date)) } : p)) }))
}
export const deleteVaccine = (petId: number, vid: number) =>
  update(d => ({ ...d, pets: d.pets.map(p => (p.id === petId ? { ...p, vaccines: p.vaccines.filter(v => v.id !== vid) } : p)) }))

/** Doses que vencem em até [days] dias (ou já venceram), só a mais recente de cada nome. */
export function dueVaccines(p: Pet, days = 30): [PetVaccine, number][] {
  const latest = new Map<string, PetVaccine>()
  for (const v of p.vaccines) { const k = v.name.toLowerCase(); const cur = latest.get(k); if (!cur || v.date > cur.date) latest.set(k, v) }
  const out: [PetVaccine, number][] = []
  for (const v of latest.values()) {
    if (!v.nextDate) continue
    const left = daysBetween(today(), v.nextDate)
    if (left !== null && left <= days) out.push([v, left])
  }
  return out.sort((a, b) => a[1] - b[1])
}

/** Modelos de cuidados: viram quests ligadas ao pet. */
export interface PetCare { title: string; daily: boolean; recur: string; stat: Stat; difficulty: Difficulty; species: PetSpecies[] }
const ALL = PET_SPECIES
const GC: PetSpecies[] = ['GATO', 'CACHORRO']
export const PET_CARE: PetCare[] = [
  { title: 'Dar comida', daily: true, recur: '', stat: 'DISCIPLINA', difficulty: 'E', species: ALL },
  { title: 'Trocar a água', daily: true, recur: '', stat: 'DISCIPLINA', difficulty: 'E', species: ALL.filter(s => s !== 'PEIXE') },
  { title: 'Limpar a caixa de areia', daily: true, recur: '', stat: 'DISCIPLINA', difficulty: 'E', species: ['GATO'] },
  { title: 'Passear', daily: true, recur: '', stat: 'VITALIDADE', difficulty: 'D', species: ['CACHORRO'] },
  { title: 'Brincar 15 minutos', daily: true, recur: '', stat: 'AGILIDADE', difficulty: 'E', species: GC },
  { title: 'Escovar o pelo', daily: false, recur: 'SEMANAL', stat: 'DISCIPLINA', difficulty: 'E', species: GC },
  { title: 'Limpar a gaiola / aquário / terrário', daily: false, recur: 'SEMANAL', stat: 'DISCIPLINA', difficulty: 'D', species: ['AVE', 'PEIXE', 'ROEDOR', 'REPTIL'] },
  { title: 'Lavar o pote e o comedouro', daily: false, recur: 'SEMANAL', stat: 'DISCIPLINA', difficulty: 'E', species: ALL },
  { title: 'Cortar as unhas', daily: false, recur: 'MENSAL', stat: 'DISCIPLINA', difficulty: 'D', species: GC },
  { title: 'Antipulgas', daily: false, recur: 'MENSAL', stat: 'DISCIPLINA', difficulty: 'D', species: GC },
  { title: 'Vermífugo', daily: false, recur: 'MENSAL', stat: 'DISCIPLINA', difficulty: 'D', species: GC },
  { title: 'Banho', daily: false, recur: 'MENSAL', stat: 'DISCIPLINA', difficulty: 'C', species: ['CACHORRO'] },
  { title: 'Comprar ração', daily: false, recur: 'MENSAL', stat: 'DISCIPLINA', difficulty: 'E', species: GC },
  { title: 'Comprar areia', daily: false, recur: 'MENSAL', stat: 'DISCIPLINA', difficulty: 'E', species: ['GATO'] },
  { title: 'Consulta no veterinário (check-up)', daily: false, recur: 'ANUAL', stat: 'DISCIPLINA', difficulty: 'B', species: ALL },
  { title: 'Vacina anual (V4/V5, V8/V10, antirrábica)', daily: false, recur: 'ANUAL', stat: 'DISCIPLINA', difficulty: 'B', species: GC }
]
export const petCareFor = (s: PetSpecies) => PET_CARE.filter(c => c.species.includes(s))

/** Cria as quests de cuidado escolhidas para o pet. */
export function addPetCare(pet: Pet, items: PetCare[]) {
  for (const t of items) addQuest(`${t.title} (${pet.name})`, t.stat, t.difficulty, t.daily, 1, [], null, t.recur, pet.id)
  if (items.length) notify(`${items.length} cuidado(s) de ${pet.name} viraram quests. Cada um feito aumenta o vínculo.`)
}

export const petQuests = (id: number) => S.data.quests.filter(q => q.petId === id)
