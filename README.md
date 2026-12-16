# NutriVida · Backend de demostración para XAMPP

## Inicio rápido en Windows

1. Extrae todo el ZIP en una carpeta nueva fuera de htdocs. Necesitas Java 17 o 21, Node.js 20 o posterior y XAMPP.
2. Pulsa Start en MySQL. La conexión predeterminada utiliza 127.0.0.1, puerto 3306, usuario root y clave vacía. Si tu configuración es distinta, copia xampp.ejemplo.json como xampp.json y modifica los campos puerto, usuario y clave.
3. Cierra cualquier instancia anterior del backend. Haz doble clic en Iniciar-demo.cmd o ejecuta el siguiente comando desde esta carpeta en Git Bash.

```bash
node iniciar.mjs --demo
```

4. Espera a que se muestren los cinco servicios y las cuentas. Deja abierta la ventana.
5. En la carpeta del frontend que ya tienes, ejecuta npm start. Si es la primera ejecución del frontend desde el código fuente, ejecuta npm ci primero. Si usas el frontend con build incluido, puedes ejecutar node servir.mjs en su lugar.
6. Abre http://localhost:3000/login e inicia sesión. Si tenías una sesión anterior, usa una pestaña nueva.

## Cuentas iniciales de la demo

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | admin@nutrivida.test | `Admin1234!` |
| Nutricionista | nutri@nutrivida.test | `Nutri1234!` |
| Nutricionista | nutri2@nutrivida.test | `Nutri1234!` |
| Paciente | paciente@nutrivida.test | `Paciente1234!` |

Estas credenciales son públicas. Utiliza solo datos ficticios. La demo trabaja en nutrivida_demo, separada de nutrivida_ep3. Las cuentas se crean al iniciar con la tabla de usuarios vacía. Las contraseñas que modifiques después desde el panel se conservan al reiniciar.

La carpeta local se crea durante el inicio. Conserva en privado local/claves.json para que los JWT vigentes sigan funcionando después de reiniciar la misma instalación. El iniciador de la demo no cambia tu instalación anterior.

Para detener los servicios, pulsa Ctrl+C antes de apagar MySQL. La documentación técnica que sigue también describe el modo normal con claves aleatorias. Para la defensa usa siempre Iniciar-demo.cmd o el argumento --demo.

## Referencia técnica del backend

Backend desarrollado con Java y Spring Boot para la Clínica Nutricional NutriVida, ubicada en Temuco, Chile.

Proyecto académico correspondiente a la Evaluación Final Transversal de la asignatura Desarrollo FullStack II (DSY1104).

## Descripción del proyecto

El sistema permite gestionar usuarios, pacientes, nutricionistas, citas médicas, fichas clínicas y planes alimenticios.

La aplicación utiliza una arquitectura de cinco microservicios que proporcionan servicios API REST, conectados a una base de datos relacional MariaDB mediante XAMPP.

## Tecnologías utilizadas

| Tecnología | Funcionalidad |
|---|---|
| Java 17 | Lenguaje de programación |
| Spring Boot 3.5.12 | Desarrollo de microservicios |
| Spring Security | Autenticación y autorización |
| Spring JDBC | Acceso a la base de datos |
| MariaDB | Base de datos relacional |
| XAMPP | Entorno local de base de datos |
| JWT | Autenticación mediante tokens |
| BCrypt | Protección de contraseñas |
| Flyway | Migraciones de base de datos |
| Maven | Gestión de dependencias |
| Swagger / OpenAPI | Documentación de APIs |
| JUnit 5 | Pruebas unitarias |
| Node.js | Ejecución de servicios y pruebas de integración |

## Arquitectura del sistema

El backend está compuesto por cinco microservicios independientes y un módulo común que centraliza las configuraciones de seguridad, validaciones y manejo de errores.

Cada microservicio dispone de su propio puerto, configuración y endpoints REST.

| Microservicio | Puerto | Responsabilidad |
|---|---|---|
| ms-pacientes | 8081 | Gestión de pacientes |
| ms-nutricionistas | 8082 | Gestión de profesionales, permisos y faltas |
| ms-citas | 8083 | Gestión de citas médicas |
| ms-fichas-clinicas | 8084 | Gestión de fichas clínicas y mediciones |
| ms-usuarios | 8085 | Gestión de usuarios, roles y autenticación JWT |

## Requisitos previos

- Java JDK 17 o 21.
- Node.js 20 o superior.
- XAMPP.
- Git.
- Variable de entorno JAVA_HOME configurada.
- Conexión a internet para descargar las dependencias iniciales.

El proyecto incluye Maven Wrapper y permite su ejecución local sin Docker.

## Instalación y ejecución

### 1. Clonar el repositorio

```bash
git clone https://github.com/MardedII/back_nutrivida.git
```

### 2. Ingresar al directorio

```bash
cd back_nutrivida
```

### 3. Verificar las herramientas instaladas

```bash
java -version
javac -version
node -v
```

### 4. Iniciar XAMPP

