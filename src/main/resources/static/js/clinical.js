const Clinical = (() => {
  const esc = App.esc;

  function fmt(s) {
    if (!s) return '';
    const d = new Date(s);
    if (isNaN(d)) return String(s);
    return d.toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
  }

  function docName(n) {
    if (!n) return '';
    return /^dr\.?\s/i.test(n) ? n : 'Dr. ' + n;
  }

  function shorten(s, n) {
    n = n || 60;
    if (!s) return 'No presenting complaint recorded';
    return s.length > n ? s.slice(0, n - 1) + '\u2026' : s;
  }

  function setBanner(p, allergies) {
    const header = document.querySelector('.topbar');
    const old = header.querySelector('.banner');
    if (old) old.remove();
    const initials = ((p.first_name || '?')[0] + ((p.last_name || '')[0] || '')).toUpperCase();
    const a = App.age(p.date_of_birth);
    const meta = [a !== '' ? a + ' yrs' : '', p.gender || '', 'ID ' + p.patient_id, p.blood_type ? 'Blood ' + p.blood_type : '']
      .filter(Boolean).join('  \u00b7  ');
    let al;
    if (allergies === null) {
      al = '<span class="pill amber">Restricted: allergies are hidden until access is confirmed</span>';
    } else if (allergies && allergies.length) {
      al = '<span class="allergy-label">Allergies:</span>' + allergies.map((x) =>
        '<span class="pill alert">' + esc(x.allergy_name) + (x.reaction ? ' \u2013 ' + esc(x.reaction) : '') + '</span>').join('');
    } else {
      al = '<span class="pill">No allergies on record</span>';
    }
    header.insertAdjacentHTML('beforeend',
      '<div class="banner" role="region" aria-label="Patient"><div class="banner-inner">' +
      '<div class="avatar" aria-hidden="true">' + esc(initials) + '</div>' +
      '<div><div class="pname">' + esc(p.first_name + ' ' + p.last_name) + '</div><div class="pmeta">' + esc(meta) + '</div></div>' +
      '<div class="allergies">' + al + '</div></div></div>');
  }

  return { fmt, docName, shorten, setBanner };
})();