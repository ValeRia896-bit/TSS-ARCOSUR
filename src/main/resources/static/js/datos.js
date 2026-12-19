(() => {
    const tab = document.body.dataset.tab;
    const modalEl = document.getElementById('modal-editar');
    const modal = new bootstrap.Modal(modalEl);
    const cont = document.getElementById('form-campos');
    let editandoId = null;

    const aviso = (txt, tipo = 'success') => {
        const d = document.createElement('div');
        d.className = `alert alert-${tipo} alert-dismissible fade show`;
        d.innerHTML = `${txt}<button type="button" class="btn-close" data-bs-dismiss="alert"></button>`;
        document.getElementById('avisos').prepend(d);
    };

    async function api(url, opciones = {}) {
        const tok = document.querySelector('meta[name="_csrf"]'), cab = document.querySelector('meta[name="_csrf_header"]');
        const headers = {'Content-Type': 'application/json'};
        if (tok && cab) headers[cab.content] = tok.content;
        const r = await fetch(url, {headers, ...opciones});
        let cuerpo = null;
        try { cuerpo = await r.json(); } catch (_) {}
        return {ok: r.ok, estado: r.status, cuerpo};
    }

    function crearCampo(c, valor) {
        const col = document.createElement('div');
        col.className = (c.tipo === 'TEXTO' || c.tipo === 'MULTIPLE') ? 'col-12' : 'col-md-6';
        const id = 'campo-' + c.propiedad;
        let control;
        if (c.tipo === 'NUMERICA') {
            control = `<input type="number" step="any" min="0" class="form-control" id="${id}" name="${c.propiedad}">`;
        } else if (c.tipo === 'TEXTO' || c.tipo === 'MULTIPLE') {
            control = `<textarea rows="2" class="form-control" id="${id}" name="${c.propiedad}"></textarea>`;
        } else if (c.tipo === 'LIKERT' && c.orden) {
            control = `<select class="form-select" id="${id}" name="${c.propiedad}"><option value=""></option>` +
                c.orden.map((o, i) => `<option value="${c.codigos[i]}">${o} (${c.codigos[i]})</option>`).join('') + '</select>';
        } else if (c.tipo === 'BOOLEANA') {
            control = `<select class="form-select" id="${id}" name="${c.propiedad}"><option value=""></option><option value="true">Sí</option><option value="false">No</option></select>`;
        } else {
            control = `<input type="text" class="form-control" id="${id}" name="${c.propiedad}">`;
        }
        const ayuda = c.tipo === 'MULTIPLE' ? '<div class="form-text">Separe las opciones con «;»</div>' : '';
        col.innerHTML = `<label class="form-label small fw-semibold" for="${id}">${c.etiqueta}</label>${control}${ayuda}<div class="invalid-feedback"></div>`;
        const el = col.querySelector('[name]');
        if (valor !== null && valor !== undefined) {
            if (el.tagName === 'SELECT' && ![...el.options].some(o => o.value === String(valor))) {
                el.add(new Option(valor, valor)); // valor histórico fuera de la escala
            }
            el.value = valor;
        }
        return col;
    }

    async function abrirEditar(id) {
        const [meta, fila] = await Promise.all([api(`/api/datos/${tab}/meta`), api(`/api/datos/${tab}/${id}`)]);
        if (!meta.ok || !fila.ok) return aviso('No se pudo cargar el registro.', 'danger');
        editandoId = id;
        document.getElementById('modal-id').textContent = id.substring(0, 8);
        cont.innerHTML = '';
        meta.cuerpo.forEach(c => cont.appendChild(crearCampo(c, fila.cuerpo[c.propiedad])));
        modal.show();
    }

    async function guardar() {
        const datos = {};
        cont.querySelectorAll('[name]').forEach(el => {
            el.classList.remove('is-invalid');
            datos[el.name] = el.value;
        });
        const r = await api(`/api/datos/${tab}/${editandoId}`, {method: 'PUT', body: JSON.stringify(datos)});
        if (r.ok) { modal.hide(); location.reload(); return; }
        if (r.estado === 400 && r.cuerpo && r.cuerpo.errores) {
            let primero = null;
            Object.entries(r.cuerpo.errores).forEach(([prop, msg]) => {
                const el = cont.querySelector(`[name="${prop}"]`);
                if (el) { el.classList.add('is-invalid'); el.parentElement.querySelector('.invalid-feedback').textContent = msg; primero = primero || el; }
            });
            if (primero) primero.focus();
        } else {
            aviso((r.cuerpo && r.cuerpo.mensaje) || 'Error al guardar.', 'danger');
        }
    }

    document.querySelectorAll('.btn-editar').forEach(b => b.addEventListener('click', () => abrirEditar(b.dataset.id)));
    document.getElementById('btn-guardar').addEventListener('click', guardar);

    document.querySelectorAll('.btn-eliminar').forEach(b => b.addEventListener('click', async () => {
        if (!confirm('¿Eliminar este registro? Se borrará también su contacto asociado. Esta acción no se puede deshacer.')) return;
        const r = await api(`/api/datos/${tab}/${b.dataset.id}`, {method: 'DELETE'});
        if (r.ok) location.reload(); else aviso('No se pudo eliminar.', 'danger');
    }));

    document.getElementById('btn-limpieza').addEventListener('click', async () => {
        if (!confirm('Limpieza rápida: quita espacios sobrantes y unifica mayúsculas/tildes en los textos ya guardados. ¿Continuar?')) return;
        const r = await api(`/api/datos/${tab}/limpieza-rapida`, {method: 'POST'});
        if (r.ok) aviso(`<b>Limpieza terminada:</b> ${r.cuerpo.registrosRevisados} registros revisados, ` +
            `${r.cuerpo.registrosModificados} modificados, ${r.cuerpo.celdasModificadas} celdas corregidas.`);
        else aviso('Error en la limpieza rápida.', 'danger');
    });
})();
