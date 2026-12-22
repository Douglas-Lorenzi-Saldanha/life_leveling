// Pets: companheiros do Jogador, com ficha, foto, saúde, vacinas e quests de cuidado (igual ao Android).
import { useState } from 'preact/hooks'
import * as G from '../game/game'
import * as P from '../game/pets'
import type { Pet, PetSpecies } from '../game/models'
import { PET_SPECIES, SPECIES_INFO } from '../game/models'
import { addDays } from '../game/dates'
import { Btn, Chip, Chips, DateField, Dialog, Divider, Field, Hint, Panel, SwitchRow, SysIcon, useGame } from './components'
import { PhotoEditor, PhotoFrame } from './PhotoEditor'

const br = (iso: string) => `${iso.substring(8, 10)}/${iso.substring(5, 7)}/${iso.substring(0, 4)}`

export function PetsScreen() {
  const d = useGame()
  const [editing, setEditing] = useState<Pet | null>(null)
  const [careFor, setCareFor] = useState<Pet | null>(null)
  return (
    <div>
      <Panel title="COMPANHEIROS" accent="var(--gold)">
        {d.pets.length === 0 && <Hint>Cadastre seus pets como companheiros da party: ficha, foto, plano de saúde, vacinas e lembretes. Cada cuidado feito (comida, água, caixa de areia...) vira XP para você e aumenta o vínculo com ele.</Hint>}
        <Btn full solid color="var(--gold)" onClick={() => setEditing(P.emptyPet())}>+ Novo companheiro</Btn>
      </Panel>
      {d.pets.map(p => <PetCard key={p.id} p={p} onEdit={() => setEditing(p)} onCare={() => setCareFor(p)} />)}
      {editing && <PetDialog p={editing} onClose={() => setEditing(null)} onCreated={id => { const n = G.S.data.pets.find(x => x.id === id); if (n) setCareFor(n) }} />}
      {careFor && <PetCareDialog p={careFor} onClose={() => setCareFor(null)} />}
    </div>
  )
}

