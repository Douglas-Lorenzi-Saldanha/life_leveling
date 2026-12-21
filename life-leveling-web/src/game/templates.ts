// Modelos prontos de quests e objetivos (iguais aos do Android).
import type { Difficulty, Stat } from "./models"

export interface QuestTemplate { title: string; stat: Stat; difficulty: Difficulty; daily: boolean; times: number }
export interface GoalTemplate { title: string; stat: Stat; target: number; unit: string }
export interface Category<T> { name: string; icon: string; items: T[] }

export const QUEST_TEMPLATES: Category<QuestTemplate>[] = [
  { name: "Saúde", icon: "💧", items: [
    { title: "Encher a garrafa de água", stat: "VITALIDADE", difficulty: "E", daily: true, times: 4 },
    { title: "Dormir antes da meia-noite", stat: "VITALIDADE", difficulty: "D", daily: true, times: 1 },
    { title: "Comer uma fruta", stat: "VITALIDADE", difficulty: "E", daily: true, times: 2 },
    { title: "Caminhar 20 minutos", stat: "VITALIDADE", difficulty: "D", daily: true, times: 1 },
    { title: "Alongar 10 minutos", stat: "AGILIDADE", difficulty: "E", daily: true, times: 1 },
    { title: "Tomar sol 15 minutos", stat: "VITALIDADE", difficulty: "E", daily: false, times: 1 },
    { title: "Marcar consulta/exame de rotina", stat: "VITALIDADE", difficulty: "C", daily: false, times: 1 }
  ] },
  { name: "Treino", icon: "💪", items: [
    { title: "Flexões", stat: "FORCA", difficulty: "E", daily: true, times: 3 },
    { title: "Abdominais", stat: "FORCA", difficulty: "E", daily: true, times: 3 },
    { title: "Agachamentos", stat: "FORCA", difficulty: "E", daily: true, times: 3 },
    { title: "Treino de muay thai", stat: "AGILIDADE", difficulty: "B", daily: false, times: 1 },
    { title: "Pular corda 10 minutos", stat: "AGILIDADE", difficulty: "D", daily: false, times: 1 },
    { title: "Treino de academia", stat: "FORCA", difficulty: "C", daily: false, times: 1 }
  ] },
  { name: "Casa", icon: "🏠", items: [
    { title: "Lavar a louça", stat: "DISCIPLINA", difficulty: "E", daily: true, times: 1 },
    { title: "Arrumar a cama", stat: "DISCIPLINA", difficulty: "E", daily: true, times: 1 },
    { title: "Tirar o lixo", stat: "DISCIPLINA", difficulty: "E", daily: false, times: 1 },
    { title: "Lavar uma máquina de roupa", stat: "DISCIPLINA", difficulty: "D", daily: false, times: 1 },
    { title: "Organizar uma gaveta", stat: "DISCIPLINA", difficulty: "D", daily: false, times: 1 },
    { title: "Preparar as marmitas da semana", stat: "DISCIPLINA", difficulty: "B", daily: false, times: 1 },
    { title: "Fazer a lista do mercado", stat: "INTELIGENCIA", difficulty: "E", daily: false, times: 1 }
  ] },
  { name: "Estudos", icon: "📚", items: [
    { title: "Estudar 25 minutos (1 bloco)", stat: "INTELIGENCIA", difficulty: "D", daily: true, times: 1 },
    { title: "Ler 10 páginas", stat: "INTELIGENCIA", difficulty: "D", daily: true, times: 1 },
    { title: "Revisar a matéria da faculdade", stat: "INTELIGENCIA", difficulty: "C", daily: false, times: 1 },
    { title: "Praticar um idioma 15 minutos", stat: "INTELIGENCIA", difficulty: "D", daily: true, times: 1 },
    { title: "Entregar um trabalho/atividade", stat: "INTELIGENCIA", difficulty: "B", daily: false, times: 1 },
    { title: "Assistir uma aula do curso", stat: "INTELIGENCIA", difficulty: "D", daily: false, times: 1 }
  ] },
  { name: "Finanças", icon: "🪙", items: [
    { title: "Registrar os gastos do dia", stat: "DISCIPLINA", difficulty: "E", daily: true, times: 1 },
    { title: "Conferir o extrato do banco", stat: "INTELIGENCIA", difficulty: "D", daily: false, times: 1 },
    { title: "Guardar dinheiro na caixinha", stat: "DISCIPLINA", difficulty: "C", daily: false, times: 1 },
    { title: "Cancelar uma assinatura que não uso", stat: "DISCIPLINA", difficulty: "C", daily: false, times: 1 },
    { title: "Negociar uma dívida", stat: "DISCIPLINA", difficulty: "A", daily: false, times: 1 }
  ] },
  { name: "Mente e rotina", icon: "🧠", items: [
    { title: "Planejar o dia seguinte", stat: "DISCIPLINA", difficulty: "E", daily: true, times: 1 },
    { title: "Meditar 5 minutos", stat: "DISCIPLINA", difficulty: "E", daily: true, times: 1 },
    { title: "1 hora sem celular", stat: "DISCIPLINA", difficulty: "D", daily: false, times: 1 },
    { title: "Escrever 3 coisas boas do dia", stat: "DISCIPLINA", difficulty: "E", daily: true, times: 1 },
    { title: "Responder mensagens pendentes", stat: "DISCIPLINA", difficulty: "E", daily: false, times: 1 }
  ] },
  { name: "Criação", icon: "🎬", items: [
    { title: "Gravar um vídeo", stat: "INTELIGENCIA", difficulty: "B", daily: false, times: 1 },
    { title: "Editar um vídeo", stat: "INTELIGENCIA", difficulty: "B", daily: false, times: 1 },
    { title: "Escrever o roteiro de um vídeo", stat: "INTELIGENCIA", difficulty: "C", daily: false, times: 1 },
    { title: "Publicar um vídeo", stat: "DISCIPLINA", difficulty: "C", daily: false, times: 1 }
  ] }
]

