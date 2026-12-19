(() => {
    const $ = id => document.getElementById(id);
    const PALETA = ['#14539a', '#f2b705', '#2e8b57', '#d9534f', '#6f42c1', '#17a2b8', '#fd7e14', '#6c757d', '#20c997', '#e83e8c', '#795548', '#9aa5b1'];
    const TIPOS = {NUMERICA: 'Numérica', CATEGORICA: 'Categórica', BOOLEANA: 'Sí/No', LIKERT: 'Likert', MULTIPLE: 'Selección múltiple'};
    const NOMBRE_TIPO = {CAT_CAT: 'Categórica × Categórica', CAT_NUM: 'Categórica × Numérica', NUM_NUM: 'Numérica × Numérica'};
    let variables = [], atajos = [], datos = null, graficos = [], segActual = 0, modoTabla = 'abs', modoGrafico = 'agrupado', ultimoAtajo = null;

    const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));
    const num = v => v === null || v === undefined ? '—' : (Number.isInteger(v) ? String(v) : Number(v).toFixed(2));
    const num3 = v => v === null || v === undefined ? '—' : Number(v).toFixed(3);
    const pval = p => p === null || p === undefined ? '—' : (p < 0.001 ? '< 0.001' : p.toFixed(3));
    const corto = (s, n = 28) => s.length > n ? s.slice(0, n - 1) + '…' : s;
    const destruir = () => { graficos.forEach(g => g.destroy()); graficos = []; };

    // ---------------------------------------------------------- selectores
    async function cargarVariables(conservar) {
        const r = await fetch('/api/cruces/variables?encuesta=' + $('f-encuesta').value);
        variables = await r.json();
        const opts = variables.map(v => `<option value="${esc(v.columna)}">${esc(v.etiqueta)}  [${TIPOS[v.tipo]}]</option>`).join('');
        $('f-x').innerHTML = '<option value="">— elegir —</option>' + opts;
        $('f-y').innerHTML = '<option value="">— elegir —</option>' + opts;
        $('f-z').innerHTML = '<option value="">— ninguna —</option>' + opts.replace(/<option[^>]*>[^<]*\[Numérica\]<\/option>/g, '');
        $('f-w').innerHTML = '<option value="">— ninguno —</option>' + opts.replace(/<option[^>]*>[^<]*\[Numérica\]<\/option>/g, '');
        $('f-wvalor').innerHTML = ''; $('f-wvalor').disabled = true;
        if (conservar) for (const k of ['x', 'y']) if (conservar[k]) $('f-' + k).value = conservar[k];
    }

    async function cargarValoresW() {
        const w = $('f-w').value;
        const sel = $('f-wvalor');
        if (!w) { sel.innerHTML = ''; sel.disabled = true; return; }
        const r = await fetch('/api/cruces/valores?' + new URLSearchParams({encuesta: $('f-encuesta').value, variable: w, origen: $('f-origen').value}));
        if (!r.ok) { sel.innerHTML = ''; sel.disabled = true; return; }
        const l = await r.json();
        sel.innerHTML = '<option value="">— todos (segmentar) —</option>' + l.map(v => `<option value="${esc(v.valor)}">${esc(v.valor)} (n=${v.n})</option>`).join('');
        sel.disabled = false;
    }

    function validar() {
        const x = $('f-x').value, y = $('f-y').value, z = $('f-z').value, w = $('f-w').value;
        if (!x || !y) return 'Debe elegir la variable X (filas) y la variable Y (columnas).';
        if (x === y) return 'X e Y deben ser variables distintas.';
        if (z && (z === x || z === y)) return 'La capa Z debe ser distinta de X e Y.';
        if (w && (w === x || w === y || w === z)) return 'El filtro W debe ser distinto de X, Y y Z.';
        return null;
    }

    // ---------------------------------------------------------- atajos
    async function cargarAtajos() {
        atajos = await (await fetch('/api/cruces/sugeridos')).json();
        const pinta = (id, lista) => {
            const el = $(id);
            el.innerHTML = lista.map(a =>
                `<button type="button" class="btn btn-sm btn-outline-primary text-start" data-num="${a.num}" ${a.nota ? `title="${esc(a.nota)}"` : ''}>
                    <strong>${a.num}.</strong> ${esc(a.titulo)} ${a.nota ? '<span class="badge text-bg-warning">≈</span>' : ''}</button>`).join('');
            el.addEventListener('click', ev => {
                const b = ev.target.closest('button[data-num]');
                if (b) usarAtajo(atajos.find(a => a.num === Number(b.dataset.num)));
            });
        };
        for (const enc of ['titulados', 'empleadores']) {
            pinta('lista-' + enc, atajos.filter(a => a.encuesta === enc && a.grupo === 'BIVARIADO'));
            pinta('lista-multi-' + enc, atajos.filter(a => a.encuesta === enc && a.grupo === 'MULTIVARIADO'));
        }
    }

    async function usarAtajo(a) {
        ultimoAtajo = a;
        $('f-encuesta').value = a.encuesta;
        await cargarVariables({x: a.x, y: a.y});
        $('f-x').value = a.x; $('f-y').value = a.y;
        $('f-z').value = a.z || '';
        $('f-w').value = a.w || '';
        await cargarValoresW();
        cruzar();
    }

    // ---------------------------------------------------------- cruce
    async function cruzar() {
        const err = validar();
        if (err) { mostrarEstado(err, true); return; }
        mostrarEstado('Calculando desde Supabase…');
        const qs = new URLSearchParams({encuesta: $('f-encuesta').value, origen: $('f-origen').value, x: $('f-x').value, y: $('f-y').value});
        if ($('f-z').value) qs.set('z', $('f-z').value);
        if ($('f-w').value) { qs.set('w', $('f-w').value); if ($('f-wvalor').value) qs.set('wValor', $('f-wvalor').value); }
        const r = await fetch('/api/cruces?' + qs);
        if (!r.ok) {
            const e = await r.json().catch(() => ({}));
            mostrarEstado('Error: ' + (e.mensaje || r.status), true);
            return;
        }
        datos = await r.json();
        segActual = 0;
        $('estado').classList.add('d-none');
        $('resultado').classList.remove('d-none');
        $('r-titulo').textContent = datos.x + ' × ' + datos.y;
        $('r-tipo').textContent = NOMBRE_TIPO[datos.tipo];
        $('r-filtros').innerHTML = datos.filtrosActivos.map(f => `<span class="badge text-bg-light border">${esc(f)}</span>`).join('') +
            `<span class="badge text-bg-primary">Registros: ${datos.registrosTrasFiltro} de ${datos.registrosOrigen}</span>`;
        let nota = '';
        if (ultimoAtajo && ultimoAtajo.nota && ultimoAtajo.x && $('f-x').value === ultimoAtajo.x && $('f-y').value === ultimoAtajo.y && ($('f-z').value || '') === (ultimoAtajo.z || '')) {
            nota = `<div class="alert alert-info py-2 small"><i class="bi bi-info-circle"></i> ${esc(ultimoAtajo.nota)}</div>`;
        }
        $('r-adv-global').innerHTML = nota + datos.advertencias.map(a => `<div class="alert alert-warning py-2 small"><i class="bi bi-exclamation-triangle"></i> ${esc(a)}</div>`).join('');
        $('tabs-seg').innerHTML = datos.segmentos.map((s, i) =>
            `<li class="nav-item"><button class="nav-link ${i === 0 ? 'active' : ''}" data-i="${i}" type="button">${esc(s.nombre)} <span class="badge ${s.nEfectivo < 5 ? 'text-bg-danger' : 'text-bg-secondary'}">n=${s.nEfectivo}</span></button></li>`).join('');
        $('tabs-seg').classList.toggle('d-none', datos.segmentos.length < 2);
        pintarSegmento();
    }

    function mostrarEstado(t, error) {
        $('estado').textContent = t;
        $('estado').className = error ? 'text-danger' : 'text-muted';
        if (error) { $('resultado').classList.add('d-none'); }
    }

    // ---------------------------------------------------------- render
    function pintarSegmento() {
        destruir();
        const s = datos.segmentos[segActual];
        const adv = s.advertencias.map(a => `<div class="alert alert-warning py-2 small mb-2"><i class="bi bi-exclamation-triangle"></i> ${esc(a)}</div>`).join('');
        const interp = `<div class="card shadow-sm mb-3 border-primary"><div class="card-header"><i class="bi bi-chat-square-text"></i> Interpretación automática</div>
            <div class="card-body interpretacion small">${s.interpretacion.map(t => `<p>${esc(t)}</p>`).join('')}</div></div>`;
        const kpis = `<div class="row g-2 mb-3">
            <div class="col-6 col-md-3"><div class="kpi ${s.nEfectivo < 5 ? 'kpi-warn' : 'kpi-ok'}"><div class="kpi-n">${s.nEfectivo}</div>n efectivo</div></div>
            <div class="col-6 col-md-3"><div class="kpi"><div class="kpi-n">${s.excluidos}</div>excluidos (vacíos)</div></div>
            <div class="col-6 col-md-3"><div class="kpi"><div class="kpi-n">${s.filas}</div>registros del segmento</div></div></div>`;
        let cuerpo = '';
        if (s.tipo === 'CAT_CAT' && s.contingencia) cuerpo = htmlCatCat(s);
        else if (s.tipo === 'CAT_NUM' && s.grupos) cuerpo = htmlCatNum(s);
        else if (s.tipo === 'NUM_NUM' && s.dispersion) cuerpo = htmlNumNum(s);
        $('panel-seg').innerHTML = adv + kpis + cuerpo + interp;
        if (s.tipo === 'CAT_CAT' && s.contingencia) { enlazarCatCat(s); dibujarCatCat(s); }
        else if (s.tipo === 'CAT_NUM' && s.grupos) dibujarCatNum(s);
        else if (s.tipo === 'NUM_NUM' && s.dispersion) dibujarNumNum(s);
    }

    // ----- Cat × Cat
    function htmlCatCat(s) {
        const c = s.contingencia, k = c.chi2;
        const test = k && k.calculable
            ? `<span class="badge text-bg-${k.p < 0.05 ? 'success' : 'secondary'}">χ² = ${num(k.chi2)} · gl = ${k.gl} · p ${k.p < 0.001 ? '< 0.001' : '= ' + pval(k.p)} · V de Cramér = ${num3(k.cramerV)} (${esc(k.fuerza)})</span>`
            : '<span class="badge text-bg-secondary">χ² no calculable</span>';
        return `<div class="row g-3 mb-3">
            <div class="col-lg-6"><div class="card shadow-sm h-100"><div class="card-header d-flex flex-wrap justify-content-between gap-2 align-items-center">
                <span>Tabla de contingencia</span>
                <div class="btn-group btn-group-sm" id="modo-tabla">
                    <button class="btn btn-outline-primary" data-m="abs">Frecuencia</button>
                    <button class="btn btn-outline-primary" data-m="fila">% fila</button>
                    <button class="btn btn-outline-primary" data-m="col">% columna</button>
                    <button class="btn btn-outline-primary" data-m="tot">% total</button></div></div>
                <div class="card-body p-2"><div class="mb-2">${test}</div><div class="tabla-scroll" id="tabla-cont"></div>
                <div class="small text-muted mt-1">Mapa de calor: el color más intenso indica el valor más alto de la tabla.</div></div></div></div>
            <div class="col-lg-6"><div class="card shadow-sm h-100"><div class="card-header d-flex justify-content-between align-items-center">
                <span>Gráfico</span>
                <div class="btn-group btn-group-sm" id="modo-graf">
                    <button class="btn btn-outline-primary" data-g="agrupado">Barras agrupadas</button>
                    <button class="btn btn-outline-primary" data-g="apilado">Apilado 100 %</button></div></div>
                <div class="card-body"><canvas id="cv-cc"></canvas></div></div></div></div>`;
    }

    function valorCelda(c, i, j, modo) {
        const o = c.obs[i][j];
        if (modo === 'abs') return o;
        const base = modo === 'fila' ? c.totFila[i] : modo === 'col' ? c.totCol[j] : c.total;
        return base ? o * 100 / base : 0;
    }

    function pintarTabla(s) {
        const c = s.contingencia, modo = modoTabla;
        let max = 0;
        c.obs.forEach((f, i) => f.forEach((_, j) => { max = Math.max(max, valorCelda(c, i, j, modo)); }));
        let h = '<table class="table table-sm table-bordered table-num mb-0 text-center align-middle"><thead><tr><th></th>' +
            c.columnas.map(x => `<th>${esc(x)}</th>`).join('') + '<th>Total</th></tr></thead><tbody>';
        c.filas.forEach((fila, i) => {
            h += `<tr><th class="text-start">${esc(fila)}</th>`;
            c.columnas.forEach((_, j) => {
                const v = valorCelda(c, i, j, modo), a = max ? v / max : 0;
                const baja = c.esperados[i][j] < 5 ? ' title="Frecuencia esperada &lt; 5"' : '';
                h += `<td style="background:rgba(20,83,154,${(a * 0.85).toFixed(2)});color:${a > 0.55 ? '#fff' : '#222'}"${baja}>${modo === 'abs' ? v : v.toFixed(1) + '%'}${c.esperados[i][j] < 5 ? '<sup>*</sup>' : ''}</td>`;
            });
            const tf = modo === 'abs' ? c.totFila[i] : (modo === 'fila' ? '100%' : (c.total ? (c.totFila[i] * 100 / c.total).toFixed(1) + '%' : '—'));
            h += `<td class="fw-semibold">${tf}</td></tr>`;
        });
        h += '<tr class="fw-semibold"><th class="text-start">Total</th>' + c.columnas.map((_, j) =>
            `<td>${modo === 'abs' ? c.totCol[j] : (modo === 'col' ? '100%' : (c.total ? (c.totCol[j] * 100 / c.total).toFixed(1) + '%' : '—'))}</td>`).join('') +
            `<td>${modo === 'abs' ? c.total : '100%'}</td></tr></tbody></table><div class="small text-muted mt-1"><sup>*</sup> frecuencia esperada &lt; 5</div>`;
        $('tabla-cont').innerHTML = h;
        document.querySelectorAll('#modo-tabla button').forEach(b => b.classList.toggle('active', b.dataset.m === modoTabla));
    }

    function enlazarCatCat(s) {
        pintarTabla(s);
        $('modo-tabla').addEventListener('click', e => { const b = e.target.closest('button'); if (b) { modoTabla = b.dataset.m; pintarTabla(s); } });
        $('modo-graf').addEventListener('click', e => { const b = e.target.closest('button'); if (b) { modoGrafico = b.dataset.g; destruir(); dibujarCatCat(s); } });
    }

    function dibujarCatCat(s) {
        document.querySelectorAll('#modo-graf button').forEach(b => b.classList.toggle('active', b.dataset.g === modoGrafico));
        const c = s.contingencia, apilado = modoGrafico === 'apilado';
        const ds = c.columnas.map((col, j) => ({
            label: corto(col), backgroundColor: PALETA[j % PALETA.length],
            data: c.obs.map((_, i) => apilado ? (c.totFila[i] ? c.obs[i][j] * 100 / c.totFila[i] : 0) : c.obs[i][j])
        }));
        graficos.push(new Chart($('cv-cc'), {
            type: 'bar', data: {labels: c.filas.map(f => corto(f)), datasets: ds},
            options: {
                responsive: true, plugins: {legend: {position: 'bottom'}, tooltip: {callbacks: {label: t => `${t.dataset.label}: ${apilado ? t.parsed.y.toFixed(1) + ' %' : t.parsed.y}`}}},
                scales: {x: {stacked: apilado}, y: {stacked: apilado, beginAtZero: true, max: apilado ? 100 : undefined, title: {display: true, text: apilado ? '% dentro de cada fila' : 'Frecuencia'}}}
            }
        }));
    }

    // ----- Cat × Num
    function htmlCatNum(s) {
        const g = s.grupos;
        const fila = (t, nombre) => !t ? '' : `<tr><td>${esc(nombre)}</td><td>${esc(t.nombre)}</td><td>${esc(t.estadistico)} = ${num(t.valor)}${t.gl2 != null ? `, gl = ${num(t.gl1)}, ${num(t.gl2)}` : `, gl = ${num(t.gl1)}`}</td>
            <td class="${t.p < 0.05 ? 'text-success fw-semibold' : ''}">${t.p < 0.001 ? '< 0.001' : pval(t.p)}</td><td>${t.efecto != null ? esc(t.efectoNombre) + ' = ' + num3(t.efecto) : '—'}</td></tr>`;
        return `<div class="row g-3 mb-3">
            <div class="col-lg-7"><div class="card shadow-sm h-100"><div class="card-header">${esc(g.numEtiqueta)} por ${esc(g.catEtiqueta)}</div>
                <div class="card-body p-2"><div class="tabla-scroll"><table class="table table-sm table-striped table-num mb-0">
                <thead><tr><th>Grupo</th><th>n</th><th>Media</th><th>Mediana</th><th>D.E.</th><th>Mín</th><th>Q1</th><th>Q3</th><th>Máx</th></tr></thead><tbody>
                ${g.grupos.map(x => `<tr><td>${esc(x.nombre)}</td><td>${x.n}</td><td>${num(x.media)}</td><td>${num(x.mediana)}</td><td>${num(x.desviacion)}</td><td>${num(x.minimo)}</td><td>${num(x.q1)}</td><td>${num(x.q3)}</td><td>${num(x.maximo)}</td></tr>`).join('')}
                </tbody></table></div>
                ${g.parametrica ? `<table class="table table-sm mt-2 mb-0 small"><thead><tr><th>Tipo</th><th>Prueba</th><th>Estadístico</th><th>p-valor</th><th>Tamaño del efecto</th></tr></thead><tbody>
                ${fila(g.parametrica, 'Paramétrica')}${fila(g.noParametrica, 'No paramétrica')}</tbody></table>` : ''}</div></div></div>
            <div class="col-lg-5"><div class="card shadow-sm h-100"><div class="card-header">Media y mediana por grupo</div>
                <div class="card-body"><canvas id="cv-cn"></canvas><div class="small text-muted mt-1">Línea gruesa: Q1–Q3 · línea fina: mínimo–máximo.</div></div></div></div></div>`;
    }

    const plugRango = {
        id: 'rangos',
        afterDatasetsDraw(chart, _a, op) {
            const g = op.grupos; if (!g) return;
            const xs = chart.scales.x, y = chart.scales.y, ctx = chart.ctx;
            ctx.save();
            g.forEach((x, i) => {
                if (x.minimo == null) return;
                const cx = xs.getPixelForValue(i);
                const lin = (a, b, w) => { ctx.lineWidth = w; ctx.strokeStyle = '#222'; ctx.beginPath(); ctx.moveTo(cx, y.getPixelForValue(a)); ctx.lineTo(cx, y.getPixelForValue(b)); ctx.stroke(); };
                lin(x.minimo, x.maximo, 1); lin(x.q1, x.q3, 4);
            });
            ctx.restore();
        }
    };

    function dibujarCatNum(s) {
        const g = s.grupos.grupos;
        graficos.push(new Chart($('cv-cn'), {
            type: 'bar', plugins: [plugRango],
            data: {labels: g.map(x => corto(x.nombre, 18)), datasets: [
                {label: 'Media', data: g.map(x => x.media), backgroundColor: PALETA[0]},
                {label: 'Mediana', data: g.map(x => x.mediana), backgroundColor: PALETA[1]}]},
            options: {responsive: true, plugins: {legend: {position: 'bottom'}, rangos: {grupos: g}},
                scales: {y: {title: {display: true, text: s.grupos.numEtiqueta}}}}
        }));
    }

    // ----- Num × Num
    function htmlNumNum(s) {
        const d = s.dispersion, c = d.correlacion;
        return `<div class="row g-3 mb-3">
            <div class="col-lg-4"><div class="card shadow-sm h-100"><div class="card-header">Correlación</div><div class="card-body p-2">
                <table class="table table-sm table-num mb-0"><tbody>
                <tr><td>n (pares)</td><td class="text-end">${c.n}</td></tr>
                <tr><td>Pearson r</td><td class="text-end">${num3(c.pearson)}</td></tr>
                <tr><td>p-valor (Pearson)</td><td class="text-end">${pval(c.pPearson)}</td></tr>
                <tr><td>Spearman ρ</td><td class="text-end">${num3(c.spearman)}</td></tr>
                <tr><td>p-valor (Spearman)</td><td class="text-end">${pval(c.pSpearman)}</td></tr>
                <tr><td>R²</td><td class="text-end">${num3(c.r2)}</td></tr>
                <tr><td>Recta</td><td class="text-end">${c.pendiente != null ? `y = ${num3(c.pendiente)}x ${c.intercepto >= 0 ? '+' : '−'} ${num3(Math.abs(c.intercepto))}` : '—'}</td></tr>
                </tbody></table></div></div></div>
            <div class="col-lg-8"><div class="card shadow-sm h-100"><div class="card-header">Diagrama de dispersión</div>
                <div class="card-body"><canvas id="cv-nn"></canvas>${d.recortado ? '<div class="small text-muted">Se grafica una muestra de los puntos; los cálculos usan todos.</div>' : ''}</div></div></div></div>`;
    }

    function dibujarNumNum(s) {
        const d = s.dispersion;
        const ds = [{type: 'scatter', label: 'Respuestas', data: d.puntos.map(p => ({x: p[0], y: p[1]})), backgroundColor: PALETA[0] + 'aa', pointRadius: 4}];
        if (d.recta) ds.push({type: 'line', label: 'Tendencia', data: [{x: d.recta[0], y: d.recta[1]}, {x: d.recta[2], y: d.recta[3]}],
            borderColor: PALETA[3], borderWidth: 2, pointRadius: 0, fill: false});
        graficos.push(new Chart($('cv-nn'), {
            data: {datasets: ds},
            options: {responsive: true, plugins: {legend: {position: 'bottom'}},
                scales: {x: {type: 'linear', title: {display: true, text: d.xEtiqueta}}, y: {title: {display: true, text: d.yEtiqueta}}}}
        }));
    }

    // ---------------------------------------------------------- eventos
    $('f-encuesta').addEventListener('change', () => { ultimoAtajo = null; cargarVariables(); });
    $('f-origen').addEventListener('change', cargarValoresW);
    $('f-w').addEventListener('change', cargarValoresW);
    $('btn-cruzar').addEventListener('click', cruzar);
    $('btn-limpiar').addEventListener('click', () => {
        ultimoAtajo = null;
        ['f-x', 'f-y', 'f-z', 'f-w'].forEach(i => $(i).value = '');
        $('f-wvalor').innerHTML = ''; $('f-wvalor').disabled = true;
        destruir(); $('resultado').classList.add('d-none');
        mostrarEstado('Elija X e Y (o use un cruce rápido) y pulse «Cruzar».');
    });
    $('tabs-seg').addEventListener('click', e => {
        const b = e.target.closest('button[data-i]'); if (!b) return;
        segActual = Number(b.dataset.i);
        document.querySelectorAll('#tabs-seg .nav-link').forEach(n => n.classList.toggle('active', n === b));
        pintarSegmento();
    });

    cargarVariables();
    cargarAtajos();
})();
