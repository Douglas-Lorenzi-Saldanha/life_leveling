# Life Leveling para iPhone (web instalável)

Versão do Life Leveling que roda no Safari e se instala na tela de início do iPhone.
As regras do jogo e o formato do backup são os mesmos do app Android.

**Link:** https://douglas-lorenzi-saldanha.github.io/life_leveling/

## Como instalar no iPhone
1. Abra o link no **Safari** (não funciona como app pelo Chrome do iPhone).
2. Toque em **Compartilhar** (⬆) → **Adicionar à Tela de Início**.
3. Abra sempre pelo ícone: os dados ficam guardados no app.

## O que só existe no Android
Lembrete diário, aviso do timer com o app fechado, leitura das notificações do Nubank,
passos/calorias do relógio (Health Connect), widget e backup automático numa pasta.

## Desenvolvimento
```
npm ci
npm test          # regras do jogo
npm run dev       # abre no navegador
npm run build     # gera a pasta dist
```
O GitHub Actions (`gerar-web-iphone.yml`) testa num iPhone 12 simulado (WebKit),
publica no GitHub Pages e marca a versão com a tag `web-v1.0.N`.
