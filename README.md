# Email JSON Extractor

Sistema completo para conectarse a una bandeja de correo electrónico vía IMAP, extraer todos los archivos JSON adjuntos de los correos, y permitir al operador descargarlos en un archivo ZIP.

## Características

- Conexión IMAP a servidores de correo (Gmail, Outlook, servidores propios)
- Extracción automática de archivos JSON adjuntos
- Interfaz web moderna y responsive
- Descarga múltiple de archivos en formato ZIP
- Autenticación Basic Auth y API Key
- Documentación interactiva con Swagger
- Frontend completamente desacoplado del backend (listo para integración con Odoo ERP)

## Tecnologías

### Backend
- Java 17
- Spring Boot 3.2+
- Maven
- Jakarta Mail (IMAP)
- Spring Security
- Springdoc OpenAPI (Swagger)
- Lombok

### Frontend
- HTML5
- CSS3
- JavaScript Vanilla (sin frameworks)

## Estructura del Proyecto

```
email-json-extractor/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/grupoconsiti/emailextractor/
│       │   │   ├── EmailExtractorApplication.java
│       │   │   ├── config/
│       │   │   ├── controller/
│       │   │   ├── service/
│       │   │   ├── dto/
│       │   │   └── exception/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── application-dev.yml
│       └── test/
└── frontend/
    ├── index.html
    ├── css/
    │   └── styles.css
    └── js/
        ├── app.js
        ├── api.js
        └── utils.js
```

## Requisitos Previos

### Para el Backend
- Java 17 o superior
- Maven 3.6+
- Cuenta de correo electrónico con acceso IMAP habilitado

### Para Gmail
1. Habilitar acceso IMAP en configuración de Gmail
2. Crear una "Contraseña de Aplicación" (App Password):
   - Ir a https://myaccount.google.com/apppasswords
   - Generar una nueva contraseña de aplicación
   - Usar esta contraseña en lugar de la contraseña regular

### Para Outlook/Hotmail
1. Habilitar acceso IMAP en configuración
2. Usar contraseña regular o generar contraseña de aplicación

## Instalación y Configuración

### 1. Clonar o descargar el proyecto

```bash
cd email-json-extractor
```

### 2. Configurar Variables de Entorno

Copiar el archivo de ejemplo y editarlo:

```bash
cp .env.example .env
```

Editar el archivo `.env` con tus credenciales:

```env
# Email IMAP Configuration
EMAIL_IMAP_HOST=imap.gmail.com
EMAIL_IMAP_PORT=993
EMAIL_USERNAME=tu-email@gmail.com
EMAIL_PASSWORD=tu-contraseña-de-app
EMAIL_FOLDER=INBOX

# API Security
API_USERNAME=admin
API_PASSWORD=admin123
API_KEY=secret-api-key-2024
```

### 3. Compilar el Backend

```bash
cd backend
mvn clean package
```

### 4. Ejecutar el Backend

#### Opción A: Con Maven

```bash
mvn spring-boot:run
```

#### Opción B: Con JAR

```bash
java -jar target/email-json-extractor-1.0.0.jar
```

#### Opción C: Con variables de entorno específicas

```bash
# Linux/Mac
export EMAIL_USERNAME=tu-email@gmail.com
export EMAIL_PASSWORD=tu-contraseña-de-app
mvn spring-boot:run

# Windows (PowerShell)
$env:EMAIL_USERNAME="tu-email@gmail.com"
$env:EMAIL_PASSWORD="tu-contraseña-de-app"
mvn spring-boot:run

# Windows (CMD)
set EMAIL_USERNAME=tu-email@gmail.com
set EMAIL_PASSWORD=tu-contraseña-de-app
mvn spring-boot:run
```

El backend estará disponible en: `http://localhost:8080`

### 5. Abrir el Frontend

Simplemente abrir el archivo `frontend/index.html` en un navegador web moderno.

Alternativamente, usar un servidor web local:

```bash
# Con Python 3
cd frontend
python -m http.server 3000

# Con Node.js (http-server)
npx http-server frontend -p 3000

# Con PHP
cd frontend
php -S localhost:3000
```

Frontend disponible en: `http://localhost:3000`

## Uso de la Aplicación

### 1. Iniciar Sesión

En la interfaz web:
1. Ingresar la URL del API: `http://localhost:8080/api/v1`
2. Usuario: `admin`
3. Contraseña: `admin123`
4. O usar API Key: `secret-api-key-2024`

### 2. Navegar por los Correos

- La tabla muestra todos los correos con archivos JSON adjuntos
- Usar los filtros de fecha para buscar correos específicos
- Hacer clic en "Ver" para expandir y ver los adjuntos de un correo

### 3. Seleccionar y Descargar

1. Seleccionar archivos JSON individualmente
2. O usar "Seleccionar Todos" para seleccionar todos los archivos visibles
3. Hacer clic en "Descargar ZIP" para generar y descargar el archivo

### 4. Vista Previa

Hacer clic en "Vista Previa" en cualquier archivo JSON para ver su contenido formateado.

## API REST - Documentación

### Swagger UI

Una vez que el backend esté ejecutándose, acceder a la documentación interactiva:

```
http://localhost:8080/swagger-ui.html
```

### Endpoints Principales

#### Health Check
```http
GET /api/v1/health
```

Respuesta:
```json
{
  "status": "success",
  "data": {
    "status": "OK",
    "emailConnected": true,
    "timestamp": "2024-01-16T10:30:00"
  }
}
```

