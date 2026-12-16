# 🥗 NutriVida | Backend

Backend desarrollado con Java y Spring Boot para la Clínica Nutricional NutriVida, ubicada en Temuco, Chile.

El sistema utiliza una arquitectura de cinco microservicios, una base de datos relacional MariaDB y autenticación mediante JSON Web Tokens (JWT).

Proyecto académico correspondiente a la Evaluación Final Transversal de la asignatura Desarrollo FullStack II (DSY1104).

---

## 📋 Descripción del proyecto

El backend de NutriVida proporciona los servicios necesarios para gestionar usuarios, pacientes, nutricionistas, citas médicas y fichas clínicas.

Cada microservicio expone una API REST y se ejecuta de manera independiente. Los servicios comparten una base de datos relacional que permite mantener la integridad de la información y gestionar las sesiones de los usuarios.

## 🚀 Tecnologías utilizadas

| Tecnología | Funcionalidad |
|---|---|
| Java 17 | Lenguaje de programación |
| Spring Boot 3.5.12 | Desarrollo de microservicios |
| Spring Security | Autenticación y autorización |
| Spring JDBC | Acceso a la base de datos |
| MariaDB | Base de datos relacional |
| XAMPP | Entorno local de base de datos |
| JWT | Autenticación mediante tokens |
| BCrypt | Hash seguro de contraseñas |
| Flyway | Migraciones de base de datos |
| Maven | Gestión de dependencias |
| Swagger / OpenAPI | Documentación de APIs |
| JUnit 5 | Pruebas unitarias |
| Node.js | Iniciador local y pruebas de integración |

## 🏗️ Arquitectura del sistema

```mermaid
flowchart TD
    A[Frontend React] --> B[API REST]

    B --> C[MS Pacientes - 8081]
    B --> D[MS Nutricionistas - 8082]
    B --> E[MS Citas - 8083]
    B --> F[MS Fichas Clínicas - 8084]
    B --> G[MS Usuarios y JWT - 8085]

    C --> H[(MariaDB - XAMPP)]
    D --> H
    E --> H
    F --> H
    G --> H
```

El frontend consume directamente las API REST de cada microservicio mediante solicitudes HTTP y respuestas JSON.

## 📦 Microservicios

| Microservicio | Puerto | Responsabilidad |
|---|---|---|
| ms-pacientes | 8081 | Gestión de pacientes |
| ms-nutricionistas | 8082 | Gestión de profesionales, permisos y faltas |
| ms-citas | 8083 | Agendamiento y gestión de citas |
| ms-fichas-clinicas | 8084 | Mediciones, historial y planes alimenticios |
| ms-usuarios | 8085 | Usuarios, roles, autenticación y JWT |

El módulo `comun` contiene las configuraciones de seguridad, acceso a cuentas, validaciones compartidas y manejo de errores.

## 📁 Estructura del proyecto

```text
back_nutrivida/
├── comun/
│   ├── src/main/java/
│   ├── src/main/resources/
│   │   └── db/migration/
│   │       └── V1__nutrivida.sql
│   └── pom.xml
├── ms-pacientes/
├── ms-nutricionistas/
├── ms-citas/
├── ms-fichas-clinicas/
├── ms-usuarios/
├── .mvn/
├── .gitignore
├── iniciar.mjs
├── integracion.mjs
├── xampp.ejemplo.json
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```

## ⚙️ Requisitos previos

- Java JDK 17 o 21.
- Node.js 20 o superior.
- XAMPP con MySQL/MariaDB.
- Git.
- Variable de entorno JAVA_HOME configurada.
- Conexión a internet para descargar las dependencias iniciales.

El proyecto incluye Maven Wrapper y puede ejecutarse localmente sin Docker.

## 💻 Instalación y ejecución

### 1. Clonar el repositorio

```bash
git clone https://github.com/MardedII/back_nutrivida.git
```

