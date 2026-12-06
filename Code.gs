const APP_CONFIG = {
  SPREADSHEET_ID: "1qSC6rOXLJWxbkq4ntKxjRgQHcQk0SAbuDOQVHni9vIg",
  GITHUB_OWNER: "franciscoalexandrecoelho-crypto",
  GITHUB_REPO: "Consumo-em-Dias",
  GITHUB_BRANCH: "main",
  HTML_PATH: "web/index.html",
  VERSION_PATH: "version.json"
};

/**
 * Entrada do aplicativo. A interface é carregada do repositório GitHub público.
 * Nenhuma chave de API é necessária para ler os arquivos do GitHub.
 */
function doGet() {
  try {
    const version = getRemoteVersion_(true);
    const html = readGithubFile_(APP_CONFIG.HTML_PATH, true)
      .replace(/__APP_VERSION__/g, version);

    return HtmlService.createHtmlOutput(html)
      .setTitle("MeuConsumo")
      .addMetaTag("viewport", "width=device-width, initial-scale=1, maximum-scale=1");
  } catch (error) {
    const message = String(error && error.message ? error.message : error);
    return HtmlService.createHtmlOutput(
      '<main style="font-family:Arial;padding:24px;max-width:600px;margin:auto">' +
      '<h2>MeuConsumo</h2><p>Não foi possível carregar a interface.</p>' +
      '<p>Confira se o repositório GitHub está público e se os arquivos existem na branch main.</p>' +
      '<small>' + escapeHtml_(message) + '</small></main>'
    ).setTitle("Configuração do Consumo em Dias");
  }
}

/** Execute uma vez no editor para conferir a planilha e preparar as abas. */
function setupDatabase() {
  const schemas = {
    Configuracoes: ["chave", "valor", "descricao"],
    Categorias: ["categoria_id", "nome", "tipo_registro", "unidade", "icone", "foto_url", "ativo"],
    ContasMensais: ["registro_id", "categoria_id", "mes_referencia", "data_inicio", "data_fim", "consumo", "valor_fatura", "custo_por_unidade", "consumo_diario", "custo_diario", "criado_em", "observacoes"],
    Veiculos: ["veiculo_id", "nome", "tipo", "marca", "modelo", "ano", "placa", "foto_url", "ativo"],
    Abastecimentos: ["abastecimento_id", "veiculo_id", "data", "litros", "valor_total", "preco_litro", "odometro_km", "km_desde_ultimo", "km_por_litro", "observacoes", "criado_em"],
    RegistrosPersonalizados: ["registro_id", "categoria_id", "data", "quantidade", "unidade", "valor", "observacoes", "criado_em"],
    VersaoApp: ["chave", "valor", "atualizado_em"]
  };

  const ss = SpreadsheetApp.openById(APP_CONFIG.SPREADSHEET_ID);
  Object.keys(schemas).forEach(function(name) {
    let sheet = ss.getSheetByName(name);
    if (!sheet) sheet = ss.insertSheet(name);
    if (sheet.getLastRow() === 0) {
      sheet.getRange(1, 1, 1, schemas[name].length).setValues([schemas[name]]);
      sheet.setFrozenRows(1);
    }
  });

  ensureDefaultCategories_();
  return {
    success: true,
    spreadsheetName: ss.getName(),
    sheets: Object.keys(schemas)
  };
}

/** Diagnóstico simples das três partes: Apps Script, Planilhas e GitHub. */
function testConnection() {
  const ss = SpreadsheetApp.openById(APP_CONFIG.SPREADSHEET_ID);
  const version = getRemoteVersion_();
  return {
    success: true,
    spreadsheet: ss.getName(),
    githubRepository: APP_CONFIG.GITHUB_OWNER + "/" + APP_CONFIG.GITHUB_REPO,
    appVersion: version
  };
}

