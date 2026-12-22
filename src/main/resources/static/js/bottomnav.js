(() => {
  const P = {
    home: '<path d="M3 11l9-8 9 8v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/>',
    patients: '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75"/>',
    mine: '<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8l1 1.1L12 21l7.8-7.5 1-1.1a5.5 5.5 0 0 0 0-7.8z"/>',
    add: '<circle cx="12" cy="12" r="10"/><path d="M12 8v8M8 12h8"/>',
    doctor: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M19 8v6M22 11h-6"/>',
    staff: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
    log: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6M8 13h8M8 17h8"/>',
    more: '<circle cx="5" cy="12" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="19" cy="12" r="1.5"/>',
    dot: '<circle cx="12" cy="12" r="4"/>'
  };
  const KEY = { '/': 'home', '/patients.html': 'patients', '/my-patients.html': 'mine', '/add-patient.html': 'add',
    '/add-doctor.html': 'doctor', '/staff.html': 'staff', '/break-glass.html': 'log', '/audit.html': 'log' };
  const svg = (k) => '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' + (P[k] || P.dot) + '</svg>';

  function item(l) {
    const a = document.createElement('a');
    a.href = l.href;
    if (l.cur) a.setAttribute('aria-current', 'page');
    a.innerHTML = svg(KEY[l.href] || 'dot');
    const s = document.createElement('span');
    s.textContent = l.text;
    a.appendChild(s);
    return a;
  }

  function build() {
    const nav = document.querySelector('.nav');
    if (!nav || document.getElementById('bnav')) return;
    const links = Array.from(nav.querySelectorAll('a')).map((a) => ({
      href: a.getAttribute('href'), text: a.textContent.trim(), cur: a.getAttribute('aria-current') === 'page' }));
    if (!links.length) return;
    const main = links.length > 5 ? links.slice(0, 4) : links;
    const rest = links.length > 5 ? links.slice(4) : [];
    const bar = document.createElement('nav');
    bar.id = 'bnav';
    bar.setAttribute('aria-label', 'Main');
    main.forEach((l) => bar.appendChild(item(l)));
    if (rest.length) {
      const dlg = document.createElement('dialog');
      dlg.id = 'moreDlg';
      dlg.innerHTML = '<h2>More</h2><div class="more-list"></div><div class="actions"><button class="btn secondary" type="button">Close</button></div>';
      const list = dlg.querySelector('.more-list');
      rest.forEach((l) => list.appendChild(item(l)));
      dlg.querySelector('button').addEventListener('click', () => dlg.close());
      dlg.addEventListener('click', (e) => { if (e.target === dlg) dlg.close(); });
      document.body.appendChild(dlg);
      const more = document.createElement('button');
      more.type = 'button';
      more.innerHTML = svg('more') + '<span>More</span>';
      if (rest.some((l) => l.cur)) more.setAttribute('aria-current', 'page');
      more.addEventListener('click', () => dlg.showModal());
      bar.appendChild(more);
    }
    document.body.appendChild(bar);
  }

  new MutationObserver(build).observe(document.body, { childList: true });
  build();
})();