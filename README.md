# FotoYa Backend — REST API

API RESTful stateless desarrollada con **Java 17 LTS** y **Spring Boot 3.2.5** para la comercialización de fotografía profesional. Permite a fotógrafos gestionar galerías privadas o públicas con marca de agua dinámica, procesar pagos mediante **Mercado Pago Checkout Pro** sin registro obligatorio del comprador (*Guest Checkout*) y entregar archivos originales en alta resolución mediante enlaces temporales cifrados.

---

## Arquitectura y Decisiones Técnicas

El proyecto sigue una **arquitectura en capas (N-Tier)** desacoplada por interfaces de servicio y DTOs específicos por contexto (público vs. administrativo):

1. **Seguridad Híbrida (`Stateless` + `Guest Checkout`):**
   - La gestión de catálogo, precios, PINs y órdenes administrativas está protegida con **Spring Security 6** y **JWT (`ROLE_PHOTOGRAPHER`)** con doble perímetro (reglas de `SecurityFilterChain` + `@PreAuthorize`).
   - El flujo de compra del cliente final es público sin fricción de registro, resguardado por códigos de acceso (`accessCode`), desbloqueo opcional por PIN y validación de doble factor (`orderNumber` + `email`) para obtener el token de descarga.
2. **Almacenamiento Offloaded & Watermarking Dinámico:**
   - Las fotografías originales se almacenan intactas en **Cloudinary** sin consumir disco local del servidor.
   - Las vistas previas públicas se generan *on-the-fly* mediante URLs firmadas criptográficamente con una marca de agua centrada al **40% del ancho de la imagen** (`w_0.4, fl_relative, c_scale, opacity: 55, color: white, gravity: center`).
3. **Integración Mercado Pago Checkout Pro (`sdk-java:3.7.0`):**
   - Cálculo de totales e ítems exclusivamente en el servidor.
   - Soporte para **Webhook IPN/v2** con validación de firma **HMAC-SHA256** y verificación directa del pago vía `PaymentClient` (validando estado `approved`, monto `>= totalAmount` y moneda).
4. **Entrega por Streaming (`StreamingResponseBody`):**
   - La descarga de originales (imagen individual o archivo `.ZIP` generado al vuelo para compras múltiples) se transmite por streaming directo hacia la respuesta HTTP sin cargar paquetes completos en memoria RAM.
   - Los enlaces de descarga tienen vigencia de **48 horas** y un límite máximo de **10 descargas** por orden con auditoría básica.
5. **Protección contra Abuso y Fugas:**
   - *Rate Limiting* por IP con **Bucket4j** (caché LRU acotada en memoria).
   - Validación de archivos por *magic bytes* reales (límite `50MB`) y protección anti-SSRF al recuperar recursos remotos.
   - Manejo centralizado de excepciones (`@RestControllerAdvice`) con `errorId` único sin exposición de *stacktraces*.

---

## Stack Tecnológico

| Componente | Tecnología |
| :--- | :--- |
| **Lenguaje** | Java 17 LTS |
| **Framework** | Spring Boot 3.2.5 (Web, Security, Data JPA, Validation) |
| **Build & Dependencias** | Apache Maven |
| **Base de Datos** | MySQL 8.0+ (`Hibernate ddl-auto=update`) |
| **Media & CDN** | Cloudinary Java SDK (`1.36.0`) |
| **Pasarela de Pagos** | Mercado Pago Java SDK (`3.7.0` — Checkout Pro) |
| **Rate Limiting** | Bucket4j |
| **Testing** | JUnit 5, Mockito, AssertJ |

---

## Estructura del Proyecto

