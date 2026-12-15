package br.govtech;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import io.grpc.Context;
import java.time.Instant;
import java.util.Map;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

record Identity(String user, String role, String agency) {
    static final Context.Key<Identity> CURRENT = Context.key("identity");
    static final Map<String, Identity> USERS = Map.of(
        "cidadao", new Identity("cidadao", "CITIZEN", ""),
        "servidor", new Identity("servidor", "OFFICER", "DETRAN"),
        "admin", new Identity("admin", "ADMIN", ""),
        "auditor", new Identity("auditor", "AUDITOR", ""));
    static Algorithm algorithm() {
        String key = System.getenv("JWT_SECRET");
        if (key == null || key.length() < 32) throw new IllegalStateException("JWT_SECRET must have 32 characters");
        return Algorithm.HMAC256(key);
    }

    static Identity login(String name, String password) {
        Identity id = USERS.get(name);
        String expected = System.getenv("PASS_" + name.toUpperCase(java.util.Locale.ROOT));
        if (id == null || expected == null || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), password.getBytes(StandardCharsets.UTF_8))) return null;
        return id;
    }
    
    String token() {
        return JWT.create().withIssuer("govtech-sa3").withAudience("govtech-rpc").withSubject(user)
            .withClaim("role", role).withClaim("agency", agency).withIssuedAt(Instant.now())
            .withExpiresAt(Instant.now().plusSeconds(900)).sign(algorithm());
    }
    static Identity verify(String token) {
        var jwt = JWT.require(algorithm()).withIssuer("govtech-sa3").withAudience("govtech-rpc").withClaimPresence("exp").build().verify(token);
        Identity id = USERS.get(jwt.getSubject());
        if (id == null || !id.role.equals(jwt.getClaim("role").asString()) || !id.agency.equals(jwt.getClaim("agency").asString())) throw new IllegalArgumentException("invalid identity");
        return id;
    }
}
