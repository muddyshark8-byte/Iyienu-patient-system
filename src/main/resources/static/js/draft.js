(async () => {
  if (new URLSearchParams(location.search).has('id')) return;
  const form = document.getElementById('f');
  const res = await fetch('/api/me', { headers: { Accept: 'application/json' } });
  if (!res.ok) return;
  const key = 'draft:patient:' + (await res.json()).username;
  const fields = Array.from(form.elements).filter((el) => el.name);

  let saved = {};
  try { saved = JSON.parse(sessionStorage.getItem(key)) || {}; } catch (e) { /* ignore */ }
  let restored = false;
  fields.forEach((el) => {
    if (saved[el.name] && !el.value) { el.value = saved[el.name]; restored = true; }
  });
  if (restored) App.toast('Your unsaved form has been restored.');

  const save = () => {
    const data = Object.fromEntries(new FormData(form));
    if (Object.values(data).some((v) => v)) sessionStorage.setItem(key, JSON.stringify(data));
    else sessionStorage.removeItem(key);
  };
  form.addEventListener('input', save);
  form.addEventListener('change', save);
  form.addEventListener('reset', () => sessionStorage.removeItem(key));
  const cancel = form.querySelector('a[href="/patients.html"]');
  if (cancel) cancel.addEventListener('click', () => sessionStorage.removeItem(key));
})();