(async () => {
  if (location.pathname === '/add-doctor.html' || location.pathname === '/login.html') return;
  let r;
  try { r = await fetch('/api/photo-ids', { headers: { Accept: 'application/json' } }); } catch (e) { return; }
  if (!r.ok) return;
  const ids = new Set(await r.json());
  const ver = {};
  const say = (m, k) => (window.App ? App.toast(m, k) : alert(m));
  const CAM = '<svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/></svg>';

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
    document.querySelectorAll('.photo-remove[data-ph="' + pid + '"]').forEach((b) => { b.hidden = !ids.has(pid); });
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
    try {
      const blob = await shrink(file);
      const res = await fetch('/api/patients/' + pid + '/photo', {
        method: 'PUT', headers: Object.assign({ 'Content-Type': 'image/jpeg', 'X-Photo-Consent': 'yes' }, await csrf()), body: blob });
      if (!res.ok) { say('Could not save the photo.', 'err'); return; }
      ids.add(pid); ver[pid] = Date.now(); paint(pid); say('Photo saved.');
    } catch (e) { say('Could not read that image.', 'err'); }
  }

  async function remove(pid) {
    if (!confirm('Remove this patient\u2019s photo?')) return;
    const res = await fetch('/api/patients/' + pid + '/photo', { method: 'DELETE', headers: await csrf() });
    if (res.ok) { ids.delete(pid); paint(pid); say('Photo removed.'); } else say('Could not remove the photo.', 'err');
  }

  function upgrade() {
    document.querySelectorAll('.avatar:not([data-ph])').forEach((av) => {
      const pid = pidOf(av);
      if (!pid) return;
      av.dataset.ph = pid;
      av.removeAttribute('aria-hidden');

      const input = document.createElement('input');
      input.type = 'file';
      input.accept = 'image/*';
      input.hidden = true;
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'cam-badge';
      b.setAttribute('aria-label', 'Add or change patient photo');
      b.title = 'Add or change photo';
      b.innerHTML = CAM;
      b.addEventListener('click', (e) => { e.preventDefault(); e.stopPropagation(); if (confirm('Does the patient (or their guardian) consent to this photo being stored?')) input.click(); });
      input.addEventListener('change', async () => {
        const f = input.files[0];
        input.value = '';
        if (!f) return;
        b.disabled = true;
        await upload(pid, f);
        b.disabled = false;
      });
      av.append(input, b);

      const banner = av.closest('.banner');
      if (banner && location.pathname === '/chart.html') {
        const rm = document.createElement('button');
        rm.type = 'button';
        rm.className = 'btn secondary photo-btn photo-remove';
        rm.dataset.ph = pid;
        rm.textContent = 'Remove photo';
        rm.addEventListener('click', () => remove(pid));
        banner.querySelector('.banner-inner').appendChild(rm);
      }
      paint(pid);
    });
  }

  let t = null;
  new MutationObserver(() => { clearTimeout(t); t = setTimeout(upgrade, 50); })
    .observe(document.body, { childList: true, subtree: true });
  upgrade();
})();