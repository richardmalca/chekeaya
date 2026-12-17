/* ---------- Almacenamiento (cae a memoria si el navegador lo bloquea) ---------- */
const mem = {};
const Alm = {
  get(k, d) { try { const v = localStorage.getItem(k); return v === null ? d : JSON.parse(v); } catch (e) { return k in mem ? mem[k] : d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) { mem[k] = v; } }
};
const $ = id => document.getElementById(id);

/* ---------- Estado ---------- */
const Estado = {
  hist: Alm.get('yape_hist', []),      // [{id,nombre,monto,ts}]
  rango: 0, limite: 100,
  servidor: Alm.get('yape_servidor', ''),
  codigo: Alm.get('yape_codigo', location.hash.slice(1) || ''),
  tema: Alm.get('yape_tema', 'sistema'),
  vozOn: Alm.get('yape_voz_on', true), vozNombre: Alm.get('yape_voz', ''), vol: Alm.get('yape_vol', 1),
  ultimoId: Alm.get('yape_ultimo', ''),
  escuchando: false, es: null, reintento: null
};

/* ---------- Utilidades ---------- */
const fmt = m => 'S/ ' + m.toFixed(2);
const html = m => `<small>S/</small>${m.toFixed(2)}`;
const inicioDia = (d = new Date()) => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime();
function fecha(ts) {
  const h = new Date(ts).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit', hour12: false });
  const hoy = inicioDia();
  if (ts >= hoy) return 'Hoy ' + h;
  if (ts >= hoy - 864e5) return 'Ayer ' + h;
  return new Date(ts).toLocaleDateString('es-PE', { day: 'numeric', month: 'short' }) + ' ' + h;
}
/** "hace 1 minuto", "hace 3 horas"; pasadas unas horas: "Hoy 09:30", "Ayer 18:02", "12 dic 14:10". */
function cuando(ts) {
  const d = Date.now() - ts, min = Math.max(Math.floor(d / 60000), 1);
  if (d < 45000) return 'hace unos segundos';
  if (d < 3600000) return `hace ${min} ${min === 1 ? 'minuto' : 'minutos'}`;
  if (d < 6 * 3600000) { const h = Math.floor(d / 3600000); return `hace ${h} ${h === 1 ? 'hora' : 'horas'}`; }
  return fecha(ts);
}
function frase(nombre, monto, codigo) {
  const c = Math.round(monto * 100), s = Math.floor(c / 100), r = c % 100;
  const sol = s === 1 ? '1 sol' : s + ' soles';
  const m = s === 0 ? r + ' céntimos' : r === 0 ? sol : sol + ' con ' + r + ' céntimos';
  const cod = codigo ? '. Código de seguridad ' + String(codigo).split('').join(' ') : '';
  return 'Recibiste un yape de ' + nombre.replace(/\*/g, '').replace(/\s+/g, ' ').trim() + ' de ' + m + cod;
}
let toastT;
function toast(t) { const e = $('toast'); e.textContent = t; e.classList.add('on'); clearTimeout(toastT); toastT = setTimeout(() => e.classList.remove('on'), 2200); }
const animar = () => !matchMedia('(prefers-reduced-motion: reduce)').matches;

/* ---------- Tema ---------- */
function aplicarTema() {
  const osc = Estado.tema === 'oscuro' || (Estado.tema === 'sistema' && matchMedia('(prefers-color-scheme: dark)').matches);
  document.documentElement.dataset.oscuro = osc ? '1' : '0';
}
matchMedia('(prefers-color-scheme: dark)').addEventListener('change', aplicarTema);