```text
foto-ya/
├── pom.xml
├── .gitignore
├── .env.example
├── README.md
└── src/
    ├── main/
    │   ├── java/com/fotoya/backend/
    │   │   ├── FotoYaBackendApplication.java
    │   │   ├── config/
    │   │   │   ├── CloudinaryConfig.java
    │   │   │   ├── CorsConfig.java
    │   │   │   ├── DataInitializer.java
    │   │   │   └── MercadoPagoConfig.java
    │   │   ├── controller/
    │   │   │   ├── AlbumController.java
    │   │   │   ├── AuthController.java
    │   │   │   ├── DownloadController.java
    │   │   │   ├── OrderController.java
    │   │   │   ├── PaymentWebhookController.java
    │   │   │   └── PhotoController.java
    │   │   ├── dto/
    │   │   │   ├── AlbumCheckoutRequestDto.java
    │   │   │   ├── AlbumCheckoutResponseDto.java
    │   │   │   ├── AlbumCreateRequestDto.java
    │   │   │   ├── AlbumPublicResponseDto.java
    │   │   │   ├── AlbumResponseDto.java
    │   │   │   ├── AlbumUnlockRequestDto.java
    │   │   │   ├── ApiResponseDto.java
    │   │   │   ├── AuthLoginRequestDto.java
    │   │   │   ├── AuthRegisterRequestDto.java
    │   │   │   ├── AuthResponseDto.java
    │   │   │   ├── CheckoutRequestDto.java
    │   │   │   ├── CheckoutResponseDto.java
    │   │   │   ├── DownloadDetailsResponseDto.java
    │   │   │   ├── OrderItemResponseDto.java
    │   │   │   ├── OrderResponseDto.java
    │   │   │   ├── PhotoPublicResponseDto.java
    │   │   │   └── PhotoResponseDto.java
    │   │   ├── exception/
    │   │   │   ├── AlbumConflictException.java
    │   │   │   ├── FileUploadException.java
    │   │   │   ├── GlobalExceptionHandler.java
    │   │   │   ├── PaymentException.java
    │   │   │   └── ResourceNotFoundException.java
    │   │   ├── model/
    │   │   │   ├── Album.java
    │   │   │   ├── Order.java
    │   │   │   ├── OrderItem.java
    │   │   │   ├── OrderStatus.java
    │   │   │   ├── Photo.java
    │   │   │   └── User.java
    │   │   ├── repository/
    │   │   │   ├── AlbumRepository.java
    │   │   │   ├── OrderItemRepository.java
    │   │   │   ├── OrderRepository.java
    │   │   │   ├── PhotoRepository.java
    │   │   │   └── UserRepository.java
    │   │   ├── security/
    │   │   │   ├── JwtAuthenticationEntryPoint.java
    │   │   │   ├── JwtAuthenticationFilter.java
    │   │   │   ├── JwtUtils.java
    │   │   │   ├── RateLimitingFilter.java
    │   │   │   ├── SecurityConfig.java
    │   │   │   └── UserDetailsServiceImpl.java
    │   │   └── service/
    │   │       ├── AlbumService.java
    │   │       ├── AuthService.java
    │   │       ├── CloudinaryService.java
    │   │       ├── MercadoPagoService.java
    │   │       ├── OrderService.java
    │   │       ├── PhotoService.java
    │   │       └── impl/
    │   │           ├── AlbumServiceImpl.java
    │   │           ├── AuthServiceImpl.java
    │   │           ├── CloudinaryServiceImpl.java
    │   │           ├── MercadoPagoServiceImpl.java
    │   │           ├── OrderServiceImpl.java
    │   │           └── PhotoServiceImpl.java
    │   └── resources/
    │       ├── application.yml
    │       ├── application-dev.yml
    │       ├── application-prod.yml
    │       └── schema.sql
    └── test/
        └── java/com/fotoya/backend/service/
            ├── AlbumServiceTest.java
            ├── OrderServiceTest.java
            └── PhotoServiceTest.java
```

---

## Configuración e Instalación

### 1. Requisitos previos
- **Java 17+**
- **Maven 3.8+**
- **MySQL 8.0+**
- Cuentas en **Cloudinary** y **Mercado Pago Developers**

### 2. Variables de entorno (Desarrollo local)
El proyecto soporta perfiles `dev` (por defecto) y `prod` mediante `application.yml`, e importa automáticamente un archivo `.env` local (ignorado por Git).

Copia la plantilla incluida y completa tus credenciales:
```bash
cp .env.example .env
```