export const GOAL_TEMPLATES: Category<GoalTemplate>[] = [
  { name: "Corpo", icon: "💪", items: [
    { title: "Perder 10 kg", stat: "VITALIDADE", target: 10, unit: "kg" },
    { title: "Treinar 100 vezes", stat: "FORCA", target: 100, unit: "treinos" },
    { title: "Correr 5 km sem parar", stat: "VITALIDADE", target: 5, unit: "km" },
    { title: "Fazer 50 flexões seguidas", stat: "FORCA", target: 50, unit: "flexões" },
    { title: "Graduar no muay thai", stat: "AGILIDADE", target: 1, unit: "graduação" }
  ] },
  { name: "Dinheiro", icon: "🪙", items: [
    { title: "Montar reserva de emergência", stat: "DISCIPLINA", target: 5000, unit: "R$" },
    { title: "Quitar todas as dívidas", stat: "DISCIPLINA", target: 100, unit: "%" },
    { title: "Juntar para um celular novo", stat: "DISCIPLINA", target: 2000, unit: "R$" }
  ] },
  { name: "Mente", icon: "📚", items: [
    { title: "Ler 12 livros", stat: "INTELIGENCIA", target: 12, unit: "livros" },
    { title: "Estudar 100 horas", stat: "INTELIGENCIA", target: 100, unit: "horas" },
    { title: "Aprender 500 palavras de um idioma", stat: "INTELIGENCIA", target: 500, unit: "palavras" },
    { title: "Concluir um curso", stat: "INTELIGENCIA", target: 100, unit: "%" }
  ] },
  { name: "Vida", icon: "🏠", items: [
    { title: "Casa limpa 4 semanas seguidas", stat: "DISCIPLINA", target: 4, unit: "semanas" },
    { title: "Missão Diária 30 dias seguidos", stat: "DISCIPLINA", target: 30, unit: "dias" },
    { title: "Publicar 20 vídeos", stat: "INTELIGENCIA", target: 20, unit: "vídeos" }
  ] }
]
