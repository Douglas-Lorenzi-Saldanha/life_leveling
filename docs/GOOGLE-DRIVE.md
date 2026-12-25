# Backup no Google Drive com login (preparação)

Objetivo: botão "Conectar Google Drive" nas Configurações (Android, iPhone e computador).
O app salva sozinho numa pasta escondida do Drive da própria pessoa e restaura em qualquer aparelho com a mesma conta.

## Permissão usada

`https://www.googleapis.com/auth/drive.appdata`: o app só vê a pasta escondida dele mesmo, nada do resto do Drive.
O Google classifica como "Recomendado / Não sensível", então não precisa da verificação demorada das permissões amplas.

## Dados do app (já conferidos)

| O que o Google pede | Valor |
|---|---|
| Nome do pacote Android | `com.lorenziinfo.lifeleveling` |
| SHA-1 da assinatura (APK de release) | `95:29:73:19:36:78:B4:F9:F5:DB:71:77:90:D1:34:A8:89:F9:BA:71` |
| SHA-256 da assinatura | `7A:20:38:FB:81:D1:E0:7D:F4:5E:0E:D0:E2:FB:8E:9B:3D:25:F2:83:75:0F:D3:7D:6F:6B:7F:03:52:AF:69:54` |
| Endereço do site (origem JavaScript) | `https://douglas-lorenzi-saldanha.github.io` |
| Origem para testes locais | `http://localhost:4173` |

O SHA-1 foi tirado do certificado público do APK publicado (android-v1.0.64). Não é segredo: está dentro de todo APK.
Se a chave de assinatura (`lifeleveling-release.jks`) mudar, esse valor muda e o login do Android para de funcionar.

## Passo a passo no Google Cloud (fazer com a conta do Douglas)

Os nomes dos menus mudam de vez em quando; o Claude acompanha na hora.

1. Abrir https://console.cloud.google.com e criar o projeto **Life Leveling**.
2. Em **APIs e serviços → Biblioteca**, ativar a **Google Drive API**.
3. Em **Google Auth Platform** (tela de consentimento OAuth):
   - **Branding**: nome "Life Leveling", e-mail de suporte, logo (opcional).
   - **Público**: Externo, em modo **Teste**. Adicionar como usuários de teste o seu Gmail e o dos amigos que vão testar.
   - **Acesso a dados**: adicionar o escopo `.../auth/drive.appdata`.
4. Em **Clientes → Criar cliente**, tipo **Android**: pacote e SHA-1 da tabela acima.
5. Em **Clientes → Criar cliente**, tipo **Aplicativo da Web**: nas origens JavaScript autorizadas, colocar os dois endereços da tabela.
6. Copiar o **ID do cliente Web** (termina em `.apps.googleusercontent.com`) e mandar para o Claude.
   O ID do cliente não é segredo. **Não mandar nenhuma "chave secreta do cliente"**: o app não usa.

## Depois (feito pelo Claude)

- Android: login com a conta Google do celular e backup automático diário na pasta escondida do Drive.
- Web (iPhone/computador): botão "Entrar com Google" e salvar/restaurar no mesmo lugar.
- Mesmo formato de backup das duas versões (com fotos do perfil e dos pets).
- Para liberar a qualquer pessoa (sair do modo Teste): o Google pede a verificação simples de marca (nome e logo).
