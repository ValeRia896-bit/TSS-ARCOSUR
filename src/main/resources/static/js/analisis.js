(() => {
    const $ = id => document.getElementById(id);
    const PALETA = ['#14539a', '#f2b705', '#2e8b57', '#d9534f', '#6f42c1', '#17a2b8', '#fd7e14', '#6c757d', '#20c997', '#e83e8c', '#795548', '#9aa5b1'];
    const TIPOS = {NUMERICA: 'Numérica', CATEGORICA: 'Categórica', BOOLEANA: 'Sí/No', LIKERT: 'Likert (ordinal)', MULTIPLE: 'Selección múltiple'};
    let variables = [];
    let graficos = [];

    const num = v => v === null || v === undefined ? '—' : (Number.isInteger(v) ? String(v) : Number(v).toFixed(2));
    const pct = v => v === null || v === undefined ? '—' : Number(v).toFixed(2) + '%';
    const norm = s => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
    const corto = (s, n = 32) => s.length > n ? s.slice(0, n - 1) + '…' : s;

    // ---------- filtros ----------
    async function cargarVariables() {
        const r = await fetch('/api/analisis/variables?encuesta=' + $('f-encuesta').value);
        variables = await r.json();
        $('f-buscar').value = '';
        pintarSelect();
    }

    function pintarSelect() {
        const q = norm($('f-buscar').value.trim());
        const previa = $('f-variable').value;
        const lista = variables.filter(v => !q || norm(v.etiqueta).includes(q) || v.columna.includes(q));
        $('f-variable').innerHTML = lista.map(v =>
            `<option value="${v.columna}">${v.etiqueta}  [${TIPOS[v.tipo]}]</option>`).join('');
        if (lista.some(v => v.columna === previa)) $('f-variable').value = previa;
    }

    async function analizar() {
        const variable = $('f-variable').value;
        if (!variable) return;
        $('estado').textContent = 'Calculando desde Supabase…';
        $('estado').classList.remove('d-none');
        const qs = new URLSearchParams({encuesta: $('f-encuesta').value, variable, origen: $('f-origen').value});
        const r = await fetch('/api/analisis?' + qs);
        if (!r.ok) {
            const e = await r.json().catch(() => ({}));
            $('estado').textContent = 'Error: ' + (e.mensaje || r.status);
            return;
        }
        mostrar(await r.json());
    }

    // ---------- render ----------
    function limpiarGraficos() { graficos.forEach(g => g.destroy()); graficos = []; }

    function mostrar(d) {
        limpiarGraficos();
        $('estado').classList.add('d-none');
        $('resultado').classList.remove('d-none');
        $('r-titulo').textContent = d.etiqueta;
        $('r-tipo').textContent = TIPOS[d.tipo];
        $('r-meta').textContent = `${d.encuesta} · origen: ${d.origen} · ${d.totalRegistros} registros · columna ${d.columna}`;
        const esNum = d.tipo === 'NUMERICA';
        $('sec-num').classList.toggle('d-none', !esNum);
        $('sec-cat').classList.toggle('d-none', esNum);
        if (esNum) pintarNumerica(d.numerico); else pintarCategorica(d.categorico, d.tipo);
        $('interpretacion').innerHTML = '';
        d.interpretacion.forEach(t => { const p = document.createElement('p'); p.textContent = t; $('interpretacion').appendChild(p); });
    }

    function pintarNumerica(s) {
        const filas = [
            ['Total válidos (n)', s.n], ['Nulos', s.nulos], ['Media (x̄)', num(s.media)], ['Mediana (Me)', num(s.mediana)],
            ['Moda (Mo)', s.moda.length ? s.moda.map(num).join(', ') + ` (f=${s.frecuenciaModa})` : 'sin moda'],
            ['Desviación estándar (s)', num(s.desviacion)], ['Varianza (s²)', num(s.varianza)],
            ['Mínimo', num(s.minimo)], ['Máximo', num(s.maximo)], ['Rango (R)', num(s.rango)],
            ['Coef. de variación (CV%)', s.cv == null ? '—' : pct(s.cv)],
            ['Cuartil 1 (Q₁)', num(s.q1)], ['Cuartil 2 (Q₂)', num(s.q2)], ['Cuartil 3 (Q₃)', num(s.q3)], ['IQR', num(s.iqr)],
            ['Percentil 90 (P₉₀)', num(s.p90)], ['Asimetría (Fisher)', num(s.asimetria)],
            ['Límites de Tukey', s.n ? `${num(s.limiteInferior)} ; ${num(s.limiteSuperior)}` : '—'],
            ['Valores atípicos', s.atipicos.length ? `${s.atipicos.length}: ${s.atipicos.slice(0, 8).map(num).join(', ')}${s.atipicos.length > 8 ? '…' : ''}` : '0']
        ];
        $('t-stats').innerHTML = '<tbody>' + filas.map(f => `<tr><td>${f[0]}</td><td>${f[1]}</td></tr>`).join('') + '</tbody>';
        if (!s.n) { $('t-intervalos').innerHTML = '<tr><td class="p-3 text-muted">Sin datos válidos</td></tr>'; return; }

        $('t-intervalos').className = 'table table-sm mb-0 table-num';
        $('t-intervalos').innerHTML = '<thead class="table-light"><tr><th>Intervalo</th><th>Marca</th><th>f<sub>i</sub></th><th>h<sub>i</sub>%</th><th>F<sub>i</sub></th><th>H<sub>i</sub>%</th></tr></thead><tbody>' +
            s.intervalos.map(i => `<tr><td>${i.etiqueta}</td><td>${num(i.marca)}</td><td>${i.fi}</td><td>${pct(i.hi)}</td><td>${i.acumulada}</td><td>${pct(i.hiAcumulada)}</td></tr>`).join('') +
            `</tbody><tfoot><tr class="table-light"><th colspan="2">Total (k = ${s.k}, amplitud = ${num(s.amplitud)})</th><th>${s.n}</th><th>100%</th><th></th><th></th></tr></tfoot>`;

        graficos.push(new Chart($('c-hist'), {
            type: 'bar',
            data: {labels: s.intervalos.map(i => i.etiqueta), datasets: [{label: 'Frecuencia', data: s.intervalos.map(i => i.fi), backgroundColor: '#14539a', borderColor: '#fff', borderWidth: 1, barPercentage: 1, categoryPercentage: 1}]},
            options: {plugins: {legend: {display: false}}, scales: {y: {beginAtZero: true, ticks: {precision: 0}, title: {display: true, text: 'Frecuencia'}}}}
        }));
        const etiquetasOjiva = [num(s.minimo), ...s.intervalos.map(i => num(i.superior))];
        graficos.push(new Chart($('c-ojiva'), {
            type: 'line',
            data: {labels: etiquetasOjiva, datasets: [{label: 'Acumulada %', data: [0, ...s.intervalos.map(i => i.hiAcumulada)], borderColor: '#2e8b57', backgroundColor: 'rgba(46,139,87,.15)', fill: true, tension: 0.15, pointRadius: 3}]},
            options: {plugins: {legend: {display: false}}, scales: {y: {min: 0, max: 100, title: {display: true, text: '% acumulado'}}, x: {title: {display: true, text: 'Límite superior del intervalo'}}}}
        }));
        graficos.push(boxplot($('c-box'), s));
    }

    // Boxplot dibujado con un plugin propio (no requiere librerías extra)
    const pluginBox = {
        id: 'boxplot',
        afterDatasetsDraw(chart, _a, opts) {
            const b = opts.box; if (!b) return;
            const {ctx, scales: {x}, chartArea: {top, bottom}} = chart;
            const yc = (top + bottom) / 2, h = (bottom - top) * 0.5;
            const linea = (x1, y1, x2, y2) => { ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke(); };
            ctx.save(); ctx.lineWidth = 2; ctx.strokeStyle = '#0b3a6e';
            linea(x.getPixelForValue(b.minimo), yc, x.getPixelForValue(b.q1), yc);
            linea(x.getPixelForValue(b.q3), yc, x.getPixelForValue(b.maximo), yc);
            linea(x.getPixelForValue(b.minimo), yc - h / 4, x.getPixelForValue(b.minimo), yc + h / 4);
            linea(x.getPixelForValue(b.maximo), yc - h / 4, x.getPixelForValue(b.maximo), yc + h / 4);
            const x1 = x.getPixelForValue(b.q1), x3 = x.getPixelForValue(b.q3);
            ctx.fillStyle = 'rgba(20,83,154,.25)'; ctx.fillRect(x1, yc - h / 2, Math.max(x3 - x1, 2), h);
            ctx.strokeRect(x1, yc - h / 2, Math.max(x3 - x1, 2), h);
            ctx.strokeStyle = '#d9534f'; ctx.lineWidth = 3;
            linea(x.getPixelForValue(b.mediana), yc - h / 2, x.getPixelForValue(b.mediana), yc + h / 2);
            ctx.fillStyle = '#f2b705'; ctx.strokeStyle = '#0b3a6e'; ctx.lineWidth = 1;
            (b.atipicos || []).forEach(a => { ctx.beginPath(); ctx.arc(x.getPixelForValue(a), yc, 5, 0, 7); ctx.fill(); ctx.stroke(); });
            ctx.restore();
        }
    };

    function boxplot(canvas, s) {
        const todos = [s.minimo, s.maximo, ...s.atipicos];
        const lo = Math.min(...todos), hi = Math.max(...todos), pad = (hi - lo) * 0.06 || 1;
        return new Chart(canvas, {
            type: 'scatter',
            data: {datasets: [{data: []}]},
            plugins: [pluginBox],
            options: {
                plugins: {legend: {display: false}, tooltip: {enabled: false},
                    boxplot: {box: s.boxplot},
                    subtitle: {display: true, text: `Mín ${num(s.boxplot.minimo)} · Q1 ${num(s.q1)} · Mediana ${num(s.q2)} · Q3 ${num(s.q3)} · Máx ${num(s.boxplot.maximo)}   (● = atípicos)`}},
                scales: {x: {min: lo - pad, max: hi + pad}, y: {display: false, min: 0, max: 1}}
            }
        });
    }

    function pintarCategorica(c, tipo) {
        const multiple = c.multiple;
        $('t-freq').className = 'table table-sm mb-0 table-num';
        $('t-freq').innerHTML = '<thead class="table-light"><tr><th>Categoría</th><th>f<sub>i</sub></th><th>h<sub>i</sub>%</th><th>F<sub>i</sub></th><th>H<sub>i</sub>%</th>' +
            (multiple ? '<th>% encuest.</th>' : '') + '</tr></thead><tbody>' +
            c.tabla.map(f => {
                const esModa = c.moda.includes(f.categoria);
                return `<tr class="${esModa ? 'table-warning' : ''}"><td>${f.categoria}${esModa ? ' <span class="badge text-bg-warning">moda</span>' : ''}</td><td>${f.fi}</td><td>${pct(f.hi)}</td><td>${f.acumulada}</td><td>${pct(f.hiAcumulada)}</td>` +
                    (multiple ? `<td>${pct(f.pctCasos)}</td>` : '') + '</tr>';
            }).join('') +
            `</tbody><tfoot><tr class="table-light"><th>Total (${multiple ? c.totalSelecciones + ' selecciones de ' + c.validos + ' encuestados' : 'n = ' + c.validos})</th><th>${c.totalSelecciones}</th><th>100%</th><th></th><th></th>${multiple ? '<th></th>' : ''}</tr>` +
            `<tr><td colspan="${multiple ? 6 : 5}" class="small text-muted">Nulos: ${c.nulos} · Moda: ${c.moda.join(', ') || '—'} (f=${c.frecuenciaModa}, ${pct(c.pctModa)})</td></tr></tfoot>`;

        const etiquetas = c.tabla.map(f => f.categoria);
        const valores = c.tabla.map(f => f.fi);
        $('h-barras').textContent = tipo === 'LIKERT' ? 'Gráfico de barras (orden de la escala)' : 'Gráfico de barras (ordenado por frecuencia)';
        graficos.push(new Chart($('c-barras'), {
            type: 'bar',
            data: {labels: etiquetas.map(e => corto(e, 24)), datasets: [{label: 'Frecuencia', data: valores, backgroundColor: etiquetas.map((_, i) => PALETA[i % PALETA.length])}]},
            options: {plugins: {legend: {display: false}, tooltip: {callbacks: {title: it => etiquetas[it[0].dataIndex]}}},
                scales: {y: {beginAtZero: true, ticks: {precision: 0}}, x: {ticks: {maxRotation: 60, minRotation: 0}}}}
        }));

        // Dona: máximo 10 categorías + "Otras"
        let dl = etiquetas, dv = valores;
        if (etiquetas.length > 10) {
            dl = [...etiquetas.slice(0, 10), 'Otras']; dv = [...valores.slice(0, 10), valores.slice(10).reduce((a, b) => a + b, 0)];
        }
        graficos.push(new Chart($('c-dona'), {
            type: 'doughnut',
            data: {labels: dl.map(e => corto(e, 40)), datasets: [{data: dv, backgroundColor: dl.map((_, i) => PALETA[i % PALETA.length])}]},
            options: {plugins: {legend: {position: 'right', labels: {boxWidth: 12}}}}
        }));

        // Ranking horizontal (útil con muchas categorías o selección múltiple)
        const verRank = multiple || etiquetas.length > 6;
        $('col-rank').classList.toggle('d-none', !verRank);
        if (verRank) {
            const top = c.tabla.slice(0, 15);
            graficos.push(new Chart($('c-rank'), {
                type: 'bar',
                data: {labels: top.map(f => corto(f.categoria, 45)), datasets: [{label: multiple ? '% de encuestados' : '% de respuestas', data: top.map(f => multiple ? f.pctCasos : f.hi), backgroundColor: '#14539a'}]},
                options: {indexAxis: 'y', plugins: {legend: {display: false}}, scales: {x: {beginAtZero: true, title: {display: true, text: multiple ? '% de encuestados' : '% de respuestas'}}}}
            }));
        }
    }

    // ---------- eventos ----------
    $('f-encuesta').addEventListener('change', async () => { await cargarVariables(); analizar(); });
    $('f-buscar').addEventListener('input', pintarSelect);
    $('f-variable').addEventListener('change', analizar);
    $('f-origen').addEventListener('change', analizar);
    $('btn-analizar').addEventListener('click', analizar);
    cargarVariables().then(analizar);
})();
