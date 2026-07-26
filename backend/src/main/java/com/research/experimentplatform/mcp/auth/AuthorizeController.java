package com.research.experimentplatform.mcp.auth;

import com.research.experimentplatform.mcp.auth.repository.OAuthClientRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import java.util.Arrays;
import java.util.List;

/**
 * Sirve la pagina de login (paso 3-4 del flujo OAuth de MCP): un formulario
 * minimo con el JS SDK de Supabase, para que el investigador se autentique
 * con las mismas credenciales que usa en la plataforma, sin que el MCP vea
 * nunca su contrasena (todo el login ocurre en el navegador contra Supabase).
 */
@RestController
public class AuthorizeController {

    private final OAuthClientRepository clientRepository;
    private final String supabaseUrl;
    private final String supabaseAnonKey;

    public AuthorizeController(OAuthClientRepository clientRepository,
            @Value("${supabase.url}") String supabaseUrl,
            @Value("${supabase.anon-key}") String supabaseAnonKey) {
        this.clientRepository = clientRepository;
        this.supabaseUrl = supabaseUrl;
        this.supabaseAnonKey = supabaseAnonKey;
    }

    @GetMapping(value = "/authorize", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> authorize(
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam(value = "state", required = false, defaultValue = "") String state,
            @RequestParam("code_challenge") String codeChallenge,
            @RequestParam(value = "code_challenge_method", defaultValue = "S256") String codeChallengeMethod) {

        var client = clientRepository.findById(clientId).orElse(null);
        if (client == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("<html><body>client_id desconocido.</body></html>");
        }
        List<String> registeredRedirects = Arrays.asList(client.getRedirectUris().split(","));
        if (!registeredRedirects.contains(redirectUri)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("<html><body>redirect_uri no coincide con el registrado.</body></html>");
        }

        String html = """
                <!doctype html>
                <html lang="es">
                <head>
                  <meta charset="utf-8">
                  <title>Conectar con la Plataforma de Investigacion</title>
                  <script src="https://cdn.jsdelivr.net/npm/@supabase/supabase-js@2/dist/umd/supabase.js"></script>
                </head>
                <body>
                  <h1>Conectar con la Plataforma de Investigacion</h1>
                  <p>Inicia sesion con tu cuenta de investigador para autorizar este cliente MCP.</p>
                  <form id="login-form">
                    <label>Email <input type="email" id="email" required></label><br>
                    <label>Contrasena <input type="password" id="password" required></label><br>
                    <button type="submit">Entrar y autorizar</button>
                  </form>
                  <p id="error-msg" style="color:red;"></p>
                  <script>
                    const supabaseClient = supabase.createClient("%s", "%s");
                    const params = {
                      clientId: "%s",
                      redirectUri: "%s",
                      state: "%s",
                      codeChallenge: "%s",
                      codeChallengeMethod: "%s"
                    };
                    document.getElementById("login-form").addEventListener("submit", async (e) => {
                      e.preventDefault();
                      const email = document.getElementById("email").value;
                      const password = document.getElementById("password").value;
                      const { data, error } = await supabaseClient.auth.signInWithPassword({ email, password });
                      if (error || !data.session) {
                        document.getElementById("error-msg").textContent = error ? error.message : "No se pudo iniciar sesion.";
                        return;
                      }
                      const resp = await fetch("/authorize/complete", {
                        method: "POST",
                        headers: { "Content-Type": "application/json" },
                        body: JSON.stringify({
                          jwt: data.session.access_token,
                          client_id: params.clientId,
                          redirect_uri: params.redirectUri,
                          state: params.state,
                          code_challenge: params.codeChallenge,
                          code_challenge_method: params.codeChallengeMethod
                        })
                      });
                      const body = await resp.json();
                      if (!resp.ok) {
                        document.getElementById("error-msg").textContent = body.error_description || "Error autorizando.";
                        return;
                      }
                      window.location.href = body.redirect_url;
                    });
                  </script>
                </body>
                </html>
                """.formatted(
                HtmlUtils.htmlEscape(supabaseUrl),
                HtmlUtils.htmlEscape(supabaseAnonKey),
                HtmlUtils.htmlEscape(clientId),
                HtmlUtils.htmlEscape(redirectUri),
                HtmlUtils.htmlEscape(state),
                HtmlUtils.htmlEscape(codeChallenge),
                HtmlUtils.htmlEscape(codeChallengeMethod)
        );

        return ResponseEntity.ok(html);
    }
}
