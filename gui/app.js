const byId = id => document.getElementById(id);

// ---- translations ------------------------------------------------------------------------
// Keys are the Turkish source text. Static markup, text written by this script and messages from the agent all pass
// through the same table: a MutationObserver translates every text node and label attribute as it appears.
// Keys with {0}, {1}… become patterns whose captured parts are translated again.
const LANGUAGES = [['', 'Sistem dili'], ['tr', 'Türkçe'], ['en', 'English'], ['de', 'Deutsch'], ['fr', 'Français'], ['es', 'Español']];
let dictionary = {};
let patterns = [];

function translateOne(text) {
  if (Object.prototype.hasOwnProperty.call(dictionary, text)) return dictionary[text];
  for (const [expression, target] of patterns) {
    const match = text.match(expression);
    if (match) return target.replace(/\{(\d)\}/g, (_, index) => translateOne(match[Number(index) + 1]));
  }
  return text;
}

function translateValue(value) {
  const trimmed = value.trim();
  if (!trimmed || !patterns.length && !Object.keys(dictionary).length) return value;
  const translated = translateOne(trimmed);
  return translated === trimmed ? value : value.replace(trimmed, translated);
}

const LABEL_ATTRIBUTES = ['placeholder', 'aria-label', 'title', 'alt'];
function translateTree(node) {
  if (node.nodeType === Node.TEXT_NODE) {
    const value = translateValue(node.nodeValue);
    if (value !== node.nodeValue) node.nodeValue = value;
    return;
  }
  if (node.nodeType !== Node.ELEMENT_NODE || node.tagName === 'SCRIPT' || node.tagName === 'STYLE') return;
  for (const name of LABEL_ATTRIBUTES) {
    if (node.hasAttribute(name)) {
      const value = translateValue(node.getAttribute(name));
      if (value !== node.getAttribute(name)) node.setAttribute(name, value);
    }
  }
  node.childNodes.forEach(translateTree);
}

const ask = message => ask(translateOne(message));

async function loadLanguage() {
  const saved = localStorage.getItem('language') || '';
  let code = saved || (navigator.language || 'en').slice(0, 2).toLowerCase();
  if (!LANGUAGES.some(([value]) => value && value === code)) code = 'en';
  document.documentElement.lang = code;
  if (code !== 'tr') {
    try {
      dictionary = await (await fetch('/i18n/' + code + '.json')).json();
    } catch (error) {
      dictionary = {};
    }
    patterns = Object.entries(dictionary).filter(([key]) => /\{\d\}/.test(key)).map(([key, value]) => {
      const escaped = key.replace(/[.*+?^$()|[\]\\]/g, '\\$&').replace(/\\?\{(\d)\\?\}/g, '(.+?)');
      return [new RegExp('^' + escaped + '$'), value];
    });
  }
  const select = byId('language');
  select.replaceChildren(...LANGUAGES.map(([value, name]) => new Option(name, value, false, value === saved)));
  select.addEventListener('change', () => {
    localStorage.setItem('language', select.value);
    location.reload();
  });
  translateTree(document.body);
  new MutationObserver(records => {
    for (const record of records) {
      if (record.type === 'characterData') translateTree(record.target);
      else if (record.type === 'attributes') translateTree(record.target);
      else record.addedNodes.forEach(translateTree);
    }
  }).observe(document.body, {subtree: true, childList: true, characterData: true, attributes: true,
    attributeFilter: LABEL_ATTRIBUTES});
}
loadLanguage();
let expires = 0;
let agentTransport;

async function request(path, body) {
  const response = await fetch(path, body === undefined ? {} : {
    method: 'POST',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify(body)
  });
  if (!response.ok) throw Error('Ajan isteği tamamlayamadı.');
  return response.json();
}

function updateCountdown() {
  const seconds = Math.max(0, Math.ceil((expires - performance.now()) / 1000));
  byId('code').hidden = !seconds;
  const key = byId('wifi-key');
  if (!seconds) {
    key.value = '';
    byId('pair-qr').removeAttribute('src');
    byId('pair-qr').hidden = true;
    byId('copy-status').textContent = '';
  }
  byId('wifi-pair').hidden = !seconds || !key.value;
  byId('expiry').textContent = seconds ? seconds + ' saniye kaldı' : '';
}

