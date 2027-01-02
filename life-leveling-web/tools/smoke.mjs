// Teste de fumaça num iPhone 12 simulado.
// No GitHub roda no WebKit (o motor do Safari); localmente pode usar o Chrome.
//  1. Abre o app como um jogador novo e passa pelas boas-vindas.
//  2. Abre as 5 abas e os módulos, usa as funções principais e tira prints.
//  3. Toca em botões aleatórios. Qualquer erro de JavaScript faz o teste falhar.
// Uso: node tools/smoke.mjs <url> <pasta-dos-prints>   (BROWSER=webkit|chromium, CHROME=/caminho)
import { chromium, webkit, devices } from 'playwright-core'
import { mkdirSync } from 'node:fs'

const url = process.argv[2] ?? 'http://localhost:4173/'
const out = process.argv[3] ?? 'prints'
mkdirSync(out, { recursive: true })
const engine = process.env.BROWSER === 'webkit' ? webkit : chromium
const browser = await engine.launch(engine === chromium ? { executablePath: process.env.CHROME ?? '/usr/bin/google-chrome', args: ['--no-sandbox'] } : {})
const iphone = devices['iPhone 12']
const ctx = await browser.newContext({ ...iphone, viewport: { width: 390, height: 844 }, locale: 'pt-BR', timezoneId: 'America/Sao_Paulo' })
const page = await ctx.newPage()

const errors = []
page.on('pageerror', e => errors.push(`ERRO: ${e.message}\n${e.stack ?? ''}`))
page.on('console', m => { if (m.type() === 'error' && !/Failed to load resource|favicon|net::|camera|getUserMedia|NotAllowed|NotFound/i.test(m.text())) errors.push(`console: ${m.text()}`) })

const log = s => console.log(`[iphone] ${s}`)
let n = 0
const shot = async name => page.screenshot({ path: `${out}/${String(n++).padStart(2, '0')}_${name}.png` })
const check = () => { if (errors.length) { console.log(errors.join('\n')); throw new Error('o app teve erro de JavaScript') } }
const dismissLevelUp = async () => {
  if (await page.locator('.levelup').isVisible().catch(() => false)) { await page.locator('.levelup').click(); await page.waitForTimeout(200) }
}
const tap = async (text, opts = {}) => {
  await dismissLevelUp()
  const loc = page.getByRole('button', { name: text, exact: opts.exact ?? false }).first()
  await loc.scrollIntoViewIfNeeded({ timeout: 8000 })
  // centraliza: barras fixas (abas e "Desfazer") podem cobrir o botão na borda de baixo
  await loc.evaluate(el => el.scrollIntoView({ block: 'center' })).catch(() => {})
  await loc.tap({ timeout: 8000 })
  await page.waitForTimeout(350)
  check()
}
const fill = async (label, value) => { await page.getByLabel(label, { exact: true }).first().fill(value); await page.waitForTimeout(150) }
const closeDialog = async () => { await page.locator('.overlay').last().click({ position: { x: 10, y: 10 } }).catch(() => {}); await page.waitForTimeout(250) }
const scrollAll = async () => { for (let i = 0; i < 6; i++) { await page.evaluate(() => window.scrollBy(0, 700)); await page.waitForTimeout(150) } await page.evaluate(() => window.scrollTo(0, 0)) }

