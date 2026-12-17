// Ejecutar únicamente sobre una base de pruebas inicializada con las cuentas demo.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { randomInt } from 'node:crypto';
const clave = JSON.parse(readFileSync(new URL('local/claves.json', import.meta.url)));
const base = Number(process.env.API_BASE || 8080);
let n = 0;
async function api(i, path, method = 'GET', body = null, s = null, status = 200) {
  const res = await fetch('http://127.0.0.1:' + (base + i) + '/api/' + path, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(s?.token ? { Authorization: 'Bearer ' + s.token } : {}),
      ...(s?.cookie ? { Cookie: s.cookie, 'X-Session': s.sid } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const dato = res.status === 204 ? null : await res.json();
  assert.equal(res.status, status, method + ' ' + path + ' → ' + res.status + ' ' + (dato?.message || ''));
  n++;
  if (dato?.token) {
    const cookie = res.headers.get('set-cookie');
    assert.match(cookie, /HttpOnly/);
    assert.match(cookie, /SameSite=Strict/);
    dato.cookie = cookie.split(';')[0];
  }
  return dato;
}
const login = (correo, clave) => api(5, 'auth/login', 'POST', { correo, clave });
const demo = (alias) =>
  login(alias + '@nutrivida.test', alias === 'admin' ? clave.ADMIN_PASSWORD : clave.DEMO_PASSWORD);
const admin = await demo('admin'),
  nutri = await demo('nutri'),
  otro = await demo('nutri2');
const usuario = await demo('paciente');
const id = nutri.usuario.id;
for (let i = 1; i <= 5; i++) {
  const spec = await fetch('http://127.0.0.1:' + (base + i) + '/v3/api-docs').then((r) => r.json());
  assert.ok(spec.components.securitySchemes.bearerAuth);
  const path = ['', 'pacientes', 'nutricionistas', 'citas', 'fichas-clinicas', 'usuarios'][i];
  assert.ok(spec.paths['/api/' + path].post && spec.paths['/api/' + path + '/{id}'].delete);
  await api(i, path, 'GET', null, null, 401);
}
console.log('OK · OpenAPI y protección de los cinco servicios');
await api(5, 'auth/login', 'POST', { correo: usuario.usuario.correo, clave: 'NoCoincide' }, null, 401);
await api(5, 'auth/me', 'GET', null, { token: usuario.token + 'xxx' }, 401);
await api(5, 'usuarios', 'GET', null, usuario, 403);
const anterior = { sid: usuario.sid, cookie: usuario.cookie };
const nuevo = await api(5, 'auth/refresh', 'POST', {}, anterior);
assert.notEqual(nuevo.token, usuario.token);
await api(5, 'auth/refresh', 'POST', {}, anterior, 401);
await api(5, 'auth/logout', 'POST', {}, { sid: nuevo.sid, cookie: nuevo.cookie }, 204);
await api(5, 'auth/me', 'GET', null, nuevo, 401);
console.log('OK · firma, rotación de cookie, rechazo de reutilización y cierre');
const num = String(randomInt(20000000, 99000000));
const rut =
  num + '0K987654321'[[...num].reverse().reduce((s, c, i) => s + Number(c) * (2 + (i % 6)), 0) % 11];
const datos = {
  nombre: 'Prueba Integración',
  correo: num + '@example.test',
  rut,
  telefono: '934567890',
  rol: 'admin',
  fechaNac: '2000-01-01',
  genero: 'Otro',
  aceptoTerminos: true,
  clave: clave.DEMO_PASSWORD,
  confirmarClave: clave.DEMO_PASSWORD,
};
const paciente = await api(5, 'auth/registro', 'POST', datos, null, 201);
assert.equal(paciente.rol, 'paciente');
assert.ok(!JSON.stringify(paciente).includes(datos.clave));
await api(5, 'auth/registro', 'POST', datos, null, 409);
const p = await login(datos.correo, datos.clave);
const u = await api(
  5,
  'usuarios/' + paciente.id,
  'PUT',
  { ...paciente, nombre: 'Prueba Actualizada' },
  admin,
);
assert.equal(u.nombre, 'Prueba Actualizada');
const fecha = new Date(Date.now() + randomInt(60, 3650) * 86400000);
while ([0, 6].includes(fecha.getUTCDay())) fecha.setUTCDate(fecha.getUTCDate() + 1);
const dia = fecha.toISOString().slice(0, 10);
const solicitud = { inicio: dia + 'T09:00:00', nutricionistaId: id, motivo: 'Revisión de prueba' };
await api(3, 'citas', 'POST', { ...solicitud, inicio: dia + 'T08:00:00' }, p, 400);
const c = await api(3, 'citas', 'POST', solicitud, p, 201);
const path = 'citas/' + c.id;
const ajeno = await demo('paciente');
await api(3, path, 'GET', null, ajeno, 403);
await api(3, 'citas', 'POST', solicitud, ajeno, 409);
await api(3, path, 'PUT', { ...solicitud, motivo: 'Seguimiento' }, p);
await api(3, path + '/accion', 'PATCH', { accion: 'confirmar' }, p, 403);
await api(3, path + '/accion', 'PATCH', { accion: 'confirmar' }, nutri);
await api(3, path + '/accion', 'PATCH', { accion: 'reprogramar', inicio: dia + 'T11:00:00' }, p);
await api(3, path + '/accion', 'PATCH', { accion: 'aprobarReprogramacion' }, admin);
assert.ok(
  (await api(3, 'citas/ocupados?nutricionistaId=' + id + '&fecha=' + dia, 'GET', null, p)).includes('11:00'),
);
console.log('OK · registro, cambios de cuenta, reserva, conflicto y reprogramación');
const baja = (u, quien = admin, estado = 204, rol = u.rol) =>
  api(5, 'usuarios/' + u.id + '/definitivo?rol=' + rol, 'DELETE', null, quien, estado);
await baja(admin.usuario, admin, 400);
await baja(admin.usuario, p, 403);
await baja(paciente, admin, 409, 'nutricionista');
await baja(paciente, admin, 409);
await baja(nutri.usuario, admin, 409);
assert.equal((await api(5, 'auth/me', 'GET', null, p)).id, paciente.id);
const control = {
  pacienteId: paciente.id,
  pesoKg: 72,
  tallaCm: 170,
  cinturaCm: 81,
  planAlimenticio: 'Control de prueba',
};
await api(4, 'fichas-clinicas', 'POST', control, otro, 403);
const f = await api(4, 'fichas-clinicas', 'POST', control, nutri, 201);
const ficha = 'fichas-clinicas/' + f.id;
assert.equal(f.imc, 24.9);
await api(4, ficha, 'PUT', { ...control, pesoKg: 70 }, nutri);
assert.equal((await api(4, ficha, 'GET', null, p)).pesoKg, 70);
await api(4, ficha, 'GET', null, ajeno, 404);
await api(4, ficha, 'GET', null, otro, 404);
await api(4, ficha, 'DELETE', null, p, 403);
await api(4, ficha, 'DELETE', null, admin, 204);
await api(3, path, 'DELETE', null, p, 204);
await api(5, 'usuarios/' + paciente.id, 'DELETE', null, admin, 204);
await api(3, 'citas', 'GET', null, p, 401);
const permiso = await api(
  2,
  'nutricionistas/permisos',
  'POST',
  { fechaInicio: dia, fechaFin: dia, justificativo: 'Prueba' },
  otro,
  201,
);
await api(2, 'nutricionistas/permisos/' + permiso.id, 'PUT', { estado: 'Rechazado' }, admin);
const falta = await api(
  2,
  'nutricionistas/faltas',
  'POST',
  { nutricionistaId: id, fecha: dia, tipo: 'Justificada', motivo: 'Prueba' },
  admin,
  201,
);
await api(2, 'nutricionistas/faltas/' + falta.id, 'DELETE', null, admin, 204);
console.log('OK · aislamiento clínico, IMC, desactivación, permisos y faltas');
await baja(paciente);
await baja(paciente, admin, 404);
await api(5, 'usuarios/' + paciente.id, 'GET', null, admin, 404);
const historial = await api(3, path, 'GET', null, admin);
assert.equal(historial.paciente, 'Paciente eliminado #' + paciente.id);
assert.equal(historial.correoPaciente, '');
assert.equal(historial.estado, 'Cancelada');
const personal = await api(5, 'usuarios', 'POST',
  { ...datos, rol: 'nutricionista', especialidad: 'Deporte' }, admin, 201);
assert.notEqual(personal.id, paciente.id);
const activo = await login(datos.correo, datos.clave);
const segunda = await login(datos.correo, datos.clave);
await baja(personal, null, 401);
await baja(personal, otro, 403);
await baja(personal);
await api(3, 'citas', 'GET', null, activo, 401);
await api(5, 'auth/me', 'GET', null, segunda, 401);
await api(5, 'auth/refresh', 'POST', {}, activo, 401);
await api(5, 'auth/login', 'POST', {correo:datos.correo,clave:datos.clave}, null, 401);
await api(5, 'usuarios/' + personal.id, 'GET', null, admin, 404);
assert.ok(!(await api(5, 'usuarios', 'GET', null, admin)).some(u => u.id === personal.id));
assert.ok(!(await api(2, 'nutricionistas/catalogo', 'GET', null, admin)).some(u => u.id === personal.id));
const suplente = await api(5, 'usuarios', 'POST', datos, admin, 201);
await baja(suplente);
console.log('OK · borrado permanente, historial, rol, autoprotección y revocación de todas las sesiones');
console.log(n + ' respuestas HTTP verificadas y 5 especificaciones Swagger.');
