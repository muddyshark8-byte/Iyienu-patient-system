(async () => {
  if (location.pathname === '/add-doctor.html' || location.pathname === '/login.html') return;
  let r;
  try { r = await fetch('/api/photo-ids', { headers: { Accept: 'application/json' } }); } catch (e) { return; }
  if (!r.ok) return;
  const ids = new Set(await r.json());
  const ver = {};
  const say = (m, k) => (window.App ? App.toast(m, k) : alert(m));

  function pidOf(el) {
    const box = el.closest('.card.patient, .banner');
    if (!box) return null;
    const meta = box.querySelector('.meta, .pmeta');
    const m = /(?:^|\s)ID (\d+)/.exec(meta ? meta.textContent : '');
    return m ? Number(m[1]) : null;
  }

  function paint(pid) {
    document.querySelectorAll('.avatar[data-ph="' + pid + '"]').forEach((av) => {
      if (ids.has(pid)) {
        av.classList.add('has-photo');
        av.style.backgroundImage = 'url(/api/patients/' + pid + '/photo?v=' + (ver[pid] || 0) + ')';
      } else {
        av.classList.remove('has-photo');
        av.style.backgroundImage = '';
      }
    });
  }

  async function shrink(file) {
    const bmp = await createImageBitmap(file, { imageOrientation: 'from-image' });
    const s = Math.min(1, 320 / Math.max(bmp.width, bmp.height));
    const c = document.createElement('canvas');
    c.width = Math.round(bmp.width * s);
    c.height = Math.round(bmp.height * s);
    c.getContext('2d').drawImage(bmp, 0, 0, c.width, c.height);
    return new Promise((res) => c.toBlob(res, 'image/jpeg', 0.85));
  }

  async function csrf() {
    const c = await (await fetch('/api/csrf', { headers: { Accept: 'application/json' } })).json();
    return { [c.headerName]: c.token };
  }

  async function upload(pid, file) {
    if (!file) return;
    try {
      const blob = await shrink(file);
      const res = await fetch('/api/patients/' + pid + '/photo', {
        method: 'PUT', headers: Object.assign({ 'Content-Type': 'image/jpeg' }, await csrf()), body: blob });
      if (!res.ok) { say('Could not save the photo.', 'err'); return; }
      ids.add(pid); ver[pid] = Date.now(); paint(pid); say('Photo saved.');
    } catch (e) { say('Could not read that image.', 'err'); }
  }

  async function remove(pid) {
    if (!ids.has(pid)) { say('This patient has no photo.', 'err'); return; }
    if (!confirm('Remove this patient\u2019s photo?')) return;
    const res = await fetch('/api/patients/' + pid + '/photo', { method: 'DELETE', headers: await csrf() });
    if (res.ok) { ids.delete(pid); paint(pid); say('Photo removed.'); } else say('Could not remove the photo.', 'err');
  }

  function picker(pid, text) {
    const label = document.createElement('label');
    label.className = 'btn secondary photo-btn';
    label.textContent = text;
    const input = document.createElement('input');
    input.type = 'file'; input.accept = 'image/*'; input.style.display = 'none';
    input.addEventListener('change', () => { upload(pid, input.files[0]); input.value = ''; });
    label.appendChild(input);
    return label;
  }

  function upgrade() {
    document.querySelectorAll('.avatar:not([data-ph])').forEach((av) => {
      const pid = pidOf(av);
      if (!pid) return;
      av.dataset.ph = pid;
      paint(pid);
      const card = av.closest('.card.patient');
      if (card && location.pathname === '/patients.html') card.appendChild(picker(pid, 'Photo'));
      const banner = av.closest('.banner');
      if (banner && location.pathname === '/chart.html') {
        const box = document.createElement('div');
        box.className = 'row-actions';
        const rm = document.createElement('button');
        rm.type = 'button'; rm.className = 'btn secondary photo-btn'; rm.textContent = 'Remove photo';
        rm.addEventListener('click', () => remove(pid));
        box.append(picker(pid, 'Change photo'), rm);
        banner.querySelector('.banner-inner').appendChild(box);
      }
    });
  }

  let t = null;
  new MutationObserver(() => { clearTimeout(t); t = setTimeout(upgrade, 50); })
    .observe(document.body, { childList: true, subtree: true });
  upgrade();
})();