Variables configurables:
```properties
# Base de datos
DB_URL=jdbc:mysql://localhost:3306/fotoya_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=America/Argentina/Buenos_Aires&allowPublicKeyRetrieval=true
DB_USERNAME=user
DB_PASSWORD=password

# Seguridad & CORS
JWT_SECRET=clave_secreta_de_al_menos_256_bits
APP_CORS_ALLOWED_ORIGINS=http://localhost:4200,http://localhost:3000

# Cloudinary
CLOUDINARY_CLOUD_NAME=tu_cloud_name
CLOUDINARY_API_KEY=tu_api_key
CLOUDINARY_API_SECRET=tu_api_secret

# Mercado Pago
MP_ACCESS_TOKEN=APP_USR-tu_access_token
MP_WEBHOOK_SECRET=tu_webhook_secret
MP_SUCCESS_URL=http://localhost:3000/pago/exitoso
MP_PENDING_URL=http://localhost:3000/pago/pendiente
MP_FAILURE_URL=http://localhost:3000/pago/fallido
MP_WEBHOOK_URL=http://localhost:8080/api/v1/payments/webhook
MP_CURRENCY_ID=ARS
```

> En producción (`SPRING_PROFILES_ACTIVE=prod`), todas las credenciales sensibles se inyectan obligatoriamente como variables de entorno del proveedor cloud (ej. Render).

### 3. Compilación, Tests y Ejecución

```bash
# Compilar el proyecto
mvn clean compile

# Ejecutar suite de pruebas unitarias
mvn test

# Iniciar el servidor (puerto 8080 por defecto)
mvn spring-boot:run

# Empaquetar y ejecutar JAR
mvn package -DskipTests
java -jar target/fotoya-backend-0.0.1-SNAPSHOT.jar
```

---

## Endpoints de la API REST

### Autenticación (`/api/v1/auth`)
| Método | Endpoint | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/auth/login` | Público | Autentica al fotógrafo y devuelve un token JWT Bearer. |
| `POST` | `/api/v1/auth/register` | JWT (`ROLE_PHOTOGRAPHER`) | Registra un nuevo fotógrafo en la plataforma. |

### Álbumes y Galerías (`/api/v1/albums`)
| Método | Endpoint | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/albums/code/{accessCode}` | Público | Consulta pública de galería por `accessCode`. Si tiene PIN, retorna `isLocked: true` y lista de fotos vacía. |
| `POST` | `/api/v1/albums/code/{accessCode}/unlock` | Público | Desbloquea un álbum protegido enviando `{ "pin": "..." }`. |
| `GET` | `/api/v1/albums` | JWT | Lista álbumes (filtros opcionales `?photographer=`, `?title=`, `?search=`). |
| `POST` | `/api/v1/albums` | JWT | Crea un álbum vacío y genera un `accessCode` único. |
| `POST` | `/api/v1/albums/with-photos` | JWT | Crea un álbum y sube múltiples fotos en una sola petición (`multipart/form-data`). |
| `POST` | `/api/v1/albums/{albumId}/photos/add` | JWT | Agrega fotos a un álbum existente manteniendo numeración correlativa. |
| `PATCH` | `/api/v1/albums/{identifier}/price` | JWT | Actualiza el precio por defecto del álbum y de todas sus fotos. |
| `PATCH` | `/api/v1/albums/{identifier}/pin` | JWT | Configura, actualiza o remueve (`null`) el PIN de acceso del álbum. |
| `DELETE` | `/api/v1/albums/{id}` | JWT | Elimina el álbum. |
| `DELETE` | `/api/v1/albums/{accessCode}/photos/{photoId}` | JWT | Elimina una foto puntual del álbum (MySQL + Cloudinary). |
| `DELETE` | `/api/v1/albums/{accessCode}/photos/batch` | JWT | Eliminación en lote enviando `[id1, id2, ...]`. |