/** Dados necessários para montar a tela inicial. */
function getInitialData(sessionToken) {
  requireAppSession_(sessionToken);
  ensureDefaultCategories_();
  const allCategories = readObjects_("Categorias");
  const fixedDefaults = [
    {categoria_id:"enel",nome:"Enel",tipo_registro:"mensal",unidade:"kWh",icone:"⚡",foto_url:"",ativo:true},
    {categoria_id:"cagece",nome:"Cagece",tipo_registro:"mensal",unidade:"m³",icone:"💧",foto_url:"",ativo:true}
  ];
  const fixedCategories = fixedDefaults.map(function(base) {
    const existing = allCategories.find(function(row) {
      return row && String(row.categoria_id || "").trim().toLowerCase() === base.categoria_id;
    }) || {};
    return Object.assign({}, base, existing, {
      categoria_id: base.categoria_id,
      nome: existing.nome || base.nome,
      tipo_registro: "mensal",
      unidade: base.unidade,
      ativo: true
    });
  });
  const customCategories = allCategories.filter(function(row) {
    return row && !fixedDefaults.some(function(base) {
      return String(row.categoria_id || "").trim().toLowerCase() === base.categoria_id;
    });
  });
  const activeCustomCategories = customCategories.filter(function(row) {
    return String(row.ativo).toUpperCase() !== "FALSE";
  });
  return {
    categories: fixedCategories.concat(activeCustomCategories),
    allCategories: fixedCategories.concat(customCategories),
    monthlyBills: readObjects_("ContasMensais"),
    vehicles: readObjects_("Veiculos").filter(function(row) {
      return String(row.ativo).toUpperCase() !== "FALSE";
    }),
    refuelings: readObjects_("Abastecimentos"),
    customRecords: readObjects_("RegistrosPersonalizados"),
    settings: getSettings_(),
    appVersion: getRemoteVersion_()
  };
}

/** Registra uma conta mensal de energia, água ou outra categoria mensal. */
function saveMonthlyBill(payload, sessionToken) {
  requireAppSession_(sessionToken);
  payload = payload || {};
  const categoryId = requiredText_(payload.categoryId, "Categoria");
  const month = requiredText_(payload.month, "Mês de referência");
  const startDate = requiredText_(payload.startDate, "Data inicial");
  const endDate = requiredText_(payload.endDate, "Data final");
  const consumption = positiveNumber_(payload.consumption, "Consumo");
  const amount = nonNegativeNumber_(payload.amount, "Valor da fatura");
  const category = readObjects_("Categorias").filter(function(row) {
    return String(row.categoria_id) === categoryId;
  })[0];

  if (!category) throw new Error("Categoria não encontrada.");
  if (String(category.tipo_registro) !== "mensal") {
    throw new Error("Esta categoria não está configurada para registros mensais.");
  }

  const days = inclusiveDays_(startDate, endDate);
  const costPerUnit = amount / consumption;
  const dailyConsumption = consumption / days;
  const dailyCost = amount / days;

  const id = Utilities.getUuid();
  appendRow_("ContasMensais", [
    id, categoryId, month, startDate, endDate, consumption, amount,
    round_(costPerUnit, 4), round_(dailyConsumption, 4),
    round_(dailyCost, 2), new Date().toISOString(),
    String(payload.notes || "")
  ]);

  return {
    success: true,
    id: id,
    days: days,
    costPerUnit: round_(costPerUnit, 4),
    dailyConsumption: round_(dailyConsumption, 4),
    dailyCost: round_(dailyCost, 2)
  };
}

/** Cria uma aba/categoria personalizada. */
function createCategory(payload, sessionToken) {
  requireAppSession_(sessionToken);
  payload = payload || {};
  const name = requiredText_(payload.name, "Nome da categoria");
  const type = String(payload.recordType || "evento");
  if (["mensal", "evento"].indexOf(type) === -1) {
    throw new Error("Tipo de registro inválido.");
  }

  const id = "cat_" + Utilities.getUuid().replace(/-/g, "").substring(0, 12);
  appendRow_("Categorias", [
    id, name, type, String(payload.unit || "unidade"),
    String(payload.icon || "📊"), String(payload.photoUrl || ""), true
  ]);
  return { success: true, id: id };
}

/** Cadastra um veículo; cada veículo recebe seu próprio histórico. */
function createVehicle(payload, sessionToken) {
  requireAppSession_(sessionToken);
  payload = payload || {};
  const name = requiredText_(payload.name, "Nome do veículo");
  const id = "veh_" + Utilities.getUuid().replace(/-/g, "").substring(0, 12);

  appendRow_("Veiculos", [
    id, name, String(payload.type || "moto"), String(payload.brand || ""),
    String(payload.model || ""), String(payload.year || ""),
    String(payload.plate || ""), String(payload.photoUrl || ""), true
  ]);
  return { success: true, id: id };
}