Abrir XAMPP Control Panel e iniciar el servicio MySQL.

Para acceder a phpMyAdmin también se debe iniciar Apache.

### 5. Configurar la base de datos

Desde Git Bash ejecutar:

```bash
cp xampp.ejemplo.json xampp.json
```

Configuración predeterminada:

```json
{
  "puerto": 3306,
  "base": "nutrivida_ep3",
  "usuario": "root",
  "clave": "",
  "demo": true
}
```

Si MySQL utiliza una contraseña o un puerto diferente, modificar los datos correspondientes.

### 6. Iniciar los microservicios en modo normal

```bash
node iniciar.mjs
```

El iniciador realiza automáticamente las siguientes operaciones:

- Verificación de la conexión con MariaDB.
- Comprobación de puertos disponibles.
- Generación de claves de seguridad.
- Descarga de dependencias.
- Compilación del proyecto.
- Creación de la base de datos.
- Ejecución de migraciones.
- Inicialización de los cinco microservicios.
- Creación de usuarios de demostración en una base vacía.

Mantener la terminal abierta durante la ejecución del sistema.

## Base de datos

El sistema utiliza MariaDB mediante XAMPP.

| Configuración | Valor |
|---|---|
| Servidor | 127.0.0.1 |
| Puerto | 3306 |
| Base de datos | nutrivida_ep3 |
| Usuario predeterminado | root |
| Motor | InnoDB |
| Codificación | utf8mb4 |

### Tablas principales

| Tabla | Descripción |
|---|---|
| usuarios | Credenciales, roles y estado de las cuentas |
| pacientes | Información de pacientes |
| nutricionistas | Información profesional |
| sesiones | Gestión de sesiones |
| citas | Reservas y estados de atención |
| fichas | Mediciones y planes alimenticios |
| permisos | Solicitudes de permisos laborales |
| faltas | Registro de ausencias laborales |

La base de datos se genera automáticamente mediante Flyway.

El archivo de migración inicial se encuentra en:

```text
comun/src/main/resources/db/migration/V1__nutrivida.sql
```

Para acceder a phpMyAdmin:

http://localhost/phpmyadmin

## Seguridad y autenticación JWT

El sistema implementa autenticación mediante Spring Security y JSON Web Tokens.

Las principales características de seguridad son:

- Protección de contraseñas mediante BCrypt.
- Generación de tokens JWT firmados con HS256.
- Validación de firma y expiración.
- Validación del emisor y audiencia.
- Control de acceso basado en roles.
- Renovación automática de tokens.
- Cookies HttpOnly y SameSite Strict.
- Revocación de sesiones.
- Protección de endpoints.
- Configuración CORS.

### Duración de las sesiones

| Elemento | Duración |
|---|---|
| Token de acceso JWT | 15 minutos |
| Sesión renovable | 8 horas |

### Funcionamiento de la autenticación

1. El usuario ingresa su correo y contraseña.
2. El frontend envía las credenciales al backend.
3. Spring Security verifica las credenciales mediante BCrypt.
4. El servidor genera un JWT firmado.
5. El frontend recibe el token de acceso.
6. Las solicitudes protegidas incluyen el token en el encabezado HTTP.
7. El backend verifica la autenticidad del token y los permisos del usuario.
8. Cuando el token expira, el frontend solicita su renovación.
9. Al cerrar sesión se revoca el acceso correspondiente.

### Encabezado de autorización

```http
Authorization: Bearer <TOKEN_JWT>
```

### Archivos principales de seguridad

| Archivo | Responsabilidad |
|---|---|
| Autenticacion.java | Generación y renovación de tokens |
| Seguridad.java | Configuración de Spring Security |
| Cuentas.java | Gestión de cuentas y contraseñas |
| Reglas.java | Validaciones y autorización |
| Errores.java | Manejo de excepciones |

## Roles del sistema

### Administrador

- Registrar usuarios.
- Editar usuarios.
- Asignar roles.
- Activar y desactivar cuentas.
- Gestionar citas médicas.
- Aprobar reprogramaciones.
- Gestionar permisos y faltas laborales.
- Consultar información administrativa.

### Nutricionista

- Consultar su agenda.
- Confirmar citas.
- Gestionar pacientes asignados.
- Registrar mediciones.
- Crear y actualizar fichas clínicas.
- Asignar planes alimenticios.
- Solicitar permisos laborales.

### Paciente

- Registrarse e iniciar sesión.
- Solicitar citas médicas.
- Cancelar citas.
- Solicitar reprogramaciones.
- Confirmar asistencia.
- Consultar su historial de mediciones.
- Visualizar planes alimenticios.

## Documentación de APIs con Swagger

Cada microservicio dispone de documentación interactiva mediante Swagger UI.

