(() => {
  const head = document.getElementById('head');
  const id = new URLSearchParams(location.search).get('id');
  if (!head || !id) return;
  const add = () => {
    if (head.querySelector('.print-link') || !head.querySelector('h1')) return;
    const a = document.createElement('a');
    a.className = 'btn secondary print-link';
    a.href = '/encounter-print.html?id=' + encodeURIComponent(id);
    a.textContent = 'Print / save as PDF';
    a.style.marginBottom = '1rem';
    head.appendChild(a);
  };
  new MutationObserver(add).observe(head, { childList: true });
  add();
})();