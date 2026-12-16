# Backend de NutriVida

Cinco procesos Spring Boot y una biblioteca común. Se requiere MariaDB de XAMPP en 127.0.0.1, Java 17 o 21 y Node.js 20+ para el lanzador. Inicia MySQL. Si es necesario, copia xampp.ejemplo.json como xampp.json y ajusta puerto, usuario, clave y base. La configuración predeterminada utiliza root sin clave solo para desarrollo local. Se crea nutrivida_ep3 automáticamente.

Desde esta carpeta:

- `node iniciar.mjs` inicia solo las API, muestra las claves iniciales y escribe logs privados en local/. Ctrl+C detiene los cinco procesos.
- `node iniciar.mjs --web` también inicia React si existe la carpeta hermana frontend con su build.
- `node iniciar.mjs --fuente` recompila con el Maven Wrapper y ejecuta los JAR resultantes. Requiere JDK, JAVA_HOME e internet en la primera compilación. También se puede combinar con --web o --pruebas. Si falta runtime/ se compila automáticamente. Si modificas Java, usa --fuente en cada arranque para no utilizar la versión precompilada.
- `node iniciar.mjs --pruebas` ejecuta las pruebas reales sobre nutrivida_ep3_pruebas con datos ficticios. Usa puertos libres. Evita ejecutar integracion.mjs directamente sobre tu base de trabajo.
- `mvnw.cmd clean verify` en Windows o `sh mvnw clean verify` en Linux compila todo y ejecuta JUnit. Para ejecutar un JAR por separado, por ejemplo `java -jar ms-citas/target/ms-citas.jar`, configura JWT_SECRET con la misma cadena de 32 bytes o más en todos los servicios, DB_URL (JDBC MariaDB), DB_USER y DB_PASSWORD. El primer inicio de usuarios requiere ADMIN_PASSWORD de al menos 12 caracteres. DEMO_PASSWORD es opcional. El iniciador configura estas variables.

| Puerto | Swagger | Recursos |
|---|---|---|
| 8081 | http://localhost:8081/swagger-ui/index.html | /api/pacientes |
| 8082 | http://localhost:8082/swagger-ui/index.html | /api/nutricionistas, catálogo, permisos, faltas |
| 8083 | http://localhost:8083/swagger-ui/index.html | /api/citas, ocupados, acciones |
| 8084 | http://localhost:8084/swagger-ui/index.html | /api/fichas-clinicas |
| 8085 | http://localhost:8085/swagger-ui/index.html | /api/auth, /api/usuarios |

En 8085 abre POST /api/auth/login, Try it out, usa el JSON `{"correo":"admin@nutrivida.test","clave":"TU_CLAVE_INICIAL"}` y pulsa Execute. Copia únicamente el valor de token a Authorize en cada servicio que uses. Para renovar desde el mismo navegador, usa POST /api/auth/refresh y pega el sid de la respuesta en X-Session. No muestres en público el JWT, las cookies ni las contraseñas. En cada puerto se puede consultar el contrato JSON en /v3/api-docs.

Los cinco servicios comparten la misma base y el historial Flyway. El modelo está en comun/src/main/resources/db/migration. No importes manualmente V1 ni modifiques migraciones aplicadas. Usa V2 y siguientes. No se incluyen ficheros H2 previos, cuentas reales ni secretos. Guarda por separado una copia privada de local/claves.json y de la base. Usa solo datos de demostración en esta configuración HTTP local.