/** Registra um abastecimento e calcula preço por litro e rendimento, se houver hodômetro. */
function saveRefueling(payload, sessionToken) {
  requireAppSession_(sessionToken);
  payload = payload || {};
  const vehicleId = requiredText_(payload.vehicleId, "Veículo");
  const date = requiredText_(payload.date, "Data");
  const liters = positiveNumber_(payload.liters, "Litros abastecidos");
  const amount = positiveNumber_(payload.amount, "Valor pago");
  const odometer = payload.odometer === "" || payload.odometer === null ||
    typeof payload.odometer === "undefined" ? "" : nonNegativeNumber_(payload.odometer, "Quilometragem");

  const vehicleExists = readObjects_("Veiculos").some(function(row) {
    return String(row.veiculo_id) === vehicleId;
  });
  if (!vehicleExists) throw new Error("Veículo não encontrado.");

  const previous = readObjects_("Abastecimentos")
    .filter(function(row) { return String(row.veiculo_id) === vehicleId && row.odometro_km !== ""; })
    .sort(function(a, b) { return String(b.data).localeCompare(String(a.data)); })[0];

  let distance = "";
  let kmPerLiter = "";
  if (odometer !== "" && previous && Number(previous.odometro_km) > 0) {
    distance = Number(odometer) - Number(previous.odometro_km);
    if (distance < 0) throw new Error("A quilometragem deve ser maior que a do abastecimento anterior.");
    if (distance > 0) kmPerLiter = round_(distance / liters, 2);
  }

  const pricePerLiter = amount / liters;
  const id = Utilities.getUuid();
  appendRow_("Abastecimentos", [
    id, vehicleId, date, liters, amount, round_(pricePerLiter, 3),
    odometer, distance, kmPerLiter, String(payload.notes || ""),
    new Date().toISOString()
  ]);

  return {
    success: true,
    id: id,
    pricePerLiter: round_(pricePerLiter, 3),
    distance: distance,
    kmPerLiter: kmPerLiter
  };
}

/** Registra um item de uma categoria personalizada do tipo evento. */
function saveCustomRecord(payload, sessionToken) {
  requireAppSession_(sessionToken);
  payload = payload || {};
  const categoryId = requiredText_(payload.categoryId, "Categoria");
  const date = requiredText_(payload.date, "Data");
  const quantity = positiveNumber_(payload.quantity, "Quantidade");
  const amount = nonNegativeNumber_(payload.amount, "Valor");
  const category = readObjects_("Categorias").filter(function(row) {
    return String(row.categoria_id) === categoryId;
  })[0];

  if (!category) throw new Error("Categoria não encontrada.");
  if (String(category.tipo_registro) !== "evento") {
    throw new Error("Use o formulário mensal para esta categoria.");
  }

  const id = Utilities.getUuid();
  appendRow_("RegistrosPersonalizados", [
    id, categoryId, date, quantity, String(payload.unit || category.unidade || ""),
    amount, String(payload.notes || ""), new Date().toISOString()
  ]);
  return { success: true, id: id };
}


/** Estado da proteção por senha. Não expõe senha, hash nem salt ao navegador. */
function getSecurityStatus() {
  const props = PropertiesService.getUserProperties();
  const passwordConfigured = !!props.getProperty("APP_PASSWORD_HASH");
  const loginName = props.getProperty("APP_LOGIN_NAME") || "";
  return {
    passwordConfigured: passwordConfigured,
    loginConfigured: !!loginName,
    accountConfigured: !!loginName && passwordConfigured,
    loginName: loginName,
    biometricConfigured: !!props.getProperty("APP_BIOMETRIC_HASH")
  };
}
function registerBiometricDevice(deviceSecret, sessionToken) {
  requireAppSession_(sessionToken);
  if (!PropertiesService.getUserProperties().getProperty("APP_PASSWORD_HASH")) {
    throw new Error("Crie uma senha do aplicativo antes de ativar a impressão digital.");
  }
  const hash = hashBiometricSecret_(deviceSecret);
  PropertiesService.getUserProperties().setProperty("APP_BIOMETRIC_HASH", hash);
  return { success: true };
}

/** Autentica um aparelho que já foi autorizado pelo usuário. */
function loginAppWithBiometric(deviceSecret) {
  const props = PropertiesService.getUserProperties();
  if (!props.getProperty("APP_LOGIN_NAME") || !props.getProperty("APP_PASSWORD_HASH")) {
    throw new Error("Cadastre seu login e senha antes de usar a digital.");
  }
  const storedHash = props.getProperty("APP_BIOMETRIC_HASH");
  const suppliedHash = hashBiometricSecret_(deviceSecret);
  if (!storedHash || storedHash !== suppliedHash) {
    throw new Error("A digital não está autorizada para este aparelho. Entre com seu login e senha.");
  }
  return { success: true, sessionToken: createAppSession_() };
}
function disableBiometricDevice(sessionToken) {
  requireAppSession_(sessionToken);
  PropertiesService.getUserProperties().deleteProperty("APP_BIOMETRIC_HASH");
  return { success: true };
}

