const App = (() => {
  let me = null;

  const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) =>
    ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  async function csrfHeaders() {
    const c = await (await fetch('/api/csrf', { headers: { Accept: 'application/json' } })).json();
    return { [c.headerName]: c.token };
  }

  async function api(path, options) {
    options = options || {};
    const method = (options.method || 'GET').toUpperCase();
    const headers = Object.assign({ Accept: 'application/json' }, options.headers || {});
    if (method !== 'GET') {
      Object.assign(headers, await csrfHeaders());
      if (options.body) headers['Content-Type'] = 'application/json';
    }
    const res = await fetch(path, Object.assign({}, options, { method, headers }));
    let data = null;
    try { data = await res.json(); } catch (e) { /* no body */ }
    return { ok: res.ok, status: res.status, data };
  }

  async function loadMe() {
    try {
      const res = await fetch('/api/me', { headers: { Accept: 'application/json' } });
      const type = res.headers.get('content-type') || '';
      if (!res.ok || type.indexOf('json') < 0) { location.href = '/login.html'; return null; }
      return await res.json();
    } catch (e) {
      return null;
    }
  }

  function greeting() {
    const h = new Date().getHours();
    if (h >= 5 && h < 12) return 'Good morning';
    if (h >= 12 && h < 17) return 'Good afternoon';
    if (h >= 17 && h < 22) return 'Good evening';
    return 'Hello';
  }

  function dateLine() {
    const now = new Date();
    return now.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }) +
      '  \u00b7  ' + now.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
  }

  function displayName(user) {
    if (user.doctorName) return /^dr\.?\s/i.test(user.doctorName) ? user.doctorName : 'Dr. ' + user.doctorName;
    return user.username;
  }

  function age(dob) {
    if (!dob) return '';
    const d = new Date(String(dob).slice(0, 10) + 'T00:00:00');
    if (isNaN(d)) return '';
    const now = new Date();
    let years = now.getFullYear() - d.getFullYear();
    const m = now.getMonth() - d.getMonth();
    if (m < 0 || (m === 0 && now.getDate() < d.getDate())) years--;
    return years;
  }

  function toast(message, kind) {
    const old = document.getElementById('toast');
    if (old) old.remove();
    const el = document.createElement('div');
    el.id = 'toast';
    el.className = 'toast' + (kind === 'err' ? ' err' : '');
    el.setAttribute('role', 'status');
    const txt = document.createElement('span');
    txt.textContent = message;
    const x = document.createElement('button');
    x.type = 'button';
    x.className = 'toast-x';
    x.setAttribute('aria-label', 'Dismiss message');
    x.textContent = '\u00d7';
    x.addEventListener('click', () => el.remove());
    el.append(txt, x);
    document.body.appendChild(el);
    setTimeout(() => el.remove(), 4000);
  }

  async function logout() {
    Object.keys(sessionStorage).filter((k) => k.startsWith('draft:')).forEach((k) => sessionStorage.removeItem(k));
    try { await fetch('/logout', { method: 'POST', headers: await csrfHeaders() }); } catch (e) { /* ignore */ }
    location.href = '/login.html';
  }

  function startSessionGuard() {
    const WARN_MS = 18 * 60 * 1000;
    const LOGOUT_MS = 20 * 60 * 1000;
    const PING_MS = 4 * 60 * 1000;
    let lastActivity = Date.now();
    let lastPing = Date.now();
    let dlg = null;
    let ended = false;

    async function timeoutLogout() {
      if (ended) return;
      ended = true;
      try { await fetch('/logout', { method: 'POST', headers: await csrfHeaders() }); } catch (e) { /* ignore */ }
      location.href = '/login.html?timeout';
    }

    async function ping() {
      lastPing = Date.now();
      try {
        const r = await fetch('/api/me', { headers: { Accept: 'application/json' } });
        const type = r.headers.get('content-type') || '';
        if (r.status === 401 || type.indexOf('json') < 0) location.href = '/login.html';
      } catch (e) { /* offline: try again later */ }
    }

    function ensureDialog() {
      if (dlg) return dlg;
      dlg = document.createElement('dialog');
      dlg.innerHTML = '<h2>Still there?</h2>' +
        '<p>For patient privacy you will be logged out in <strong id="idle-left">2:00</strong> unless you continue.</p>' +
        '<div class="actions"><button class="btn" id="idle-stay" type="button">Stay logged in</button>' +
        '<button class="btn secondary" id="idle-out" type="button">Log out now</button></div>';
      document.body.appendChild(dlg);
      dlg.querySelector('#idle-stay').addEventListener('click', () => activity(true));
      dlg.querySelector('#idle-out').addEventListener('click', logout);
      dlg.addEventListener('cancel', (e) => { e.preventDefault(); activity(true); });
      return dlg;
    }

    function activity(force) {
      const open = !!(dlg && dlg.open);
      if (open && !force) return;
      lastActivity = Date.now();
      if (open) dlg.close();
      if (Date.now() - lastPing > PING_MS) ping();
    }

    ['mousemove', 'keydown', 'click', 'touchstart', 'scroll'].forEach((ev) =>
      window.addEventListener(ev, () => activity(false), { passive: true }));

    setInterval(() => {
      const idle = Date.now() - lastActivity;
      if (idle >= LOGOUT_MS) { timeoutLogout(); return; }
      if (idle >= WARN_MS) {
        const d = ensureDialog();
        if (!d.open) d.showModal();
        const left = Math.max(0, Math.ceil((LOGOUT_MS - idle) / 1000));
        d.querySelector('#idle-left').textContent = Math.floor(left / 60) + ':' + String(left % 60).padStart(2, '0');
      }
    }, 1000);
  }

  function confirmLogout() {
    let d = document.getElementById('logoutDlg');
    if (!d) {
      d = document.createElement('dialog');
      d.id = 'logoutDlg';
      d.innerHTML = '<h2>Log out?</h2><p>Anything you have not saved may be lost.</p>' +
        '<div class="actions"><button class="btn secondary" type="button" id="lo-cancel">Stay logged in</button>' +
        '<button class="btn" type="button" id="lo-go">Log out</button></div>';
      document.body.appendChild(d);
      d.querySelector('#lo-cancel').addEventListener('click', () => d.close());
      d.querySelector('#lo-go').addEventListener('click', logout);
    }
    d.showModal();
  }

  async function init(active) {
    me = await loadMe();
    if (!me) return null;
    if (me.mustChange) {
      App.mustChange = true;
      if (location.pathname !== '/change-password.html') { location.href = '/change-password.html'; return null; }
      toast('Choose your own password to continue.');
    }
    const links = [['home', '/', 'Home'], ['patients', '/patients.html', 'Patients']];
    if (me.role === 'DOCTOR') links.push(['my-patients', '/my-patients.html', 'My patients']);
    if (me.role === 'ADMIN' || me.role === 'RECEPTIONIST' || me.role === 'DOCTOR') links.push(['add-patient', '/add-patient.html', 'Add patient']);
    if (me.role === 'ADMIN') { links.push(['add-doctor', '/add-doctor.html', 'Doctors']); links.push(['staff', '/staff.html', 'Staff']); links.push(['break-glass', '/break-glass.html', 'Break-glass log']); links.push(['audit', '/audit.html', 'Audit log']); }
    const nav = links.map((l) =>
      '<a href="' + l[1] + '"' + (l[0] === active ? ' aria-current="page"' : '') + '>' + l[2] + '</a>').join('');
    document.body.insertAdjacentHTML('afterbegin',
      '<header class="topbar"><div class="topbar-inner">' +
      '<a class="brand" href="/"><span class="logo-wrap"><span class="logo-crop" role="img" aria-label="University on the Niger and Iyienu Mission Hospital emblems"></span></span><span class="brand-text">UONTH Patient System</span></a>' +
      '<nav class="nav" aria-label="Main">' + nav + '</nav>' +
      '<div class="user"><span class="who">' + esc(displayName(me)) + '</span>' +
      '<span class="pill">' + esc(me.role.charAt(0) + me.role.slice(1).toLowerCase()) + '</span>' +
      '<a class="pwlink" href="/change-password.html">Password</a><button type="button" id="logout-btn">Log out</button></div></div></header>');
    document.getElementById('logout-btn').addEventListener('click', confirmLogout);
    startSessionGuard();
    return me;
  }

  return { init, api, esc, age, toast, greeting, dateLine, displayName };
})();