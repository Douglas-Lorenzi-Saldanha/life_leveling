// Configuração rápida: a pessoa marca o que faz parte da vida dela e o app cria tudo de uma vez
// (quests, tarefas, treinos, contas, matérias, itens). Mesmas opções do Android.
import { useMemo, useState } from 'preact/hooks'
import * as G from '../game/game'
import { saveWallet } from '../game/finance'
import { addSubject, saveItem } from '../game/diet'
import type { Difficulty, ItemCategory, Stat, WalletKind } from '../game/models'
import { ITEM_INFO, PLACE_INFO, WALLET_INFO } from '../game/models'
import { ACTIVITY_TEMPLATES, CLEAN_TEMPLATES, QUEST_TEMPLATES } from '../game/templates'
import { Btn, Dialog, Hint, SysIcon } from './components'
import { CheckRow } from './PetsScreen'

export type QuickSection = 'QUESTS' | 'LIMPEZA' | 'TREINO' | 'FINANCAS' | 'DIETA' | 'ESTUDOS' | 'INVENTARIO'
const TITLES: Record<QuickSection, string> = { QUESTS: 'Quests', LIMPEZA: 'Limpeza', TREINO: 'Treino', FINANCAS: 'Finanças', DIETA: 'Dieta', ESTUDOS: 'Estudos', INVENTARIO: 'Inventário' }

interface QuickItem { key: string; group: string; label: string; detail: string; checked: boolean; apply: () => void }

function quest(group: string, title: string, stat: Stat, diff: Difficulty, daily: boolean, recur = '', checked = false): QuickItem {
  return { key: `q:${title}`, group, label: title, detail: daily ? 'todo dia' : G.recurLabel(recur) || 'uma vez', checked, apply: () => G.addQuest(title, stat, diff, daily, 1, [], null, recur) }
}

function quickItems(s: QuickSection): QuickItem[] {
  const d = G.S.data
  const titles = new Set(d.quests.map(q => q.title.toLowerCase()))
  const newQ = (q: QuickItem) => !titles.has(q.label.toLowerCase())
  switch (s) {
    case 'QUESTS':
      return QUEST_TEMPLATES.flatMap(c => c.items.map<QuickItem>(t => ({
        key: `q:${t.title}`, group: c.name, label: t.title, detail: (t.daily ? 'diária' : 'única') + (t.times > 1 ? ` · ${t.times}x` : ''), checked: false,
        apply: () => G.addQuest(t.title, t.stat, t.difficulty, t.daily, t.times)
      }))).filter(newQ)
    case 'LIMPEZA': {
      const have = new Set(d.cleanTasks.map(t => `${t.room}|${t.title}`.toLowerCase()))
      return CLEAN_TEMPLATES.flatMap(c => c.items.filter(t => !have.has(`${t.room}|${t.title}`.toLowerCase())).map<QuickItem>(t => ({
        key: `c:${t.room}:${t.title}`, group: c.name, label: t.title, detail: t.everyDays === 1 ? 'todo dia' : `a cada ${t.everyDays} dias`, checked: false,
        apply: () => G.addCleanTask(t.room, t.title, t.everyDays)
      })))
    }
    case 'TREINO': {
      const have = new Set(d.plans.map(p => p.name.toLowerCase()))
      return ACTIVITY_TEMPLATES.flatMap(c => c.items.filter(t => !have.has(t.name.toLowerCase())).map<QuickItem>(t => ({
        key: `t:${t.name}`, group: c.name, label: t.name, detail: PLACE_INFO[t.place].label, checked: false,
        apply: () => G.savePlan({ id: 0, name: t.name, place: t.place, exercises: t.exercises.map(e => ({ ...e, muscles: [...e.muscles] })), statSplit: { ...t.split }, notes: '' })
      })))
    }
    case 'FINANCAS': {
      const have = new Set(d.wallets.map(w => w.name.toLowerCase()))
      const wallets: [string, WalletKind, boolean][] = [['Conta do banco', 'BANCO', true], ['Caixinha / poupança', 'CAIXINHA', false],
        ['Vale-alimentação', 'VOUCHER', false], ['Vale-refeição', 'VOUCHER', false], ['Dinheiro na carteira', 'DINHEIRO', true], ['Cartão de crédito', 'CREDITO', false]]
      return [
        ...wallets.filter(w => !have.has(w[0].toLowerCase())).map<QuickItem>(([n, k, c]) => ({
          key: `w:${n}`, group: 'Contas (saldo e limite começam em zero; ajuste depois)', label: n, detail: WALLET_INFO[k].label, checked: c,
          apply: () => saveWallet({ id: 0, name: n, kind: k, balance: 0, parentId: null, limit: 0 })
        })),
        ...[
          quest('Hábitos de dinheiro', 'Anotar os gastos do dia', 'DISCIPLINA', 'E', true, '', true),
          quest('Hábitos de dinheiro', 'Revisar o orçamento da semana', 'INTELIGENCIA', 'D', false, 'SEMANAL'),
          quest('Hábitos de dinheiro', 'Pagar as contas do mês', 'DISCIPLINA', 'C', false, 'MENSAL'),
          quest('Hábitos de dinheiro', 'Guardar uma parte do salário', 'DISCIPLINA', 'C', false, 'MENSAL')
        ].filter(newQ)
      ]
    }
    case 'DIETA':
      return [
        quest('Alimentação', 'Comer uma fruta', 'VITALIDADE', 'E', true, '', true),
        quest('Alimentação', 'Comer salada ou legumes no almoço', 'VITALIDADE', 'E', true),
        quest('Alimentação', 'Registrar as refeições do dia', 'DISCIPLINA', 'E', true),
        quest('Alimentação', 'Preparar as marmitas da semana', 'DISCIPLINA', 'C', false, 'SEMANAL'),
        quest('Alimentação', 'Fazer a compra do mercado', 'DISCIPLINA', 'D', false, 'SEMANAL'),
        quest('Acompanhamento', 'Pesar-se', 'DISCIPLINA', 'E', false, 'SEMANAL', true),
        quest('Acompanhamento', 'Consulta com nutricionista ou médico', 'VITALIDADE', 'B', false, 'ANUAL')
      ].filter(newQ)
    case 'ESTUDOS':
      return [
        ...['Matemática', 'Português', 'Inglês', 'Programação', 'Lógica', 'Redes', 'Banco de dados', 'Computação em nuvem', 'Segurança da informação']
          .filter(n => !d.subjects.some(x => x.toLowerCase() === n.toLowerCase()))
          .map<QuickItem>(n => ({ key: `s:${n}`, group: 'Matérias', label: n, detail: '', checked: false, apply: () => addSubject(n) })),
        ...[
          quest('Rotina de estudo', 'Estudar 30 minutos', 'INTELIGENCIA', 'D', true, '', true),
          quest('Rotina de estudo', 'Revisar a matéria da semana', 'INTELIGENCIA', 'C', false, 'SEMANAL'),
          quest('Rotina de estudo', 'Ler 10 páginas de um livro', 'INTELIGENCIA', 'E', true)
        ].filter(newQ)
      ]
    case 'INVENTARIO': {
      const have = new Set(d.items.map(i => i.name.toLowerCase()))
      const items: [string, ItemCategory][] = [['Celular', 'ELETRONICOS'], ['Carregador do celular', 'ELETRONICOS'], ['Fone de ouvido', 'ELETRONICOS'],
        ['Notebook / computador', 'ELETRONICOS'], ['Relógio smart', 'ELETRONICOS'], ['Documentos pessoais', 'DOCUMENTOS'], ['Carteira de motorista (CNH)', 'DOCUMENTOS'],
        ['Capacete', 'MOTO'], ['Capa de chuva', 'MOTO'], ['Luvas de treino', 'TREINO'], ['Mochila', 'OUTROS'], ['Kit de ferramentas', 'FERRAMENTAS'], ['Videogame', 'COLECAO']]
      return items.filter(i => !have.has(i[0].toLowerCase())).map<QuickItem>(([n, c]) => ({
        key: `i:${n}`, group: ITEM_INFO[c].label, label: n, detail: '', checked: false,
        apply: () => saveItem({ id: 0, name: n, category: c, quantity: 1, value: 0, location: '', notes: '', addedAt: '', expiry: null, kcal: 0, protein: 0 })
      }))
    }
  }
}

