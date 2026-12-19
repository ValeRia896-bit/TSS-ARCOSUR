(function () {
  document.documentElement.classList.add('js');
  const form = document.getElementById('survey');
  if (!form) return;

  const steps = [...form.querySelectorAll('.step')];
  const bar = document.getElementById('bar'), label = document.getElementById('barLabel');
  const prev = document.getElementById('prev'), next = document.getElementById('next'), send = document.getElementById('send');
  let cur = 0;

  const values = (name) => {
    const out = [];
    form.querySelectorAll('[name="' + name + '"]').forEach((e) => {
      if (e.disabled) return;
      if (e.type === 'radio' || e.type === 'checkbox') { if (e.checked) out.push(e.value); }
      else if (e.value.trim()) out.push(e.value.trim());
    });
    return out;
  };

  const passes = (attr) => !attr || attr.split(';').every((c) => {
    const [name, op, val] = c.split('|');
    const has = values(name).includes(val);
    return op === 'eq' ? has : !has;
  });

  // Visibilidad condicional: en orden de documento, igual que en el servidor.
  function updateVisibility() {
    form.querySelectorAll('[data-show]').forEach((el) => {
      const parent = el.parentElement.closest('[data-show]');
      const visible = (!parent || parent.dataset.vis !== '0') && passes(el.dataset.show);
      el.dataset.vis = visible ? '1' : '0';
      el.hidden = !visible;
      el.querySelectorAll('input,select').forEach((i) => { i.disabled = !visible; });
    });
    // re-aplicar a los campos anidados que el paso padre acaba de habilitar
    form.querySelectorAll('.field[data-vis="0"]').forEach((el) => el.querySelectorAll('input,select').forEach((i) => { i.disabled = true; }));
  }

  const visibleSteps = () => steps.filter((s) => s.dataset.vis !== '0' && s.querySelector('.field:not([hidden])'));

  function render() {
    updateVisibility();
    const vs = visibleSteps();
    if (cur >= vs.length) cur = vs.length - 1;
    steps.forEach((s) => s.classList.remove('active'));
    vs[cur].classList.add('active');
    bar.style.width = ((cur + 1) / vs.length * 100) + '%';
    label.textContent = 'Sección ' + (cur + 1) + ' de ' + vs.length + ': ' + vs[cur].querySelector('h2').textContent;
    prev.style.visibility = cur === 0 ? 'hidden' : 'visible';
    next.hidden = cur === vs.length - 1;
    send.hidden = cur !== vs.length - 1;
  }

  // ---- validación de un campo (espejo de la del servidor)
  const RX = {
    email: /^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$/,
    tel: /^\+?\d{8,15}$/,
    url: /^(?:https?:\/\/)?(?:[a-z]{2,3}\.|www\.)?linkedin\.com\/in\/[A-Za-z0-9\-_%]{3,100}\/?$/i,
    num: /^\d{1,4}(?:[.,]\d{1,2})?$/
  };

  function check(field) {
    const t = field.dataset.type, req = field.dataset.required === '1', name = field.dataset.name;
    const exact = parseInt(field.dataset.exact || '0', 10);
    let msg = '';
    if (t === 'radio' || t === 'likert' || t === 'likert_ns') {
      if (req && values(name).length === 0) msg = 'Seleccione una opción.';
    } else if (t === 'select') {
      if (req && values(name).length === 0) msg = 'Seleccione una opción.';
    } else if (t === 'checkbox') {
      const n = values(name).length;
      if (exact > 0 && n !== exact) msg = 'Seleccione exactamente ' + exact + ' opciones (marcó ' + n + ').';
      else if (req && n === 0) msg = 'Seleccione al menos una opción.';
    } else if (t === 'number_unit') {
      const v = (field.querySelector('input[type=number]').value || '').trim();
      if (!v) { if (req) msg = 'Ingrese un número.'; }
      else if (!RX.num.test(v)) msg = 'Escriba solo un número (por ejemplo 2 o 1.5).';
      else if (months(field) > 720) msg = 'Valor fuera de rango (máximo 60 años).';
    } else {
      let v = (field.querySelector('input').value || '').trim();
      if (!v) { if (req) msg = 'Este campo es obligatorio.'; }
      else if (t === 'email' && !RX.email.test(v)) msg = 'Ingrese un correo válido.';
      else if (t === 'tel' && !RX.tel.test(v.replace(/[\s\-().]/g, ''))) msg = 'Solo dígitos, con código de país opcional (+591...).';
      else if (t === 'url' && !RX.url.test(v)) msg = 'Use el formato linkedin.com/in/su-usuario.';
    }
    setError(field, msg);
    return msg === '';
  }

  function months(field) {
    const v = parseFloat((field.querySelector('input[type=number]').value || '').replace(',', '.'));
    if (isNaN(v)) return NaN;
    return field.querySelector('select').value === 'Años' ? v * 12 : v;
  }

  function setError(field, msg) {
    field.classList.toggle('invalid', msg !== '');
    const p = field.querySelector(':scope > .err'); if (p) p.textContent = msg;
  }

  function crossCheck() {
    if (form.dataset.code !== 'titulados') return true;
    const v = form.querySelector('[data-name="vida_profesional"]'), d = form.querySelector('[data-name="desempleo"]');
    if (!v || !d || v.hidden || d.hidden) return true;
    const mv = months(v), md = months(d);
    if (!isNaN(mv) && !isNaN(md) && md > mv) { setError(d, 'El tiempo desempleado no puede ser mayor que su vida profesional.'); return false; }
    return true;
  }

  function validateStep(step) {
    let first = null;
    step.querySelectorAll('.field:not([hidden])').forEach((f) => { if (!check(f) && !first) first = f; });
    if (!first && step.contains(form.querySelector('[data-name="desempleo"]')) && !crossCheck())
      first = form.querySelector('[data-name="desempleo"]');
    if (first) first.scrollIntoView({ behavior: 'smooth', block: 'center' });
    return first === null;
  }

  // ---- límite de opciones en checkboxes
  form.querySelectorAll('.field[data-type="checkbox"][data-exact]').forEach((f) => {
    const exact = parseInt(f.dataset.exact, 10); if (!exact) return;
    const counter = f.querySelector('.count');
    const update = () => { if (counter) counter.textContent = 'Elegidas: ' + f.querySelectorAll('input:checked').length; };
    f.addEventListener('change', (e) => {
      if (f.querySelectorAll('input:checked').length > exact) {
        e.target.checked = false;
        setError(f, 'Solo puede elegir ' + exact + '. Desmarque otra opción primero.');
      } else setError(f, '');
      update(); updateVisibility();
    });
    update();
  });

  form.addEventListener('change', () => { updateVisibility(); const vs = visibleSteps(); label.textContent = 'Sección ' + (cur + 1) + ' de ' + vs.length + ': ' + (vs[cur] ? vs[cur].querySelector('h2').textContent : ''); bar.style.width = ((cur + 1) / vs.length * 100) + '%'; });

  next.addEventListener('click', () => { if (validateStep(visibleSteps()[cur])) { cur++; render(); window.scrollTo({ top: 0, behavior: 'smooth' }); } });
  prev.addEventListener('click', () => { cur--; render(); window.scrollTo({ top: 0, behavior: 'smooth' }); });

  form.addEventListener('submit', (e) => {
    const vs = visibleSteps();
    for (let i = 0; i < vs.length; i++) {
      if (!validateStep(vs[i])) { e.preventDefault(); cur = i; render(); return; }
    }
    send.disabled = true; // evita doble envío
  });

  // Si el servidor devolvió errores, ir a la primera sección con error.
  updateVisibility();
  const firstBad = form.querySelector('.field.invalid');
  if (firstBad) { const i = visibleSteps().indexOf(firstBad.closest('.step')); if (i >= 0) cur = i; }
  render();
})();
