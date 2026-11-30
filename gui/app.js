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
  byId('expiry').textContent = seconds ? seconds + ' saniye kaldı' : '';
}

async function refresh() {
  try {
    const {agent, devices} = await request('/api/admin');
    byId('host').textContent = agent.name;
    byId('platform').textContent = ({Darwin: 'macOS', Windows: 'Windows', Linux: 'Linux'})[agent.platform] || agent.platform;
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
    byId('message').textContent = '';
  } catch (error) {
    byId('connection').textContent = 'Ajan bağlantısı yok';
    byId('generate').disabled = true;
    byId('message').textContent = error.message;
  }
}

byId('generate').addEventListener('click', async () => {
  const button = byId('generate');
  button.disabled = true;
  try {
    const {code, seconds} = await request('/api/code', {});
    byId('code').textContent = code;
    expires = performance.now() + seconds * 1000;
    updateCountdown();
  } catch (error) {
    byId('message').textContent = error.message;
  } finally {
    button.disabled = false;
  }
});
refresh();
setInterval(refresh, 4000);
setInterval(updateCountdown, 250);