/** Guarda somente o hash do segredo; o segredo original fica protegido no Android Keystore. */
function hashBiometricSecret_(secret) {
  secret = String(secret || "");
  if (!/^[A-Za-z0-9+/=_-]{40,64}$/.test(secret)) {
    throw new Error("Não foi possível validar a autorização biométrica.");
  }
  const digest = Utilities.computeDigest(
    Utilities.DigestAlgorithm.SHA_256,
    secret,
    Utilities.Charset.UTF_8
  );
  return Utilities.base64EncodeWebSafe(digest);
}

/** Abre uma sessão sem senha somente enquanto o usuário ainda não configurou uma. */
function openAppSession() {
  throw new Error("Crie seu login e senha para acessar o MeuConsumo.");
}
function normalizeAppLogin_(login) {
  login = String(login || "").trim().toLowerCase();
  if (!/^[a-z0-9][a-z0-9._@+-]{2,49}$/.test(login)) {
    throw new Error("O login deve ter de 3 a 50 caracteres, sem espaços. Use letras, números, ponto, hífen ou underline.");
  }
  return login;
}

/** Cadastro inicial do login e senha do aplicativo. */
function setupAppAccount(login, password) {
  login = normalizeAppLogin_(login);
  password = String(password || "");
  if (password.length < 6) throw new Error("A senha deve ter pelo menos 6 caracteres.");

  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    const props = PropertiesService.getUserProperties();
    if (props.getProperty("APP_LOGIN_NAME")) {
      throw new Error("Já existe um login cadastrado. Entre com seu login e senha.");
    }

    // Mantém a senha já existente em instalações antigas que ainda não tinham login.
    const oldHash = props.getProperty("APP_PASSWORD_HASH");
    if (oldHash && !verifyAppPassword_(password)) {
      throw new Error("Para concluir o cadastro, informe a senha que você já usava no aplicativo.");
    }
    if (!oldHash) {
      const salt = Utilities.getUuid() + Utilities.getUuid();
      props.setProperty("APP_PASSWORD_SALT", salt);
      props.setProperty("APP_PASSWORD_HASH", hashAppPassword_(password, salt));
    }

    props.setProperty("APP_LOGIN_NAME", login);
    return { success: true, loginName: login, sessionToken: createAppSession_() };
  } finally {
    lock.releaseLock();
  }
}

/** Autentica login e senha e cria uma sessão temporária. */
function loginAppAccount(login, password) {
  const props = PropertiesService.getUserProperties();
  const savedLogin = props.getProperty("APP_LOGIN_NAME");
  if (!savedLogin) throw new Error("Ainda não existe uma conta. Cadastre seu login e senha.");
  let suppliedLogin = "";
  try { suppliedLogin = normalizeAppLogin_(login); } catch (e) { suppliedLogin = ""; }
  if (suppliedLogin !== savedLogin || !verifyAppPassword_(String(password || ""))) {
    throw new Error("Login ou senha incorretos. Tente novamente.");
  }
  return { success: true, sessionToken: createAppSession_() };
}
function setupAppPassword() {
  throw new Error("Cadastre seu login e sua senha na tela inicial.");
}
function loginAppPassword() {
  throw new Error("Informe seu login e sua senha.");
}
function changeAppPassword(currentPassword, newPassword, sessionToken) {
  requireAppSession_(sessionToken);
  if (!verifyAppPassword_(String(currentPassword || ""))) {
    throw new Error("A senha atual está incorreta.");
  }
  newPassword = String(newPassword || "");
  if (newPassword.length < 6) throw new Error("A nova senha deve ter pelo menos 6 caracteres.");

  const props = PropertiesService.getUserProperties();
  const salt = Utilities.getUuid() + Utilities.getUuid();
  props.setProperty("APP_PASSWORD_SALT", salt);
  props.setProperty("APP_PASSWORD_HASH", hashAppPassword_(newPassword, salt));

  props.deleteProperty("APP_BIOMETRIC_HASH");
  CacheService.getUserCache().remove("consumo_session_" + sessionToken);
  return { success: true, sessionToken: createAppSession_() };
}

