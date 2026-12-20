(() => {
    const $ = id => document.getElementById(id);
    const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));
    const f = (v, d = 2) => v == null ? '—' : Number(v).toLocaleString('es-BO', {minimumFractionDigits: d, maximumFractionDigits: d});
    const i0 = v => v == null ? '—' : Number(v).toLocaleString('es-BO');
    const estado = (txt) => {
        const t = String(txt || '');
        const cls = /^(OK|CUMPLE)/.test(t) ? 'ok' : /^(INCONSISTENCIA|REVISAR|ERROR)/.test(t) ? 'bad' : 'warn';
        return `<span class="v-badge ${cls}">${esc(t)}</span>`;
    };
    const tabla = (cab, filas, cls = []) => `<div class="v-tabla-scroll"><table class="v-tabla"><thead><tr>${cab.map((c, i) => `<th class="${cls[i] || ''}">${c}</th>`).join('')}</tr></thead><tbody>${
        filas.map(r => `<tr>${r.map((c, i) => `<td class="${cls[i] || ''}">${c}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;
    const tarjeta = (n, e) => `<div class="v-tarjeta"><div class="num">${n}</div><div class="et">${esc(e)}</div></div>`;

    let ns = true, origen = 'TODOS', datos = null, filtro = 'TODOS';

    async function cargar() {
        $('cargando').classList.remove('d-none');
        $('error').classList.add('d-none');
        try {
            const r = await fetch(`/api/validacion?excluirNoSabe=${ns}&origen=${origen}`);
            if (!r.ok) throw new Error('HTTP ' + r.status);
            datos = await r.json();
            pintar();
        } catch (e) {
            $('error').textContent = 'No se pudo calcular la auditoría: ' + e.message;
            $('error').classList.remove('d-none');
        } finally {
            $('cargando').classList.add('d-none');
        }
    }

    function pintar() {
        c1(datos.confiabilidad); c2(datos.integridad); c3(datos.normalidad); c4(datos.cruces); c5(datos.simulacion); c6(datos.certificacion);
        mostrar(document.querySelector('#tabs a.activa').dataset.sec);
    }

    function mostrar(id) {
        document.querySelectorAll('.v-sec').forEach(s => s.classList.toggle('d-none', s.id !== id));
        document.querySelectorAll('#tabs a').forEach(a => a.classList.toggle('activa', a.dataset.sec === id));
    }

    // ---- 1. Confiabilidad
    function c1(c) {
        const g = c.global;
        const sub = c.subdimensiones.concat([]);
        let h = `<div class="v-tarjetas">${tarjeta(f(g.alfa, 3), 'α de Cronbach global (k = ' + g.k + ')')}${tarjeta(i0(g.n), 'n válido (casos completos)')}${tarjeta(i0(c.nRegistros), 'Registros de empleadores')}${tarjeta(esc(g.interpretacion), 'Interpretación')}</div>`;
        h += `<p class="v-nota"><strong>Σsᵢ² = ${f(g.sumaVarianzas, 4)}</strong> · <strong>s²<sub>T</sub> = ${f(g.varianzaTotal, 4)}</strong> · α = k/(k−1)·(1 − Σsᵢ²/s²<sub>T</sub>)</p>`;
        h += `<h3>Alfa por subdimensión</h3>` + tabla(['Subdimensión', 'Ítems', 'k', 'n válido', 'Σsᵢ²', 's²_T', 'α', 'Interpretación'],
            [g, ...sub].map(a => [esc(a.nombre), esc(a.items), a.k, i0(a.n), f(a.sumaVarianzas, 4), f(a.varianzaTotal, 4), `<strong>${f(a.alfa, 3)}</strong>`, esc(a.interpretacion)]),
            ['', '', 'n', 'n', 'n', 'n', 'n', '']);
        h += `<p class="v-nota">Criterio: Excelente ≥ 0.90 · Buena 0.80–0.89 · Aceptable 0.70–0.79 · Cuestionable 0.60–0.69 · Deficiente &lt; 0.60.</p>`;
        h += `<h3>Índice de calidad de respuesta</h3><p class="small">${estado(c.itemsNoSabeAlto === 0 ? 'OK' : 'ADVERTENCIA')} ${esc(c.alertaCalidad)} <span class="v-muted">(${c.itemsNoSabeAlto} de 18 ítems = ${f(c.pctItemsNoSabeAlto, 1)} %)</span></p>`;
        h += `<h3>Matriz por ítem (${c.excluirNoSabe ? '«No sabe» excluido' : '«No sabe» incluido como 0'})</h3>` + tabla(
            ['#', 'Indicador', 'Sub.', 'n válido', '«No sabe» n', '«No sabe» %', 'Media', 'D. est.', 'Varianza sᵢ²', 'r ítem-total', 'α sin ítem', 'Diagnóstico'],
            c.items.map(i => [i.num, esc(i.indicador), i.subdimension, i0(i.nValido), i0(i.nNoSabe), f(i.pctNoSabe, 1), f(i.media, 3), f(i.desviacion, 3), f(i.varianza, 4), f(i.ritCorregida, 3), f(i.alfaSinItem, 3), estado(i.diagnostico)]),
            ['n', '', '', 'n', 'n', 'n', 'n', 'n', 'n', 'n', 'n', '']);
        h += c.notas.map(n => `<p class="v-nota">• ${esc(n)}</p>`).join('');
        $('c1').innerHTML = h;
    }

    // ---- 2. Integridad
    function c2(g) {
        let h = `<div class="v-tarjetas">${g.resumenTitulados.map(i => tarjeta(i0(i.valor), i.nombre + ' (' + f(i.pct, 1) + ' %)')).join('')}</div>`;
        h += `<h3>Saltos lógicos — Titulados (N = ${i0(g.nTitulados)})</h3>` + tabla(
            ['Bloque', 'Variable', 'Subgrupo esperado', 'n esperado', 'n_ef', 'Excluidos (N − n_ef)', '% cobertura', 'Estado'],
            g.filas.map(r => [esc(r.bloque), `<span class="v-mono">${esc(r.variable)}</span>`, esc(r.subgrupo), i0(r.esperado), i0(r.nEfectivo), i0(r.excluidos), f(r.coberturaTotal, 1), estado(r.estado)]),
            ['', '', '', 'n', 'n', 'n', 'n', '']);
        const e = g.empresas;
        h += `<h3>Empresas y desacople por UUID — Empleadores (N = ${i0(g.nEmpleadores)})</h3>` + tabla(['Indicador', 'Valor'], [
            ['Registros con nombre de empresa', i0(e.registrosConNombre)], ['Empresas únicas normalizadas', i0(e.empresasUnicas)],
            ['Coincidencias legítimas (misma empresa, distinto informante)', i0(e.coincidenciasLegitimas)], ['Empresas con más de un informante', i0(e.empresasConVariosInformantes)],
            ['Máximo de informantes por empresa', i0(e.maxInformantesPorEmpresa)], ['Contactos privados totales (Titulado / Empleador / Ambos)', `${i0(e.totalContactos)} (${e.contactosTitulado} / ${e.contactosEmpleador} / ${e.contactosAmbos})`],
            ['Respuestas de titulados sin contacto (huérfanas)', i0(e.titsuSinContacto)], ['Respuestas de empleadores sin contacto (huérfanas)', i0(e.empleadoresSinContacto)],
            ['Contactos sin respuesta asociada', i0(e.contactosSinRespuesta)], ['Registros con valores fuera de rango', i0(e.valoresFueraDeRango)],
            ['Desempleo mayor que la vida profesional', i0(e.desempleoMayorQueVida)], ['Columnas personales en tablas de respuestas', i0(e.columnasPersonalesEnRespuestas)],
            ['Desacople por UUID (id_participante)', estado(e.desacopladoOk ? 'OK — desacoplado' : 'REVISAR')]], ['', 'n']);
        h += `<p class="v-nota">${esc(e.mensaje)} No se muestran correos, teléfonos ni nombres de empresa.</p>`;
        $('c2').innerHTML = h;
    }

    // ---- 3. Normalidad (SVG en grises)
    function histograma(n) {
        const H = n.histograma || []; if (!H.length) return '';
        const W = 360, A = 190, m = {l: 34, b: 38, t: 12, r: 8}, max = Math.max(...H.map(h => h.fi), 1), bw = (W - m.l - m.r) / H.length;
        let s = `<svg viewBox="0 0 ${W} ${A}" width="${W}" role="img" aria-label="Histograma de ${esc(n.variable)}"><line x1="${m.l}" y1="${A - m.b}" x2="${W - m.r}" y2="${A - m.b}" stroke="#111827"/><line x1="${m.l}" y1="${m.t}" x2="${m.l}" y2="${A - m.b}" stroke="#111827"/>`;
        H.forEach((h, i) => {
            const bh = (A - m.b - m.t) * h.fi / max, x = m.l + i * bw;
            s += `<rect x="${x + 1}" y="${A - m.b - bh}" width="${bw - 2}" height="${bh}" fill="#9ca3af" stroke="#111827" stroke-width=".6"/><text x="${x + bw / 2}" y="${A - m.b - bh - 2}" font-size="8" text-anchor="middle" fill="#111827">${h.fi}</text>`;
            if (H.length <= 12 || i % 2 === 0) s += `<text x="${x + bw / 2}" y="${A - m.b + 11}" font-size="7" text-anchor="middle" fill="#111827">${esc(f(h.marca, 1))}</text>`;
        });
        return s + `<text x="${W / 2}" y="${A - 4}" font-size="8" text-anchor="middle" fill="#4b5563">Frecuencia por intervalo (marca de clase)</text></svg>`;
    }
    function boxplot(n) {
        const b = n.boxplot; if (!b) return '';
        const W = 360, A = 110, m = 24, lo = Math.min(b.minimo, ...(b.atipicos || [])), hi = Math.max(b.maximo, ...(b.atipicos || [])), rg = (hi - lo) || 1;
        const x = v => m + (W - 2 * m) * (v - lo) / rg, y = 50;
        let s = `<svg viewBox="0 0 ${W} ${A}" width="${W}" role="img" aria-label="Diagrama de caja de ${esc(n.variable)}"><line x1="${x(b.minimo)}" y1="${y}" x2="${x(b.q1)}" y2="${y}" stroke="#111827"/><line x1="${x(b.q3)}" y1="${y}" x2="${x(b.maximo)}" y2="${y}" stroke="#111827"/>
            <rect x="${x(b.q1)}" y="${y - 16}" width="${Math.max(1, x(b.q3) - x(b.q1))}" height="32" fill="#e5e7eb" stroke="#111827"/><line x1="${x(b.mediana)}" y1="${y - 16}" x2="${x(b.mediana)}" y2="${y + 16}" stroke="#111827" stroke-width="2.4"/>
            <line x1="${x(b.minimo)}" y1="${y - 8}" x2="${x(b.minimo)}" y2="${y + 8}" stroke="#111827"/><line x1="${x(b.maximo)}" y1="${y - 8}" x2="${x(b.maximo)}" y2="${y + 8}" stroke="#111827"/>`;
        (b.atipicos || []).slice(0, 60).forEach(a => { s += `<circle cx="${x(a)}" cy="${y}" r="3" fill="#fff" stroke="#111827"/>`; });
        [lo, b.q1, b.mediana, b.q3, hi].forEach((v, i) => { s += `<text x="${x(v)}" y="${i % 2 ? 90 : 80}" font-size="8" text-anchor="middle" fill="#111827">${esc(f(v, 1))}</text>`; });
        return s + `<text x="${W / 2}" y="106" font-size="8" text-anchor="middle" fill="#4b5563">Caja: Q1–Q3 · barra gruesa: mediana · círculos: atípicos (1.5·RIC)</text></svg>`;
    }
    function c3(lista) {
        $('c3').innerHTML = lista.map(n => `<h3>${esc(n.variable)} <span class="v-mono">${esc(n.columna)}</span></h3>` + tabla(
            ['n', 'Mín.', 'Máx.', 'Rango', 'Media', 'Mediana', 'Moda', 'D. est.', 'CV %', 'Q1', 'Q3', 'RIC', 'Lím. inf.', 'Lím. sup.', 'Atípicos', 'Asimetría', 'Curtosis exc.'],
            [[i0(n.n), f(n.minimo), f(n.maximo), f(n.rango), f(n.media), f(n.mediana), esc((n.moda || []).slice(0, 3).map(v => f(v)).join('; ') || '—'), f(n.desviacion), f(n.cv, 1), f(n.q1), f(n.q3), f(n.iqr),
                f(n.limiteInferior), f(n.limiteSuperior), `${n.nOutliers} (${f(n.pctOutliers, 1)} %)`, f(n.asimetria, 3), f(n.curtosisExceso, 3)]], Array(17).fill('n'))
            + `<p class="small">${estado(Math.abs(n.asimetria ?? 0) > 1 ? 'ADVERTENCIA' : 'OK')} <strong>${esc(n.recomendacion)}</strong> <span class="v-muted">(|asimetría| &gt; 1.0 ⇒ mediana y pruebas no paramétricas${n.jarqueBera != null ? '; Jarque–Bera = ' + f(n.jarqueBera, 2) + ', p = ' + f(n.pJarqueBera, 4) : ''})</span></p>`
            + `<div class="v-graf">${histograma(n)}${boxplot(n)}</div>`).join('');
    }

    // ---- 4. Cruces
    function c4(a) {
        $('c4-res').innerHTML = `<div class="v-tarjetas">${tarjeta(a.total, 'Total de cruces')}${tarjeta(a.cumplen, 'Cumplen χ²')}${tarjeta(a.advertencia, 'Con advertencia (celdas < 5)')}${tarjeta(a.noCalculables, 'No calculables')}${tarjeta(a.noAplica, 'No aplica χ² (variable numérica)')}</div>`;
        const filas = a.filas.filter(r => filtro === 'TODOS' || r.estado === filtro);
        $('c4').innerHTML = tabla(['#', 'Cruce', 'Tabla r×c', 'gl', 'n efectivo', '% celdas esp. < 5', 'χ²', 'p', 'V de Cramér', 'Dictamen', 'Recomendación'],
            filas.map(r => [r.num, esc(r.titulo), esc(r.tabla), r.gl ?? '—', i0(r.nEfectivo), f(r.pctCeldasBajas, 1), f(r.chi2, 3), r.p == null ? '—' : (r.p < 0.0001 ? '&lt; 0,0001' : f(r.p, 4)), f(r.cramerV, 3), estado(r.dictamen), esc(r.recomendacion)]),
            ['n', '', '', 'n', 'n', 'n', 'n', 'n', 'n', '', '']);
        $('c4').innerHTML += `<p class="v-nota">Cumple: ≥ 80 % de celdas con frecuencia esperada ≥ 5 y ninguna &lt; 1. Con advertencia, el p-valor del χ² es solo indicativo: reagrupar categorías, usar Fisher exacto o simulación de Monte Carlo.</p>`;
    }

    // ---- 5. Simulación
    function c5(s) {
        let h = `<p class="small">${estado(s.coherenciaGlobal)}</p><h3>Parámetros empíricos de partida: simulación vs. base de datos</h3>` + tabla(['Parámetro', 'En la simulación', 'En la base de datos', 'Estado'],
            s.verificacion.map(v => [esc(v.parametro), esc(v.enSimulacion), esc(v.enBaseDatos), estado(v.estado)]), ['', 'n', 'n', '']);
        h += `<h3>Coherencia Conservador ≤ Base ≤ Optimista</h3>` + tabla(['Serie', 'Detalle', 'Estado'], s.coherencia.map(c => [esc(c.serie), esc(c.detalle), estado(c.estado)]));
        h += `<h3>Sensibilidad (±10 % y ±20 % sobre el parámetro, resto constante)</h3>` + tabla(['Parámetro', 'Métrica', 'Variación', 'Valor', 'Conservador', 'Base', 'Optimista', 'Δ% Base', 'Orden'],
            s.sensibilidad.map(r => [esc(r.parametro), esc(r.metrica), (r.variacionPct > 0 ? '+' : '') + r.variacionPct + ' %', f(r.valorParametro, 3), f(r.conservador, 1), `<strong>${f(r.base, 1)}</strong>`, f(r.optimista, 1), f(r.deltaBasePct, 1) + ' %',
                estado(r.conservador <= r.base + 1e-9 && r.base <= r.optimista + 1e-9 ? 'OK' : 'REVISAR')]), ['', '', 'n', 'n', 'n', 'n', 'n', 'n', '']);
        $('c5').innerHTML = h;
    }

    // ---- 6. Certificación
    function c6(c) {
        $('c6').innerHTML = tabla(['Elemento', 'Valor'], [
            ['Fecha y hora de generación', `${esc(c.generado)} <span class="v-muted">(${esc(c.zona)})</span>`], ['Versión de datos · titulados', i0(c.totalTitulados)], ['Versión de datos · empleadores', i0(c.totalEmpleadores)],
            ['Empresas únicas', i0(c.empresasUnicas)], ['SHA-256 titulados', `<span class="v-mono">${esc(c.huellaTitulados)}</span>`], ['SHA-256 empleadores', `<span class="v-mono">${esc(c.huellaEmpleadores)}</span>`],
            ['SHA-256 global', `<span class="v-mono"><strong>${esc(c.huellaGlobal)}</strong></span>`]], ['', '']) +
            `<p class="v-nota">${esc(c.mensaje)}</p><p class="no-print"><a class="btn btn-sm btn-outline-dark" href="${esc(c.enlaceExcel)}">Descargar Excel de /reportes (incluye la hoja Validacion_ARCUSUR)</a></p>`;
    }

    // ---- eventos
    document.querySelectorAll('#tabs a').forEach(a => a.addEventListener('click', ev => { ev.preventDefault(); mostrar(a.dataset.sec); }));
    document.querySelectorAll('[data-ns]').forEach(b => b.addEventListener('click', () => {
        ns = b.dataset.ns === 'true';
        document.querySelectorAll('[data-ns]').forEach(x => x.classList.toggle('active', x === b));
        cargar();
    }));
    $('origen').addEventListener('change', e => { origen = e.target.value; cargar(); });
    $('filtros4').addEventListener('click', ev => {
        const b = ev.target.closest('[data-f]'); if (!b) return;
        filtro = b.dataset.f;
        document.querySelectorAll('#filtros4 [data-f]').forEach(x => x.classList.toggle('active', x === b));
        if (datos) c4(datos.cruces);
    });
    $('btn-imprimir').addEventListener('click', () => {
        const prev = [...document.querySelectorAll('.v-sec')].map(s => s.classList.contains('d-none'));
        window.print();
    });
    cargar();
})();