| Microservicio | Documentación |
|---|---|
| Pacientes | [Swagger 8081](http://localhost:8081/swagger-ui/index.html) |
| Nutricionistas | [Swagger 8082](http://localhost:8082/swagger-ui/index.html) |
| Citas | [Swagger 8083](http://localhost:8083/swagger-ui/index.html) |
| Fichas clínicas | [Swagger 8084](http://localhost:8084/swagger-ui/index.html) |
| Usuarios y autenticación | [Swagger 8085](http://localhost:8085/swagger-ui/index.html) |

## Endpoints principales

### Autenticación

| Método | Endpoint | Descripción |
|---|---|---|
| POST | /api/auth/login | Iniciar sesión |
| POST | /api/auth/registro | Registrar paciente |
| POST | /api/auth/refresh | Renovar token |
| POST | /api/auth/logout | Cerrar sesión |
| GET | /api/auth/me | Consultar usuario autenticado |

### Usuarios

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/usuarios | Listar usuarios |
| GET | /api/usuarios/{id} | Buscar usuario |
| POST | /api/usuarios | Crear usuario |
| PUT | /api/usuarios/{id} | Actualizar usuario |
| DELETE | /api/usuarios/{id} | Desactivar usuario |

### Pacientes

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/pacientes | Listar pacientes autorizados |
| GET | /api/pacientes/{id} | Buscar paciente |
| POST | /api/pacientes | Crear paciente |
| PUT | /api/pacientes/{id} | Actualizar paciente |
| DELETE | /api/pacientes/{id} | Desactivar paciente |

### Nutricionistas

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/nutricionistas | Listar nutricionistas |
| GET | /api/nutricionistas/{id} | Buscar nutricionista |
| POST | /api/nutricionistas | Crear nutricionista |
| PUT | /api/nutricionistas/{id} | Actualizar nutricionista |
| DELETE | /api/nutricionistas/{id} | Desactivar nutricionista |
| GET | /api/nutricionistas/catalogo | Consultar profesionales activos |

### Citas médicas

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/citas | Consultar citas |
| GET | /api/citas/{id} | Buscar cita |
| POST | /api/citas | Solicitar cita |
| PUT | /api/citas/{id} | Modificar cita pendiente |
| PATCH | /api/citas/{id}/accion | Actualizar estado |
| DELETE | /api/citas/{id} | Cancelar cita |
| GET | /api/citas/ocupados | Consultar horarios ocupados |

### Fichas clínicas

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/fichas-clinicas | Consultar fichas autorizadas |
| GET | /api/fichas-clinicas/{id} | Buscar ficha |
| POST | /api/fichas-clinicas | Registrar ficha |
| PUT | /api/fichas-clinicas/{id} | Actualizar ficha |
| DELETE | /api/fichas-clinicas/{id} | Eliminar ficha con autorización administrativa |

## Reglas de negocio

- Validación de RUT chileno.
- Validación de correos electrónicos únicos.
- Validación de teléfonos móviles chilenos.
- Edad mínima de registro de 14 años.
- Contraseñas de al menos ocho caracteres.
- Atención de lunes a viernes.
- Horarios disponibles desde las 09:00 hasta las 17:00 horas.
- Duración de consultas de 45 minutos.
- Prevención de reservas duplicadas.
- Validación de disponibilidad de profesionales.
- Restricción de acceso a información clínica.
- Cálculo automático del índice de masa corporal.
- Desactivación lógica de usuarios.

## Códigos de respuesta HTTP

| Código | Descripción |
|---|---|
| 200 | Operación exitosa |
| 201 | Registro creado correctamente |
| 204 | Operación completada sin contenido |
| 400 | Solicitud inválida |
| 401 | Autenticación requerida o token inválido |
| 403 | Acceso denegado |
| 404 | Recurso no encontrado |
| 409 | Conflicto de datos |
| 500 | Error interno del servidor |

## Pruebas de software

### Pruebas unitarias

```bash
sh mvnw test
```

### Compilación y verificación

```bash
sh mvnw clean verify
```

### Pruebas de integración

Con MySQL activo y los microservicios detenidos, ejecutar:

```bash
node iniciar.mjs --pruebas
```

Las pruebas utilizan una base de datos independiente denominada `nutrivida_ep3_pruebas`.

### Resultados verificados

| Tipo de prueba | Resultado |
|---|---|
| Pruebas unitarias JUnit | 3 exitosas |
| Comprobaciones HTTP | 46 exitosas |
| Contratos OpenAPI | 5 verificados |

## Consideraciones de seguridad

Las claves iniciales del modo normal se generan automáticamente y se almacenan localmente en:

```text
local/claves.json
```

Este archivo debe conservarse entre reinicios y mantenerse fuera del repositorio público.

La configuración del proyecto está destinada al desarrollo académico local.

## Repositorios relacionados

- [Frontend NutriVida](https://github.com/MardedII/front_nutrivida)
- [Backend NutriVida](https://github.com/MardedII/back_nutrivida)

## Información académica

- Proyecto: Clínica Nutricional NutriVida.
- Asignatura: Desarrollo FullStack II.
- Código: DSY1104.
- Evaluación: Evaluación Final Transversal.
- Año: 2026.
