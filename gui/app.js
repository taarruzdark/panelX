const byId = id => document.getElementById(id);
let expires = 0;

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

async function refresh() {
  try {
    const {agent, devices, links, videos, transport, metrics} = await request('/api/admin');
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
    renderVideos(links, videos);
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
    title.textContent = link.title;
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