function PetCard(props: { p: Pet; onEdit: () => void; onCare: () => void }) {
  const p = props.p
  const d = useGame()
  const [vaccine, setVaccine] = useState(false)
  const [del, setDel] = useState(false)
  const photo = P.getPetPhoto(p.id)
  const quests = d.quests.filter(q => q.petId === p.id)
  const info = [P.petAgeText(p), p.sex, p.weightKg > 0 ? `${p.weightKg.toFixed(1).replace('.', ',')} kg` : '', p.neutered ? 'castrado(a)' : ''].filter(Boolean)
  const [photoMenu, setPhotoMenu] = useState(false)
  return (
    <Panel title={p.name.toUpperCase()} accent="var(--gold)">
      <div class="row top" style={{ gap: '12px' }}>
        <PhotoFrame photo={photo} icon={SPECIES_INFO[p.species].icon} color="var(--gold)" size={84} alt={`Foto de ${p.name}`} onClick={() => setPhotoMenu(true)} />
        <div class="grow">
          <div class="row" style={{ gap: '6px' }}><SysIcon name={SPECIES_INFO[p.species].icon} size={18} glow="var(--gold)" /><b>{[SPECIES_INFO[p.species].label, p.breed].filter(Boolean).join(' · ')}</b></div>
          {info.length > 0 && <div class="muted small">{info.join(' · ')}</div>}
          <div class="gold bold small" style={{ marginTop: '6px' }}>VÍNCULO Nv {P.petBondLevel(p)} · {P.petBondTitle(p)}</div>
          <div class="sys-bar" style={{ '--c': 'var(--gold)' } as Record<string, string>}><i style={{ width: `${(p.bond % 10) * 10}%` }} /></div>
          <div class="muted tiny">{p.bond} cuidado(s) feitos</div>
        </div>
      </div>
      {P.dueVaccines(p).map(([v, left]) => (
        <div class={`${left <= 0 ? 'red' : 'orange'} bold small`}>{left < 0 ? `⚠ ${v.name}: atrasada há ${-left} dia(s)` : left === 0 ? `⚠ ${v.name}: é hoje` : `${v.name}: em ${left} dia(s)`}</div>
      ))}
      <Divider title="SAÚDE" accent="var(--gold)" />
      {p.insurance && <div class="small"><SysIcon name="plano" size={16} glow="var(--green)" /> Plano: {p.insurance}</div>}
      {p.insuranceNotes && <div class="muted small">{p.insuranceNotes}</div>}
      {(p.vet || p.vetPhone) && <div class="small"><SysIcon name="vet" size={16} /> {[p.vet, p.vetPhone].filter(Boolean).join(' · ')}</div>}
      {p.microchip && <div class="small"><SysIcon name="chip" size={16} /> Microchip: {p.microchip}</div>}
      {p.notes && <div class="muted small">{p.notes}</div>}
      <div class="muted small" style={{ marginTop: '6px' }}>Vacinas e remédios</div>
      {p.vaccines.length === 0 && <Hint>Nenhuma registrada. Registre a última dose e a próxima: o app avisa quando estiver perto.</Hint>}
      {p.vaccines.slice(0, 8).map(v => (
        <div class="row" style={{ gap: '6px', margin: '2px 0' }}>
          <SysIcon name="vacina" size={16} />
          <div class="grow"><div class="small">{v.name}</div><div class="muted tiny">tomou {br(v.date)}{v.nextDate ? ` · próxima ${br(v.nextDate)}` : ''}</div></div>
          <button class="icon-btn" aria-label="Apagar" onClick={() => P.deleteVaccine(p.id, v.id)}>✕</button>
        </div>
      ))}
      <Btn full color="var(--green)" onClick={() => setVaccine(true)}>+ Vacina ou remédio</Btn>
      <Divider title="CUIDADOS" accent="var(--gold)" />
      <div class="muted small">{quests.length === 0 ? 'Nenhum cuidado virou quest ainda.' : quests.map(q => q.title.split(' (')[0]).join(' · ')}</div>
      <Btn full color="var(--gold)" onClick={props.onCare}>Cuidados (quests)</Btn>
      <div class="row" style={{ marginTop: '6px' }}>
        <div class="grow"><Btn full onClick={props.onEdit}>✎ Editar ficha</Btn></div>
        <div class="grow"><Btn full color="var(--red)" onClick={() => setDel(true)}>Apagar</Btn></div>
      </div>
      {vaccine && <VaccineDialog p={p} onClose={() => setVaccine(false)} />}
      {photoMenu && (
        <Dialog title={`Foto de ${p.name}`} onClose={() => setPhotoMenu(false)} actions={<Btn color="var(--gold)" onClick={() => setPhotoMenu(false)}>Pronto</Btn>}>
          <PhotoEditor photo={photo} original={P.getPetPhotoOriginal(p.id)} icon={SPECIES_INFO[p.species].icon} color="var(--gold)" alt={`Foto de ${p.name}`}
            onChange={(ph, orig) => P.setPetPhoto(p.id, ph, orig)} />
        </Dialog>
      )}
      {del && (
        <Dialog title={`Apagar ${p.name}?`} onClose={() => setDel(false)}
          actions={<><Btn color="var(--muted)" onClick={() => setDel(false)}>Cancelar</Btn><Btn color="var(--red)" onClick={() => { P.deletePet(p.id); setDel(false) }}>Apagar</Btn></>}>
          <div class="small">A ficha, a foto, as vacinas e as quests de cuidado dele serão apagadas.</div>
        </Dialog>
      )}
    </Panel>
  )
}