/* ---------- Control segmentado con indicador deslizante ---------- */
function segmento(el, etiquetas, inicial, alCambiar) {
  el.innerHTML = '<div class="ind"></div>';
  const ind = el.firstChild, btns = [];
  let sel = inicial;
  function pintar(animado) {
    btns.forEach((b, i) => b.classList.toggle('sel', i === sel));
    const b = btns[sel]; if (!b) return;
    if (!animado) ind.style.transition = 'none';
    ind.style.width = b.offsetWidth + 'px'; ind.style.transform = `translateX(${b.offsetLeft - 4}px)`;
    if (!animado) { ind.offsetWidth; ind.style.transition = ''; }
  }
  etiquetas.forEach((t, i) => {
    const b = document.createElement('button'); b.textContent = t; if (el.style.display === 'flex') b.style.flex = '1';
    b.onclick = () => { if (sel !== i) { sel = i; pintar(true); alCambiar(i); } };
    el.appendChild(b); btns.push(b);
  });
  el._pintar = () => pintar(false);
  requestAnimationFrame(() => pintar(false));
}

/* ---------- Navegación ---------- */
function ir(v) {
  document.querySelectorAll('.nav button').forEach(b => b.classList.toggle('activa', b.dataset.vista === v));
  document.querySelectorAll('.vista').forEach(s => s.classList.toggle('visible', s.id === 'v-' + v));
  if (v === 'pagos') render();
  requestAnimationFrame(() => { $('segRango')._pintar && $('segRango')._pintar(); $('segTema')._pintar && $('segTema')._pintar(); });
}
$('nav').onclick = e => { const b = e.target.closest('button'); if (b) ir(b.dataset.vista); };

/* ---------- Render del panel ---------- */
function desdeRango() { return Estado.rango === 0 ? inicioDia() : Estado.rango === 1 ? Date.now() - 7 * 864e5 : 0; }
function render(nuevoId) {
  const desde = desdeRango();
  const lista = Estado.hist.filter(p => p.ts >= desde).sort((a, b) => b.ts - a.ts);
  const total = lista.reduce((s, p) => s + p.monto, 0);
  $('rangoLabel').textContent = ['Hoy', 'Últimos 7 días', 'Total'][Estado.rango];
  $('monto').innerHTML = html(total); $('monto').classList.toggle('vacio', lista.length === 0);
  $('detalle').textContent = lista.length ? `${lista.length} ${lista.length === 1 ? 'pago' : 'pagos'}  ·  último ${cuando(lista[0].ts).toLowerCase()}` : '';

  // Barras: últimos 7 días
  const dias = [], hoy0 = inicioDia();
  for (let i = 6; i >= 0; i--) { const t0 = hoy0 - i * 864e5; dias.push({ t0, suma: 0 }); }
  Estado.hist.forEach(p => { const d = dias.find(d => p.ts >= d.t0 && p.ts < d.t0 + 864e5); if (d) d.suma += p.monto; });
  const max = Math.max(...dias.map(d => d.suma), 1);
  $('barras').innerHTML = dias.map((d, i) => {
    const nom = new Date(d.t0).toLocaleDateString('es-PE', { weekday: 'short' }).replace('.', '');
    return `<div class="barra ${i === 6 ? 'hoy' : ''}" title="${nom} · ${fmt(d.suma)}"><i style="height:${d.suma ? Math.max(4, d.suma / max * 100) : 0}%"></i><span>${nom}</span></div>`;
  }).join('');

  // Filas
  const visibles = lista.slice(0, Estado.limite);
  $('filas').innerHTML = visibles.map(p =>
    `<div class="fila ${p.id === nuevoId ? 'nuevo' : ''}"><span class="nom">${esc(p.nombre)}</span><span class="fec">${cuando(p.ts)}</span><span class="cod">${esc(p.codigo || "")}</span><span class="mon">${fmt(p.monto)}</span></div>`).join('');
  $('mas').hidden = lista.length <= Estado.limite;
}
const esc = s => s.replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
$('mas').onclick = () => { Estado.limite += 100; render(); };