### 2. Ingresar al proyecto

```bash
cd back_nutrivida
```

### 3. Comprobar las versiones instaladas

```bash
java -version
javac -version
node -v
```

### 4. Iniciar XAMPP

Abrir XAMPP Control Panel e iniciar el servicio MySQL.

Apache es opcional y permite utilizar phpMyAdmin para administrar la base de datos.

### 5. Configurar la conexión

Crear el archivo de configuración local desde Git Bash:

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

Si MySQL utiliza otra contraseña o puerto, modificar los valores correspondientes.

Estas credenciales predeterminadas están destinadas exclusivamente al desarrollo local.

### 6. Ejecutar los microservicios

```bash
node iniciar.mjs
```

El iniciador realiza automáticamente las siguientes operaciones:

- Verifica la conexión con MariaDB.
- Comprueba la disponibilidad de los puertos.
- Genera las claves de seguridad locales.
- Descarga las dependencias y compila el proyecto mediante Maven Wrapper.
- Crea la base de datos si no existe.
- Ejecuta las migraciones de Flyway.
- Inicia los cinco microservicios.
- Genera las cuentas de demostración durante la primera inicialización.

Mantener la terminal abierta mientras se utiliza el sistema.

Para detener los servicios:

```bash
Ctrl + C
```

## 🗄️ Base de datos

El sistema utiliza MariaDB mediante XAMPP.

| Configuración | Valor predeterminado |
|---|---|
| Servidor | 127.0.0.1 |
| Puerto | 3306 |
| Base de datos | nutrivida_ep3 |
| Usuario | root |
| Motor | InnoDB |
| Codificación | utf8mb4 |

### Tablas principales

| Tabla | Descripción |
|---|---|
| usuarios | Credenciales, roles y estado de las cuentas |
| pacientes | Información de pacientes |
| nutricionistas | Información profesional y especialidades |
| sesiones | Control y renovación de sesiones |
| citas | Reservas y estados de atención |
| fichas | Mediciones y planes alimenticios |
| permisos | Solicitudes de permisos laborales |
| faltas | Registro de ausencias laborales |

La estructura inicial de la base de datos se encuentra en:

```text
comun/src/main/resources/db/migration/V1__nutrivida.sql
```

Flyway ejecuta automáticamente las migraciones pendientes.

Para visualizar la base de datos desde phpMyAdmin, iniciar Apache y acceder a:

http://localhost/phpmyadmin

## 🔐 Seguridad y autenticación JWT

El sistema implementa autenticación mediante Spring Security y JSON Web Tokens.

### Características

- Contraseñas protegidas mediante BCrypt.
- Generación de tokens JWT firmados con HS256.
- Validación de firma, emisor, audiencia y expiración.
- Control de acceso basado en roles (RBAC).
- Renovación automática de tokens.
- Cookie de renovación HttpOnly y SameSite Strict.
- Revocación de sesiones.
- Protección de endpoints.
- Configuración CORS para el frontend autorizado.

### Duración de las sesiones

| Elemento | Duración |
|---|---|
| Token de acceso JWT | 15 minutos |
| Sesión renovable | 8 horas |

### Flujo de autenticación

```mermaid
sequenceDiagram
    participant U as Usuario
    participant F as Frontend React
    participant B as Spring Security
    participant D as MariaDB

    U->>F: Ingresar correo y contraseña
    F->>B: POST /api/auth/login
    B->>D: Consultar usuario y credenciales
    D-->>B: Datos de la cuenta
    B->>B: Verificar contraseña con BCrypt
    B-->>F: JWT y cookie de renovación
    F->>B: Solicitud con Authorization Bearer
    B->>B: Validar token y permisos
    B->>D: Procesar operación autorizada
    D-->>B: Resultado
    B-->>F: Respuesta JSON
```

### Encabezado de autorización

Las solicitudes protegidas deben incluir el siguiente encabezado HTTP:

```http
Authorization: Bearer <TOKEN_JWT>
```

### Archivos principales de seguridad

| Archivo | Responsabilidad |
|---|---|
| Autenticacion.java | Generación, renovación y revocación de tokens |
| Seguridad.java | Configuración de Spring Security y validación JWT |
| Cuentas.java | Gestión de usuarios y BCrypt |
| Reglas.java | Validaciones y autorización por roles |
| Errores.java | Manejo de excepciones y respuestas HTTP |

## 👥 Roles del sistema

### Administrador

- Administrar usuarios.
- Asignar roles.
- Activar y desactivar cuentas.
- Gestionar citas y reprogramaciones.
- Resolver permisos laborales.
- Consultar información de gestión.

### Nutricionista

- Consultar su agenda.
- Confirmar citas asignadas.
- Registrar mediciones.
- Crear y actualizar fichas clínicas autorizadas.
- Registrar planes alimenticios.
- Solicitar permisos laborales.

### Paciente

- Registrarse e iniciar sesión.
- Solicitar citas.
- Cancelar y solicitar reprogramaciones.
- Confirmar asistencia.
- Consultar su historial clínico y planes alimenticios.

## 📖 Documentación de APIs con Swagger

Cada microservicio dispone de documentación interactiva mediante Swagger UI.