function PetDialog(props: { p: Pet; onClose: () => void; onCreated: (id: number) => void }) {
  const p = props.p
  const [f, setF] = useState<Pet>({ ...p })
  const [weight, setWeight] = useState(p.weightKg > 0 ? String(p.weightKg).replace('.', ',') : '')
  const [birthOk, setBirthOk] = useState(true)
  const [photo, setPhoto] = useState<string | null>(p.id ? P.getPetPhoto(p.id) : null)
  const [original, setOriginal] = useState<string | null>(p.id ? P.getPetPhotoOriginal(p.id) : null)
  const [photoChanged, setPhotoChanged] = useState(false)
  const set = (patch: Partial<Pet>) => setF({ ...f, ...patch })
  return (
    <Dialog title={p.id === 0 ? 'Novo companheiro' : `Ficha de ${p.name}`} onClose={props.onClose}
      actions={<><Btn color="var(--muted)" onClick={props.onClose}>Cancelar</Btn><Btn solid color="var(--gold)" disabled={!f.name.trim() || !birthOk} onClick={() => {
        const id = P.savePet({ ...f, weightKg: Number(weight.replace(',', '.')) || 0 })
        if (id && photoChanged) P.setPetPhoto(id, photo, original)
        if (p.id === 0 && id) props.onCreated(id)
        props.onClose()
      }}>Salvar</Btn></>}>
      <PhotoEditor photo={photo} original={original} icon={SPECIES_INFO[f.species].icon} color="var(--gold)" alt="Foto do pet"
        onChange={(ph, orig) => { setPhoto(ph); setOriginal(orig); setPhotoChanged(true) }} />
      <div class="gap" />
      <Field label="Nome" value={f.name} onInput={v => set({ name: v.substring(0, 30) })} />
      <div class="muted small">Espécie</div>
      <Chips>{PET_SPECIES.map(s => <Chip label={SPECIES_INFO[s].label} on={f.species === s} color="var(--gold)" onClick={() => set({ species: s as PetSpecies })} />)}</Chips>
      <Field label="Raça (opcional)" value={f.breed} onInput={v => set({ breed: v.substring(0, 40) })} />
      <Chips>{['Macho', 'Fêmea'].map(s => <Chip label={s} on={f.sex === s} onClick={() => set({ sex: f.sex === s ? '' : s })} />)}</Chips>
      <DateField label="Nascimento (aprox.)" iso={f.birthDate || null} min="1980-01-01" max={G.today()} onChange={(iso, ok) => { set({ birthDate: iso ?? '' }); setBirthOk(ok) }} />
      <Field label="Peso (kg)" value={weight} inputMode="decimal" onInput={v => setWeight(v.replace(/[^\d,.]/g, '').substring(0, 5))} />
      <SwitchRow title="Castrado(a)" on={f.neutered} onChange={v => set({ neutered: v })} />
      <Divider title="SAÚDE" accent="var(--gold)" />
      <Field label="Plano de saúde (nome)" value={f.insurance} onInput={v => set({ insurance: v.substring(0, 40) })} />
      <Field label="Carteirinha, carências, telefone do plano" value={f.insuranceNotes} onInput={v => set({ insuranceNotes: v.substring(0, 200) })} />
      <Field label="Veterinário / clínica" value={f.vet} onInput={v => set({ vet: v.substring(0, 40) })} />
      <Field label="Telefone do veterinário" value={f.vetPhone} inputMode="tel" onInput={v => set({ vetPhone: v.substring(0, 20) })} />
      <Field label="Microchip (opcional)" value={f.microchip} onInput={v => set({ microchip: v.substring(0, 20) })} />
      <Field label="Ração, alergias, remédios, manias..." value={f.notes} onInput={v => set({ notes: v.substring(0, 300) })} />
    </Dialog>
  )
}

