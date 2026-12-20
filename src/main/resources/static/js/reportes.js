(() => {
    const $ = id => document.getElementById(id);
    const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));
    let atajos = [];

    const marcar = pred => document.querySelectorAll('#lista-cruces input').forEach(i => { i.checked = pred(atajos.find(a => a.num === Number(i.value))); });

    async function init() {
        atajos = await (await fetch('/api/cruces/sugeridos')).json();
        $('lista-cruces').innerHTML = atajos.map(a => `<div class="col-md-6"><div class="form-check">
            <input class="form-check-input" type="checkbox" id="x${a.num}" value="${a.num}" checked>
            <label class="form-check-label small" for="x${a.num}"><strong>${a.num}.</strong> ${esc(a.titulo)}
            <span class="badge text-bg-light border">${a.encuesta === 'titulados' ? 'Tit.' : 'Emp.'}</span>${a.grupo === 'MULTIVARIADO' ? ' <span class="badge text-bg-primary">multi</span>' : ''}</label></div></div>`).join('');
    }

    [['sel-todos', () => true], ['sel-ninguno', () => false], ['sel-bi', a => a.grupo === 'BIVARIADO'], ['sel-multi', a => a.grupo === 'MULTIVARIADO']]
        .forEach(([id, f]) => $(id).addEventListener('click', ev => { ev.preventDefault(); marcar(f); }));

    $('btn-xlsx').addEventListener('click', () => {
        const ids = [...document.querySelectorAll('#lista-cruces input:checked')].map(i => i.value).join(',');
        const qs = new URLSearchParams({
            limpieza: $('c-limpieza').checked, univariado: $('c-univariado').checked, cruces: $('c-cruces').checked,
            proyeccion: $('c-proyeccion').checked, validacion: $('c-validacion').checked, datos: $('c-datos').checked, cruceIds: ids
        });
        window.location.href = '/reportes/xlsx?' + qs;
    });

    init();
})();
