# Life Leveling (Android)

App Android nativo (Kotlin + Jetpack Compose) que gamifica a vida no estilo do Sistema de Solo Leveling.
Módulos: **Status (com foto), Quests (Missão Diária), Limpeza (Dungeon + cômodos + timer), Treino, Finanças, Dieta, Estudos e Inventário**.
Extras: 6 temas inspirados em Solo Leveling, tela de abertura animada e efeitos sonoros do Sistema.

Funciona 100% offline. Os dados ficam salvos no próprio celular.

---

## Como instalar no celular (passo a passo)

### 1. Coloque a pasta no seu repositório
Extraia o zip e coloque a pasta `life-leveling-android` dentro do seu repositório `life_leveling`,
ao lado de `life-leveling-frontend`. Depois:

```bash
git add life-leveling-android
git commit -m "App Android: Status, Quests, Limpeza e Treino"
git push
```

### 2. Abra no Android Studio
1. Instale o **Android Studio** (https://developer.android.com/studio) se ainda não tiver.
2. `File > Open` e escolha a pasta **`life-leveling-android`** (não a raiz do repositório).
3. Espere o **Gradle Sync** terminar (barra no rodapé). Na primeira vez ele baixa bastante coisa, então pode demorar.
4. Se o Android Studio sugerir atualizar o "Android Gradle Plugin", pode aceitar.

### 3. Prepare o Redmi Note 9
1. `Configurações > Sobre o telefone` e toque **7 vezes** em **Versão do MIUI** até liberar as opções de desenvolvedor.
2. `Configurações > Configurações adicionais > Opções do desenvolvedor`:
   - ative **Depuração USB**
   - ative **Instalar via USB** (no MIUI isso pede login na conta Mi e às vezes um chip no celular)
3. Ligue o celular no PC pelo cabo e aceite o aviso "Permitir depuração USB".

### 4. Rode o app
No topo do Android Studio, escolha o seu Redmi na lista de dispositivos e clique no **▶ Run**.
O app instala e abre sozinho.

**Alternativa sem cabo:** `Build > Build App Bundle(s) / APK(s) > Build APK(s)`.
O arquivo sai em `app/build/outputs/apk/debug/app-debug.apk`. Mande para o celular e instale.

### 5. Permissões no MIUI (importante para o timer)
O MIUI costuma matar apps em segundo plano. Para o aviso do timer tocar com a tela apagada:
- `Configurações > Apps > Gerenciar apps > Life Leveling`:
  - **Notificações**: permitir
  - **Economia de bateria**: **Sem restrições**
  - **Início automático**: ativar

---

## Como o jogo funciona

| Mecânica | Regra |
|---|---|
| XP para subir de nível | 100 no nível 1, +50 a cada nível |
| Atributos | só sobem com atividades reais: a cada 100 XP ganhos num atributo, +1 (não há pontos livres) |
| Rank | E (1–9), D (10–19), C (20–34), B (35–49), A (50–69), S (70+) |
| Quest | XP pela dificuldade: E 10, D 20, C 35, B 50, A 80, S 120 |
| Missão Diária completa | +100 XP e +1 na sequência |
| Penalidade | dia sem completar a Missão Diária: sequência zera e aparece uma quest de penalidade |
| Limpeza | tarefa diária 20 XP, até semanal 40 XP, mensal 60 XP (Disciplina) |
| Dungeon Resgate | 50 XP por bloco da etapa; concluir tudo: +300 XP |
| Timer | 1 XP por minuto de foco; blocos de limpeza/organização valem 50% a mais |
| Treino | 1 XP a cada 2 minutos (10 a 60), no atributo do tipo de treino |
| Recorde de carga | +10 XP por série; bater o 1RM estimado: +40 XP |
| Desfazer | toda ação pode ser desfeita por 7 segundos |
| Gasto registrado | +5 XP (até 5 registros por dia) |
| Dia sem supérfluo | fechar o dia sem gasto evitável: +25 XP e sequência |
| Dívida (chefe) | cada pagamento +30 XP; quitar a dívida: +200 XP |
| Pesagem | +10 XP (1 por dia) |
| Meta de água | +15 XP por dia |
| Refeição | comida de verdade +10 XP; besteira registrada +2 XP (honestidade) |
| Marmita da semana | +50 XP (1 por semana) |
| Estudo | 1 XP por minuto (5 a 120) + 2 XP por questão |
| Prova/entrega concluída | +50 XP |
| Item catalogado | +3 XP (até 10 por dia) |
| Treino | XP dividido entre os atributos que você escolher no treino (ex.: FOR 60% · VIT 40%) |
| Pagamento em dia | +20 XP (atrasado +10); quitar parcelamento +100 XP |
| Guardar na caixinha | +15 XP |
| Dia dentro da meta de calorias | +30 XP (só se comeu entre 70% e 100% da meta) |
| Jejum concluído | +30 XP (protocolos de 12 a 18 h) |
| Meta de passos (relógio) | +20 XP |
| Prestígio | no nível 100: volta ao 1, mantém atributos e ganha +10% de XP para sempre |
| Cristais 💎 | 1 a cada 5 XP; trocados na Loja por recompensas reais que você define |
| Escudo 🛡 | 1 a cada 7 dias de sequência (ou 150 💎); protege a sequência num dia perdido (máx. 3) |
| HP | hábitos ruins tiram HP; cada 10 XP recupera 1 HP; Missão Diária +20 HP; HP zerado = penalidade e -50 💎 |
| Modo foco rígido | sair do app durante o foco (com a tela ligada) por mais de 10 s faz o bloco falhar |
| Lembrete | notificação diária (padrão 19:30) se a Missão Diária estiver pendente |

Atributos: **Força** (musculação), **Agilidade** (muay thai), **Vitalidade** (cardio e saúde),
**Inteligência** (estudo), **Disciplina** (limpeza, rotina e foco).

## Atualizações sem perder progresso
Toda versão nova instala por cima da anterior **desde que** o GitHub tenha os segredos
`KS_PASS` e `KEYSTORE_BASE64` cadastrados (a mesma chave assina todas as versões).
Mudanças grandes no formato dos dados são convertidas automaticamente em `Game.migrate()`.
Se um dia o app não conseguir ler os dados salvos, ele guarda uma cópia antes de começar do zero.

## Relógio Samsung (Health Connect)
1. Instale o **Health Connect** (Play Store) se o celular não tiver.
2. No **Samsung Health**: Configurações → Health Connect → permita Passos, Calorias ativas e Peso.
3. No app: Mais → Dieta → Relógio → **Conectar**.

## Backup
Na aba **Status > Ajustes > Salvar backup**, o app salva um arquivo `.json` com todo o progresso
(ex.: na pasta Downloads ou no Google Drive). Para restaurar, use **Abrir backup**.

---

## Estrutura do código

```
app/src/main/java/com/lorenziinfo/lifeleveling/
├── MainActivity.kt          ponto de entrada
├── data/
│   ├── Models.kt            classes de dados (Player, Quest, CleanTask, Workout...)
│   ├── Defaults.kt          conteúdo inicial (tarefas, dungeon, exercícios)
│   └── Game.kt              o "Sistema": regras de XP, nível, missão diária, timer, salvamento
├── timer/
│   ├── TimerAlarm.kt        alarmes e notificações do timer
│   └── Feedback.kt          som e vibração
└── ui/
    ├── Components.kt        tema e componentes visuais (janela do Sistema, barras, botões)
    ├── AppRoot.kt           navegação, avisos do Sistema e janela de LEVEL UP
    ├── StatusScreen.kt
    ├── QuestsScreen.kt
    ├── CleaningScreen.kt
    ├── TimerScreen.kt
    ├── TrainingScreen.kt
    └── FinanceScreen.kt
```

**Para mudar as regras do jogo**, mexa em `Game.kt` (`xpToNext`, `rank`, `title`, `gainXp`).
**Para mudar as tarefas iniciais**, mexa em `Defaults.kt`. Atenção: o que já está salvo no celular não muda;
para ver os novos padrões, use "Zerar progresso".

## Como adicionar um módulo novo
1. Dados em `Models.kt` (e um campo novo em `GameData`, sempre com valor padrão).
2. Regras em `Game.kt`, dando XP com `gainXp` dentro de `act { }` (assim a ação pode ser desfeita).
3. Uma tela `ui/NomeScreen.kt` e uma entrada no enum `Module` em `AppRoot.kt`.

## Sons
Os efeitos ficam em `app/src/main/res/raw/sfx_*.wav` e foram sintetizados para o app.
Para trocar um som, substitua o arquivo mantendo o mesmo nome.