/* ---------- Voz ---------- */
let voces = [];
function cargarVoces() {
  voces = speechSynthesis.getVoices().filter(v => v.lang.toLowerCase().startsWith('es'));
  const sel = $('selVoz'); sel.innerHTML = '';
  if (!voces.length) { sel.innerHTML = '<option>Voz del sistema</option>'; return; }
  voces.sort((a, b) => (a.lang.includes('PE') ? -1 : 0) - (b.lang.includes('PE') ? -1 : 0));
  voces.forEach(v => { const o = document.createElement('option'); o.value = v.name; o.textContent = `${v.name}  (${v.lang})`; sel.appendChild(o); });
  sel.value = voces.some(v => v.name === Estado.vozNombre) ? Estado.vozNombre : voces[0].name;
}
if ('speechSynthesis' in window) { speechSynthesis.onvoiceschanged = cargarVoces; cargarVoces(); }
function hablar(texto, forzar) {
  if (!('speechSynthesis' in window) || (!Estado.vozOn && !forzar)) return;
  const u = new SpeechSynthesisUtterance(texto); u.lang = 'es-PE'; u.volume = Estado.vol; u.rate = 0.97;
  const v = voces.find(v => v.name === $('selVoz').value) || voces[0]; if (v) { u.voice = v; u.lang = v.lang; }
  u.onerror = e => { if (e.error === 'not-allowed') { interactuo = false; pintarVoz(); } };   // el navegador la bloqueó
  speechSynthesis.speak(u);
}
$('selVoz').onchange = e => { Estado.vozNombre = e.target.value; Alm.set('yape_voz', Estado.vozNombre); };
$('vol').value = Estado.vol; $('vol').oninput = e => { Estado.vol = parseFloat(e.target.value); Alm.set('yape_vol', Estado.vol); };
function pintarSwVoz() { $('swVoz').classList.toggle('on', Estado.vozOn); $('swVoz').setAttribute('aria-checked', Estado.vozOn); pintarVoz(); }
$('swVoz').onclick = () => { Estado.vozOn = !Estado.vozOn; Alm.set('yape_voz_on', Estado.vozOn); pintarSwVoz(); };
$('swVoz').onkeydown = e => { if (e.key === ' ' || e.key === 'Enter') { e.preventDefault(); $('swVoz').click(); } };
$('probarVoz').onclick = () => hablar(frase('Juan Pérez', 3.4, '578'), true);

/* Los navegadores exigen un clic antes de hablar. "Voz activa" refleja el estado real desde el primer fotograma. */
let interactuo = !!(navigator.userActivation && navigator.userActivation.hasBeenActive);
function pintarVoz() {
  let on = false, pide = false, txt;
  if (!('speechSynthesis' in window)) txt = 'Voz no disponible';
  else if (!Estado.vozOn) txt = 'Voz apagada';
  else if (!interactuo) { txt = 'Activar voz'; pide = true; }
  else { txt = 'Voz activa'; on = true; }
  $('voz').classList.toggle('on', on); $('voz').classList.toggle('pide', pide); $('vozTxt').textContent = txt;
}
function marcarInteraccion() { if (!interactuo) { interactuo = true; pintarVoz(); } }
document.addEventListener('pointerdown', marcarInteraccion);
document.addEventListener('keydown', marcarInteraccion);
$('voz').onclick = () => {
  if (!Estado.vozOn) { Estado.vozOn = true; Alm.set('yape_voz_on', true); pintarSwVoz(); }
  marcarInteraccion(); hablar('Voz activada', true);
};

/* ---------- Aviso grande ---------- */
let avisoT;
function mostrarAviso(p) {
  const a = $('aviso'); clearTimeout(avisoT);
  a.innerHTML = `<div class="a-monto">${html(p.monto)}</div><div class="a-nombre">${esc(p.nombre)}</div>${p.codigo ? `<div class="a-cod">Código ${esc(p.codigo)}</div>` : ''}`;
  a.classList.remove('sale', 'on'); a.offsetWidth; a.classList.add('on');
  avisoT = setTimeout(() => { a.classList.add('sale'); setTimeout(() => a.classList.remove('on', 'sale'), 220); }, 9000);
}