function renderHook(state = {}) {
  const button = byId('hook-toggle');
  button.disabled = false;
  button.dataset.installed = state.installed ? '1' : '';
  button.textContent = state.installed ? 'Kaldır' : 'Kur';
  if (!byId('hook-status').dataset.busy) {
    byId('hook-status').textContent = !state.installed ? 'Kurulu değil.'
      : state.current ? 'Kurulu. Yeni açılan Claude Code oturumları kullanır; açık oturumlar yeniden başlatılınca devreye girer.'
      : 'Hook’lar başka bir konumdaki PanelX kurulumuna işaret ediyor. Kaldır, sonra yeniden Kur.';
  }
}

byId('hook-toggle').addEventListener('click', async () => {
  const button = byId('hook-toggle');
  const enable = !button.dataset.installed;
  // Two-step confirmation inside the page; window.confirm is silently dismissed in some embedded browsers.
  if (enable && !button.dataset.confirming) {
    button.dataset.confirming = '1';
    button.textContent = 'Evet, ayar dosyasına ekle';
    byId('hook-status').dataset.busy = '1';
    byId('hook-status').textContent = '~/.claude/settings.json dosyasına dört hook eklenecek; önce yedeği alınır. Onaylamak için düğmeye bir kez daha bas.';
    setTimeout(() => {
      if (!button.dataset.confirming) return;
      delete button.dataset.confirming;
      delete byId('hook-status').dataset.busy;
      button.textContent = 'Kur';
      byId('hook-status').textContent = 'Kurulu değil.';
    }, 15000);
    return;
  }
  delete button.dataset.confirming;
  button.disabled = true;
  byId('hook-status').dataset.busy = '1';
  try {
    const result = await request('/api/claude-hook', {enabled: enable});
    byId('hook-status').textContent = result.message;
    renderHook(result);
  } catch (error) {
    byId('hook-status').textContent = error.message || 'İşlem tamamlanamadı.';
    button.disabled = false;
  } finally {
    delete byId('hook-status').dataset.busy;
  }
});

async function refresh() {
  try {
    const {agent, devices, links, videos, transport, metrics, shortcuts, desktopAudio, webhooks, home, claudeHook} = await request('/api/admin');
    renderHook(claudeHook);
    byId('host').textContent = agent.name;
    byId('platform').textContent = ({Darwin: 'macOS', Windows: 'Windows', Linux: 'Linux'})[agent.platform] || agent.platform;
    byId('wifi-name').hidden = !transport.wifiName;
    byId('wifi-name').textContent = transport.wifiName ? 'Yerel Wi-Fi adı · ' + transport.wifiName : '';
    byId('connection').textContent = 'Ajan bağlı';
    byId('generate').disabled = false;
    byId('count').textContent = devices.length ? devices.length + ' cihaz' : 'Henüz eşleştirilmiş cihaz yok.';
    const items = devices.map(device => {
      const item = document.createElement('li');
      const name = document.createElement('span');
      const remove = document.createElement('button');
      name.textContent = device.name;
      remove.textContent = 'Eşleşmeyi kaldır';
      remove.addEventListener('click', async () => {
        if (!ask(device.name + ' cihazının erişimini kaldır?')) return;
        try {
          await request('/api/revoke', {deviceId: device.id});
          await refresh();
        } catch (error) {
          byId('message').textContent = error.message;
        }
      });
      item.append(name, remove);
      return item;
    });
    const signature = devices.map(({id, name}) => [id, name]);
    const serialized = JSON.stringify(signature);
    const list = byId('devices');
    if (list.dataset.signature !== serialized) {
      if (list.dataset.signature && devices.length > list.children.length) {
        expires = 0;
        updateCountdown();
      }
      list.replaceChildren(...items);
      list.dataset.signature = serialized;
    }
    renderMetrics(metrics);
    renderShortcuts(shortcuts, desktopAudio);
    renderVideos(links, videos);
    agentTransport = transport;
    renderWebhooks(webhooks);
    renderHome(home);
    byId('message').textContent = '';
  } catch (error) {
    renderMetrics({});
    byId('connection').textContent = 'Ajan bağlantısı yok';
    byId('generate').disabled = true;
    byId('message').textContent = error.message;
  }
}