/** Botão "Configuração rápida" que fica no topo de cada seção. */
export function QuickSetupButton(p: { section: QuickSection }) {
  const [open, setOpen] = useState(false)
  return (
    <div style={{ marginBottom: '12px' }}>
      <Btn full color="var(--gold)" onClick={() => setOpen(true)}><SysIcon name="rapido" size={16} glow="var(--gold)" /> Configuração rápida</Btn>
      {open && <QuickSetupDialog section={p.section} onClose={() => setOpen(false)} />}
    </div>
  )
}

export function QuickSetupDialog(p: { section: QuickSection; onClose: () => void }) {
  const items = useMemo(() => quickItems(p.section), [p.section])
  const [chosen, setChosen] = useState<Set<string>>(new Set(items.filter(i => i.checked).map(i => i.key)))
  const toggle = (k: string) => { const n = new Set(chosen); if (n.has(k)) n.delete(k); else n.add(k); setChosen(n) }
  const groups = [...new Set(items.map(i => i.group))]
  return (
    <Dialog title={`Configuração rápida · ${TITLES[p.section]}`} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid color="var(--gold)" disabled={chosen.size === 0} onClick={() => {
        for (const i of items) if (chosen.has(i.key)) i.apply()
        G.notify(`Configuração rápida: ${chosen.size} item(ns) adicionado(s).`)
        p.onClose()
      }}>Adicionar {chosen.size}</Btn></>}>
      <Hint>{items.length === 0 ? 'Tudo o que tem aqui já foi adicionado.' : 'Marque o que faz parte da sua rotina e toque em Adicionar. Dá para editar ou apagar depois.'}</Hint>
      {groups.map(g => {
        const list = items.filter(i => i.group === g)
        const all = list.every(i => chosen.has(i.key))
        return (
          <div>
            <div class="row" style={{ marginTop: '8px' }}>
              <span class="grow blue bold small" style={{ letterSpacing: '1px' }}>{g.toUpperCase()}</span>
              <button class="link small" onClick={() => { const n = new Set(chosen); for (const i of list) { if (all) n.delete(i.key); else n.add(i.key) } setChosen(n) }}>{all ? 'Nenhum' : 'Todos'}</button>
            </div>
            {list.map(i => <CheckRow label={i.label} detail={i.detail} on={chosen.has(i.key)} onToggle={() => toggle(i.key)} />)}
          </div>
        )
      })}
    </Dialog>
  )
}
