package ar.edu.iua.iw3;

import ar.edu.iua.iw3.business.IUserBusiness;
import ar.edu.iua.iw3.model.persistence.OrderRepository;
import ar.edu.iua.iw3.model.persistence.UserRepository;
import ar.edu.iua.iw3.security.JwtService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthenticationIntegrationTest extends SecurityTestSupport {
    @LocalServerPort int port;
    @Autowired IUserBusiness users;
    @Autowired UserRepository userRepository;
    @Autowired OrderRepository orders;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtEncoder encoder;
    @Autowired JwtDecoder decoder;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();
    private final String username = "test-" + UUID.randomUUID();
    private final String password = UUID.randomUUID().toString();

    @BeforeAll
    void createUser() {
        users.createInitialUser(username, password);
    }

    @Test
    void loginValidoDevuelveJwtSinSecretos() throws Exception {
        var response = login(username, password);
        assertEquals(200, response.statusCode());
        JsonNode body = mapper.readTree(response.body());
        assertEquals("Bearer", body.path("tokenType").asText());
        assertEquals(3600, body.path("expiresIn").asInt());
        assertEquals(username, decoder.decode(body.path("accessToken").asText()).getSubject());
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElse(""));
        assertFalse(response.body().contains(password));
        assertFalse(response.body().contains("$2"));
        assertTrue(response.headers().allValues("Set-Cookie").isEmpty());
    }

    @Test
    void credencialesIncorrectasYUsuarioInexistenteDevuelvenElMismo401() throws Exception {
        var wrongPassword = login(username, "incorrecta");
        var unknownUser = login("usuario-inexistente", password);
        assertEquals(401, wrongPassword.statusCode());
        assertEquals(401, unknownUser.statusCode());
        assertEquals(wrongPassword.body(), unknownUser.body());
        assertEquals(401, login(username, "").statusCode());
    }

    @Test
    void sinTokenOConTokenInvalidoNoSeEjecutaLaOperacion() throws Exception {
        String path = "/api/v1/orders/initial-weight";
        assertEquals(401, send("POST", path, "{}", null).statusCode());
        var invalid = send("POST", path, "{}", "token-invalido");
        assertEquals(401, invalid.statusCode());
        assertTrue(invalid.headers().firstValue("WWW-Authenticate").orElse("").startsWith("Bearer"));
        assertEquals(401, send("GET", "/h2-console/", null, null).statusCode());
    }

    @Test
    void rechazaTokenVencidoAlteradoSinExpiracionOConIssuerIncorrecto() throws Exception {
        Instant now = Instant.now();
        String expired = sign(JwtClaimsSet.builder().issuer(JwtService.ISSUER).subject(username)
                .issuedAt(now.minusSeconds(120)).expiresAt(now.minusSeconds(1)).build());
        String noExpiry = sign(JwtClaimsSet.builder().issuer(JwtService.ISSUER).subject(username).build());
        String wrongIssuer = sign(JwtClaimsSet.builder().issuer("otro").subject(username)
                .expiresAt(now.plusSeconds(60)).build());
        String valid = token();
        String[] parts = valid.split("\\.");
        byte[] signature = Base64.getUrlDecoder().decode(parts[2]);
        signature[0] ^= 1;
        String altered = parts[0] + "." + parts[1] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
        for (String jwt : List.of(expired, altered, noExpiry, wrongIssuer)) {
            assertEquals(401, send("POST", "/api/v1/orders/initial-weight", "{}", jwt).statusCode());
        }
    }

    @Test
    void tokenValidoPermiteLlegarALaValidacionDeNegocio() throws Exception {
        assertEquals(400, send("POST", "/api/v1/orders/initial-weight", "{}", token()).statusCode());
    }

    @Test
    void swaggerEsPublicoYDocumentaBearerSinExigirloEnLogin() throws Exception {
        assertEquals(200, send("GET", "/swagger-ui/index.html", null, null).statusCode());
        var response = send("GET", "/v3/api-docs", null, null);
        assertEquals(200, response.statusCode());
        JsonNode document = mapper.readTree(response.body());
        assertEquals("bearer", document.at("/components/securitySchemes/bearerAuth/scheme").asText());
        assertTrue(document.at("/paths/~1api~1v1~1login/post/security").isArray());
        assertEquals(0, document.at("/paths/~1api~1v1~1login/post/security").size());
        assertTrue(document.at("/paths/~1api~1v1~1orders/post/responses/401").isObject());
    }

    @Test
    void bootstrapGuardaBCryptYNoReemplazaCredencialesExistentes() throws Exception {
        var user = userRepository.findByUsername(username).orElseThrow();
        String hash = user.getPassword();
        assertNotEquals(password, hash);
        assertTrue(passwordEncoder.matches(password, hash));
        users.createInitialUser(username, UUID.randomUUID().toString());
        assertEquals(hash, userRepository.findByUsername(username).orElseThrow().getPassword());
        assertFalse(mapper.writeValueAsString(user).contains(hash));
        assertThrows(IllegalArgumentException.class, () -> users.createInitialUser("otro", "corta"));
    }

    @Test
    void circuitoOriginalCompletoConservaEstadosYReglasDeMedicion() throws Exception {
        JsonNode collection = mapper.readTree(Files.readString(
                Path.of("postman/IW3 - Circuito integral.postman_collection.json")));
        String jwt = token();
        String number = Integer.toString(10000000 + new Random().nextInt(100000000));
        String activation = "";
        int requests = 0;
        // Ejecuta las mismas once solicitudes funcionales de la colección existente.
        for (JsonNode folder : collection.path("item")) {
            if (folder.path("name").asText().startsWith("00 -")) continue;
            boolean invalidMeasurement = folder.path("name").asText().startsWith("90 -");
            for (JsonNode item : folder.path("item")) {
                JsonNode request = item.path("request");
                if (request.isMissingNode()) continue;
                String path = request.path("url").asText().replace("{{baseUrl}}", "")
                        .replace("{{numeroOrden}}", number);
                String body = request.path("body").path("raw").asText(null);
                if (body != null) body = body.replace("{{numeroOrden}}", number)
                        .replace("{{password}}", activation);
                var response = send(request.path("method").asText(), path, body, jwt);
                int expected = invalidMeasurement ? 400 : path.equals("/api/v1/orders") ? 201 : 200;
                assertEquals(expected, response.statusCode(), item.path("name").asText() + ": " + response.body());
                if (path.endsWith("/initial-weight")) {
                    activation = mapper.readTree(response.body()).path("password").asText();
                    assertTrue(activation.matches("\\d{5}"));
                    assertEquals(2, orders.findByNumeroOrden(Integer.valueOf(number)).orElseThrow().getEstado());
                }
                if (path.endsWith("/close")) {
                    assertEquals(3, orders.findByNumeroOrden(Integer.valueOf(number)).orElseThrow().getEstado());
                }
                if (path.endsWith("/conciliation")) {
                    JsonNode result = mapper.readTree(response.body());
                    assertEquals(Integer.parseInt(number), result.path("numeroOrden").asInt());
                    assertEquals(12500.0, result.path("tara").asDouble(), 0.001);
                    assertEquals(17000.0, result.path("pesajeFinal").asDouble(), 0.001);
                    assertEquals(4500.0, result.path("productoCargadoBalanza").asDouble(), 0.001);
                    assertEquals(4000.0, result.path("masaCaudalimetro").asDouble(), 0.001);
                    assertEquals(500.0, result.path("diferencia").asDouble(), 0.001);
                }
                requests++;
            }
        }
        assertEquals(11, requests);
        assertEquals(4, orders.findByNumeroOrden(Integer.valueOf(number)).orElseThrow().getEstado());
    }

    private String sign(JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private HttpResponse<String> login(String name, String pass) throws Exception {
        return send("POST", "/api/v1/login", mapper.writeValueAsString(Map.of(
                "username", name, "password", pass)), null);
    }

    private String token() throws Exception {
        return mapper.readTree(login(username, password).body()).path("accessToken").asText();
    }

    private HttpResponse<String> send(String method, String path, String body, String jwt) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (jwt != null) builder.header("Authorization", "Bearer " + jwt);
        if (body != null) builder.header("Content-Type", "application/json");
        return client.send(builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