byId('generate').addEventListener('click', async () => {
  const button = byId('generate');
  button.disabled = true;
  try {
    const {code, seconds, wifiKey, qrId} = await request('/api/code', {});
    byId('code').textContent = code;
    byId('wifi-key').value = wifiKey || '';
    const qr = byId('pair-qr');
    qr.hidden = !qrId;
    if (qrId) qr.src = '/api/pair-qr/' + encodeURIComponent(qrId);
    else qr.removeAttribute('src');
    byId('copy-status').textContent = '';
    expires = performance.now() + seconds * 1000;
    updateCountdown();
  } catch (error) {
    byId('message').textContent = error.message;
  } finally {
    button.disabled = false;
  }
});
byId('pair-qr').addEventListener('error', event => { event.currentTarget.hidden = true; });

byId('copy-wifi').addEventListener('click', async () => {
  const key = byId('wifi-key');
  if (!key.value) return;
  try {
    await navigator.clipboard.writeText(key.value);
    byId('copy-status').textContent = 'Anahtar kopyalandı.';
  } catch {
    key.select();
    byId('copy-status').textContent = 'Seçili anahtarı kopyala.';
  }
});

function renderMetrics(metrics = {}) {
  function percentage(item) { return item?.total > 0 ? 100 * item.used / item.total : null; }
  for (const [key, value] of Object.entries({
    cpu: metrics.cpuPercent, memory: percentage(metrics.memory), disk: percentage(metrics.disk)
  })) {
    const known = Number.isFinite(value);
    byId('metric-' + key).textContent = known ? Math.round(value) + '%' : '—';
    const meter = byId('meter-' + key);
    meter.hidden = !known;
    if (known) meter.value = value;
  }
  const speed = bytes => (bytes / 1024).toLocaleString('tr-TR', {maximumFractionDigits: 1}) + ' KB/sn';
  byId('metric-network').textContent = metrics.network
    ? '↓ ' + speed(metrics.network.receivedPerSecond) + ' · ↑ ' + speed(metrics.network.sentPerSecond)
    : '—';
}

function renderShortcuts(shortcuts = [], audio = false) {
  const list = byId('shortcut-list');
  const identities = JSON.stringify(shortcuts.map(({id, title}) => [id, title]));
  if (list.dataset.identities !== identities) {
    list.dataset.identities = identities;
    list.replaceChildren(...shortcuts.map(({id, title}) => {
      const item = document.createElement('li');
      item.dataset.id = id;
      const label = document.createElement('label');
      const input = document.createElement('input');
      input.type = 'checkbox';
      const name = document.createElement('span');
      name.textContent = title;
      const state = document.createElement('span');
      state.className = 'shortcut-state';
      state.setAttribute('aria-hidden', 'true');
      label.append(input, name, state);
      item.append(label);
      input.addEventListener('change', async () => {
        input.dataset.pending = 'true';
        input.disabled = true;
        const requested = input.checked;
        try {
          await request('/api/shortcut', {id, enabled: requested});
          byId('shortcut-status').textContent = requested ? title + ' etkinleştirildi.' : title + ' kapatıldı.';
        } catch (error) {
          input.checked = !requested;
          byId('shortcut-status').textContent = error.message;
        } finally {
          delete input.dataset.pending;
          input.disabled = false;
          await refresh();
        }
      });
      return item;
    }));
    if (!shortcuts.length) {
      const empty = document.createElement('li');
      empty.textContent = 'Bu bilgisayarda desteklenen kısayol bulunamadı.';
      list.append(empty);
    }
  }
  shortcuts.forEach(({enabled}, index) => {
    const item = list.children[index];
    const input = item.querySelector('input');
    if (!input.dataset.pending) input.checked = enabled;
    item.querySelector('.shortcut-state').textContent = input.checked ? 'Açık' : 'Kapalı';
  });
  const preview = [
    {title: 'Oynat / duraklat'},
    ...(audio ? ['Ses −', 'Ses +', 'Sessiz'].map(title => ({title})) : []),
    ...shortcuts.filter(shortcut => shortcut.enabled)
  ];
  byId('shortcut-preview').replaceChildren(...preview.map(({title, enabled}) => {
    const chip = document.createElement('span');
    chip.className = enabled ? 'shortcut-chip enabled' : 'shortcut-chip';
    chip.textContent = title;
    return chip;
  }));
}

