# Email JSON Extractor - Documentación Completa

## 1. Estructura del Proyecto

```
email-json-extractor/
├── backend/
│   ├── pom.xml                          # Configuración Maven y dependencias
│   ├── src/main/java/com/grupoconsiti/emailextractor/
│   │   ├── EmailExtractorApplication.java    # Punto de entrada Spring Boot
│   │   ├── config/
│   │   │   ├── SecurityConfig.java           # Configuración OAuth2 + Basic Auth
│   │   │   ├── CorsConfig.java               # Configuración CORS
│   │   │   └── OpenApiConfig.java            # Configuración Swagger/OpenAPI
│   │   ├── controller/
│   │   │   └── EmailController.java          # REST API endpoints
│   │   ├── dto/
│   │   │   ├── ApiResponseDTO.java           # Respuesta estándar API
│   │   │   ├── EmailDTO.java                 # Datos de email
│   │   │   ├── JsonAttachmentDTO.java        # Datos de adjunto JSON
│   │   │   ├── DownloadRequestDTO.java       # Request para descargar ZIP
│   │   │   ├── AuthRequestDTO.java           # Request de autenticación
│   │   │   └── AuthResponseDTO.java          # Response de autenticación
│   │   ├── service/
│   │   │   ├── EmailService.java             # Interface servicio email
│   │   │   ├── EmailServiceImpl.java         # Implementación IMAP
│   │   │   ├── GmailService.java             # Implementación Gmail API
│   │   │   ├── ZipService.java               # Interface servicio ZIP
│   │   │   └── ZipServiceImpl.java           # Implementación ZIP
│   │   ├── security/
│   │   │   ├── JwtService.java               # Servicio JWT (opcional)
│   │   │   └── EmailCredentials.java         # Modelo credenciales
│   │   └── exception/
│   │       ├── GlobalExceptionHandler.java   # Manejo global de errores
│   │       ├── EmailConnectionException.java # Excepción conexión
│   │       └── ResourceNotFoundException.java# Excepción recurso no encontrado
│   └── src/main/resources/
│       ├── application.yml                   # Configuración principal
│       ├── application-dev.yml               # Configuración desarrollo
│       └── static/
│           ├── index.html                    # Página de inicio/redirección
│           ├── login.html                    # Página de login OAuth2
│           ├── dashboard.html                # Dashboard principal (ACTIVO)
│           ├── dashboard-v2.html             # Dashboard versión anterior
│           └── diagnostico.html              # Página de diagnóstico
├── .env.example                              # Ejemplo variables de entorno
├── README.md                                 # Documentación básica
└── DOCUMENTACION.md                          # Este archivo
```

---

## 2. Descripción de Cada Archivo

### 2.1 Configuración

| Archivo | Función |
|---------|---------|
| `pom.xml` | Define dependencias Maven, versión Java 17, plugins de compilación |
| `application.yml` | Configuración OAuth2 Google, puerto 8080, credenciales |
| `SecurityConfig.java` | Configura OAuth2 login con Google, permite rutas públicas (login.html, css, js) |
| `CorsConfig.java` | Permite requests desde cualquier origen (desarrollo) |
| `OpenApiConfig.java` | Configura Swagger UI en `/swagger-ui.html` |

### 2.2 Controladores

| Archivo | Función |
|---------|---------|
| `EmailController.java` | REST API con endpoints: `/api/v1/emails`, `/api/v1/user`, `/api/v1/emails/{id}/attachments`, `/api/v1/emails/download` |

### 2.3 Servicios

| Archivo | Función |
|---------|---------|
| `GmailService.java` | Conecta con Gmail API usando OAuth2, lista emails, descarga adjuntos JSON |
| `EmailServiceImpl.java` | Alternativa IMAP para servidores de correo tradicionales |
| `ZipServiceImpl.java` | Crea archivos ZIP con los JSON seleccionados |

### 2.4 DTOs (Data Transfer Objects)

