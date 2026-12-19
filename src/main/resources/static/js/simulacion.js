(() => {
    const $ = id => document.getElementById(id);
    const COL = {Conservador: '#d9534f', Base: '#14539a', Optimista: '#2e8b57'};
    const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));
    const f1 = v => v === null || v === undefined ? '—' : Number(v).toLocaleString('es-BO', {maximumFractionDigits: 1});
    // [clave, etiqueta, min, max, paso, defecto, ayuda]
    const SUP = [
        ['universoOrg', 'Organizaciones empleadoras del entorno', 10, 1000, 10, 100, 'Universo al que se extrapola la encuesta'],
        ['ingPorOrg', 'Ingenieros por organización que contrata (al año)', 0.5, 10, 0.5, 1.5, ''],
        ['crecimientoPct', 'Crecimiento anual de la demanda (%)', -10, 25, 1, 5, ''],
        ['pAlta', 'Prob. real de contratar: «alta probabilidad»', 0, 1, 0.05, 0.85, 'Peso de esa respuesta'],
        ['pMedia', 'Prob. real de contratar: «según crecimiento / proyectos»', 0, 1, 0.05, 0.5, ''],
        ['pBaja', 'Prob. real de contratar: «no prevista»', 0, 1, 0.05, 0.1, ''],
        ['variacionEscenarioPct', 'Variación de escenarios (± %)', 0, 60, 5, 25, 'Conservador −, Optimista +'],
        ['deltaCrecimientoPp', 'Diferencia de crecimiento entre escenarios (pp)', 0, 10, 1, 3, ''],
        ['egresadosActivos', 'Titulados/egresados alcanzables', 50, 3000, 50, 500, ''],
        ['conversionPosgrado', 'Conversión de interesados a matriculados', 0.1, 1, 0.05, 0.7, ''],
        ['nuevosTituladosAnio', 'Nuevos titulados por año', 0, 300, 5, 40, ''],
        ['anios', 'Años a proyectar', 1, 10, 1, 5, '']
    ];
    let graficos = [], temporizador = null;

    function sliders() {
        $('sliders').innerHTML = SUP.map(([k, et, mn, mx, st, df, ay]) => `
            <div class="col-md-4"><label class="form-label small fw-semibold mb-0" for="s-${k}">${et}: <span id="v-${k}">${df}</span></label>
            <input type="range" class="form-range" id="s-${k}" min="${mn}" max="${mx}" step="${st}" value="${df}">
            ${ay ? `<div class="form-text mt-0">${ay}</div>` : ''}</div>`).join('');
        SUP.forEach(([k]) => $('s-' + k).addEventListener('input', () => { $('v-' + k).textContent = $('s-' + k).value; programar(); }));
    }

    const programar = () => { clearTimeout(temporizador); temporizador = setTimeout(calcular, 250); };

    async function calcular() {
        const qs = new URLSearchParams();
        SUP.forEach(([k]) => qs.set(k, $('s-' + k).value));
        const r = await fetch('/api/simulacion?' + qs);
        if (!r.ok) { $('estado').textContent = 'Error ' + r.status; $('estado').className = 'text-danger'; return; }
        pintar(await r.json());
    }

    function linea(id, etiquetas, series, titulo) {
        return new Chart($(id), {type: 'line',
            data: {labels: etiquetas, datasets: series.map(s => ({label: s.escenario, data: s.valores, borderColor: COL[s.escenario], backgroundColor: COL[s.escenario], tension: .25}))},
            options: {responsive: true, plugins: {legend: {position: 'bottom'}}, scales: {y: {beginAtZero: true, title: {display: true, text: titulo}}, x: {title: {display: true, text: 'Año'}}}}});
    }

    function tablaSeries(anios, series, pref) {
        return `<table class="table table-sm table-bordered table-num text-end mb-0"><thead><tr><th class="text-start">Escenario</th>${anios.map(a => `<th>${pref}${a}</th>`).join('')}</tr></thead><tbody>
            ${series.map(s => `<tr><th class="text-start" style="color:${COL[s.escenario]}">${esc(s.escenario)}</th>${s.valores.map(v => `<td>${f1(v)}</td>`).join('')}</tr>`).join('')}</tbody></table>`;
    }

    function pintar(d) {
        graficos.forEach(g => g.destroy()); graficos = [];
        $('estado').classList.add('d-none');
        $('resultado').classList.remove('d-none');
        $('notas').innerHTML = d.notas.map(n => `<div class="alert alert-info py-2 small mb-2"><i class="bi bi-info-circle"></i> ${esc(n)}</div>`).join('');

        const dm = d.demanda;
        $('t-demanda').innerHTML = `<div class="row g-3"><div class="col-lg-5"><div class="card shadow-sm h-100"><div class="card-header">Distribución real (n = ${dm.nEmpleadores} empleadores)</div><div class="card-body p-2">
            <table class="table table-sm mb-2"><thead><tr><th>Posibilidad de contratar</th><th class="text-end">n</th><th class="text-end">%</th></tr></thead><tbody>
            ${dm.categorias.map(c => `<tr><td>${esc(c.etiqueta)}</td><td class="text-end">${c.n}</td><td class="text-end">${f1(c.pct)}%</td></tr>`).join('')}</tbody></table>
            ${dm.sinClasificar ? `<div class="small text-warning">${dm.sinClasificar} respuesta(s) con texto no reconocido no entran al modelo.</div>` : ''}
            </div></div></div>
            <div class="col-lg-7"><div class="card shadow-sm h-100"><div class="card-header">Ingenieros requeridos (años 1 a ${d.params.anios})</div><div class="card-body"><canvas id="cv-dem"></canvas></div></div></div>
            <div class="col-12">${tablaSeries(dm.anios, dm.series, 'Año ')}</div></div>`;
        graficos.push(linea('cv-dem', dm.anios.map(a => 'Año ' + a), dm.series, 'Ingenieros requeridos'));

        const pg = d.posgrado;
        const esc3 = ['Conservador', 'Base', 'Optimista'];
        $('t-posgrado').innerHTML = `<div class="row g-3 mb-3">
            <div class="col-6 col-md-3"><div class="kpi"><div class="kpi-n">${f1(pg.pctInteres)}%</div>interesados en posgrado (n=${pg.nConRespuesta})</div></div>
            <div class="col-6 col-md-3"><div class="kpi"><div class="kpi-n">${f1(pg.totalCohorte.Base)}</div>cohorte potencial total (Base)</div></div>
            <div class="col-6 col-md-3"><div class="kpi"><div class="kpi-n">${f1(pg.totalCohorteFcyt.Base)}</div>de ellos, preferirían UMSS/FCyT (Base)</div></div></div>
            <div class="row g-3"><div class="col-lg-7"><div class="card shadow-sm"><div class="card-header">Cohorte potencial por área</div><div class="card-body p-2"><div class="tabla-scroll">
            <table class="table table-sm table-striped table-num text-end mb-0"><thead><tr><th class="text-start">Área</th><th>n</th><th>% interesados</th><th>% prefiere UMSS/FCyT</th>${esc3.map(e => `<th>${e}</th>`).join('')}<th>FCyT (Base)</th></tr></thead><tbody>
            ${pg.areas.map(a => `<tr><td class="text-start">${esc(a.area)}</td><td>${a.n}</td><td>${f1(a.pctDeInteresados)}%</td><td>${f1(a.pctUmss)}%</td>${esc3.map(e => `<td>${f1(a.cohorte[e])}</td>`).join('')}<td>${f1(a.cohorteFcyt.Base)}</td></tr>`).join('')}</tbody></table></div></div></div></div>
            <div class="col-lg-5"><div class="card shadow-sm"><div class="card-header">Cohorte por área y escenario</div><div class="card-body"><canvas id="cv-pg"></canvas></div></div></div>
            <div class="col-md-6"><div class="card shadow-sm"><div class="card-header">Institución preferida (real)</div><div class="card-body p-2">${listaCat(pg.instituciones)}</div></div></div>
            <div class="col-md-6"><div class="card shadow-sm"><div class="card-header">Financiamiento (real)</div><div class="card-body p-2">${listaCat(pg.financiamiento)}</div></div></div></div>`;
        graficos.push(new Chart($('cv-pg'), {type: 'bar', data: {labels: pg.areas.map(a => a.area),
            datasets: esc3.map(e => ({label: e, data: pg.areas.map(a => a.cohorte[e]), backgroundColor: COL[e]}))},
            options: {responsive: true, plugins: {legend: {position: 'bottom'}}, scales: {y: {beginAtZero: true, title: {display: true, text: 'Personas'}}}}}));

        const rd = d.red;
        $('t-red').innerHTML = `<div class="row g-3 mb-3"><div class="col-6 col-md-3"><div class="kpi"><div class="kpi-n">${f1(rd.pctAcepta)}%</div>aceptan la red (${rd.nAcepta} de ${rd.nParticipantes})</div></div></div>
            <div class="row g-3"><div class="col-lg-7"><div class="card shadow-sm"><div class="card-header">Miembros proyectados de la red</div><div class="card-body"><canvas id="cv-red"></canvas></div></div></div>
            <div class="col-lg-5">${tablaSeries(rd.anios, rd.series, 'Año ')}<div class="small text-muted mt-2">Solo se usa el porcentaje agregado de aceptación; no se consulta ni se muestra ningún dato de contacto.</div></div></div>`;
        graficos.push(linea('cv-red', rd.anios.map(a => 'Año ' + a), rd.series, 'Miembros'));

        $('t-arcusur').innerHTML = `<div class="card shadow-sm"><div class="card-header">Matriz de articulación: indicadores reales → ejes ARCUSUR</div><div class="card-body p-2"><div class="tabla-scroll" style="max-height:none">
            <table class="table table-sm table-bordered align-middle mb-0"><thead><tr><th>Indicador (BD)</th><th class="text-end">Valor</th><th class="text-end">n</th><th>Autoevaluación</th><th>Plan de Desarrollo Estratégico</th><th>Red de Egresados</th></tr></thead><tbody>
            ${d.arcusur.map(f => `<tr><td>${esc(f.indicador)}</td><td class="text-end fw-semibold">${f.valor === null ? '—' : f1(f.valor) + ' ' + esc(f.unidad)}</td><td class="text-end">${f.n}</td><td class="small">${esc(f.autoevaluacion)}</td><td class="small">${esc(f.plan)}</td><td class="small">${esc(f.red)}</td></tr>`).join('')}</tbody></table></div>
            <div class="small text-muted mt-2">Los textos de los tres ejes son una propuesta de articulación; revíselos con el comité de autoevaluación.</div></div></div>`;
    }

    const listaCat = l => l.length ? `<table class="table table-sm mb-0"><tbody>${l.map(c => `<tr><td>${esc(c.etiqueta)}</td><td class="text-end">${c.n}</td><td class="text-end">${f1(c.pct)}%</td></tr>`).join('')}</tbody></table>` : '<span class="text-muted small">Sin datos</span>';

    $('btn-reset').addEventListener('click', () => { SUP.forEach(([k, , , , , df]) => { $('s-' + k).value = df; $('v-' + k).textContent = df; }); calcular(); });
    sliders();
    calcular();
})();