try {
  await page.goto(url, { waitUntil: 'networkidle' })
  await page.waitForTimeout(600)
  await shot('abertura')
  // a abertura dura ~2,6 s: toca para pular só se ainda estiver na tela
  if (await page.locator('.splash').isVisible().catch(() => false)) await page.locator('.splash').click().catch(() => {})
  await page.getByRole('button', { name: 'Aceitar' }).waitFor({ timeout: 15000 })

  log('boas-vindas')
  await tap('Recusar')
  await tap('Aceitar')
  await tap('Pular por agora')
  await fill('Nome do Jogador', 'Robô de Teste')
  await fill('Data de nascimento', '25041991')
  await shot('registro')
  await tap('Próximo')
  await fill('Altura (cm)', '169')
  await fill('Peso (kg)', '95,5')
  await tap('Próximo')
  await tap('Próximo')
  await shot('conclusao')
  await tap('Entrar no Sistema')
  await page.waitForTimeout(500)
  await page.locator('.levelup').click().catch(() => {})
  await shot('status')

  log('quests: concluir, repetir, modelos, objetivos')
  await tap('Quests', { exact: true })
  await page.locator('.check').first().tap()
  await page.waitForTimeout(300)
  await dismissLevelUp()
  await tap('+ Nova quest')
  await tap('Modelos prontos')
  await shot('modelos_quest')
  await page.locator('.dialog .btn', { hasText: 'Única' }).first().tap()
  await tap('Pronto')
  await tap('+ Novo objetivo')
  await tap('Modelos prontos')
  await page.locator('.dialog .task', { hasText: 'Correr 5 km' }).locator('.btn').tap()
  await page.locator('.dialog .task', { hasText: 'Perder 10 kg' }).locator('.btn').tap()
  await tap('Pronto')
  await tap('+1')
  if (!(await page.getByText('Automático').first().isVisible())) throw new Error('meta de peso não ficou automática')
  await page.getByRole('button', { name: 'Caí' }).first().tap()
  const habito = page.locator('.task', { hasText: 'Arrumei a cama' }).first()
  await habito.getByRole('button', { name: '+1' }).tap(); await page.waitForTimeout(200)
  await habito.getByRole('button', { name: '+1' }).tap(); await page.waitForTimeout(200)
  await habito.getByText('hoje 2x').waitFor({ timeout: 5000 })
  await shot('quests')
  await scrollAll()
  check()

  log('limpeza e timer')
  await tap('Limpeza', { exact: true })
  await page.locator('.check').first().tap()
  await tap('+ Nova tarefa de limpeza')
  await tap('Modelos prontos')
  await page.locator('.dialog .btn', { hasText: '+' }).first().tap()
  await shot('modelos_limpeza')
  await tap('Pronto', { exact: true })
  await tap('Modo 15 minutos')
  await shot('modo15')
  await tap('Timer de 15 min')
  await tap('INICIAR BLOCO')
  await shot('timer')
  await tap('Pausar')
  await tap('Parar')
  await tap('‹ Limpeza')

  log('treino')
  await tap('Treino', { exact: true })
  await page.getByRole('button', { name: 'Treinar' }).first().tap()
  await page.locator('.dialog .check').first().tap()
  await page.waitForTimeout(300)
  await shot('treino_registro')
  await tap('Concluir (+')
  log('mapa muscular')
  await page.waitForTimeout(400)
  await dismissLevelUp()
  await page.locator('.task', { hasText: 'Academia A' }).getByRole('button', { name: 'Editar' }).tap()
  await page.locator('.dialog .grow', { hasText: 'Supino reto' }).first().tap()
  await page.waitForTimeout(300)
  await page.locator('.dialog').last().locator('svg path title', { hasText: 'Peito' }).first().evaluate(t => t.parentElement.dispatchEvent(new MouseEvent('click', { bubbles: true })))
  await shot('mapa_muscular')
  await tap('Pronto', { exact: true })
  await tap('Sugerir pelos músculos')
  await tap('Salvar', { exact: true })
  await tap('+ Registrar série')
  await tap('Supino', { exact: true })
  await fill('Peso (kg) · vazio = corpo', '60')
  await tap('Registrar', { exact: true })
  await tap('+ Registrar série')
  await page.locator('.dialog').last().getByLabel('Exercício', { exact: true }).fill('Flexão')
  await fill('Repetições', '20')
  await tap('Registrar', { exact: true })
  await page.getByText('peso do corpo x 20').first().waitFor({ timeout: 5000 })
  await page.getByRole('button', { name: 'Missão', exact: true }).first().waitFor({ timeout: 5000 })
  await scrollAll()
  check()

  log('módulos')
  for (const mod of ['Agenda', 'Loja', 'Finanças', 'Dieta', 'Estudos', 'Inventário', 'Pets', 'Configurações']) {
    await tap('Mais', { exact: true })
    await page.locator('.more-open').filter({ has: page.getByText(mod, { exact: true }) }).first().tap()
    await page.waitForTimeout(300)
    if (mod !== 'Loja' && mod !== 'Configurações' && mod !== 'Pets' && mod !== 'Agenda') {
      await tap('Configuração rápida')
      const add = page.locator('.overlay button', { hasText: 'Adicionar' }).last()
      if (await add.isDisabled()) await page.locator('.overlay .check-row').first().tap()
      await page.locator('.overlay button', { hasText: 'Adicionar' }).last().tap()
      await page.waitForTimeout(300)
      check()
    }
    if (mod === 'Agenda') {
      await tap('Sono 23:00–07:00')
      await tap('Salvar', { exact: true })
      await page.getByText('23:00–07:00 · todo dia · Sono').first().waitFor({ timeout: 5000 })
      // horário do próprio navegador (o fuso dele pode ser outro que o do servidor do teste)
      const hhmm = await page.evaluate(() => {
        const t = new Date(Date.now() + 20 * 60000), now = new Date()
        return t.getDate() !== now.getDate() ? '23:59' : `${String(t.getHours()).padStart(2, '0')}:${String(t.getMinutes()).padStart(2, '0')}`
      })
      await tap('+ Compromisso')
      await fill('O quê? (ex.: dentista, reunião)', 'Dentista')
      await fill('Horário', hhmm)
      await tap('Salvar', { exact: true })
      await page.getByText('Dentista').first().waitFor({ timeout: 5000 })
      await tap('⚔ Iniciar Raid')
      await page.getByText('Raid em andamento').first().waitFor({ timeout: 5000 })
      await page.getByRole('button', { name: 'Concluir Dentista' }).first().tap()
      await page.waitForTimeout(300)
      await page.getByText(`✓ ${hhmm}  Dentista`).first().waitFor({ timeout: 5000 })
      await shot('agenda')
      // folga amanhã, semana e mês
      await tap('Próximo')
      await tap('🏖 Marcar folga neste dia')
      await page.getByText('🏖 FOLGA').first().waitFor({ timeout: 5000 })
      await tap('Semana', { exact: true })
      await page.getByText('Semana de').first().waitFor({ timeout: 5000 })
      await page.getByText('🏖 folga').first().waitFor({ timeout: 5000 })
      await tap('Mês', { exact: true })
      await page.locator('.month-cell').first().waitFor({ timeout: 5000 })
      await shot('agenda-mes')
      await page.locator('.month-cell.today').tap()
      await page.getByText('MODO RAID').first().waitFor({ timeout: 5000 })
      check()
    }
    if (mod === 'Pets') {
      await tap('+ Novo companheiro')
      await fill('Nome', 'Mingau')
      await tap('Salvar', { exact: true })
      await page.locator('.overlay button', { hasText: 'Criar' }).last().tap()
      await page.waitForTimeout(300)
      await tap('+ Vacina ou remédio')
      await tap('V4', { exact: true })
      await tap('+1 ano', { exact: true })
      await tap('Salvar', { exact: true })
      await shot('pets')
    }
    if (mod === 'Finanças') {
      await tap('+ Conta')
      await fill('Nome (ex.: Nubank, Caixa, Reserva)', 'Nubank')
      await fill('Saldo atual', '1.250,00')
      await tap('Salvar', { exact: true })
      await tap('− Gasto')
      await fill('Valor', '45,90')
      await tap('Registrar', { exact: true })
      await tap('+ Conta a pagar')
      await fill('Nome (ex.: Internet, Celular parcelado)', 'Internet')
      await fill('Valor', '99,90')
      await tap('Salvar', { exact: true })
      await page.getByRole('button', { name: 'Pagar' }).first().tap()
      await page.waitForTimeout(300)
      await page.locator('.dialog').getByRole('button', { name: 'Pagar' }).tap()
      await page.waitForTimeout(300)
      // cartão de crédito: limite, gasto no cartão e fatura
      await tap('+ Cartão de crédito')
      await fill('Nome (ex.: Nubank crédito, Inter)', 'Nubank crédito')
      await fill('Limite do cartão', '2.000,00')
      await fill('Quanto já está usado (fatura em aberto + parcelas)', '150,00')
      await tap('Salvar', { exact: true })
      if (!(await page.getByText('R$ 1.850,00').first().isVisible())) throw new Error('crédito disponível errado')
      await tap('− Gasto')
      await fill('Valor', '100,00')
      await page.locator('.dialog .chip', { hasText: 'Nubank crédito' }).tap()
      await tap('Registrar', { exact: true })
      if (!(await page.getByText('R$ 1.750,00').first().isVisible())) throw new Error('gasto no cartão não usou o limite')
      await page.getByRole('button', { name: 'Pagar fatura' }).first().tap()
      await page.locator('.dialog').getByRole('button', { name: 'Pagar' }).tap()
      await page.waitForTimeout(300)
      // parcelado que começa no mês que vem
      await tap('+ Conta a pagar')
      await fill('Nome (ex.: Internet, Celular parcelado)', 'Celular')
      await tap('Parcelada', { exact: true })
      await fill('Valor de cada parcela', '150,00')
      await tap('Próximo mês', { exact: true })
      if (!(await page.getByText('nada a pagar em').first().isVisible())) throw new Error('parcelado começou neste mês')
      await tap('Salvar', { exact: true })
      if (!(await page.getByText('Começam depois').first().isVisible())) throw new Error('parcelado futuro não listado')
      await shot('credito-e-parcelas')
      check()
    }
    if (mod === 'Dieta') {
      await tap('+1 copo')
      await tap('+500 ml')
      await tap('+ Refeição')
      await fill('O que comeu?', 'Arroz, feijão e frango')
      await fill('Calorias (kcal)', '650')
      await fill('Proteína (g)', '40')
      await tap('Registrar', { exact: true })
      await tap('⚖ Registrar peso')
      await fill('Peso de hoje (kg)', '95,1')
      await fill('Peso-meta (kg, opcional)', '85')
      await tap('Salvar', { exact: true })
    }
    if (mod === 'Inventário') {
      await page.locator('.slot', { hasText: 'Novo' }).tap()
      await fill('Nome', 'Iogurte')
      await tap('Alimentos')
      await fill('Validade', '01012020')
      await tap('Salvar', { exact: true })
      // lista de compras -> inventário -> refeição com item da despensa
      await tap('+ Adicionar à lista')
      await fill('O que comprar?', 'Ovos')
      await page.locator('.overlay button', { hasText: 'Adicionar' }).last().tap()
      await page.getByRole('button', { name: 'Comprei Ovos' }).tap()
      await tap('Pôr no inventário')
      await page.locator('.slot', { hasText: 'Ovos' }).first().waitFor({ timeout: 5000 })
      await page.locator('.slot', { hasText: 'Ovos' }).first().tap()
      await fill('kcal (1 porção)', '70')
      await tap('Salvar', { exact: true })
      await shot('inventario-compras')
      await tap('‹ Mais')
      await page.locator('.more-open').filter({ has: page.getByText('Dieta', { exact: true }) }).first().tap()
      await tap('+ Refeição')
      await tap('Ovos (1) · 70')
      await tap('Registrar', { exact: true })
      await page.getByText('Ovos').first().waitFor({ timeout: 5000 })
      await tap('‹ Mais')
      await page.locator('.more-open').filter({ has: page.getByText('Inventário', { exact: true }) }).first().tap()
      await page.getByText('1× Ovos').first().waitFor({ timeout: 5000 })
    }
    await shot(mod)
    await scrollAll()
    check()
    await tap('‹ Mais')
  }

  log('barra de atalhos e metas ligadas')
  await tap('Mais', { exact: true })
  await tap('Fixar Finanças na barra')
  await tap('Finanças', { exact: true })
  await tap('+ Nova meta')
  await fill('Quanto quer juntar (R$)', '2000')
  await page.locator('.overlay button', { hasText: 'Criar' }).last().tap()
  await page.waitForTimeout(300)
  check()
  if (!(await page.getByText('Automático').first().isVisible())) throw new Error('meta de dinheiro não apareceu')
  await shot('meta-dinheiro')
  await tap('Quests', { exact: true })
  await scrollAll()
  check()

  log('save ligado a um arquivo do Drive')
  const nativeFs = await page.evaluate(() => typeof window.showSaveFilePicker === 'function')
  if (!nativeFs) {
    // Safari/iPhone: o recurso não existe; a tela tem que avisar
    await tap('Mais', { exact: true })
    await page.locator('.more-open', { hasText: 'Configurações' }).first().tap()
    await page.waitForTimeout(300)
    if (!(await page.getByText('Este navegador não deixa').first().isVisible())) throw new Error('aviso de save ligado indisponível não apareceu')
    check()
  } else {
    await page.evaluate(() => {
      const f = { text: '' }
      window.__fakeFile = f
      const h = {
        name: 'life-leveling-save.json', kind: 'file',
        queryPermission: async () => 'granted', requestPermission: async () => 'granted',
        getFile: async () => ({ text: async () => f.text }),
        createWritable: async () => { let buf = ''; return { write: async t => { buf = t }, close: async () => { f.text = buf } } }
      }
      window.showSaveFilePicker = async () => h
      window.showOpenFilePicker = async () => [h]
    })
    await tap('Mais', { exact: true })
    await page.locator('.more-open', { hasText: 'Configurações' }).first().tap()
    await page.waitForTimeout(300)
    await tap('☁ Criar save no Drive')
    await page.waitForTimeout(800)
    const first = await page.evaluate(() => window.__fakeFile.text)
    if (!first.startsWith('{"savedAt":')) throw new Error('save ligado não gravou o arquivo')
    if (!(await page.getByText('Ligado a: life-leveling-save.json').first().isVisible())) throw new Error('save ligado não aparece')
    // outro aparelho grava um save mais novo: ao voltar para a aba, o app puxa
    await page.evaluate(() => {
      const j = JSON.parse(window.__fakeFile.text)
      j.savedAt = Date.now() + 60000; j.savedBy = 'Android'; j.crystals = 4321
      window.__fakeFile.text = JSON.stringify(j)
      Object.defineProperty(document, 'visibilityState', { value: 'visible', configurable: true })
      document.dispatchEvent(new Event('visibilitychange'))
    })
    await page.waitForTimeout(1200)
    const crystals = await page.evaluate(() => JSON.parse(localStorage.getItem('ll_game_data')).crystals)
    if (crystals !== 4321) throw new Error('não puxou o save mais novo do arquivo: ' + crystals)
    await shot('save-ligado')
    check()
  }

  log('modo foco rígido: pergunta ao voltar')
  await page.evaluate(() => window.dispatchEvent(new CustomEvent('ll-strict-check', { detail: 180000 })))
  await page.waitForTimeout(400)
  if (!(await page.getByText('Só bloqueei a tela').first().isVisible())) throw new Error('modo rígido não perguntou')
  await shot('foco-rigido')
  await tap('Só bloqueei a tela')
  check()

  log('toques aleatórios')
  for (let i = 0; i < 200; i++) {
    const buttons = page.locator('button:visible, .task:visible, .slot:visible, .chip:visible')
    const count = await buttons.count()
    if (count === 0) break
    const b = buttons.nth(Math.floor(Math.random() * count))
    const text = (await b.textContent().catch(() => '')) ?? ''
    // não zerar o progresso nem trocar de arquivo no meio do teste
    if (/Zerar|Restaurar|Atualizar agora|Fazer backup|Salvar arquivo|Tirar ou escolher|Ler código/i.test(text)) continue
    if (process.env.DEBUG) console.log(`  toque ${i}: ${text.trim().substring(0, 40)}`)
    await b.tap({ timeout: 400, force: true }).catch(() => {})
    await page.waitForTimeout(60)
    if (i % 25 === 0) { await page.locator('.levelup').click().catch(() => {}); await closeDialog() }
    check()
  }
  await shot('final')

  log('dados continuam depois de recarregar')
  await page.reload({ waitUntil: 'networkidle' })
  if (await page.locator('.splash').isVisible().catch(() => false)) await page.locator('.splash').click().catch(() => {})
  await page.locator('text=Robô de Teste').first().waitFor({ timeout: 15000 })
  const name = await page.locator('text=Robô de Teste').count()
  if (name === 0) throw new Error('o progresso não ficou salvo depois de recarregar')
  check()
  log('OK: nenhum erro')
} catch (e) {
  await shot('ERRO').catch(() => {})
  console.log(errors.join('\n'))
  console.log(`[iphone] FALHOU: ${e.message}`)
  await browser.close()
  process.exit(1)
}
await browser.close()