| Archivo | Función |
|---------|---------|
| `EmailDTO.java` | Representa un email: id, subject, from, to, fecha, attachments |
| `JsonAttachmentDTO.java` | Representa adjunto: id, filename, size, content, emailId |
| `ApiResponseDTO.java` | Respuesta estándar: status, message, data, pagination |
| `DownloadRequestDTO.java` | Request para ZIP: attachmentIds, attachments, zipFilename |

### 2.5 Frontend (Static)

| Archivo | Función |
|---------|---------|
| `login.html` | Botón "Iniciar sesión con Google" |
| `dashboard.html` | Lista emails, botones "Ver JSON", selección múltiple, descarga ZIP |
| `index.html` | Redirección automática a login o dashboard |

---

## 3. Flujo de Usuario

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           FLUJO DE USUARIO                                   │
└─────────────────────────────────────────────────────────────────────────────┘

1. AUTENTICACIÓN
   ┌──────────┐     ┌──────────────┐     ┌─────────────────┐
   │ Usuario  │────▶│  login.html  │────▶│  Google OAuth2  │
   └──────────┘     └──────────────┘     └─────────────────┘
                                                  │
                                                  ▼
                                         ┌───────────────┐
                                         │ Token OAuth2  │
                                         └───────────────┘
                                                  │
                                                  ▼
2. DASHBOARD                             ┌───────────────┐
                                         │ dashboard.html│
                                         └───────────────┘
                                                  │
                    ┌─────────────────────────────┼─────────────────────────────┐
                    ▼                             ▼                             ▼
           ┌──────────────┐             ┌──────────────┐             ┌──────────────┐
           │ GET /emails  │             │ Filtrar por  │             │ Seleccionar  │
           │ (primeros 10)│             │   fechas     │             │   correos    │
           └──────────────┘             └──────────────┘             └──────────────┘
                    │                                                        │
                    ▼                                                        ▼
3. VER JSON ┌──────────────┐                                        ┌──────────────┐
            │ Click "Ver   │                                        │ Click        │
            │   JSON"      │                                        │ "Descargar"  │
            └──────────────┘                                        └──────────────┘
                    │                                                        │
                    ▼                                                        ▼
            ┌────────────────────┐                              ┌────────────────────┐
            │ GET /emails/{id}/  │                              │ POST /emails/      │
            │    attachments     │                              │    download        │
            └────────────────────┘                              └────────────────────┘
                    │                                                        │
                    ▼                                                        ▼
            ┌──────────────┐                                        ┌──────────────┐
            │ GmailService │                                        │ ZipService   │
            │ descarga     │                                        │ crea ZIP     │
            │ contenido    │                                        └──────────────┘
            └──────────────┘                                                 │
                    │                                                        ▼
                    ▼                                               ┌──────────────┐
            ┌──────────────┐                                        │  Descarga    │
            │   Modal con  │                                        │  archivo.zip │
            │  JSON preview│                                        └──────────────┘
            └──────────────┘
