# Colección Postman: circuito integral IW3

## Importación y ejecución

1. Configurá JWT y el usuario inicial siguiendo [la guía de autenticación](../docs/AUTHENTICATION.md), e iniciá el backend en `http://localhost:8080`.
2. Importá `IW3 - Circuito integral.postman_collection.json` en Postman.
3. Configurá `loginUsername` y `loginPassword` en un environment privado seleccionado. No uses la password de activación de una orden como credencial de usuario.
4. Abrí **Collection Runner**, seleccioná la colección completa y ejecutala una vez, respetando el orden de carpetas y requests.

`baseUrl`, `numeroOrden`, `password` y `accessToken` son variables de colección. La carpeta `00 - Autenticación` inicia sesión y captura `accessToken`. Sus cuatro casos negativos verifican contraseña incorrecta, usuario inexistente, ausencia de token y JWT inválido. No sobrescriben el token válido. Todas las solicitudes de negocio heredan `Authorization: Bearer {{accessToken}}` desde la colección.

El request de SAP crea un `numeroOrden` numérico nuevo para cada ejecución, evita colisiones con órdenes ya registradas y limpia la password de activación anterior. El endpoint de pesaje inicial guarda automáticamente esa password; activación la reutiliza. El login utiliza `loginPassword`, una credencial independiente.

La colección contiene 16 requests: 5 de autenticación y las 11 originales del circuito. Conserva las 21 assertions funcionales y agrega 6 de autenticación. Los JWT vencidos y alterados se cubren también en las pruebas HTTP automatizadas de Java.

Todos los datos son ficticios. Los códigos maestros (`PM-CAM-001`, `PM-CHO-001`, `PM-CLI-001`, `PM-PROD-001`) son de prueba; la lógica del backend los sincroniza por código externo. Se usan valores positivos para tara, masas, caudales y pesaje final. La masa queda por debajo del preset de 8000 kg.

## Secuencia

1. SAP recibe la orden y la crea en estado 1.
2. TMS registra la tara; se captura `password` y la orden pasa a estado 2.
3. El sistema de carga activa la orden y envía dos mediciones válidas con masa creciente.
4. La carpeta `90 - Casos de error - mediciones` se ejecuta antes del cierre: verifica el rechazo de caudal cero, masa cero y masa decreciente. Cada caso espera HTTP 400.
5. Se cierra la carga (estado 3) y TMS registra el peso final (estado 4).
6. El cliente consulta la conciliación y verifica sus campos y valores principales.

## Variables de colección

| Variable | Uso |
| --- | --- |
| `baseUrl` | URL base del backend; por defecto `http://localhost:8080`. |
| `numeroOrden` | Número externo generado por el pre-request de SAP para cada ejecución. |
| `password` | Password capturada de la respuesta del pesaje inicial y utilizada para activar. |
| `accessToken` | JWT capturado por login y heredado en las solicitudes protegidas. |
| `loginUsername` | Nombre de usuario configurado en un environment privado. |
| `loginPassword` | Contraseña de login configurada en un environment privado. |

No se almacenan credenciales ni secretos reales. Para apuntar a otra instancia, cambiá `baseUrl` en las variables de colección.

## Newman

Con Node.js y Newman disponibles, crear fuera de Git un environment `postman/desarrollo.local.json` con las variables `loginUsername`, `loginPassword` y, opcionalmente, `baseUrl`. Su estructura es:

```json
{
  "name": "Desarrollo privado",
  "values": [
    {"key": "loginUsername", "value": "", "enabled": true},
    {"key": "loginPassword", "value": "", "enabled": true},
    {"key": "baseUrl", "value": "http://localhost:8080", "enabled": true}
  ]
}
```

Completar los valores privados y ejecutar:

```bash
newman run "postman/IW3 - Circuito integral.postman_collection.json" -e postman/desarrollo.local.json
```

No exportar ni subir credenciales o tokens capturados al repositorio. Los archivos `*.local.json` de esta carpeta están ignorados por Git. Las pruebas negativas no modifican el token y permiten continuar con el circuito original.

Validación local del 14 de noviembre de 2026: **16 requests, 27 assertions y 0 fallos**, ejecutando Newman contra el JAR del proyecto con H2 y credenciales temporales aleatorias. No se probó la VM ni MySQL.