#### Listar Correos
```http
GET /api/v1/emails?page=0&size=20&fromDate=2024-01-01T00:00:00&toDate=2024-12-31T23:59:59
```

#### Obtener Adjuntos de un Correo
```http
GET /api/v1/emails/{emailId}/attachments
```

#### Vista Previa de Adjunto
```http
GET /api/v1/emails/{emailId}/attachments/{attachmentId}/preview
```

#### Descargar ZIP
```http
POST /api/v1/emails/download
Content-Type: application/json

{
  "attachmentIds": ["id1", "id2", "id3"],
  "zipFilename": "mis-archivos",
  "includeManifest": true
}
```

### Autenticación

La API soporta dos métodos de autenticación:

#### 1. Basic Authentication
```http
Authorization: Basic YWRtaW46YWRtaW4xMjM=
```

#### 2. API Key
```http
X-API-KEY: secret-api-key-2024
```

## Configuración Avanzada

### Cambiar Puerto del Servidor

En `application.yml` o como variable de entorno:

```yaml
server:
  port: 9090
```

```bash
java -jar -Dserver.port=9090 email-json-extractor-1.0.0.jar
```

### Configurar Diferentes Carpetas de Correo

```yaml
email:
  imap:
    folder: "INBOX/Subfolder"
```

### Deshabilitar Seguridad (Solo para desarrollo)

```yaml
api:
  security:
    enabled: false
```

### Configurar CORS

```yaml
cors:
  allowed-origins: "http://localhost:3000,https://mi-dominio.com"
  allowed-methods: "GET,POST,PUT,DELETE,OPTIONS"
```

## Integración con Odoo ERP

El frontend está completamente desacoplado y se comunica con el backend únicamente vía API REST. Para integrarlo con Odoo:

### Opción 1: Backend Standalone + Módulo Odoo Frontend

1. Mantener el backend Java ejecutándose como servicio independiente
2. Crear un módulo Odoo que incluya el frontend (HTML/CSS/JS)
3. El frontend se conectará al backend Java vía API REST

### Opción 2: Proxy desde Odoo

1. Configurar un controlador Odoo que haga de proxy
2. El controlador Odoo redirige las peticiones al backend Java
3. Frontend integrado en vistas Odoo

### Opción 3: Reimplementación en Python

1. Usar el backend Java como referencia
2. Reimplementar la lógica en Python/Odoo
3. Usar las mismas bibliotecas (imaplib, zipfile)

## Solución de Problemas

### Error de Conexión IMAP

**Problema:** `javax.mail.AuthenticationFailedException`

**Soluciones:**
- Verificar que el acceso IMAP esté habilitado
- Para Gmail: Usar contraseña de aplicación, no contraseña regular
- Verificar que las credenciales sean correctas
- Verificar firewall y configuración de red

### Error de CORS

**Problema:** `Access to fetch at 'http://localhost:8080' ... blocked by CORS policy`

**Solución:**
```yaml
cors:
  allowed-origins: "*"
```

### Puerto en Uso

**Problema:** `Port 8080 is already in use`

**Solución:**
```bash
# Cambiar puerto
java -jar -Dserver.port=9090 email-json-extractor-1.0.0.jar

# O encontrar y matar el proceso
# Linux/Mac
lsof -ti:8080 | xargs kill -9

# Windows
netstat -ano | findstr :8080
taskkill /PID <PID> /F
```

### No se Encuentran Correos

**Verificar:**
1. Que existan correos con archivos .json adjuntos en la carpeta configurada
2. Que el filtro de fechas no esté excluyendo los correos
3. Revisar los logs del backend para errores

## Logs y Debugging

Los logs del backend se imprimen en la consola. Para más detalle:

```yaml
logging:
  level:
    root: INFO
    com.grupoconsiti.emailextractor: DEBUG
    jakarta.mail: DEBUG
```

## Consideraciones de Seguridad

### Producción
1. **Cambiar credenciales por defecto**
2. **Usar HTTPS** en lugar de HTTP
3. **Configurar CORS** con orígenes específicos
4. **Usar variables de entorno** para credenciales sensibles
5. **Implementar rate limiting** si es necesario
6. **Configurar SSL/TLS** para la conexión IMAP

### Credenciales
- Nunca commitear credenciales en Git
- Usar variables de entorno o servicios de gestión de secretos
- Rotar contraseñas y API keys regularmente

## Pruebas

### Probar la Conexión IMAP

```bash
curl -u admin:admin123 http://localhost:8080/api/v1/health
```

### Probar Listado de Correos

```bash
curl -u admin:admin123 "http://localhost:8080/api/v1/emails?page=0&size=10"
```

### Probar con API Key

```bash
curl -H "X-API-KEY: secret-api-key-2024" http://localhost:8080/api/v1/emails
```

## Mantenimiento

### Backup de Configuración
- Hacer backup de archivos `.env` y `application.yml`
- Documentar configuraciones personalizadas

### Actualizaciones
```bash
cd backend
mvn clean package
# Reiniciar el servicio
```

## Soporte y Contribuciones

Para reportar problemas o solicitar funcionalidades:
- Crear un issue en el repositorio
- Contactar al equipo de desarrollo

## Licencia

Copyright © 2024 Grupo Consiti. Todos los derechos reservados.

## Autor

Desarrollado por Grupo Consiti

---

**Versión:** 1.0.0
**Última actualización:** Enero 2024