```

---

## 4. Dependencias y APIs

### 4.1 Dependencias Maven Principales

| Dependencia | Versión | Función |
|-------------|---------|---------|
| `spring-boot-starter-web` | 3.2.1 | Framework web REST |
| `spring-boot-starter-security` | 3.2.1 | Seguridad y autenticación |
| `spring-boot-starter-oauth2-client` | 3.2.1 | Cliente OAuth2 para Google |
| `google-api-services-gmail` | v1-rev20220404 | API Gmail para leer correos |
| `google-api-client` | 2.2.0 | Cliente HTTP Google |
| `jakarta.mail` | 2.0.1 | API JavaMail (IMAP alternativo) |
| `springdoc-openapi` | 2.3.0 | Swagger/OpenAPI documentación |
| `jackson-databind` | (Spring) | Serialización JSON |
| `lombok` | 1.18.34 | Reducción de boilerplate |
| `jjwt` | 0.12.3 | Tokens JWT (opcional) |

### 4.2 APIs Externas

| API | Endpoint | Función |
|-----|----------|---------|
| **Google OAuth2** | `accounts.google.com/o/oauth2/v2/auth` | Autenticación usuario |
| **Gmail API** | `gmail.googleapis.com/gmail/v1/users/{userId}/messages` | Listar mensajes |
| **Gmail API** | `gmail.googleapis.com/gmail/v1/users/{userId}/messages/{id}` | Obtener mensaje completo |
| **Gmail API** | `gmail.googleapis.com/gmail/v1/users/{userId}/messages/{id}/attachments/{attachmentId}` | Descargar adjunto |

### 4.3 Endpoints REST Internos

| Método | Endpoint | Función |
|--------|----------|---------|
| `GET` | `/api/v1/user` | Info usuario autenticado |
| `GET` | `/api/v1/emails` | Listar emails con adjuntos JSON |
| `GET` | `/api/v1/emails?fromDate=X&toDate=Y` | Filtrar por fechas |
| `GET` | `/api/v1/emails/{emailId}/attachments` | Obtener adjuntos de un email |
| `GET` | `/api/v1/emails/{emailId}/attachments/{attachmentId}/preview` | Preview de un adjunto |
| `POST` | `/api/v1/emails/download` | Descargar ZIP con adjuntos seleccionados |
| `GET` | `/api/v1/health` | Estado del servicio |

---

## 5. Desacoplamiento Frontend-Backend

### 5.1 Arquitectura

```
┌─────────────────────────────────────────────────────────────────┐
│                        FRONTEND                                  │
│  (dashboard.html - JavaScript puro, sin framework)              │
│                                                                  │
│  ┌─────────────┐    ┌─────────────┐    ┌─────────────┐         │
│  │  fetch()    │    │  fetch()    │    │  fetch()    │         │
│  │ /api/v1/user│    │/api/v1/emails│   │.../download │         │
│  └──────┬──────┘    └──────┬──────┘    └──────┬──────┘         │
└─────────┼──────────────────┼──────────────────┼─────────────────┘
          │                  │                  │
          ▼                  ▼                  ▼
┌─────────────────────────────────────────────────────────────────┐
│                     REST API (JSON)                              │
│              Content-Type: application/json                      │
└─────────────────────────────────────────────────────────────────┘
          │                  │                  │
          ▼                  ▼                  ▼
