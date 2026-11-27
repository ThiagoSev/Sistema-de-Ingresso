package br.com.ingressos.service;

import br.com.ingressos.config.DatabaseConfig;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

/** Fluxo OAuth 2.0 Authorization Code e validação OIDC do Google. */
public class GoogleOAuthService {
    private static final String AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public record Config(String clientId, String clientSecret, String redirectUri) { }
    public record Perfil(String subject, String email, String nome) { }

    public Config configuracao(String contextPath) {
        String id = DatabaseConfig.getOptionalValue("GOOGLE_CLIENT_ID");
        String segredo = DatabaseConfig.getOptionalValue("GOOGLE_CLIENT_SECRET");
        String redirect = DatabaseConfig.getOptionalValue("GOOGLE_REDIRECT_URI");
        if (redirect == null || redirect.isBlank()) redirect = "http://localhost:8080" + contextPath + "/google/callback";
        if (id == null || id.isBlank() || segredo == null || segredo.isBlank()) return null;
        return new Config(id.strip(), segredo, redirect.strip());
    }

    public String urlAutorizacao(Config config, String state, String nonce) {
        return AUTH_ENDPOINT + "?" + form("client_id", config.clientId()) + "&"
                + form("redirect_uri", config.redirectUri()) + "&response_type=code&scope="
                + encode("openid email profile") + "&" + form("state", state) + "&" + form("nonce", nonce)
                + "&prompt=select_account";
    }

    public Perfil trocarCodigoEValidar(Config config, String code, String nonce)
            throws IOException, InterruptedException, GeneralSecurityException {
        String body = form("code", code) + "&" + form("client_id", config.clientId()) + "&"
                + form("client_secret", config.clientSecret()) + "&" + form("redirect_uri", config.redirectUri())
                + "&grant_type=authorization_code";
        HttpRequest request = HttpRequest.newBuilder(URI.create(TOKEN_ENDPOINT))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("A troca do código Google falhou.");
        JsonObject tokenResponse = JsonParser.parseString(response.body()).getAsJsonObject();
        String idToken = tokenResponse.has("id_token") ? tokenResponse.get("id_token").getAsString() : "";
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(config.clientId())).build();
        GoogleIdToken token = verifier.verify(idToken);
        if (token == null) throw new GeneralSecurityException("Token Google inválido.");
        var payload = token.getPayload();
        Object tokenNonce = payload.get("nonce");
        if (!(tokenNonce instanceof String value) || !constantTimeEquals(value, nonce))
            throw new GeneralSecurityException("Nonce Google inválido.");
        if (!Boolean.TRUE.equals(payload.getEmailVerified())) throw new GeneralSecurityException("E-mail Google não verificado.");
        String subject = payload.getSubject();
        String email = payload.getEmail();
        Object nomeClaim = payload.get("name");
        String nome = nomeClaim instanceof String nomeValor ? nomeValor : "";
        if (subject == null || email == null) throw new GeneralSecurityException("Perfil Google incompleto.");
        return new Perfil(subject, email.toLowerCase(Locale.ROOT), nome);
    }

    private static String form(String key, String value) { return encode(key) + "=" + encode(value); }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static boolean constantTimeEquals(String first, String second) {
        if (second == null) return false;
        return java.security.MessageDigest.isEqual(first.getBytes(StandardCharsets.UTF_8), second.getBytes(StandardCharsets.UTF_8));
    }
}