/* ---------- Pagos ---------- */
function agregar(p, hablarAhora) {
  if (Estado.hist.some(x => x.id === p.id)) return;
  Estado.hist.push(p); Estado.hist.sort((a, b) => b.ts - a.ts);
  if (Estado.hist.length > 5000) Estado.hist.length = 5000;
  Alm.set('yape_hist', Estado.hist);
  render(hablarAhora ? p.id : undefined);
  if (hablarAhora) { mostrarAviso(p); hablar(frase(p.nombre, p.monto, p.codigo)); }
}
const probados = new Set();
function procesar(j) {
  if (j.event !== 'message') return;
  Estado.ultimoId = j.id; Alm.set('yape_ultimo', j.id);
  const x = String(j.message || '').trim().split('|');
  if (x.length < 4 || x[0] !== 'YAPE') return;                     // YAPE|id|nombre|monto[|codigo[|ts]]
  const monto = parseFloat(x[3]); if (isNaN(monto)) return;
  const tsAviso = parseInt(x[5], 10), codigo = /^\d+$/.test(x[4] || '') ? x[4] : '';
  const ts = !isNaN(tsAviso) ? tsAviso : (j.time || Date.now() / 1000) * 1000, reciente = Date.now() - ts < 120000;
  const p = { id: x[1], nombre: x[2], monto, codigo, ts };
  if (x[1].startsWith('prueba')) {                     // las pruebas suenan pero no se guardan
    if (reciente && !probados.has(x[1])) { probados.add(x[1]); mostrarAviso(p); hablar(frase(p.nombre, p.monto, p.codigo)); }
    return;
  }
  agregar(p, reciente);                                // lo anterior (cuando estuvo apagada) entra sin hablar
}

/* ---------- Conexión ---------- */
function estado(on, txt) { $('estado').classList.toggle('on', on); $('estadoTxt').textContent = txt; }
function conectar() {
  detener(true);
  const t = Estado.codigo.trim();
  if (t.length < 8) { toast('El código debe tener 8 o más caracteres'); return; }
  Estado.escuchando = true; $('escuchar').textContent = 'Detener'; estado(false, 'Conectando');
  const desde = Estado.ultimoId || '12h';
  const es = new EventSource(`${base()}/${encodeURIComponent(t)}/sse?since=${encodeURIComponent(desde)}`);
  Estado.es = es;
  es.onopen = () => estado(true, 'Escuchando');
  es.onmessage = e => { try { procesar(JSON.parse(e.data)); } catch (_) {} };
  es.onerror = () => {
    estado(false, 'Sin conexión'); es.close();
    clearTimeout(Estado.reintento); if (Estado.escuchando) Estado.reintento = setTimeout(conectar, 4000);
  };
}
function detener(silencioso) {
  clearTimeout(Estado.reintento);
  if (Estado.es) { Estado.es.close(); Estado.es = null; }
  if (!silencioso) { Estado.escuchando = false; $('escuchar').textContent = 'Empezar a escuchar'; estado(false, 'Detenido'); }
}
$('escuchar').onclick = () => { marcarInteraccion(); if (Estado.escuchando) detener(); else { guardarCodigo(); conectar(); } };
$('prueba').onclick = () => {
  guardarCodigo(); const t = Estado.codigo.trim(); if (t.length < 8) return toast('Primero escribe el código');
  fetch(`${base()}/${encodeURIComponent(t)}`, { method: 'POST', body: `YAPE|prueba${Date.now().toString(36)}|Juan Pérez|3.40` })
    .then(r => toast(r.ok ? 'Prueba enviada' : 'No se pudo enviar')).catch(() => toast('Sin internet'));
};