function PetCareDialog(props: { p: Pet; onClose: () => void }) {
  const p = props.p
  const existing = new Set(G.S.data.quests.filter(q => q.petId === p.id).map(q => q.title.split(' (')[0]))
  const options = P.petCareFor(p.species).filter(t => !existing.has(t.title))
  const [chosen, setChosen] = useState<Set<string>>(new Set(options.filter(o => o.daily).map(o => o.title)))
  const toggle = (t: string) => { const n = new Set(chosen); if (n.has(t)) n.delete(t); else n.add(t); setChosen(n) }
  return (
    <Dialog title={`Cuidados de ${p.name}`} onClose={props.onClose}
      actions={<><Btn color="var(--muted)" onClick={props.onClose}>Agora não</Btn><Btn solid color="var(--gold)" disabled={chosen.size === 0}
        onClick={() => { P.addPetCare(p, options.filter(o => chosen.has(o.title))); props.onClose() }}>Criar {chosen.size} quest(s)</Btn></>}>
      <Hint>{options.length === 0 ? 'Todos os cuidados sugeridos já viraram quests.' : `Marque o que você faz por ${p.name}. Cada um vira uma quest ligada a ele: fazer dá XP e aumenta o vínculo.`}</Hint>
      {options.map(o => <CheckRow label={o.title} detail={o.daily ? 'todo dia' : G.recurLabel(o.recur)} on={chosen.has(o.title)} onToggle={() => toggle(o.title)} />)}
    </Dialog>
  )
}

/** Linha com caixa de marcar (usada também na configuração rápida). */
export function CheckRow(p: { label: string; detail?: string; on: boolean; onToggle: () => void }) {
  return (
    <button type="button" class="check-row" onClick={p.onToggle}>
      <span class={`check${p.on ? ' on' : ''}`}>{p.on ? '✓' : ''}</span>
      <span class="grow" style={{ textAlign: 'left' }}><span>{p.label}</span>{p.detail && <span class="muted tiny" style={{ display: 'block' }}>{p.detail}</span>}</span>
    </button>
  )
}

function VaccineDialog(props: { p: Pet; onClose: () => void }) {
  const p = props.p
  const [name, setName] = useState('')
  const [date, setDate] = useState<string | null>(G.today())
  const [next, setNext] = useState<string | null>(null)
  const [nextKey, setNextKey] = useState(0)
  const sug = p.species === 'GATO' ? ['V4', 'V5', 'Antirrábica', 'FeLV', 'Vermífugo', 'Antipulgas']
    : p.species === 'CACHORRO' ? ['V8', 'V10', 'Antirrábica', 'Gripe canina', 'Giárdia', 'Vermífugo', 'Antipulgas'] : ['Vermífugo', 'Consulta']
  return (
    <Dialog title={`Vacina ou remédio de ${p.name}`} onClose={props.onClose}
      actions={<><Btn color="var(--muted)" onClick={props.onClose}>Cancelar</Btn><Btn solid color="var(--green)" disabled={!name.trim() || !date}
        onClick={() => { P.addVaccine(p.id, name, date!, next); props.onClose() }}>Salvar</Btn></>}>
      <Chips>{sug.map(s => <Chip label={s} on={name === s} color="var(--green)" onClick={() => setName(s)} />)}</Chips>
      <Field label="Nome" value={name} onInput={v => setName(v.substring(0, 40))} />
      <DateField label="Tomou em" iso={date} max={G.today()} onChange={iso => setDate(iso)} />
      <DateField key={nextKey} label="Próxima dose (opcional)" iso={next} onChange={iso => setNext(iso)} />
      <Chips>{([['+1 mês', 30], ['+3 meses', 91], ['+1 ano', 365]] as [string, number][]).map(([l, n]) =>
        <Chip label={l} on={false} color="var(--green)" onClick={() => { setNext(addDays(date ?? G.today(), n)); setNextKey(nextKey + 1) }} />)}</Chips>
      <Hint>Com a próxima dose, o app avisa 30 dias antes. Confirme as datas com o veterinário.</Hint>
    </Dialog>
  )
}
