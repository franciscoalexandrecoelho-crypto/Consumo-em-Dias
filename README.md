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

[Consumo em Dias - Banco de Dados](https://docs.google.com/spreadsheets/d/1qShBK4MJUc-b_ZfS0o92GLbi7oFWY9RjAumkDXSFQNU/edit)

Abas esperadas: Configuracoes, Categorias, ContasMensais, Veiculos, Abastecimentos, RegistrosPersonalizados e VersaoApp.

## Configuração inicial do Apps Script

1. Abra https://script.google.com/home e crie um projeto chamado **Consumo em Dias**.
2. No arquivo `Code.gs`, substitua o conteúdo pelo arquivo `Code.gs` deste repositório.
3. Em **Configurações do projeto**, habilite a exibição do arquivo de manifesto `appsscript.json), se necessário, e substitua seu conteúdo pelo manifesto deste repositório.
4. O repositório está público neste momento, então o aplicativo consegue ler os arquivos sem token.
5. Se você mudar o repositório para privado, crie nas **Propriedades do script** a propriedade `GITHUB_TOKEN`, usando um token pessoal de acesso fino com acesso somente ao repositório `Consumo-em-Dias` e permissão **Contents: Read-only**.
6. Nunca coloque um token no código, no HTML, na planilha ou em conversas. Ele deve ficar somente nas Propriedades do script.
7. Salve e execute `setupDatabase` uma vez, autorizando o acesso à planilha.
8. Execute `testConnection` para conferir Apps Script, Planilhas e GitHub.
9. Implante como **Aplicativo da web**, executar como sua conta e acesso **Somente eu**.
10. Abra a URL da implantação no celular ou computador.

## Atualização

A interface em `web/index.html` é carregada do GitHub. Ao publicar uma nova interface, atualize também o campo `version` de `version.json`. O botão de atualização do aplicativo compara a versão e recarrega a interface.

Alterações no backend `Code.gs` exigem atualizar o código do projeto Apps Script e publicar uma nova versão da implantação. A atualização automática inicial cobre a interface; não instala automaticamente código servidor novo no Apps Script.

## Recursos da versão 1.0.0

- Lançamento mensal de contas (kWh, m³ ou outra unidade).
- Cálculo de custo por unidade, consumo médio diário e custo médio diário.
- Cadastro de veículos independentes.
- Registro de abastecimentos por data, litros e valor.
- Cálculo de preço por litro e km/L quando a quilometragem é informada em abastecimentos consecutivos.
- Categorias personalizadas por mês ou por evento.
- Tema claro/escuro.
- Histórico de lançamentos.

Senha de aplicativo e biometria ainda não estão implementadas nesta versão. O acesso inicial fica restrito à conta Google proprietária da implantação.