function castButton(body) {
  const button = document.createElement('button');
  button.type = 'button';
  button.textContent = translateOne('Tablette oynat');
  button.addEventListener('click', () => cast(body));
  return button;
}

async function cast(body) {
  byId('cast-message').textContent = '';
  try {
    const response = await fetch('/api/cast', {method: 'POST', headers: {'Content-Type': 'application/json'},
      body: JSON.stringify(body)});
    const reply = await response.json().catch(() => ({}));
    if (!response.ok) throw Error(translateOne(reply.error || 'Ajan isteği tamamlayamadı.'));
    byId('cast-message').textContent = f('Tablete gönderildi: {0}', reply.sent.title);
  } catch (error) { byId('cast-message').textContent = error.message; }
}

function renderVideos(links, videos) {
  byId('shared-videos').textContent = videos.length
    ? videos.length + ' bilgisayar videosu paylaşılıyor'
    : 'Paylaşılan bilgisayar videosu yok. Ajanı --videos ile başlatabilirsin.';
  const files = byId('video-files');
  const fileSignature = JSON.stringify(videos);
  if (files.dataset.signature !== fileSignature) {
    files.dataset.signature = fileSignature;
    files.replaceChildren(...videos.map(video => {
      const item = document.createElement('li');
      const title = document.createElement('span');
      title.textContent = video.title;
      item.append(title, castButton({file: video.title}));
      return item;
    }));
  }
  const list = byId('video-links');
  const signature = JSON.stringify(links);
  if (list.dataset.signature === signature) return;
  list.dataset.signature = signature;
  list.replaceChildren(...links.map(link => {
    const item = document.createElement('li');
    const title = document.createElement('span');
    const remove = document.createElement('button');
    title.textContent = link.title + (link.kind === 'stream' ? ' · Doğrudan video' : ' · Web');
    remove.type = 'button';
    remove.textContent = 'Kaldır';
    remove.addEventListener('click', async () => {
      try {
        await request('/api/delete-video-link', {id: link.id});
        await refresh();
      } catch (error) { byId('video-message').textContent = error.message; }
    });
    item.append(title, castButton({link: link.id}), remove);
    return item;
  }));
}

byId('cast-form').addEventListener('submit', async event => {
  event.preventDefault();
  await cast({url: new FormData(event.currentTarget).get('url')});
});

byId('upload-form').addEventListener('submit', event => {
  event.preventDefault();
  const file = byId('upload-file').files[0];
  if (!file) return;
  const progress = byId('upload-progress');
  const button = event.currentTarget.querySelector('button');
  const xhr = new XMLHttpRequest();
  xhr.open('POST', '/api/video-upload?name=' + encodeURIComponent(file.name));
  xhr.setRequestHeader('Content-Type', 'application/octet-stream');
  xhr.upload.onprogress = e => { if (e.lengthComputable) progress.value = Math.round(e.loaded * 100 / e.total); };
  xhr.onloadend = () => {
    button.disabled = false;
    progress.hidden = true;
    let reply = {};
    try { reply = JSON.parse(xhr.responseText); } catch (error) { /* shown below */ }
    byId('cast-message').textContent = xhr.status === 200
      ? f('Tablete gönderildi: {0}', reply.saved)
      : translateOne(reply.error || 'Dosya kaydedilemedi.');
    if (xhr.status === 200) { event.target.reset(); refresh(); }
  };
  button.disabled = true;
  progress.value = 0;
  progress.hidden = false;
  byId('cast-message').textContent = translateOne('Yükleniyor…');
  xhr.send(file);
});

