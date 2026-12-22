(() => {
  if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => {}));
  }
  const bar = document.createElement('div');
  bar.id = 'offline-bar';
  bar.setAttribute('role', 'status');
  bar.hidden = true;
  document.body.appendChild(bar);
  let failed = false;
  function show() {
    const off = !navigator.onLine;
    bar.hidden = !off && !failed;
    bar.textContent = off ? 'You are offline. Changes will not be saved until the connection returns.'
                          : 'Weak connection. Some requests are not getting through.';
  }
  window.addEventListener('online', () => { failed = false; show(); });
  window.addEventListener('offline', show);
  show();

  if (window.App && App.api) {
    const orig = App.api;
    const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
    App.api = async function (path, options) {
      const method = ((options && options.method) || 'GET').toUpperCase();
      const tries = method === 'GET' ? 3 : 1;
      for (let i = 0; i < tries; i++) {
        try {
          let opts = options;
          if (method === 'GET' && window.AbortSignal && AbortSignal.timeout) {
            opts = Object.assign({}, options, { signal: AbortSignal.timeout(30000) });
          }
          const res = await orig(path, opts);
          if (failed) { failed = false; show(); }
          return res;
        } catch (e) {
          if (i < tries - 1) await sleep(800 * (i + 1));
        }
      }
      failed = true;
      show();
      return { ok: false, status: 0, data: { message: method === 'GET'
        ? 'No connection. Check your signal and try again.'
        : 'Not saved: no connection. Check your signal and try again.' } };
    };
  }
})();