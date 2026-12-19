(() => {
  const area = document.getElementById('form-area');
  const params = new URLSearchParams(location.search);
  const encId = params.get('id') || '0';
  let url = null, baseline = '', last = '', busy = false, first = null;

  const fields = () => Array.from(area.querySelectorAll('[data-clerk]'));
  const snap = () => JSON.stringify(Object.fromEntries(fields().map((el) => [el.id, el.value])));
  const apply = (data) => fields().forEach((el) => {
    if (el.id in data) { el.value = data[el.id]; el.dispatchEvent(new Event('input')); }
  });

  const note = document.createElement('div');
  note.className = 'hint';
  note.setAttribute('role', 'status');
  note.style.cssText = 'position:fixed;right:1rem;bottom:1rem;background:#fff;padding:.3rem .7rem;border-radius:8px';

  new MutationObserver(async () => {
    if (!first || first === area.firstElementChild) return;
    start();
  }).observe(area, { childList: true });
  new MutationObserver(() => { if (!first) start(); }).observe(area, { childList: true });

  async function start() {
    first = area.firstElementChild;
    url = null;
    const link = document.querySelector('#head a[href^="/chart.html?id="]');
    if (!link || !fields().length) return;
    const target = '/api/drafts/' + new URL(link.href).searchParams.get('id') + '/' + encId;
    baseline = last = snap();
    const r = await App.api(target);
    url = target;
    const draft = r.ok && r.data ? r.data : {};
    const saved = JSON.parse(baseline);
    if (!Object.keys(draft).some((k) => k in saved && draft[k] !== saved[k])) return;
    apply(draft);
    last = snap();
    area.insertAdjacentHTML('beforebegin', '<div class="notice warn" id="draft-note">Unsaved notes have been restored. Check them, then press Save. ' +
      '<button type="button" class="btn secondary">Discard draft</button></div>');
    const box = document.getElementById('draft-note');
    box.querySelector('button').addEventListener('click', async () => {
      if (!confirm('Discard the unsaved notes?')) return;
      apply(saved);
      last = baseline;
      await App.api(url, { method: 'DELETE' });
      box.remove();
    });
  }

  setInterval(async () => {
    if (!url || busy || !fields().length) return;
    const now = snap();
    if (now === last) return;
    busy = true;
    if (!note.isConnected) document.body.appendChild(note);
    try {
      const r = await App.api(url, now === baseline ? { method: 'DELETE' } : { method: 'PUT', body: now });
      if (r.ok) { last = now; note.textContent = 'Draft saved ' + new Date().toLocaleTimeString(); }
      else note.textContent = 'Draft NOT saved';
    } catch (e) { note.textContent = 'Draft NOT saved. Check the server.'; }
    busy = false;
  }, 3000);

  // once the real record is saved, remove the draft
  const api = App.api;
  App.api = async (path, options) => {
    const res = await api(path, options);
    const method = options && options.method;
    const isSave = (method === 'POST' && path === '/api/encounters') || (method === 'PUT' && /^\/api\/encounters\/\d+$/.test(path));
    if (isSave && res.ok && url) {
      last = baseline = snap();
      await api(url, { method: 'DELETE' });
      const box = document.getElementById('draft-note');
      if (box) box.remove();
      note.textContent = '';
    }
    return res;
  };
})();