byId('video-form').addEventListener('submit', async event => {
  event.preventDefault();
  const form = event.currentTarget;
  const button = form.querySelector('button');
  button.disabled = true;
  try {
    await request('/api/video-link', Object.fromEntries(new FormData(form)));
    form.reset();
    byId('video-message').textContent = 'Bağlantı tablet listesine eklendi.';
    await refresh();
  } catch (error) { byId('video-message').textContent = error.message; }
  finally { button.disabled = false; }
});
refresh();
setInterval(refresh, 4000);
setInterval(updateCountdown, 250);

function hideWebhookKey() {
  byId('webhook-credential').hidden = true;
  byId('webhook-key').value = '';
  byId('webhook-url').value = '';
  byId('webhook-lan').value = '';
  delete byId('webhook-credential').dataset.id;
}

// ---- Git repositories --------------------------------------------------------------------
async function repoRequest(body) {
  const response = await fetch('/api/repos', body === undefined ? {} : {
    method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body)});
  const reply = await response.json().catch(() => ({}));
  if (!response.ok) throw Error(translateOne(reply.error || 'Ajan isteği tamamlayamadı.'));
  return reply;
}

function renderRepos(reply) {
  const states = new Map((reply.repos || []).map((repo, index) => [reply.folders[index], repo]));
  byId('repo-list').replaceChildren(...(reply.folders || []).map(folder => {
    const item = document.createElement('li');
    const name = document.createElement('span');
    const state = document.createElement('strong');
    const remove = document.createElement('button');
    const repo = states.get(folder) || {};
    name.textContent = folder.replace(/^\/Users\/[^/]+/, '~');
    state.textContent = repo.error ? translateOne('okunamadı') : repo.branch ? '⎇ ' + repo.branch : '';
    remove.type = 'button';
    remove.textContent = translateOne('Kaldır');
    remove.addEventListener('click', async () => {
      try { renderRepos(await repoRequest({action: 'remove', path: folder})); }
      catch (error) { byId('repo-message').textContent = error.message; }
    });
    item.append(name, state, remove);
    return item;
  }));
}

byId('repo-form').addEventListener('submit', async event => {
  event.preventDefault();
  byId('repo-message').textContent = '';
  try {
    renderRepos(await repoRequest({action: 'add', path: byId('repo-path').value}));
    byId('repo-path').value = '';
  } catch (error) { byId('repo-message').textContent = error.message; }
});
repoRequest().then(renderRepos).catch(() => {});

function renderWebhooks(cards = []) {
  const list = byId('webhook-list');
  const signature = JSON.stringify(cards);
  if (list.dataset.signature === signature) return;
  list.dataset.signature = signature;
  list.replaceChildren(...cards.map(card => {
    const item = document.createElement('li');
    const title = document.createElement('span');
    const value = document.createElement('strong');
    const time = document.createElement('time');
    const remove = document.createElement('button');
    title.textContent = card.title;
    const formatted = typeof card.value === 'boolean' ? (card.value ? 'Evet' : 'Hayır') : card.value;
    value.textContent = formatted == null ? 'Veri bekleniyor' : formatted + (card.unit ? ' ' + card.unit : '');
    if (card.updatedAt) {
      const at = new Date(card.updatedAt);
      time.dateTime = at.toISOString();
      time.textContent = at.toLocaleString('tr-TR');
    }
    remove.type = 'button';
    remove.textContent = 'Kaynağı kaldır';
    remove.setAttribute('aria-label', card.title + ' kaynağını kaldır');
    remove.addEventListener('click', async () => {
      if (!ask(card.title + ' kaynağını kaldır?')) return;
      try {
        await request('/api/delete-webhook', {id: card.id});
        if (byId('webhook-credential').dataset.id === card.id) hideWebhookKey();
        await refresh();
      } catch (error) { byId('webhook-message').textContent = error.message; }
    });
    item.append(title, value, time, remove);
    return item;
  }));
}