### Fotografías (`/api/v1/photos`)
| Método | Endpoint | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/photos` | JWT | Sube una fotografía individual (`multipart/form-data`). |
| `GET` | `/api/v1/photos` | JWT | Lista el catálogo completo con filtros opcionales (`?photographer=`, `?albumCode=`). |
| `GET` | `/api/v1/photos/{id}` | JWT | Obtiene el detalle de una foto con su `watermarkedUrl`. |
| `GET` | `/api/v1/photos/{id}/original` | JWT | Genera una URL firmada efímera (5 min) del archivo original sin marca de agua. |
| `PATCH` | `/api/v1/photos/{id}/price` | JWT | Actualiza el precio individual de una fotografía. |
| `DELETE` | `/api/v1/photos/{id}` | JWT | Elimina una fotografía de MySQL y Cloudinary. |
| `DELETE` | `/api/v1/photos/batch` | JWT | Elimina múltiples fotografías por arreglo de IDs. |

### Órdenes y Checkout (`/api/v1/orders`)
| Método | Endpoint | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/orders/checkout` | Público | Crea orden `PENDING` para `{ buyerEmail, buyerName, photoIds }` y genera preferencia en Mercado Pago. |
| `POST` | `/api/v1/orders/checkout/album/{accessCode}` | Público | Compra del álbum completo con **10% de descuento** automático. |
| `GET` | `/api/v1/orders/{orderNumber}?email=...` | Público (2FA) | Consulta el estado de la orden; si está `APPROVED` y el `email` coincide, habilita `downloadToken` y `downloadUrl`. |
| `GET` | `/api/v1/orders/buyer?email=...&orderNumber=...` | Público (2FA) | Verifica y retorna el detalle de la orden validando correo y número de orden. |
| `GET` | `/api/v1/orders/admin` | JWT | Listado completo de órdenes para administración del fotógrafo. |

### Pagos y Descargas (`/api/v1/payments` & `/api/v1/orders/download`)
| Método | Endpoint | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `POST` / `GET` | `/api/v1/payments/webhook` | Público (MP) | Receptor de notificaciones IPN / Webhook v2 con verificación HMAC-SHA256. Responde `{ "status": "ok" }` sin exponer tokens. |
| `GET` | `/api/v1/payments/verify/{paymentId}` | Público | Sincroniza el estado del pago contra la API de Mercado Pago y actualiza la orden. Retorna `{ status, orderNumber, paymentId }` sin exponer `downloadToken`. |
| `GET` | `/api/v1/orders/download/{downloadToken}/details` | Público (Token) | Metadatos del paquete de descarga (conteo, resolución, expiración e identidad enmascarada). |
| `GET` | `/api/v1/orders/download/{downloadToken}` | Público (Token) | Descarga por streaming de la foto original o paquete `.ZIP` (`FotoYa-{orderNumber}.zip`). |

---

## Flujo Completo End-to-End (Sandbox Mercado Pago)

```text
1. GET  /api/v1/albums/code/{accessCode}            → El cliente visualiza fotos con marca de agua (y desbloquea con PIN si aplica)
2. POST /api/v1/orders/checkout                     → Crea orden PENDING; guardar "orderNumber" y "sandboxCheckoutUrl"
3. Navegador (incógnito)                            → Abrir "sandboxCheckoutUrl" y completar el pago de prueba
4. GET  /api/v1/payments/verify/{paymentId}         → Sincroniza el pago contra Mercado Pago y aprueba la orden (en prod lo hace el webhook)
5. GET  /api/v1/orders/{orderNumber}?email=...      → Valida doble factor y obtiene "downloadToken" / "downloadUrl"
6. GET  /api/v1/orders/download/{downloadToken}     → Descarga por streaming la foto original o el .ZIP sin marca de agua
```

---

## Reglas de Negocio Relevantes

- **Resolución de precios en checkout:** `photo.price` → `album.defaultPhotoPrice` → fallback `$1000.00` (con validación estricta `> 0`).
- **Descarga temporal:** Token criptográfico de 32 caracteres hexadecimales, válido por **48 horas** y hasta **10 descargas** por orden.
- **Comprobante en Mercado Pago:** Los ítems se envían formateados como `"[Título] : [Fotógrafo] (Álbum: [Álbum])"` con descriptor `"FOTOYA"`.
- **Entorno local vs. Producción:** En `localhost`, Mercado Pago no admite `auto_return` ni alcanza URLs locales para webhooks; ambas opciones se habilitan automáticamente al configurar URLs públicas HTTPS.

## PRUEBA DE CI GITHUB 2
