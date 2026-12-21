import type { GameData } from './models'

// Conquistas: cada uma dá +50 XP e libera um título (iguais às do Android).
export interface Achievement {
  id: string; name: string; description: string; title: string
  progress: (d: GameData) => [number, number]
  done: (d: GameData) => boolean
}

const flag = (b: boolean): [number, number] => [b ? 1 : 0, 1]
const lvl = (d: GameData) => Math.max(d.player.level, d.player.prestige > 0 ? 100 : 0)

function a(id: string, name: string, description: string, title: string, progress: (d: GameData) => [number, number]): Achievement {
  return { id, name, description, title, progress, done: d => { const [x, y] = progress(d); return x >= y } }
}

export const ACHIEVEMENTS: Achievement[] = [
  a('primeira_quest', 'Primeiro passo', 'Concluir a primeira quest', 'Iniciante', d => flag(d.quests.some(q => q.lastDone !== null))),
  a('streak7', 'Uma semana firme', '7 dias seguidos de Missão Diária', 'Persistente', d => [d.player.bestStreak, 7]),
  a('streak30', 'Um mês sem falhar', '30 dias seguidos de Missão Diária', 'Inabalável', d => [d.player.bestStreak, 30]),
  a('streak100', 'Cem dias', '100 dias seguidos de Missão Diária', 'Lenda da Rotina', d => [d.player.bestStreak, 100]),
  a('dungeon', 'Dungeon limpa', 'Concluir a Dungeon Resgate', 'Purificador', d => [d.dungeonClears, 1]),
  a('nivel10', 'Rank D', 'Chegar ao nível 10', 'Caçador Rank D', d => [lvl(d), 10]),
  a('nivel50', 'Rank A', 'Chegar ao nível 50', 'Caçador Rank A', d => [lvl(d), 50]),
  a('prestigio', 'Renascido', 'Fazer o primeiro Prestígio', 'Monarca Renascido', d => [d.player.prestige, 1]),
  a('treino1', 'Primeiro treino', 'Registrar um treino', 'Guerreiro', d => [d.workouts.length, 1]),
  a('treino50', 'Cinquenta treinos', 'Registrar 50 treinos', 'Máquina', d => [d.workouts.length, 50]),
  a('estudo10h', 'Dez horas de estudo', 'Somar 600 minutos de estudo', 'Estudioso', d => [d.studySessions.reduce((s, x) => s + x.minutes, 0), 600]),
  a('poupador', 'Guardião do Gold', 'Guardar dinheiro numa caixinha', 'Poupador',
    d => flag(d.transactions.some(t => t.transferTo !== null && d.wallets.find(w => w.id === t.transferTo)?.kind === 'CAIXINHA'))),
  a('quitador', 'Chefe derrotado', 'Quitar um parcelamento', 'Livre de Dívidas',
    d => flag(d.bills.some(b => b.kind === 'PARCELADA' && b.paidMonths.length >= b.installments))),
  a('asceta', 'Sete dias sem supérfluo', '7 dias seguidos sem gasto supérfluo', 'Asceta', d => [d.noSpendStreak, 7]),
  a('jejum', 'Disciplina de ferro', 'Completar um jejum', 'Mestre do Jejum',
    d => flag(d.fasts.some(f => f.end !== null && f.end - f.start >= f.targetHours * 3_600_000))),
  a('passos', 'Andarilho', 'Bater a meta de passos do relógio', 'Andarilho', d => flag(d.stepsRewardDate !== '')),
  a('colecionador', 'Inventário cheio', 'Catalogar 20 itens', 'Colecionador', d => [d.items.length, 20]),
  a('transformado', 'Transformação', 'Alcançar a meta de peso', 'Transformado', d => {
    const last = d.weights[d.weights.length - 1]?.kg
    return flag(d.weightGoal > 0 && last !== undefined && last <= d.weightGoal)
  })
]