byId('webhook-form').addEventListener('submit', async event => {
  event.preventDefault();
  const form = event.currentTarget;
  const button = form.querySelector('button');
  button.disabled = true;
  try {
    if (!agentTransport) throw Error('Ajan bağlantısı yok.');
    const {id, path, key} = await request('/api/webhook', Object.fromEntries(new FormData(form)));
    const credential = byId('webhook-credential');
    const {usbPort, wifiName, wifiPort} = agentTransport;
    credential.dataset.id = id;
    byId('webhook-url').value = 'http://127.0.0.1:' + usbPort + path;
    byId('webhook-lan-row').hidden = !wifiName || !wifiPort;
    byId('webhook-lan').value = wifiName && wifiPort ? 'https://' + wifiName + ':' + wifiPort + path : '';
    byId('webhook-key').value = key;
    credential.hidden = false;
    byId('webhook-message').textContent = 'Kaynak oluşturuldu.';
    form.reset();
    await refresh();
  } catch (error) { byId('webhook-message').textContent = error.message; }
  finally { button.disabled = false; }
});

byId('hide-webhook').addEventListener('click', hideWebhookKey);
byId('copy-webhook').addEventListener('click', async () => {
  const key = byId('webhook-key');
  if (!key.value) return;
  try {
    await navigator.clipboard.writeText(key.value);
    byId('webhook-message').textContent = 'Anahtar kopyalandı.';
  } catch {
    key.select();
    byId('webhook-message').textContent = 'Seçili anahtarı kopyala.';
  }
});

function renderHome(devices = []) {
  byId('home-status').textContent = devices.length
    ? devices.filter(device => device.state != null).length + ' / ' + devices.length + ' cihaz erişilebilir'
    : 'Yerel bağlantı için ajanı --home-assistant ile başlat.';
  const list = byId('home-devices');
  const signature = JSON.stringify(devices);
  if (list.dataset.signature === signature) return;
  list.dataset.signature = signature;
  list.replaceChildren(...devices.map(device => {
    const item = document.createElement('li');
    const name = document.createElement('strong');
    const detail = document.createElement('span');
    name.textContent = device.title;
    const state = ({on: 'Açık', off: 'Kapalı'})[device.state] ?? device.state;
    detail.textContent = state == null ? 'Kullanılamıyor' : state + (device.unit ? ' ' + device.unit : '');
    item.append(name, detail);
    return item;
  }));
}

// ---- setup: macOS permissions --------------------------------------------------------------
const setupLabels = {granted: 'Verildi', missing: 'İzin gerekli', unknown: 'Kontrol edilmedi', checking: 'Bekleniyor…'};
let setupTimer = null;
let setupAdvanced = false;

function setupWanted() {
  return location.hash === '#kurulum' || !localStorage.getItem('setupDone');
}

