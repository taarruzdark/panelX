const byId = id => document.getElementById(id);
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
    byId('hook-status').textContent = state.installed ? 'Kurulu. Claude Code oturumları yeni hook’ları bir sonraki istekte kullanır.' : 'Kurulu değil.';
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
        if (!window.confirm(device.name + ' cihazının erişimini kaldır?')) return;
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

function renderVideos(links, videos) {
  byId('shared-videos').textContent = videos.length
    ? videos.length + ' bilgisayar videosu paylaşılıyor'
    : 'Paylaşılan bilgisayar videosu yok. Ajanı --videos ile başlatabilirsin.';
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
    item.append(title, remove);
    return item;
  }));
}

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
      if (!window.confirm(card.title + ' kaynağını kaldır?')) return;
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
