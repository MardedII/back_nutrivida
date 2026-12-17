import { spawn, spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, writeFileSync, openSync, closeSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { delimiter } from 'node:path';
import { connect } from 'node:net';
import { setTimeout as pausa } from 'node:timers/promises';

process.chdir(fileURLToPath(new URL('.', import.meta.url)));
const pruebas = process.argv.includes('--pruebas');
const demoLocal = process.argv.includes('--demo');
if (demoLocal && pruebas) throw new Error('Ejecuta --demo y --pruebas por separado.');
const config = JSON.parse(
  readFileSync(existsSync('xampp.json') ? 'xampp.json' : 'xampp.ejemplo.json', 'utf8'),
);
if (pruebas) {
  config.base = 'nutrivida_ep3_pruebas';
  config.demo = true;
}
// La defensa usa una base local propia y nunca toma la URL de la instalación habitual.
if (demoLocal) {
  config.base = 'nutrivida_demo';
  config.demo = true;
  if (!Number.isInteger(Number(config.puerto)) || Number(config.puerto) < 1 || Number(config.puerto) > 65535)
    throw new Error('Revisa el puerto de MySQL en xampp.json.');
}
const db =
  (!pruebas && !demoLocal && process.env.DB_URL) ||
  'jdbc:mariadb://127.0.0.1:' + config.puerto + '/' + config.base + '?createDatabaseIfNotExist=true';
const url = new URL(db.slice(5));
const base = Number(process.env.API_BASE || 8080);
const web = Number(process.env.WEB_PORT || 3000);
const procesos = [];
let apagando = false;
function terminar(codigo) {
  if (apagando) return;
  apagando = true;
  for (const proceso of procesos) proceso.kill();
  process.exitCode = codigo;
}
process.on('SIGINT', () => terminar(0));
process.on('SIGTERM', () => terminar(0));
function abierto(host, puerto) {
  return new Promise((resolve) => {
    const client = connect({ host, port: puerto, timeout: 2000 });
    const fin = (valor) => {
      client.destroy();
      resolve(valor);
    };
    client
      .once('timeout', () => fin(false))
      .once('error', () => fin(false))
      .once('connect', () => fin(true));
  });
}
function ejecutar(nombre, comando, args, env) {
  const log = openSync('local/' + nombre + '.log', 'w');
  const p = spawn(comando, args, { env, stdio: ['ignore', log, log], windowsHide: true });
  closeSync(log);
  procesos.push(p);
  p.on('error', (e) => {
    console.error(e.message);
    terminar(1);
  });
  p.on('exit', () => {
    if (apagando) return;
    console.error(nombre + ' se detuvo. Revisa backend/local/' + nombre + '.log y los datos de xampp.json.');
    terminar(1);
  });
}
async function esperar(puerto) {
  for (let i = 0; i < 180 && !apagando; i++) {
    if (await abierto('127.0.0.1', puerto)) return;
    await pausa(500);
  }
  if (!apagando) throw Error('No respondió el puerto ' + puerto + '. Revisa los logs de backend/local.');
}
async function iniciar() {
  const conWeb = !pruebas && process.argv.includes('--web');
  if (Number(process.versions.node.split('.')[0]) < 20) throw Error('Instala Node.js 20 o superior.');
  const version = spawnSync('java', ['-version'], { encoding: 'utf8' }).stderr?.match(/version "(\d+)/);
  if (!version || Number(version[1]) < 17) throw Error('Instala Java 17 o 21 y agrega java al PATH.');
  if (!(await abierto(url.hostname, Number(url.port || 3306))))
    throw Error('Inicia MySQL en XAMPP y revisa el puerto en backend/xampp.json.');
  for (const puerto of [1, 2, 3, 4, 5].map((n) => base + n).concat(conWeb ? [web] : []))
    if (await abierto('127.0.0.1', puerto))
      throw Error('Puerto ocupado: ' + puerto + '. Cierra la aplicación que lo usa.');
  mkdirSync('local', { recursive: true, mode: 0o700 });
  const ruta = 'local/claves.json';
  if (!existsSync(ruta)) {
    const claves = {
      JWT_SECRET: randomBytes(48).toString('hex'),
      ADMIN_PASSWORD: randomBytes(10).toString('hex'),
      DEMO_PASSWORD: randomBytes(10).toString('hex'),
    };
    writeFileSync(ruta, JSON.stringify(claves, null, 2), { mode: 0o600, flag: 'wx' });
  }
  const claves = JSON.parse(readFileSync(ruta, 'utf8'));
  const cuentas = demoLocal
    ? { ADMIN_PASSWORD: 'Admin1234!', DEMO_PASSWORD: 'Nutri1234!', PACIENTE_PASSWORD: 'Paciente1234!' }
    : {
        ADMIN_PASSWORD: claves.ADMIN_PASSWORD,
        DEMO_PASSWORD: config.demo ? claves.DEMO_PASSWORD : '',
        PACIENTE_PASSWORD: config.demo ? claves.DEMO_PASSWORD : '',
      };
  const env = {
    ...process.env,
    DB_URL: db,
    DB_USER: process.env.DB_USER ?? config.usuario,
    DB_PASSWORD: process.env.DB_PASSWORD ?? config.clave,
    JWT_SECRET: claves.JWT_SECRET,
    FRONTEND_ORIGINS: 'http://localhost:' + web + ',http://127.0.0.1:' + web,
  };
  // Una actualización parcial sobre el código fuente puede traer solamente la biblioteca común.
  const fuente = process.argv.includes('--fuente') || !existsSync('runtime/lib')
    || !existsSync('runtime/ms-pacientes/cl/nutrivida/Aplicacion.class');
  if (fuente) {
    console.log('Compilando con Maven Wrapper...');
    const win = process.platform === 'win32';
    const build = spawnSync(
      win ? 'cmd.exe' : 'sh',
      win ? ['/c', 'mvnw.cmd', 'clean', 'package'] : ['mvnw', 'clean', 'package'],
      { stdio: 'inherit' },
    );
    if (build.status !== 0) throw Error('Revisa JAVA_HOME, el JDK y la conexión a Maven Central.');
  }
  const servicios = ['pacientes', 'nutricionistas', 'citas', 'fichas-clinicas', 'usuarios'];
  async function arrancar(i) {
    if (apagando) return;
    const nombre = 'ms-' + servicios[i - 1];
    const args = fuente
      ? ['-jar', nombre + '/target/' + nombre + '.jar']
      : ['-cp', 'runtime/' + nombre + delimiter + 'runtime/lib/*', 'cl.nutrivida.Aplicacion'];
    const cred = i === 5 ? { ...cuentas, NUTRI_DEMO_LOCAL: String(demoLocal) } : {};
    ejecutar(
      nombre,
      'java',
      ['-Xms32m', '-Xmx192m', '-XX:ActiveProcessorCount=2', '-Dfile.encoding=UTF-8', ...args],
      { ...env, ...cred, SERVER_PORT: String(base + i) },
    );
    await esperar(base + i);
    if (!apagando) console.log(nombre + '  http://localhost:' + (base + i) + '/swagger-ui/index.html');
  }
  console.log('Conectando a MariaDB e iniciando servicios...');
  await arrancar(5);
  await Promise.all([1, 2, 3, 4].map(arrancar));
  if (apagando) return;
  if (pruebas) {
    try {
      await import('./integracion.mjs');
      terminar(0);
    } catch (e) {
      console.error(e.message);
      terminar(1);
    }
    return;
  }
  if (conWeb) {
    ejecutar('frontend', process.execPath, ['../frontend/servir.mjs'], process.env);
    await esperar(web);
    if (apagando) return;
    console.log('\nNutriVida: http://localhost:' + web + '/');
  }
  if (demoLocal) {
    console.log('DEMO LOCAL · Base nutrivida_demo. Usa solo datos ficticios.');
  }
  console.log('Claves iniciales. Los cambios de contraseña se conservan al reiniciar.');
  console.log('admin@nutrivida.test   ' + cuentas.ADMIN_PASSWORD);
  if (config.demo) {
    console.log('nutri@nutrivida.test, nutri2@nutrivida.test   ' + cuentas.DEMO_PASSWORD);
    console.log('paciente@nutrivida.test   ' + cuentas.PACIENTE_PASSWORD);
  }
  console.log('Mantén esta ventana abierta. Ctrl+C para detener.');
}
iniciar().catch((e) => {
  console.error(e.message);
  terminar(1);
});