async function refreshPermissions() {
  let permissions;
  try {
    ({permissions} = await request('/api/permissions'));
  } catch (error) {
    return;
  }
  const section = byId('kurulum');
  if (!permissions.length) { section.hidden = true; return; }
  const required = permissions.filter(item => item.id !== 'network');
  const ready = required.every(item => item.state === 'granted');
  if (!setupWanted() || (ready && localStorage.getItem('setupDone') && location.hash !== '#kurulum')) {
    section.hidden = true;
    return;
  }
  section.hidden = false;
  const current = required.find(item => item.state !== 'granted');
  byId('permission-list').replaceChildren(...permissions.map((item, index) => {
    const row = document.createElement('li');
    const done = item.state === 'granted';
    row.className = done ? 'done' : item === current ? 'current' : '';
    const mark = document.createElement('span');
    mark.className = 'state';
    mark.textContent = done ? '✓' : String(index + 1);
    const text = document.createElement('div');
    const title = document.createElement('strong');
    // Translated part by part: the title itself may contain “·”, which would split the {0} · {1} pattern.
    title.textContent = translateOne(item.title) + ' · ' + translateOne(setupLabels[item.state] || item.state);
    const why = document.createElement('small');
    why.textContent = item.why;
    text.append(title, why);
    row.append(mark, text);
    if (!done && item.id !== 'network') {
      const ask = document.createElement('button');
      ask.type = 'button';
      ask.textContent = item.state === 'missing' ? 'Ayarları aç' : 'İzin ver';
      ask.disabled = item.state === 'checking';
      ask.addEventListener('click', async () => {
        ask.disabled = true;
        byId('setup-status').textContent = 'macOS’un açtığı pencerede izin ver veya Sistem Ayarları’nda Python’u aç.';
        try { await request('/api/permissions', {id: item.id}); } catch (error) { /* the next poll shows the state */ }
        refreshPermissions();
      });
      row.append(ask);
    } else if (!done) {
      const later = document.createElement('small');
      later.textContent = 'Tablet Wi-Fi ile bağlanınca';
      row.append(later);
    } else {
      row.append(document.createElement('span'));
    }
    return row;
  }));
  byId('setup-next').hidden = !ready;
  if (ready) {
    byId('setup-status').textContent = 'Gerekli izinler tamam. Sıradaki adım: tableti eşleştir.';
    if (!setupAdvanced) {
      setupAdvanced = true;
      setTimeout(finishSetup, 1500);  // go on by itself once everything is granted
    }
  } else if (current) {
    byId('setup-status').textContent = current.state === 'missing'
      ? current.title + ' reddedilmiş. “Ayarları aç” ile Sistem Ayarları’nda Python’u aç; açtığında burada görünür.'
      : 'Sıradaki: ' + current.title + '.';
  }
}

function finishSetup() {
  localStorage.setItem('setupDone', '1');
  if (location.hash === '#kurulum') history.replaceState(null, '', '#cihazlar');
  byId('kurulum').hidden = true;
  byId('cihazlar').scrollIntoView({behavior: 'smooth'});
  byId('generate').focus({preventScroll: true});
}

byId('setup-next').addEventListener('click', finishSetup);
byId('setup-skip').addEventListener('click', () => {
  localStorage.setItem('setupDone', '1');
  byId('kurulum').hidden = true;
});
window.addEventListener('hashchange', () => { setupAdvanced = false; refreshPermissions(); });
refreshPermissions();
setupTimer = setInterval(() => { if (!byId('kurulum').hidden || location.hash === '#kurulum') refreshPermissions(); }, 2000);

// ---- updates -----------------------------------------------------------------------------
const updateLabels = {idle: 'Henüz denetlenmedi.', checking: 'Denetleniyor…', downloading: 'İndiriliyor ve doğrulanıyor…',
  ready: 'Güncelleme indirildi ve doğrulandı.', current: 'Bu Mac güncel.', installing: 'Kuruluyor; PanelX birazdan yeniden başlar.',
  error: 'Denetlenemedi.'};

function renderUpdate(state) {
  byId('update-versions').textContent = f('Kurulu sürüm {0} · Son sürüm {1}', state.current, state.latest || '—');
  let text = translateOne(updateLabels[state.status] || state.status);
  if (state.message) text += ' ' + translateOne(state.message);
  byId('update-status').textContent = text;
  byId('update-install').hidden = !(state.status === 'ready' && state.installable);
  byId('update-check').disabled = ['checking', 'downloading', 'installing'].includes(state.status);
  byId('update-auto-check').checked = state.check;
  byId('update-auto-install').checked = state.install;
}

function f(pattern, ...values) {
  return values.reduce((text, value, index) => text.replaceAll('{' + index + '}', value), translateOne(pattern));
}

async function refreshUpdate() {
  try { renderUpdate(await request('/api/update')); } catch (error) { /* shown again on the next poll */ }
}

byId('update-check').addEventListener('click', async () => renderUpdate(await request('/api/update', {action: 'check'})));
byId('update-install').addEventListener('click', async () => renderUpdate(await request('/api/update', {action: 'install'})));
for (const id of ['update-auto-check', 'update-auto-install']) {
  byId(id).addEventListener('change', async () => renderUpdate(await request('/api/update', {action: 'settings',
    check: byId('update-auto-check').checked, install: byId('update-auto-install').checked})));
}
refreshUpdate();
setInterval(refreshUpdate, 4000);