/** Desativa uma categoria sem apagar seus lançamentos antigos. */
function setCategoryActive(categoryId, active, sessionToken) {
  requireAppSession_(sessionToken);
  categoryId = requiredText_(categoryId, "Categoria");
  if (["enel","cagece"].indexOf(categoryId.toLowerCase())>=0 && !(active===true || String(active).toUpperCase()==="TRUE")) throw new Error("Enel e Cagece são abas fixas.");
  const sheet = getSheet_("Categorias");
  const rows = sheet.getDataRange().getValues();

  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][0]) === categoryId) {
      sheet.getRange(i + 1, 7).setValue(active === true || String(active).toUpperCase() === "TRUE");
      return { success: true, categoryId: categoryId, active: active === true || String(active).toUpperCase() === "TRUE" };
    }
  }
  throw new Error("Categoria não encontrada.");
}

function createAppSession_() {
  const token = Utilities.getUuid() + Utilities.getUuid();
  CacheService.getUserCache().put("consumo_session_" + token, "1", 21600);
  return token;
}

function requireAppSession_(token) {
  token = String(token || "");
  if (!token || CacheService.getUserCache().get("consumo_session_" + token) !== "1") {
    throw new Error("Sua sessão expirou. Desbloqueie o aplicativo novamente.");
  }
}

function hashAppPassword_(password, salt) {
  const digest = Utilities.computeDigest(
    Utilities.DigestAlgorithm.SHA_256,
    String(salt) + "|" + String(password)
  );
  return Utilities.base64Encode(digest);
}

function verifyAppPassword_(password) {
  const props = PropertiesService.getUserProperties();
  const salt = props.getProperty("APP_PASSWORD_SALT");
  const expected = props.getProperty("APP_PASSWORD_HASH");
  if (!salt || !expected) return false;
  return hashAppPassword_(password, salt) === expected;
}

/** Salva preferências simples, como o tema claro/escuro. */
/** Atualiza a foto de uma aba/categoria existente. Aceita somente URL HTTPS. */
function updateCategoryPhoto(categoryId, photoUrl, sessionToken) {
  requireAppSession_(sessionToken);
  categoryId = requiredText_(categoryId, "Categoria");
  photoUrl = String(photoUrl || "").trim();

  if (photoUrl && !/^https:\/\/\S+$/i.test(photoUrl)) {
    throw new Error("A foto precisa estar em um endereço HTTPS válido.");
  }

  const sheet = getSheet_("Categorias");
  const rows = sheet.getDataRange().getValues();

  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][0]) === categoryId) {
      sheet.getRange(i + 1, 6).setValue(photoUrl);
      return { success: true, categoryId: categoryId, photoUrl: photoUrl };
    }
  }

  throw new Error("Categoria não encontrada.");
}

function saveSetting(key, value, sessionToken) {
  requireAppSession_(sessionToken);
  key = requiredText_(key, "Configuração");
  if (["tema"].indexOf(key) === -1) throw new Error("Configuração não permitida.");
  const sheet = getSheet_("Configuracoes");
  const rows = sheet.getDataRange().getValues();
  let foundRow = 0;

  for (let i = 1; i < rows.length; i++) {
    if (String(rows[i][0]) === key) {
      foundRow = i + 1;
      break;
    }
  }

  if (foundRow) {
    sheet.getRange(foundRow, 2).setValue(String(value));
  } else {
    sheet.appendRow([key, String(value), "Preferência do usuário"]);
  }
  return { success: true };
}

/** Compara a versão do aplicativo com a versão publicada no GitHub. */
function checkForUpdates(currentVersion, sessionToken) {
  requireAppSession_(sessionToken);
  const remoteVersion = getRemoteVersion_(true);
  const updateAvailable = String(remoteVersion) !== String(currentVersion || "");
  if (updateAvailable) {
    CacheService.getScriptCache().remove("github_" + APP_CONFIG.HTML_PATH);
  }
  return {
    success: true,
    updateAvailable: updateAvailable,
    currentVersion: String(currentVersion || ""),
    latestVersion: remoteVersion
  };
}

/* ----------------------- Funções internas ----------------------- */

function getRemoteVersion_(forceRefresh) {
  const raw = readGithubFile_(APP_CONFIG.VERSION_PATH, !!forceRefresh);
  const data = JSON.parse(raw);
  return String(data.version || "1.0.0");
}

