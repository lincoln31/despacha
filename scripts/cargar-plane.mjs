// Crea en Plane el proyecto Despacha a partir de plan.mjs. Se puede repetir: no duplica
// y no cambia el estado de las tareas que ya existen.
//   node scripts/cargar-plane.mjs --simular   (valida el plan sin conectarse)
//   node scripts/cargar-plane.mjs             (usa PLANE_API_KEY de .env)
import { existsSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { ciclos, modulos, tareas } from './plan.mjs';

const raiz = join(dirname(fileURLToPath(import.meta.url)), '..');
const adjuntos = [['DEFINICION.md', 'text/markdown'], ['ARQUITECTURA.pdf', 'application/pdf']];

// ---- validación del plan ----
const codigos = new Set(tareas.map((t) => t[0]));
const errores = [];
if (codigos.size !== tareas.length) errores.push('hay códigos repetidos');
for (const [c, , , , , dep] of tareas) for (const d of dep) if (!codigos.has(d)) errores.push(`${c} depende de ${d}, que no existe`);
const enCiclos = ciclos.flatMap((c) => c[3]);
for (const c of enCiclos) if (!codigos.has(c)) errores.push(`ciclo con tarea inexistente ${c}`);
if (new Set(enCiclos).size !== enCiclos.length) errores.push('una tarea está en dos ciclos');
for (const [c, , , , , , , hecha] of tareas)
  if (!hecha && !c.startsWith('T7') && !enCiclos.includes(c)) errores.push(`${c} no está en ningún ciclo`);
for (const [a] of adjuntos) if (!existsSync(join(raiz, 'docs', a))) errores.push(`falta docs/${a}`);
if (errores.length) { console.error(errores.join('\n')); process.exit(1); }
console.log(`Plan válido: ${modulos.length} módulos, ${tareas.length} tareas (${tareas.filter((t) => t[7]).length} hechas), ${ciclos.length} ciclos.`);
if (process.argv.includes('--simular')) process.exit(0);

// ---- conexión ----
if (existsSync(join(raiz, '.env'))) process.loadEnvFile(join(raiz, '.env'));
const URL_BASE = (process.env.PLANE_URL || 'http://localhost:8090').replace(/\/$/, '');
const WS = process.env.PLANE_WORKSPACE || 'kora';
const CLAVE = process.env.PLANE_API_KEY;
if (!CLAVE) { console.error('Falta PLANE_API_KEY en .env'); process.exit(1); }

async function api(metodo, ruta, cuerpo) {
  for (let n = 1; ; n++) {
    const r = await fetch(`${URL_BASE}/api/v1${ruta}`, {
      method: metodo,
      headers: { 'X-API-Key': CLAVE, 'Content-Type': 'application/json' },
      body: cuerpo && JSON.stringify(cuerpo),
    });
    if (r.status === 429 && n < 6) {
      await new Promise((ok) => setTimeout(ok, (Number(r.headers.get('retry-after')) || 10) * 1000));
      continue;
    }
    const texto = await r.text();
    if (!r.ok) throw new Error(`${metodo} ${ruta} -> ${r.status} ${texto.slice(0, 300)}`);
    return texto ? JSON.parse(texto) : null;
  }
}
async function todos(ruta) {
  const salida = [];
  for (let cursor = ''; ; ) {
    const d = await api('GET', `${ruta}?per_page=100${cursor && `&cursor=${encodeURIComponent(cursor)}`}`);
    salida.push(...(Array.isArray(d) ? d : d.results));
    if (!d.next_page_results) return salida;
    cursor = d.next_cursor;
  }
}
const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

const base = `/workspaces/${WS}`;
let proyecto = (await todos(`${base}/projects/`)).find((p) => p.identifier === 'DESP');
proyecto ??= await api('POST', `${base}/projects/`, {
  name: 'Despacha', identifier: 'DESP', description: 'Pedidos y avisos orientados a eventos (Java, Go, AWS)',
});
const P = `${base}/projects/${proyecto.id}`;
await api('PATCH', `${P}/`, { module_view: true, cycle_view: true });

const etiquetas = await todos(`${P}/labels/`);
const etiqueta = async (nombre, color) =>
  (etiquetas.find((e) => e.name === nombre) ?? (await api('POST', `${P}/labels/`, { name: nombre, color }).then((e) => (etiquetas.push(e), e)))).id;

const colores = { feature: '#2563eb', tech: '#7c3aed', test: '#059669', docs: '#d97706', devops: '#dc2626', decision: '#0891b2' };
const estados = await todos(`${P}/states/`);
const estado = (grupo) => estados.find((e) => e.group === grupo)?.id;

const existentes = await todos(`${P}/work-items/`);
const ids = {};
for (const [codigo, titulo, tam, prioridad, tipo, dep, criterio, hecha] of tareas) {
  const datos = {
    name: `${codigo} · ${titulo}`,
    priority: prioridad,
    labels: [await etiqueta(tipo, colores[tipo]), await etiqueta(`Tamaño ${tam}`, '#64748b')],
    description_html:
      `<p><strong>Criterio de aceptación:</strong> ${esc(criterio)}</p>` +
      `<p><strong>Depende de:</strong> ${dep.join(', ') || 'nada'}</p><p><strong>Tamaño:</strong> ${tam}</p>`,
  };
  const previa = existentes.find((i) => i.name.startsWith(`${codigo} · `));
  if (previa) {
    await api('PATCH', `${P}/work-items/${previa.id}/`, datos);
    ids[codigo] = previa.id;
  } else {
    const grupo = hecha ? 'completed' : enCiclos.slice(0, ciclos[0][3].length).includes(codigo) ? 'unstarted' : 'backlog';
    ids[codigo] = (await api('POST', `${P}/work-items/`, { ...datos, state: estado(grupo) })).id;
  }
}
console.log('Tareas listas.');

const mods = await todos(`${P}/modules/`);
for (const [clave, nombre, descripcion] of modulos) {
  const completo = `${clave} · ${nombre}`;
  const m = mods.find((x) => x.name === completo) ?? (await api('POST', `${P}/modules/`, { name: completo, description: descripcion }));
  const propias = tareas.filter((t) => t[0].startsWith(`T${clave.slice(1)}.`)).map((t) => ids[t[0]]);
  await api('POST', `${P}/modules/${m.id}/module-issues/`, { issues: propias });
}
console.log('Módulos listos.');

for (const [codigo, , , , , dep] of tareas) {
  if (!dep.length) continue;
  try {
    await api('POST', `${P}/work-items/${ids[codigo]}/relations/`, { relation_type: 'blocked_by', issues: dep.map((d) => ids[d]) });
  } catch (e) {
    if (!/already|exist|duplicate|unique/i.test(e.message)) console.warn(e.message);
  }
}
console.log('Dependencias listas.');

const yo = await api('GET', '/users/me/');
const cs = await todos(`${P}/cycles/`);
for (const [nombre, inicio, fin, codigosCiclo] of ciclos) {
  const c = cs.find((x) => x.name === nombre) ?? (await api('POST', `${P}/cycles/`, {
    name: nombre, start_date: inicio, end_date: fin, owned_by: yo.id, project_id: proyecto.id,
  }));
  await api('POST', `${P}/cycles/${c.id}/cycle-issues/`, { issues: codigosCiclo.map((x) => ids[x]) });
}
console.log('Ciclos listos.');

const ruta = `${P}/work-items/${ids['T0.1']}/attachments/`;
const subidos = await api('GET', ruta);
for (const [nombre, tipo] of adjuntos) {
  if ((subidos.results ?? subidos).some((a) => a.attributes?.name === nombre)) continue;
  const bytes = readFileSync(join(raiz, 'docs', nombre));
  const r = await api('POST', ruta, { name: nombre, type: tipo, size: bytes.length });
  const formulario = new FormData();
  for (const [k, v] of Object.entries(r.upload_data.fields)) formulario.append(k, v);
  formulario.append('file', new Blob([bytes], { type: tipo }), nombre);
  const subida = await fetch(r.upload_data.url, { method: 'POST', body: formulario });
  if (!subida.ok) throw new Error(`No se pudo subir ${nombre}: ${subida.status}`);
  await api('PATCH', `${ruta}${r.asset_id}/`, { is_uploaded: true });
  console.log(`Adjuntado ${nombre}`);
}
console.log(`Listo: ${URL_BASE}/${WS}/projects/${proyecto.id}/issues/`);