| Microservicio | Documentación |
|---|---|
| Pacientes | [Swagger 8081](http://localhost:8081/swagger-ui/index.html) |
| Nutricionistas | [Swagger 8082](http://localhost:8082/swagger-ui/index.html) |
| Citas | [Swagger 8083](http://localhost:8083/swagger-ui/index.html) |
| Fichas clínicas | [Swagger 8084](http://localhost:8084/swagger-ui/index.html) |
| Usuarios y autenticación | [Swagger 8085](http://localhost:8085/swagger-ui/index.html) |

También se puede consultar la especificación OpenAPI de cada servicio mediante `/v3/api-docs`.

## 🔗 Endpoints principales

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

### Pacientes y nutricionistas

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/pacientes | Consultar pacientes autorizados |
| POST | /api/pacientes | Crear paciente |
| PUT | /api/pacientes/{id} | Actualizar paciente |
| DELETE | /api/pacientes/{id} | Desactivar paciente |
| GET | /api/nutricionistas | Consultar profesionales |
| GET | /api/nutricionistas/catalogo | Consultar profesionales activos |
| POST | /api/nutricionistas | Crear nutricionista |
| PUT | /api/nutricionistas/{id} | Actualizar nutricionista |
| DELETE | /api/nutricionistas/{id} | Desactivar nutricionista |

### Citas médicas

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/citas | Consultar citas autorizadas |
| GET | /api/citas/{id} | Buscar cita |
| POST | /api/citas | Solicitar cita |
| PUT | /api/citas/{id} | Modificar solicitud pendiente |
| PATCH | /api/citas/{id}/accion | Cambiar estado |
| DELETE | /api/citas/{id} | Cancelar cita |
| GET | /api/citas/ocupados | Consultar horarios ocupados |

### Fichas clínicas

| Método | Endpoint | Descripción |
|---|---|---|
| GET | /api/fichas-clinicas | Consultar fichas autorizadas |
| GET | /api/fichas-clinicas/{id} | Buscar ficha |
| POST | /api/fichas-clinicas | Registrar ficha clínica |
| PUT | /api/fichas-clinicas/{id} | Actualizar mediciones |
| DELETE | /api/fichas-clinicas/{id} | Eliminar ficha con autorización administrativa |

## 📩 Ejemplo de solicitud de autenticación

```http
POST http://localhost:8085/api/auth/login
Content-Type: application/json
```

```json
{
  "correo": "admin@nutrivida.test",
  "clave": "REEMPLAZAR_CON_CLAVE_LOCAL"
}
```

La respuesta contiene el token JWT, los datos del usuario, el identificador de sesión y el tiempo de expiración.

Para probar los endpoints protegidos desde Swagger, utilizar el botón Authorize e introducir el token obtenido.

## 🧠 Reglas de negocio

- Validación de RUT chileno mediante dígito verificador.
- Validación de correos electrónicos únicos.
- Validación de teléfonos móviles chilenos.
- Edad mínima de registro de 14 años.
- Contraseñas de al menos ocho caracteres.
- Atención de lunes a viernes.
- Horarios disponibles entre las 09:00 y las 17:00 horas.
- Duración de cada consulta de 45 minutos.
- Restricción de citas duplicadas.
- Validación de disponibilidad de profesionales.
- Acceso restringido a información clínica.
- Cálculo automático del índice de masa corporal.
- Desactivación lógica de usuarios.
- Revocación de sesiones ante cambios de rol o contraseña.

## 📊 Códigos de respuesta HTTP

| Código | Significado |
|---|---|
| 200 | Operación exitosa |
| 201 | Registro creado correctamente |
| 204 | Operación completada sin contenido |
| 400 | Solicitud inválida |
| 401 | Autenticación requerida o token inválido |
| 403 | Permisos insuficientes |
| 404 | Recurso no encontrado |
| 409 | Conflicto de datos o disponibilidad |
| 500 | Error interno del servidor |

## 🧪 Pruebas de software

### Pruebas unitarias

Desde Git Bash:

```bash
sh mvnw test
```

### Compilación y verificación

```bash
sh mvnw clean verify
```

### Pruebas de integración

Con MySQL iniciado y los microservicios detenidos, ejecutar:

```bash
node iniciar.mjs --pruebas
```

Las pruebas utilizan una base de datos independiente denominada `nutrivida_ep3_pruebas`.

### Resultados verificados durante el desarrollo

| Tipo de prueba | Resultado |
|---|---|
| Pruebas unitarias JUnit | 3 exitosas |
| Comprobaciones HTTP de integración | 46 exitosas |
| Especificaciones OpenAPI verificadas | 5 |

Las comprobaciones incluyen autenticación, autorización, renovación de tokens, operaciones CRUD, restricciones por roles, disponibilidad de citas y privacidad de fichas clínicas.

## 👤 Usuarios de demostración

Durante la primera inicialización de una base vacía se generan las siguientes cuentas cuando la opción demo está habilitada.

| Rol | Correo |
|---|---|
| Administrador | admin@nutrivida.test |
| Paciente | paciente@nutrivida.test |
| Nutricionista | nutri@nutrivida.test |
| Nutricionista | nutri2@nutrivida.test |

Las contraseñas iniciales se generan aleatoriamente y se muestran en la terminal durante el arranque.

## ⚠️ Consideraciones de seguridad

El sistema almacena las claves de seguridad locales en:

```text
local/claves.json
```

Este archivo debe mantenerse privado y conservarse entre reinicios para mantener la validez de los tokens vigentes.

Los siguientes archivos y directorios se excluyen del repositorio mediante `.gitignore`:

- local/
- runtime/
- target/
- xampp.json
- .env

La configuración incluida está destinada al desarrollo académico local. Para un entorno de producción se deben configurar HTTPS, cookies seguras, credenciales restringidas y almacenamiento seguro de secretos.

## 🔗 Integración con el frontend

El frontend se ejecuta de manera predeterminada en:

http://localhost:3000

El backend permite las solicitudes locales autorizadas mediante configuración CORS.

- [Repositorio Frontend](https://github.com/MardedII/front_nutrivida)
- [Repositorio Backend](https://github.com/MardedII/back_nutrivida)

---

## 🎓 Información académica

- **Proyecto:** Clínica Nutricional NutriVida
- **Asignatura:** Desarrollo FullStack II
- **Código:** DSY1104
- **Evaluación:** Evaluación Final Transversal
- **Año:** 2026