function readGithubFile_(path, forceRefresh) {
  const cache = CacheService.getScriptCache();
  const cacheKey = "github_" + path;

  if (!forceRefresh) {
    const cached = cache.get(cacheKey);
    if (cached) return cached;
  }

  // O repositório é público: use o endereço RAW para evitar limites
  // da API REST do GitHub (que podem responder HTTP 403).
  const encodedPath = path.split("/")
    .map(encodeURIComponent)
    .join("/");

  const url = "https://raw.githubusercontent.com/" +
    APP_CONFIG.GITHUB_OWNER + "/" +
    APP_CONFIG.GITHUB_REPO + "/" +
    encodeURIComponent(APP_CONFIG.GITHUB_BRANCH) + "/" +
    encodedPath;

  const response = UrlFetchApp.fetch(url, {
    method: "get",
    muteHttpExceptions: true,
    headers: {
      "Cache-Control": "no-cache"
    }
  });

  const status = response.getResponseCode();

  if (status !== 200) {
    throw new Error(
      "GitHub RAW respondeu HTTP " + status +
      " ao buscar " + path +
      ". Confira se o arquivo existe no repositório público."
    );
  }

  const content = response.getContentText("UTF-8");
  cache.put(cacheKey, content, 60);
  return content;
}

function ensureDefaultCategories_() {
  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    const sheet = getSheet_("Categorias");
    const rows = sheet.getDataRange().getValues();
    const defaults = [["enel","Enel","mensal","kWh","⚡","",true],["cagece","Cagece","mensal","m³","💧","",true]];
    defaults.forEach(function(item) {
      const index = rows.findIndex(function(row,i){return i>0 && String(row[0]).trim().toLowerCase()===item[0];});
      if(index<0){sheet.appendRow(item);return;}
      const row=rows[index];
      if(String(row[0])!==item[0])sheet.getRange(index+1,1).setValue(item[0]);
      if(!String(row[1]).trim())sheet.getRange(index+1,2).setValue(item[1]);
      if(String(row[2])!=="mensal"||String(row[3])!==item[3])sheet.getRange(index+1,3,1,2).setValues([[item[2],item[3]]]);
      if(row[6]!==true)sheet.getRange(index+1,7).setValue(true);
    });
    SpreadsheetApp.flush();
  } finally { lock.releaseLock(); }
}
function getSettings_() {
  const result = {};
  readObjects_("Configuracoes").forEach(function(row) {
    result[String(row.chave)] = String(row.valor);
  });
  return result;
}

function getSheet_(name) {
  const ss = SpreadsheetApp.openById(APP_CONFIG.SPREADSHEET_ID);
  const sheet = ss.getSheetByName(name);
  if (!sheet) throw new Error("A aba " + name + " não existe. Execute setupDatabase() no Apps Script.");
  return sheet;
}

function readObjects_(sheetName) {
  const values = getSheet_(sheetName).getDataRange().getValues();
  if (values.length < 2) return [];
  const headers = values[0].map(function(value) { return String(value); });
  return values.slice(1).filter(function(row) {
    return row.some(function(value) { return value !== "" && value !== null; });
  }).map(function(row) {
    const item = {};
    headers.forEach(function(header, index) {
      let value = row[index];
      if (value instanceof Date) value = Utilities.formatDate(value, Session.getScriptTimeZone(), "yyyy-MM-dd'T'HH:mm:ss");
      item[header] = value;
    });
    return item;
  });
}

function appendRow_(sheetName, values) {
  getSheet_(sheetName).appendRow(values);
}

function requiredText_(value, label) {
  const text = String(value === null || typeof value === "undefined" ? "" : value).trim();
  if (!text) throw new Error(label + " é obrigatório.");
  return text;
}

function positiveNumber_(value, label) {
  const number = Number(String(value).replace(",", "."));
  if (!isFinite(number) || number <= 0) throw new Error(label + " deve ser maior que zero.");
  return number;
}

function nonNegativeNumber_(value, label) {
  const number = Number(String(value).replace(",", "."));
  if (!isFinite(number) || number < 0) throw new Error(label + " não pode ser negativo.");
  return number;
}

function inclusiveDays_(startDate, endDate) {
  const start = new Date(startDate + "T12:00:00");
  const end = new Date(endDate + "T12:00:00");
  if (isNaN(start.getTime()) || isNaN(end.getTime()) || end < start) {
    throw new Error("Confira o período inicial e final da leitura.");
  }
  return Math.floor((end.getTime() - start.getTime()) / 86400000) + 1;
}

function round_(value, decimals) {
  const factor = Math.pow(10, decimals);
  return Math.round(Number(value) * factor) / factor;
}

function escapeHtml_(value) {
  return String(value).replace(/[&<>"']/g, function(char) {
    return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[char];
  });
}