/* ---------- Código del canal (se pega el del celular) ---------- */
function guardarCodigo() { Estado.codigo = $('codigo').value.replace(/\s+/g, ''); $('codigo').value = Estado.codigo; Alm.set('yape_codigo', Estado.codigo); }
function aplicarCodigo(texto) {
  $('codigo').value = texto; guardarCodigo();
  if (Estado.codigo.length < 8) return toast('El código debe tener 8 o más caracteres');
  marcarInteraccion(); conectar();                    // con un código válido empieza a escuchar
}
$('codigo').value = Estado.codigo;
$('codigo').onchange = guardarCodigo;
$('codigo').addEventListener('paste', () => setTimeout(() => aplicarCodigo($('codigo').value), 0));
$('codigo').addEventListener('keydown', e => { if (e.key === 'Enter') aplicarCodigo($('codigo').value); });
$('pegar').onclick = async () => {
  try {
    const t = (await navigator.clipboard.readText()).trim();
    if (!t) return toast('No hay nada copiado');
    aplicarCodigo(t);
  } catch (_) { $('codigo').focus(); toast('Pega con Ctrl+V en el cuadro'); }
};

/* ---------- Servidor de avisos (ntfy.sh si se deja vacío) ---------- */
function base() { return (Estado.servidor || 'https://ntfy.sh').replace(/\/+$/, ''); }
$('servidor').value = Estado.servidor;
$('servidor').onchange = () => {
  const v = $('servidor').value.trim().replace(/\/+$/, '');
  if (v && !/^https:\/\/[^\s/]+(\/\S*)?$/.test(v)) { toast('El servidor debe empezar con https://'); $('servidor').value = Estado.servidor; return; }
  Estado.servidor = v; Alm.set('yape_servidor', v);
  Estado.ultimoId = ''; Alm.set('yape_ultimo', '');                 // los ids de un servidor no valen en otro
  if (Estado.escuchando) conectar();
};

/* ---------- Ajustes ---------- */
segmento($('segRango'), ['Hoy', '7 días', 'Todo'], 0, i => { Estado.rango = i; Estado.limite = 100; render(); });
segmento($('segTema'), ['Sistema', 'Claro', 'Oscuro'], ['sistema', 'claro', 'oscuro'].indexOf(Estado.tema), i => {
  Estado.tema = ['sistema', 'claro', 'oscuro'][i]; Alm.set('yape_tema', Estado.tema); aplicarTema();
});
$('exportar').onclick = () => {
  const filas = [['fecha', 'cliente', 'monto']].concat(Estado.hist.map(p => [new Date(p.ts).toLocaleString('es-PE'), p.nombre, p.monto.toFixed(2)]));
  const csv = '﻿' + filas.map(f => f.map(c => `"${String(c).replace(/"/g, '""')}"`).join(',')).join('\r\n');
  const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
  a.download = 'pagos-yape.csv'; a.click(); setTimeout(() => URL.revokeObjectURL(a.href), 2000);
};
let confirmarBorrar = false, borrarT;
$('borrar').onclick = () => {
  if (!confirmarBorrar) { confirmarBorrar = true; $('borrarTxt').textContent = 'Haz clic de nuevo para borrar todo (no se puede deshacer)'; borrarT = setTimeout(() => { confirmarBorrar = false; $('borrarTxt').textContent = 'Borrar historial de pagos'; }, 5000); return; }
  clearTimeout(borrarT); confirmarBorrar = false; Estado.hist = []; Alm.set('yape_hist', []); render(); $('borrarTxt').textContent = 'Historial borrado';
};

/* ---------- Arranque ---------- */
aplicarTema(); pintarSwVoz(); render();
if (Estado.codigo.length >= 8) conectar();            // si ya hay código, empieza a escuchar solo
if ('wakeLock' in navigator) {                        // la pantalla de la tienda no se apaga
  const pedir = () => navigator.wakeLock.request('screen').catch(() => {});
  pedir(); document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') pedir(); });
}
setInterval(() => { if ($('v-pagos').classList.contains('visible')) render(); }, 30000);   // "hoy" cambia a medianoche
