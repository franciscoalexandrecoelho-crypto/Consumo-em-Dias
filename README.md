# Consumo em Dias

Aplicativo de controle de contas mensais e consumo por veículo.

## Estrutura

- `Code.gs`: backend Google Apps Script e comunicação com Google Planilhas/GitHub.
- `web/index.html`: interface responsiva do aplicativo.
- `version.json`: versão da interface usada pelo botão "Verificar atualizações".
- `appsscript.json`: manifesto sugerido para o projeto Apps Script.

## Serviços utilizados

- GitHub: guarda os códigos.
- Google Planilhas: banco de dados.
- Google Apps Script: backend e entrega da interface.

## Planilha

[Consumo em Dias - Banco de Dados](https://docs.google.com/spreadsheets/d/1qSC6rOXLJWxbkq4ntKxjRgQHcQk0SAbuDOQVHni9vIg/edit)

Abas esperadas: Configuracoes, Categorias, ContasMensais, Veiculos, Abastecimentos, RegistrosPersonalizados e VersaoApp.

## Configuração do Apps Script (usar o projeto existente)

1. Abra https://script.google.com/home e entre no projeto Apps Script já criado. Não crie outro projeto se a implantação atual estiver sendo usada.
2. No arquivo `Code.gs`, cole o conteúdo atualizado deste repositório e salve.
3. Se o manifesto `appsscript.json` estiver disponível no editor, mantenha o fuso `America/Fortaleza`, runtime `V8` e acesso `MYSELF`.
4. O repositório está público neste momento, então o aplicativo consegue ler os arquivos sem token.
5. Execute `setupDatabase` uma vez, autorizando o acesso à planilha.
6. Execute `testConnection` para conferir Apps Script, Planilhas e GitHub.
7. Em **Implantar > Gerenciar implantações**, edite a implantação existente, escolha **Nova versão** e clique em **Implantar**.
8. Mantenha o acesso restrito à sua conta Google enquanto os dados não tiverem um sistema próprio de usuários e autenticação.
9. Abra a URL da implantação no celular ou computador.

## Atualização

A interface em `web/index.html` é carregada do GitHub. Ao publicar uma nova interface, atualize também o campo `version` de `version.json`. O botão de atualização do aplicativo compara a versão e recarrega a interface.

Alterações no backend `Code.gs` exigem atualizar o código do projeto Apps Script e publicar uma nova versão da implantação. A atualização automática inicial cobre a interface; não instala automaticamente código servidor novo no Apps Script.

## Recursos da versão 1.1.0

- Lançamento mensal de contas (kWh, m³ ou outra unidade).
- Cálculo de custo por unidade, consumo médio diário e custo médio diário.
- Cadastro de veículos independentes.
- Registro de abastecimentos por data, litros e valor.
- Cálculo de preço por litro e km/L quando a quilometragem é informada em abastecimentos consecutivos.
- Categorias personalizadas por mês ou por evento.
- Tema claro/escuro.
- Histórico de lançamentos.
- Foto por categoria/aba usando endereço HTTPS, gerenciada nas Configurações.
- Painel mensal inclui também os valores de registros personalizados.

Senha de aplicativo e biometria ainda não estão implementadas nesta versão. O acesso inicial fica restrito à conta Google proprietária da implantação.