┌─────────────────────────────────────────────────────────────────┐
│                        BACKEND                                   │
│                    (Spring Boot 3.2.1)                          │
│                                                                  │
│  ┌─────────────────┐                                            │
│  │EmailController  │◄─── Punto de entrada REST                  │
│  └────────┬────────┘                                            │
│           │                                                      │
│           ▼                                                      │
│  ┌─────────────────┐    ┌─────────────────┐                     │
│  │  GmailService   │    │  ZipService     │                     │
│  │  (OAuth2)       │    │  (crear ZIP)    │                     │
│  └────────┬────────┘    └─────────────────┘                     │
│           │                                                      │
│           ▼                                                      │
│  ┌─────────────────┐                                            │
│  │   Gmail API     │◄─── API Externa Google                     │
│  └─────────────────┘                                            │
└─────────────────────────────────────────────────────────────────┘
```

### 5.2 Formato de Respuesta API

Todas las respuestas usan `ApiResponseDTO`:

```json
{
  "status": "success",
  "message": "Operación exitosa",
  "data": [...],
  "total": 10,
  "page": 0,
  "size": 20,
  "timestamp": "2026-01-22T05:30:00"
}
```

### 5.3 Cómo Desacoplar Completamente

El frontend puede ejecutarse por separado:

1. **Opción 1: Servidor estático**
   ```bash
   # Servir frontend desde cualquier servidor
   npx serve backend/src/main/resources/static -p 3000
   ```

2. **Opción 2: Integrar en React/Vue/Angular**
   - Usar las mismas llamadas `fetch()` a `/api/v1/*`
   - Configurar proxy en desarrollo
   - CORS ya está habilitado en el backend

---

## 6. Plan de Pruebas con Otros Correos

### 6.1 Configurar Nuevas Cuentas de Prueba

#### Paso 1: Google Cloud Console
1. Ir a [console.cloud.google.com](https://console.cloud.google.com)
2. Agregar emails de prueba en **APIs & Services > OAuth consent screen > Test users**

#### Paso 2: Emails de Prueba Sugeridos
| Email | Propósito |
|-------|-----------|
| `prueba1@gmail.com` | Cuenta con muchos JSON (>100) |
| `prueba2@gmail.com` | Cuenta con JSON grandes (>1MB) |
| `prueba3@gmail.com` | Cuenta con JSON anidados/complejos |
| `prueba4@gmail.com` | Cuenta con caracteres especiales en nombres |

### 6.2 Escenarios de Prueba

| # | Escenario | Pasos | Resultado Esperado |
|---|-----------|-------|-------------------|
| 1 | **Carga rápida** | Login > Ver dashboard | Primeros 10 emails en <3 segundos |
| 2 | **Ver JSON** | Click "Ver JSON" en cualquier email | Modal muestra contenido JSON formateado |
| 3 | **Filtro fechas** | Seleccionar rango de fechas > Filtrar | Solo emails en ese rango |
| 4 | **Descargar 1** | Seleccionar 1 email > Descargar | ZIP con 1 JSON + manifest.json |
| 5 | **Descargar múltiples** | Seleccionar 5 emails > Descargar | ZIP con 5 JSONs + manifest.json |
| 6 | **JSON grande** | Email con JSON >1MB > Ver JSON | Muestra sin errores |
| 7 | **Sin JSON** | Email sin adjuntos JSON | No aparece en lista |
| 8 | **Sesión expirada** | Esperar 1 hora > Hacer acción | Redirige a login |

### 6.3 Comandos para Pruebas

```bash
# Compilar y ejecutar
cd backend
mvn clean package -DskipTests
java -jar target/email-json-extractor-1.0.0.jar

# Probar API directamente (requiere token)
curl -H "Authorization: Bearer TOKEN" http://localhost:8080/api/v1/emails

# Ver logs en tiempo real
tail -f logs/application.log
```

### 6.4 Crear Emails de Prueba

Para generar emails con JSON adjuntos:

1. **Usando Python:**
```python
import smtplib
from email.mime.multipart import MIMEMultipart
from email.mime.base import MIMEBase
from email import encoders
import json

# Crear JSON de prueba
test_json = {"test": "data", "numero": 123}

# Enviar email con adjunto
msg = MIMEMultipart()
msg['Subject'] = 'Test JSON Attachment'
msg['From'] = 'sender@gmail.com'
msg['To'] = 'receiver@gmail.com'

attachment = MIMEBase('application', 'json')
attachment.set_payload(json.dumps(test_json))
encoders.encode_base64(attachment)
attachment.add_header('Content-Disposition', 'attachment', filename='test.json')
msg.attach(attachment)

# Enviar via SMTP
```

2. **Manualmente:**
   - Crear archivo `.json` en tu PC
   - Enviarlo como adjunto desde Gmail web

---

## 7. Configuración para Producción

### 7.1 Variables de Entorno

```yaml
# application.yml para producción
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ${GOOGLE_CLIENT_ID}
            client-secret: ${GOOGLE_CLIENT_SECRET}
            redirect-uri: https://tu-dominio.com/login/oauth2/code/google

server:
  port: ${PORT:8080}
```

### 7.2 Despliegue

```bash
# Docker
docker build -t email-json-extractor .
docker run -p 8080:8080 -e GOOGLE_CLIENT_ID=xxx -e GOOGLE_CLIENT_SECRET=yyy email-json-extractor

# Jar directo
java -jar -Dspring.profiles.active=prod email-json-extractor-1.0.0.jar
```

---

## 8. Troubleshooting

| Problema | Causa | Solución |
|----------|-------|----------|
| "Ver JSON" muestra vacío | JAR no actualizado | Recompilar: `mvn clean package` |
| ZIP vacío | Nombres placeholder | Ya corregido en ZipServiceImpl |
| Error 500 en filtro fechas | Formato fecha incorrecto | Usar YYYY-MM-DD |
| Login loop infinito | Credenciales OAuth inválidas | Verificar client-id/secret |
| Emails no cargan | Token expirado | Cerrar sesión y volver a login |

---

**Última actualización:** 2026-01-22
**Versión:** 1.0.0
**Autor:** Claude + Usuario
