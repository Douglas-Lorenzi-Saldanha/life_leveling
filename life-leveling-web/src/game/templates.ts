// Modelos prontos de quests e objetivos (iguais aos do Android).
import type { Difficulty, Exercise, GoalLink, Muscle, Stat, StatMap, TrainPlace } from "./models"

export interface QuestTemplate { title: string; stat: Stat; difficulty: Difficulty; daily: boolean; times: number }
export interface GoalTemplate { title: string; stat: Stat; target: number; unit: string; link?: GoalLink }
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
    { title: "Treino de luta ou arte marcial", stat: "AGILIDADE", difficulty: "B", daily: false, times: 1 },
    { title: "Praticar um esporte", stat: "AGILIDADE", difficulty: "C", daily: false, times: 1 },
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
    { title: "Perder 10 kg", stat: "VITALIDADE", target: 10, unit: "kg", link: 'PESO_PERDER' },
    { title: "Treinar 100 vezes", stat: "FORCA", target: 100, unit: "treinos", link: 'TREINOS' },
    { title: "Correr 5 km sem parar", stat: "VITALIDADE", target: 5, unit: "km" },
    { title: "Fazer 50 flexões seguidas", stat: "FORCA", target: 50, unit: "flexões" },
    { title: "Subir de faixa / graduação no esporte", stat: "AGILIDADE", target: 1, unit: "graduação" }
  ] },
  { name: "Dinheiro", icon: "🪙", items: [
    { title: "Montar reserva de emergência", stat: "DISCIPLINA", target: 5000, unit: "R$", link: 'SALDO' },
    { title: "Quitar todas as dívidas", stat: "DISCIPLINA", target: 100, unit: "%" },
    { title: "Juntar para um celular novo", stat: "DISCIPLINA", target: 2000, unit: "R$", link: 'SALDO' }
  ] },
  { name: "Mente", icon: "📚", items: [
    { title: "Ler 12 livros", stat: "INTELIGENCIA", target: 12, unit: "livros" },
    { title: "Estudar 100 horas", stat: "INTELIGENCIA", target: 100, unit: "horas", link: 'ESTUDO' },
    { title: "Aprender 500 palavras de um idioma", stat: "INTELIGENCIA", target: 500, unit: "palavras" },
    { title: "Concluir um curso", stat: "INTELIGENCIA", target: 100, unit: "%" }
  ] },
  { name: "Vida", icon: "🏠", items: [
    { title: "Casa limpa 4 semanas seguidas", stat: "DISCIPLINA", target: 4, unit: "semanas" },
    { title: "Missão Diária 30 dias seguidos", stat: "DISCIPLINA", target: 30, unit: "dias", link: 'SEQUENCIA' },
    { title: "Publicar 20 vídeos", stat: "INTELIGENCIA", target: 20, unit: "vídeos" }
  ] }
]

export interface CleanTemplate { room: string; title: string; everyDays: number }
const c = (room: string, title: string, everyDays: number): CleanTemplate => ({ room, title, everyDays })

/** Tarefas de casa prontas, por cômodo, com a frequência sugerida (iguais às do Android). */
export const CLEAN_TEMPLATES: Category<CleanTemplate>[] = [
  { name: 'Cozinha', icon: '🍳', items: [c('Cozinha', 'Lavar a louça', 1), c('Cozinha', 'Limpar pia e bancada', 1), c('Cozinha', 'Tirar o lixo', 2), c('Cozinha', 'Limpar o fogão', 7), c('Cozinha', 'Limpar o micro-ondas', 7), c('Cozinha', 'Passar pano no chão da cozinha', 7), c('Cozinha', 'Limpar a geladeira (jogar fora o vencido)', 30), c('Cozinha', 'Limpar o forno', 30), c('Cozinha', 'Organizar os armários', 30)] },
  { name: 'Banheiro', icon: '🚿', items: [c('Banheiro', 'Limpar vaso, pia e box', 7), c('Banheiro', 'Trocar a toalha', 7), c('Banheiro', 'Tirar o lixo do banheiro', 3), c('Banheiro', 'Limpar o espelho', 7), c('Banheiro', 'Lavar o tapete do banheiro', 14), c('Banheiro', 'Limpar os azulejos e o rejunte', 30)] },
  { name: 'Quarto', icon: '🛏', items: [c('Quarto', 'Arrumar a cama', 1), c('Quarto', 'Guardar roupas', 3), c('Quarto', 'Trocar a roupa de cama', 14), c('Quarto', 'Tirar o pó dos móveis do quarto', 7), c('Quarto', 'Limpar embaixo da cama', 30), c('Quarto', 'Organizar o guarda-roupa', 30)] },
  { name: 'Sala', icon: '🛋', items: [c('Sala', 'Recolher objetos fora do lugar', 2), c('Sala', 'Tirar o pó dos móveis', 7), c('Sala', 'Aspirar o sofá', 14), c('Sala', 'Organizar a mesa do computador', 7), c('Sala', 'Limpar tela e controles', 14)] },
  { name: 'Área de serviço', icon: '🧺', items: [c('Área de serviço', 'Lavar uma máquina de roupa', 4), c('Área de serviço', 'Estender e recolher a roupa', 4), c('Área de serviço', 'Dobrar e guardar a roupa limpa', 4), c('Área de serviço', 'Varrer e passar pano no chão da casa', 7), c('Área de serviço', 'Limpar a máquina de lavar', 30)] },
  { name: 'Casa toda', icon: '🏠', items: [c('Casa toda', 'Limpar as janelas', 30), c('Casa toda', 'Limpar as portas e maçanetas', 30), c('Casa toda', 'Trocar o filtro / limpar o ventilador', 30), c('Casa toda', 'Revisar a validade da despensa', 14), c('Casa toda', 'Lavar a moto', 14)] }
]

