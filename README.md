# encuestas-umss — Encuestas de Titulados y Empleadores · Ing. en Sistemas UMSS (ARCUSUR)

Aplicación única (Spring Boot 3.3.5, Java 17/21) conectada a Supabase (PostgreSQL). Une el formulario web público, la carga de Excel histórico, la administración de datos, el análisis estadístico, la simulación a futuro y los reportes.

## Ejecutar
```bash
cp .env.example .env        # y edite SUPABASE_PASSWORD y ADMIN_PASSWORD
mvn spring-boot:run
```
Variables (en `.env` o del sistema; `.env` está en `.gitignore`):

| Variable | Obligatoria | Descripción |
|---|---|---|
| `SUPABASE_PASSWORD` | sí | contraseña de la base de datos |
| `ADMIN_PASSWORD` | sí en producción | clave del administrador. Si falta se genera una temporal y se imprime en el log |
| `ADMIN_USER` | no | usuario admin (por defecto `admin`) |
| `SUPABASE_PROJECT_ID`, `SUPABASE_DB_HOST`, `SUPABASE_DB_PORT` | no | por defecto `qbvzifkxgygfuownsjjd`, host del pooler y puerto 6543 (copie el host exacto de Supabase → Connect) |

La conexión usa el Transaction Pooler con `prepareThreshold=0` (pgBouncer no admite prepared statements).

## ANTES de ejecutar: migración SQL (obligatoria)
Compare `db/schema.sql` (esquema base, idéntico a `docs/01_esquema_supabase.sql` del proyecto B: mismas columnas) con `db/02_migracion_app.sql`. **Falta en Supabase** lo que el formulario web necesita y el esquema base no tiene:

- Columna `datos_contacto_privados.empresa_repetida` (el formulario la actualiza en cada envío: **sin ella el envío falla**).
- 5 columnas `*_otro` en `respuestas_titulados` y 6 en `respuestas_empleadores` («Otro (especifique)»; se usan solo si la persona escribe un «Otro»).
- Índices únicos `uk_resp_titulados_participante` / `uk_resp_empleadores_participante` (un registro por participante) e índice sobre `lower(correo)`.

Ejecute `db/02_migracion_app.sql` una vez en Supabase → SQL Editor (es idempotente).

## Rutas
**Públicas (sin login):** `/`, `/inicio`, `/filtro`, `/encuesta/{titulados|empleadores}`, `/gracias`, `/sin-perfil`, `/admin/login`, `/css/**`, `/js/**`, `/img/**`.

**Protegidas (login de administrador):** `/admin` (panel y exportaciones de contacto), `/carga`, `/datos`, `/analisis-univariado`, `/analisis-cruces`, `/simulacion`, `/reportes`, `/api/**`. Todo lo que no esté en la lista pública requiere login.

| Módulo | Qué hace |
|---|---|
| `/carga` | importa los Excel históricos (`origen_dato = EXCEL_HISTORICO`) con bitácora de limpieza |
| `/datos` | CRUD, filtro por origen, limpieza rápida |
| `/analisis-univariado` | frecuencias, estadísticos, gráficos e interpretación |
| `/analisis-cruces` | 30 cruces bivariados + 10 multivariados (3 y 4 variables) con Chi², t/Mann-Whitney, ANOVA/Kruskal-Wallis, Pearson/Spearman |
| `/simulacion` | proyección de demanda de contratación, cohorte de posgrado FCyT, red de egresados y matriz ARCUSUR, con 3 escenarios y deslizadores |
| `/reportes` | informe `.xlsx` con gráficos nativos y CSV de datos limpios |

## Privacidad y `origen_dato`
- El formulario guarda las respuestas con `origen_dato = 'FORMULARIO_WEB'`; la importación de Excel, con `'EXCEL_HISTORICO'`.
- Cada participante recibe un UUID. Correo, WhatsApp, LinkedIn y empresa van solo a `datos_contacto_privados`; las tablas de respuestas no los contienen.
- Los reportes, la simulación y el CSV no incluyen datos personales ni `id_participante`. Los únicos datos de contacto exportables están en `/admin/export?tabla=contacto` (protegido).

## Seguridad
- CSRF activo. Las llamadas `fetch` de `/datos` envían el token; el formulario de `/carga` lo lleva en la URL (porque es multipart).
- CSP estricta (solo `self`) en las páginas públicas; en las de administración se permite además `cdn.jsdelivr.net` (Bootstrap y Chart.js).
- La clave por defecto del proyecto B ya no está en el código: se toma de `ADMIN_PASSWORD`.

## Estructura del código
- `bo.umss.encuestas` — módulos de administración y análisis (`catalog`, `model`, `repository`, `service`, `web`).
- `bo.umss.encuestas.publico` — formulario web del proyecto B (`survey`, `service`, `web`), sin cambios de lógica. No hay choques de nombres (`Catalog` ≠ `Catalogo`).
- `bo.umss.encuestas.config.SecurityConfig` — rutas públicas/protegidas.
- Plantillas públicas: `inicio`, `filtro`, `encuesta`, `gracias`, `sin-perfil`, `admin/login` usan `fragments-publico.html` y `publico.css/js`. Las de administración usan `fragments.html` (con logos reales `umss.png` y `fcyt.png`).

## Dos cosas que debe decidir (datos)
1. **Escalas Likert distintas.** El formulario web guarda escalas de **1 a 5** (y «No sabe» = vacío), mientras que el Excel histórico usa 1–4 / 1–3 y «No sabe» = 0. Los datos no se convirtieron (no hay conversión sin pérdida). En el análisis univariado los códigos fuera de la escala histórica aparecen como «Nivel N (escala del formulario web)», y en `/simulacion` y en el reporte los índices se normalizan a 0–100 por origen. Conviene decidir una escala común antes del informe final.
2. **«Satisfacción general», «competencias SW/BD/IA», «trabajo en equipo», etc.** no son ítems exactos de la encuesta de empleadores; los atajos usan el ítem más cercano y lo indican con una marca ≈.

## Verificación realizada y límites
- Las pruebas estadísticas y el modelo de simulación se compilaron aparte y se contrastaron con scipy / cálculo manual.
- **No se pudo compilar el proyecto completo con Maven** en el entorno de desarrollo (Maven Central bloqueado). Ejecute `mvn clean compile` primero. El código nuevo que más conviene probar es `ReporteService`/`XlsxCharts` (gráficos Apache POI XDDF). El `pom.xml` usa `poi-ooxml-full` (en lugar de `poi-ooxml-lite`), necesario para los gráficos nativos.
- Las proyecciones de `/simulacion` combinan proporciones reales con supuestos editables; no son pronósticos estadísticos.

## Módulo `/validacion` (Auditoría ARCUSUR)
- Vista `/validacion` (menú «Validación ARCUSUR», solo admin) con 6 secciones: confiabilidad (α de Cronbach), integridad/saltos lógicos, normalidad, supuestos de χ² de los 40 cruces, validación de la simulación y certificación (SHA-256).
- API: `GET /api/validacion?excluirNoSabe=true|false&origen=TODOS|EXCEL_HISTORICO|FORMULARIO_WEB`.
- Excel: hoja `Validacion_ARCUSUR` en `/reportes/xlsx` (casilla «Auditoría y validación estadística»).
- `FormValidator`: los textos libres que solo tengan símbolos se rechazan (hallazgo CP-07).
