# Login y JWT

El login de usuarios es independiente de la clave de activación de una orden. Esta última sigue generándose en el pesaje inicial y validándose en la activación de carga, sin cambios.

## Arquitectura y revisión previa

El proyecto declara Java 17 y Spring Boot 4.1.1; se verificó con Java 21.0.12. Conserva Web MVC, JPA/Hibernate, Lombok, MySQL, H2 y Springdoc 3.2.0. La configuración versionada usa H2 en memoria; MySQL se configura externamente. No había configuración de seguridad ni endpoints de salud.

Se revisaron las nueve clases solicitadas del [repositorio del profesor](https://github.com/magm3333/iw3_2026/tree/main/iw3/src/main/java/ar/edu/iua/iw3): `AuthRestController`, `SecurityConfiguration`, `CustomAuthenticationManager`, `JWTAuthorizationFilter`, `User`, `UserRepository`, `UserBusiness`, `AuthConstants` y `OpenApiConfig`.

Se conservó el concepto de usuario persistido, BCrypt, login, firma JWT y Bearer en Swagger. Se usan `DaoAuthenticationProvider`, `ProviderManager` y el filtro Bearer del Resource Server de Spring Security en lugar de implementar un manager y filtro manuales. No se copiaron roles, secreto fijo, HTTP Basic, token por query string, endpoints de demostración ni políticas CORS abiertas. Referencia: [Resource Server JWT de Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html).

Archivos nuevos, bajo `src/main/java/ar/edu/iua/iw3/`:

- `model/User.java`, `model/persistence/UserRepository.java`: tabla `usuarios`, username único y hash BCrypt. El password tiene `@JsonIgnore`.
- `business/IUserBusiness.java`, `business/impl/UserBusinessImpl.java`: carga de usuarios para Security y creación inicial.
- `business/IAuthBusiness.java`, `business/impl/AuthBusinessImpl.java`: validación de entrada, autenticación y emisión de tokens.
- `security/JwtProperties.java`, `security/JwtService.java`, `security/SecurityConfiguration.java`: configuración externa, firma, validación y filtro de seguridad.
- `web/dto/LoginRequestDTO.java`, `web/dto/LoginResponseDTO.java`, `web/controller/AuthRestController.java`: contrato REST de login.
- `config/InitialUserInitializer.java`, `config/OpenApiConfig.java`: bootstrap optativo y documentación Bearer.

Se modifican `pom.xml`, `application.properties`, `.gitignore`, la colección y guía Postman, `README.md` y el test de contexto. Se agregan tests de integración de seguridad y su configuración de H2 aislada. No se modifican los servicios ni controllers de negocio existentes.

## Variables de entorno

| Variable | Uso |
| --- | --- |
| `JWT_SECRET` | Obligatoria: Base64 de al menos 32 bytes aleatorios. Sin valor predeterminado. |
| `JWT_EXPIRATION_SECONDS` | Entero positivo; por defecto `3600`. |
| `APP_BOOTSTRAP_ENABLED` | Por defecto `false`. Habilita la creación inicial al arrancar. |
| `APP_BOOTSTRAP_USERNAME` | Nombre del usuario inicial; obligatorio si bootstrap está habilitado. Máximo 100 caracteres, sin espacios en los extremos. |
| `APP_BOOTSTRAP_PASSWORD` | Contraseña inicial externa, al menos 12 caracteres y hasta 72 bytes UTF-8. |

No guardar claves ni contraseñas en Git. Spring Boot no carga un archivo `.env` automáticamente: hay que exportar las variables o inyectarlas mediante el mecanismo de ejecución del contenedor. La aplicación falla al arrancar si la clave JWT falta, no es Base64 o es demasiado corta.

## Crear el usuario inicial y ejecutar en desarrollo

En PowerShell, desde la raíz del proyecto:

```powershell
$jwtBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($jwtBytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes)
$env:APP_BOOTSTRAP_ENABLED = 'true'
$env:APP_BOOTSTRAP_USERNAME = Read-Host 'Nombre de usuario inicial'
$securePassword = Read-Host 'Contraseña inicial (12 caracteres como mínimo)' -AsSecureString
$env:APP_BOOTSTRAP_PASSWORD = [System.Net.NetworkCredential]::new('', $securePassword).Password
.\mvnw.cmd spring-boot:run
```

En Bash:

```bash
export JWT_SECRET="$(openssl rand -base64 32)"
export APP_BOOTSTRAP_ENABLED=true
read -r -p 'Usuario inicial: ' APP_BOOTSTRAP_USERNAME
export APP_BOOTSTRAP_USERNAME
read -r -s -p 'Contraseña inicial (12 caracteres como mínimo): ' APP_BOOTSTRAP_PASSWORD
export APP_BOOTSTRAP_PASSWORD
printf '\n'
./mvnw spring-boot:run
```

El inicializador crea el usuario solamente si no existe. Repetir el arranque no cambia su hash ni restablece su contraseña. No hay endpoint de registro público. Las contraseñas y hashes no se registran en logs.

Después de provisionar una base persistente, arrancar con `APP_BOOTSTRAP_ENABLED=false` y retirar `APP_BOOTSTRAP_PASSWORD` del entorno. H2 en memoria pierde usuarios y órdenes al detener el proceso: en desarrollo se puede mantener el bootstrap habilitado para recrear el usuario en cada arranque. Mantener estable la clave JWT entre reinicios; cambiarla invalida todos los tokens emitidos con la anterior.

Si el wrapper de Windows falla con `Cannot start maven from wrapper` / `NullArray`, es un problema previo a la compilación. Puede utilizarse un Maven instalado (`mvn`) o el `bin/mvn.cmd` de la distribución descargada en `.m2/wrapper/dists`, con `-Dmaven.repo.local=<ruta de caché accesible>`. No es necesario cambiar la versión de Java del proyecto para este cambio.

## Flujo de autenticación

1. `POST /api/v1/login` recibe JSON con `username` y `password`.
2. `AuthBusinessImpl` entrega las credenciales al `AuthenticationManager`.
3. `DaoAuthenticationProvider` carga el hash mediante `UserBusinessImpl` y `UserRepository`. `BCryptPasswordEncoder` usa `matches`, nunca una comparación de texto plano. Los hashes se crean con sal aleatoria y costo 12.
4. Si las credenciales son correctas, `JwtService` emite un JWT HS256 con `sub` (username), `iss` (`iw3-integrador`), `iat` y `exp`. No incluye contraseñas, hashes ni roles.
5. La respuesta HTTP 200 contiene `accessToken`, `tokenType: "Bearer"` y `expiresIn` en segundos. Usa `Cache-Control: no-store`. Contraseña incorrecta, usuario inexistente o credenciales vacías producen el mismo HTTP 401 y mensaje genérico. Un JSON mal formado produce HTTP 400.
6. Cada solicitud de negocio requiere `Authorization: Bearer <accessToken>`. El filtro estándar verifica firma HS256, emisor, identidad y expiración (sin tolerancia adicional al vencimiento). Un token ausente, alterado, vencido o inválido obtiene HTTP 401 antes de ejecutar el controller.

La configuración es sin estado; no crea sesión, formulario de login ni HTTP Basic. No hay roles ni permisos diferenciados. CSRF se desactiva porque la autenticación se envía mediante Bearer, no mediante cookies. No se amplía CORS porque no hay un frontend solicitado.

Son públicos únicamente `POST /api/v1/login`, `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs` y `/v3/api-docs/**`. El despacho interno de errores conserva la respuesta de error de Spring. No se publica la consola H2 ni se agregan rutas de salud.

Los JWT son autocontenidos: no existe logout con revocación ni refresh token en este alcance. Un token válido conserva su vigencia hasta `exp`, incluso si se cambia una contraseña o se elimina el usuario. Ante compromiso, rotar la clave invalida los tokens existentes. Evitar registrar cuerpos de login o cabeceras Authorization en proxies, herramientas APM o logs de diagnóstico.

## Probar desde Swagger

1. Configurar el entorno, crear el usuario e iniciar el backend.
2. Abrir `http://localhost:8080/swagger-ui.html`.
3. Ejecutar `POST /api/v1/login` con las credenciales del usuario inicial.
4. Copiar `accessToken`, pulsar **Authorize** y pegar solamente el token (Swagger agrega `Bearer`).
5. Ejecutar los endpoints de órdenes, pesajes, carga y conciliación. Están documentados con el esquema global `bearerAuth` y respuesta 401; el login está exento de ese requisito.

La password que devuelve el pesaje inicial es la clave de activación de la orden; no es la contraseña del usuario.

## Postman y Newman

Ver [la guía de Postman](../postman/README.md). La colección conserva las once solicitudes y sus veintiuna assertions funcionales; agrega cinco solicitudes de autenticación. El login guarda `accessToken` y todas las solicitudes de negocio heredan Bearer. Los casos negativos usan `noauth` o un token inválido local y no cambian el token capturado.

Usar un environment privado y no versionado con `loginUsername` y `loginPassword`. Se puede ejecutar con:

```bash
newman run 'postman/IW3 - Circuito integral.postman_collection.json' \
  -e postman/desarrollo.local.json
```

No publicar exports con tokens ni contraseñas. La colección deja las credenciales y `accessToken` vacíos. Para probar otra instancia, cambiar `baseUrl` en el environment privado.

## Validación automatizada

```bash
./mvnw test
./mvnw -DskipTests package
```

Los tests generan clave y contraseña aleatorias, deshabilitan el bootstrap y fuerzan H2 en memoria, sin utilizar MySQL ni secretos del entorno. Verifican login válido, contraseñas incorrectas, usuario inexistente, ausencia de JWT, JWT inválido, alterado, vencido, sin expiración o con otro emisor; acceso válido; Swagger público; BCrypt, protección del hash e inicialización idempotente. También ejecutan por HTTP las once solicitudes funcionales de la colección y verifican estados, rechazos de mediciones y conciliación de 500 kg para sus datos de prueba. Se mantienen los tests existentes.

Resultado local del 14 de noviembre de 2026:

- Maven `verify`: **BUILD SUCCESS**, 19 tests, 0 fallos, 0 errores y 0 omitidos. Incluye los ocho tests existentes, ocho de integración de autenticación/circuito y tres de configuración JWT.
- Maven `-DskipTests package`, tras completar los ejemplos OpenAPI del login: **BUILD SUCCESS**. JAR ejecutable: `target/iw3-0.0.1-SNAPSHOT.jar`.
- Newman contra ese JAR: **16 requests, 27 assertions, 0 fallos**. Se ejecutó con Node 22.23.5 y Newman temporales bajo `target`, sin instalación global. El backend de prueba usó H2 y credenciales y clave JWT aleatorias; se detuvo al finalizar.
- `git diff --check`: sin errores.

Se utilizó Maven 3.10.0 ya descargado en la caché del usuario, con ruta explícita de repositorio local, debido al fallo previo del wrapper de Windows. Los resultados y logs de trabajo están en `target/verification.log`, `target/package.log`, `target/newman-run.log` y `target/newman-summary.json` (ignorados por Git).

Los tests nuevos son `AuthenticationIntegrationTest`, `SecurityTestSupport` y `security/JwtConfigurationTest`. Estas pruebas locales no acreditan compatibilidad operativa de la VM ni sustituyen una ejecución sobre un MySQL de pruebas. No se ejecutaron operaciones contra MySQL ni se accedió a la infraestructura remota.

## Despliegue posterior en VM (no realizado)

- Inyectar `JWT_SECRET` de alta entropía y conservarla entre recreaciones del contenedor. Nunca incluirla en la imagen, Dockerfile o repositorio. Configurar una expiración adecuada.
- Configurar MySQL externamente con `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATASOURCE_DRIVER_CLASS_NAME=com.mysql.cj.jdbc.Driver` y `SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.MySQLDialect`, reemplazando la configuración local H2.
- Revisar y aplicar una migración aditiva para la tabla `usuarios`: `id BIGINT AUTO_INCREMENT PRIMARY KEY`, `username VARCHAR(100) NOT NULL UNIQUE`, `password VARCHAR(60) NOT NULL`. No hay tablas ni relaciones de roles. El proyecto conserva su política existente `ddl-auto=update`; en producción coordinar la migración y usar `validate` según el procedimiento de despliegue. No usar `create` ni `create-drop` sobre datos reales.
- Provisionar el usuario con una contraseña aleatoria y privada; deshabilitar bootstrap después. En varias réplicas, ejecutar el primer arranque de provisión en una sola instancia para evitar carreras sobre el username único.
- Desactivar la consola H2 (`SPRING_H2_CONSOLE_ENABLED=false`) en la VM. Mantener HTTPS y asegurar que Nginx reenvíe `Authorization` y no registre tokens ni cuerpos de login.
- Actualizar los clientes SAP/TMS/carga y Newman para que inicien sesión y envíen Bearer: tras este cambio, las solicitudes de negocio sin token obtienen 401.
- Probar primero contra una base MySQL de pruebas, incluyendo el circuito completo. No se modificó la VM, Nginx, Docker ni infraestructura remota; tampoco se hicieron commits o push.
