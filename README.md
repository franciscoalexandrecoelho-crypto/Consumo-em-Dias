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

## Recursos da versão 1.3.0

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

A impressão digital ainda não foi ativada. O endereço atual do Apps Script não oferece uma origem própria que permita garantir o fluxo biométrico WebAuthn. A interface informa essa limitação em vez de apresentar um botão de biometria que não autentique corretamente.
