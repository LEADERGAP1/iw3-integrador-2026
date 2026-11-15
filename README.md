# Trabajo Integrador — Ingeniería Web III

Backend académico para gestionar órdenes de carga de gas líquido e integrar, mediante APIs REST, los procesos de SAP, TMS y el sistema de carga.

## Stack y requisitos

- Java; el entorno usado para las pruebas fue Java 21. El `pom.xml` declara `java.version` 17.
- Spring Boot 4.1.1, Spring Web MVC, Spring Data JPA e Hibernate.
- H2 en memoria como base configurada para ejecución local.
- Maven Wrapper y Springdoc OpenAPI 3.2.0.

No se requiere instalar Maven por separado.

## Ejecución local

La API ahora requiere login y JWT para las operaciones de negocio. Antes de iniciar, configurar `JWT_SECRET` y el usuario inicial según [la guía de autenticación](docs/AUTHENTICATION.md). Swagger y `POST /api/v1/login` siguen siendo públicos.

Desde la raíz del repositorio:

```bash
./mvnw spring-boot:run
```

En Windows también se puede usar `mvnw.cmd spring-boot:run`.

> `spring-boot:run` es el goal de Maven para iniciar la aplicación.

## Tests

```bash
./mvnw test
```

Resultado validado con autenticación: **19 tests, 0 fallos y 0 errores**; `mvn verify` también genera el JAR ejecutable. La suite usa H2 y claves aleatorias de prueba, sin requerir credenciales externas.

## OpenAPI / Swagger

- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- Especificación OpenAPI: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

## Postman

La colección exportable está en `postman/IW3 - Circuito integral.postman_collection.json`. En Postman, importá ese archivo desde **Import**, configurá `loginUsername` y `loginPassword` en un environment privado y ejecutá la colección completa con **Collection Runner**. El login captura `accessToken` y las solicitudes de negocio heredan Bearer. Ver [la guía de Postman y Newman](postman/README.md).

El circuito simula SAP (recepción de la orden), TMS (tara y password), el sistema de carga (activación, mediciones y cierre), TMS (pesaje final) y la consulta de conciliación. Se conservan las 11 solicitudes y 21 assertions originales; se agregan 5 solicitudes y 6 assertions de autenticación.

Resultado local con Newman sobre el JAR y H2: **16 requests, 27 assertions, 0 fallos**.

## APIs disponibles

El login es público. Las operaciones de negocio requieren JWT; las rutas con `{numeroOrden}` usan el número externo de integración.

| Método | Ruta | Operación |
|---|---|---|
| `POST` | `/api/v1/login` | Autenticar usuario y obtener JWT |
| `POST` | `/api/v1/orders` | Recibir una orden externa |
| `POST` | `/api/v1/orders/initial-weight` | Registrar pesaje inicial y generar password |
| `POST` | `/api/v1/orders/{numeroOrden}/activate` | Activar la carga |
| `POST` | `/api/v1/orders/{numeroOrden}/measurements` | Registrar una medición |
| `POST` | `/api/v1/orders/{numeroOrden}/close` | Cerrar la carga |
| `POST` | `/api/v1/orders/final-weight` | Registrar pesaje final |
| `GET` | `/api/v1/orders/{numeroOrden}/conciliation` | Consultar conciliación |

## Estructura relevante

```text
src/       Código y tests del backend
postman/   Colección y guía de ejecución
pom.xml    Configuración Maven y dependencias
mvnw       Maven Wrapper para Unix
mvnw.cmd   Maven Wrapper para Windows
```

---

Proyecto académico — Ingeniería Web III, IUA, 2026.