/** Atividades prontas (cada um escolhe a sua): viram treinos com os atributos e músculos já definidos. */
export interface ActivityTemplate { name: string; place: TrainPlace; split: StatMap; exercises: Exercise[] }
const ex = (name: string, sets: number, reps: string, ...muscles: Muscle[]): Exercise => ({ name, sets, reps, weightKg: 0, muscles })
const LEGS: Muscle[] = ['QUADRICEPS', 'POSTERIORES', 'GLUTEOS', 'PANTURRILHAS', 'ADUTORES']
const CORE: Muscle[] = ['ABDOMEN', 'OBLIQUOS', 'LOMBAR']

export const ACTIVITY_TEMPLATES: Category<ActivityTemplate>[] = [
  { name: "Cardio", icon: "🏃", items: [
    { name: "Corrida", place: 'RUA', split: { VITALIDADE: 60, AGILIDADE: 40 }, exercises: [ex("Corrida", 1, "30 min", ...LEGS, 'TIBIAL', 'FLEXORES_QUADRIL')] },
    { name: "Caminhada", place: 'RUA', split: { VITALIDADE: 80, DISCIPLINA: 20 }, exercises: [ex("Caminhada", 1, "40 min", ...LEGS, 'TIBIAL')] },
    { name: "Ciclismo", place: 'RUA', split: { VITALIDADE: 60, FORCA: 40 }, exercises: [ex("Pedal", 1, "45 min", 'QUADRICEPS', 'GLUTEOS', 'PANTURRILHAS', 'FLEXORES_QUADRIL')] },
    { name: "Natação", place: 'PISCINA', split: { VITALIDADE: 50, FORCA: 30, AGILIDADE: 20 }, exercises: [ex("Nado", 1, "30 min", 'COSTAS', 'OMBROS', 'PEITO', 'TRICEPS', ...CORE, 'MEIO_COSTAS')] },
    { name: "Pular corda", place: 'CASA', split: { VITALIDADE: 50, AGILIDADE: 50 }, exercises: [ex("Corda", 5, "2 min", 'PANTURRILHAS', 'QUADRICEPS', 'OMBROS')] },
    { name: "Trilha", place: 'RUA', split: { VITALIDADE: 70, FORCA: 30 }, exercises: [ex("Trilha", 1, "1 h", ...LEGS, 'TIBIAL', 'FLEXORES_QUADRIL')] }
  ] },
  { name: "Lutas", icon: "🥊", items: [
    { name: "Muay thai", place: 'LUTA', split: { AGILIDADE: 60, VITALIDADE: 30, FORCA: 10 }, exercises: [ex("Corda", 3, "3 min", 'PANTURRILHAS'), ex("Sombra", 3, "3 min", 'OMBROS', ...CORE), ex("Saco / manopla", 5, "3 min", 'OMBROS', 'PEITO', 'TRICEPS', 'QUADRICEPS', ...CORE, 'SERRATIL')] },
    { name: "Boxe", place: 'LUTA', split: { AGILIDADE: 50, VITALIDADE: 30, FORCA: 20 }, exercises: [ex("Sombra", 3, "3 min", 'OMBROS'), ex("Saco", 5, "3 min", 'OMBROS', 'PEITO', 'TRICEPS', ...CORE, 'SERRATIL')] },
    { name: "Jiu-jitsu", place: 'LUTA', split: { FORCA: 40, AGILIDADE: 40, VITALIDADE: 20 }, exercises: [ex("Técnica", 1, "30 min", 'COSTAS', 'ANTEBRACO', ...CORE), ex("Rola", 5, "5 min", 'COSTAS', 'BICEPS', 'ANTEBRACO', ...LEGS, ...CORE, 'PESCOCO')] },
    { name: "Judô", place: 'LUTA', split: { FORCA: 50, AGILIDADE: 50 }, exercises: [ex("Quedas e técnica", 1, "40 min", 'COSTAS', 'ANTEBRACO', 'QUADRICEPS', ...CORE, 'PESCOCO')] },
    { name: "Karatê / taekwondo", place: 'LUTA', split: { AGILIDADE: 70, VITALIDADE: 30 }, exercises: [ex("Kihon / chutes", 1, "40 min", 'QUADRICEPS', 'GLUTEOS', 'OBLIQUOS', 'OMBROS', 'FLEXORES_QUADRIL', 'ADUTORES')] }
  ] },
  { name: "Esportes", icon: "⚽", items: [
    { name: "Futebol", place: 'QUADRA', split: { AGILIDADE: 50, VITALIDADE: 50 }, exercises: [ex("Partida", 1, "60 min", ...LEGS)] },
    { name: "Basquete", place: 'QUADRA', split: { AGILIDADE: 60, VITALIDADE: 40 }, exercises: [ex("Partida", 1, "60 min", ...LEGS, 'OMBROS')] },
    { name: "Vôlei", place: 'QUADRA', split: { AGILIDADE: 70, VITALIDADE: 30 }, exercises: [ex("Partida", 1, "60 min", 'QUADRICEPS', 'PANTURRILHAS', 'OMBROS')] },
    { name: "Tênis / beach tennis", place: 'QUADRA', split: { AGILIDADE: 60, VITALIDADE: 40 }, exercises: [ex("Partida", 1, "60 min", 'OMBROS', 'ANTEBRACO', 'OBLIQUOS', ...LEGS)] },
    { name: "Skate / patins", place: 'RUA', split: { AGILIDADE: 80, VITALIDADE: 20 }, exercises: [ex("Sessão", 1, "45 min", 'QUADRICEPS', 'PANTURRILHAS', ...CORE)] },
    { name: "Escalada", place: 'ACADEMIA', split: { FORCA: 60, AGILIDADE: 40 }, exercises: [ex("Vias", 6, "1 via", 'COSTAS', 'ANTEBRACO', 'BICEPS', 'OMBROS', ...CORE)] }
  ] },
  { name: "Corpo e mente", icon: "🧘", items: [
    { name: "Yoga", place: 'ESTUDIO', split: { AGILIDADE: 50, VITALIDADE: 30, DISCIPLINA: 20 }, exercises: [ex("Sequência", 1, "45 min", ...CORE, 'POSTERIORES', 'OMBROS', 'FLEXORES_QUADRIL', 'ADUTORES')] },
    { name: "Pilates", place: 'ESTUDIO', split: { FORCA: 40, AGILIDADE: 40, VITALIDADE: 20 }, exercises: [ex("Aula", 1, "50 min", ...CORE, 'GLUTEOS', 'ABDUTORES')] },
    { name: "Dança", place: 'ESTUDIO', split: { AGILIDADE: 70, VITALIDADE: 30 }, exercises: [ex("Aula", 1, "60 min", ...LEGS, ...CORE)] },
    { name: "Alongamento", place: 'CASA', split: { AGILIDADE: 70, VITALIDADE: 30 }, exercises: [ex("Alongamento", 1, "15 min", 'POSTERIORES', 'LOMBAR', 'OMBROS', 'FLEXORES_QUADRIL', 'ADUTORES', 'PESCOCO')] }
  ] },
  { name: "Força", icon: "🏋", items: [
    { name: "Funcional / crossfit", place: 'ACADEMIA', split: { FORCA: 50, VITALIDADE: 30, AGILIDADE: 20 }, exercises: [ex("Circuito", 4, "10 min", ...LEGS, ...CORE, 'OMBROS', 'PEITO')] },
    { name: "Calistenia", place: 'CASA', split: { FORCA: 60, AGILIDADE: 20, VITALIDADE: 20 }, exercises: [ex("Flexão", 4, "até a falha", 'PEITO', 'TRICEPS', 'OMBROS'), ex("Barra fixa", 4, "até a falha", 'COSTAS', 'BICEPS', 'MEIO_COSTAS'), ex("Agachamento", 4, "20", ...LEGS)] },
    { name: "Academia: corpo todo", place: 'ACADEMIA', split: { FORCA: 80, VITALIDADE: 20 }, exercises: [ex("Agachamento", 4, "10", ...LEGS), ex("Supino", 4, "10", 'PEITO', 'TRICEPS', 'OMBROS'), ex("Remada", 4, "10", 'COSTAS', 'BICEPS', 'MEIO_COSTAS'), ex("Desenvolvimento", 3, "10", 'OMBROS', 'TRICEPS')] }
  ] }
]
