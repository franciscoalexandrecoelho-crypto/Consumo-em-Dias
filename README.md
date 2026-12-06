# MeuConsumo

Aplicativo responsivo para acompanhar contas mensais, consumo diário, categorias personalizadas e abastecimento de veículos.

## Estrutura

- `Code.gs`: backend Google Apps Script e comunicação com Google Planilhas/GitHub.
- `web/index.html`: interface responsiva do aplicativo.
- `version.json`: versão da interface usada pelo botão "Verificar atualizações".
- `appsscript.json`: manifesto sugerido para o projeto Apps Script.

## Serviços utilizados

- GitHub: guarda os códigos e versões da interface.
- Google Planilhas: banco de dados dos registros.
- Google Apps Script: backend, autenticação por senha e entrega da interface.

## Planilha

[Consumo em Dias - Banco de Dados](https://docs.google.com/spreadsheets/d/1qSC6rOXLJWxbkq4ntKxjRgQHcQk0SAbuDOQVHni9vIg/edit)

Abas: Configuracoes, Categorias, ContasMensais, Veiculos, Abastecimentos, RegistrosPersonalizados e VersaoApp.

## Configuração do Apps Script

1. Abra https://script.google.com/home e entre no projeto Apps Script já criado.
2. No arquivo `Code.gs`, cole o conteúdo atualizado deste repositório e salve.
3. Mantenha o fuso `America/Fortaleza`, runtime `V8` e acesso `MYSELF` no manifesto.
4. O repositório está público; os arquivos são carregados por endereço RAW do GitHub, sem token.
5. Execute `setupDatabase` uma vez, autorizando o acesso à planilha.
6. Execute `testConnection` para conferir Apps Script, Planilhas e GitHub.
7. Em **Implantar > Gerenciar implantações**, edite a implantação existente, escolha **Nova versão** e clique em **Implantar**.
8. Mantenha o acesso restrito à sua conta Google.

## Recursos da versão 1.4.0

- Abas mensais iniciais para Enel (kWh) e Cagece (m³).
- Cálculo de consumo médio diário, custo diário e custo por unidade.
- Criação de categorias mensais ou por evento.
- Ativação e desativação de categorias sem apagar o histórico.
- Foto por categoria/aba usando endereço HTTPS.
- Cadastro de veículos e histórico de abastecimentos.
- Cálculo de preço por litro e km/L quando há hodômetro em abastecimentos consecutivos.
- Histórico consolidado de contas, abastecimentos e registros personalizados.
- Tema claro e escuro.
- Criação e alteração de senha do aplicativo, com hash e salt armazenados nas propriedades privadas do Apps Script.
- Bloqueio e desbloqueio do aplicativo por senha.
- Verificação de atualização da interface pelo GitHub.
- Painel MeuConsumo com tema preto/vermelho, cartões de energia, água e combustível e resumo mensal.
- Navegação inferior com Início, Relatórios, Nova Aba e Configurações.
- Configurações reorganizadas em Perfil, Segurança, Tema, Gerenciar Abas, Funções, Notificações, Backup e Sobre.

## Atualizações

A interface em `web/index.html` é carregada do GitHub. Ao publicar uma nova interface, atualize também o campo `version` de `version.json`. O botão de atualização compara a versão e recarrega a interface.

Alterações no backend `Code.gs` exigem atualizar o código do projeto Apps Script e publicar uma nova versão da implantação. A atualização pelo botão cobre a interface, não instala automaticamente código servidor novo no Apps Script.

## Biometria

- O APK Android usa `BiometricPrompt` e o leitor de impressão digital cadastrado nas configurações do celular.
- A autorização é vinculada ao aparelho: o segredo de autenticação é criptografado com uma chave do Android Keystore que exige autenticação biométrica para cada uso.
- O Apps Script armazena somente o hash desse segredo e cria uma sessão após validar a digital.
- O usuário ativa ou desativa a função em Configurações > Segurança; a senha do aplicativo continua disponível como alternativa.
- Se o aparelho não tiver uma digital cadastrada, cadastre-a em Configurações do Android > Segurança antes de ativar o recurso no MeuConsumo.

**Importante:** depois de atualizar este repositório, cole também o novo `Code.gs` no projeto Google Apps Script e publique uma nova versão da implantação para ativar a validação biométrica no servidor.


## Atualizações Android por cima da versão instalada

O aplicativo mantém o mesmo identificador Android (`com.consumoemdias.app`) e usa uma chave de assinatura permanente. Cada compilação recebe um `versionCode` crescente. Depois da migração inicial, o Android aceita as próximas versões por cima da instalação existente, sem desinstalar.

**Configuração única no GitHub:**

1. Abra o repositório e entre em **Settings > Secrets and variables > Actions**.
2. Crie o segredo `ANDROID_KEYSTORE_BASE64` copiando o valor correspondente do arquivo seguro fornecido nesta conversa.
3. Crie o segredo `ANDROID_KEYSTORE_PASSWORD`, também copiando o valor correspondente desse arquivo.
4. Não publique nem coloque esses valores no código ou em arquivos do repositório.
5. Depois de cadastrar os dois segredos, o workflow **Build Android APK** compilará APKs assinados com a mesma chave.

**Migração única:** as versões de teste 1.4.0 e 1.4.1 foram assinadas com chaves temporárias geradas nos ambientes descartáveis do GitHub Actions. O Android não permite substituir a assinatura durante uma atualização. Portanto, se uma dessas versões estiver instalada, será necessário desinstalar uma última vez e instalar a primeira versão assinada permanentemente. Os registros que já estão no Google Planilhas continuarão preservados; a biometria deste aparelho precisará ser cadastrada novamente. Depois dessa migração, não será necessário desinstalar para atualizar.

A chave permanente não pode ser perdida nem substituída. Nunca gere outra chave para esse mesmo aplicativo.


## Cadastro e acesso ao aplicativo

- No primeiro acesso, o MeuConsumo exige a criação de um login (nome de usuário ou e-mail) e uma senha com pelo menos 6 caracteres.
- Nas próximas aberturas, o usuário precisa informar login e senha para criar uma sessão.
- A impressão digital permanece como alternativa opcional depois de ativada pelo usuário.
- Instalações antigas que já tinham uma senha e ainda não tinham login precisam informar a senha atual durante o cadastro inicial do login.
- O login é salvo nas propriedades privadas do Apps Script; a senha é armazenada somente como hash com salt.
- O cadastro inicial não cria uma conta separada por pessoa: este projeto mantém uma conta de acesso do aplicativo.
