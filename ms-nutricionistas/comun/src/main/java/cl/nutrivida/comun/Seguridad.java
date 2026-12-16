package cl.nutrivida.comun;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.*;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;

@Configuration
public class Seguridad {
  @Bean
  OpenAPI documentacion(@Value("${spring.application.name}") String nombre) {
    return new OpenAPI()
        .info(
            new Info()
                .title("NutriVida · " + nombre)
                .version("1.0")
                .description(
                    "Inicia sesión en ms-usuarios y pega el token en Authorize. Los errores"
                        + " incluyen status y message."))
        .components(
            new Components()
                .addSecuritySchemes(
                    "bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
        .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
  }

  @Bean
  SecretKeySpec llave(@Value("${nutri.jwt}") String secreto) {
    var bytes = secreto.getBytes(StandardCharsets.UTF_8);
    if (bytes.length < 32)
      throw new IllegalArgumentException("JWT_SECRET requiere al menos 32 bytes");
    return new SecretKeySpec(bytes, "HmacSHA256");
  }

  @Bean
  JwtDecoder decoder(SecretKeySpec llave, JdbcTemplate db) {
    var decoder = NimbusJwtDecoder.withSecretKey(llave).macAlgorithm(MacAlgorithm.HS256).build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(Duration.ZERO),
            new JwtIssuerValidator("nutrivida"),
            jwt -> {
              if (jwt.getExpiresAt() != null
                  && jwt.getAudience() != null
                  && jwt.getAudience().contains("nutrivida-api")
                  && jwt.getSubject() != null
                  && jwt.getSubject().matches("[0-9]+")
                  && Boolean.TRUE.equals(
                      db.queryForObject(
                          """
SELECT EXISTS (SELECT 1 FROM sesiones s JOIN usuarios u ON u.id=s.usuario_id
WHERE s.sid=? AND s.vence>now() AND u.activo AND u.id=? AND u.rol=?)
""",
                          Boolean.class,
                          jwt.getClaimAsString("sid"),
                          Long.valueOf(jwt.getSubject()),
                          jwt.getClaimAsString("rol"))))
                return OAuth2TokenValidatorResult.success();
              return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
            }));
    return decoder;
  }

  private void error(HttpServletResponse r, int status, String texto) throws java.io.IOException {
    r.setStatus(status);
    r.setContentType("application/json;charset=UTF-8");
    r.getWriter().write("{\"status\":" + status + ",\"message\":\"" + texto + "\"}");
  }

  @Bean
  SecurityFilterChain filtros(HttpSecurity http, @Value("${nutri.origenes}") List<String> origenes)
      throws Exception {
    var cors = new CorsConfiguration();
    cors.setAllowedOrigins(origenes);
    cors.setAllowCredentials(true);
    cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    cors.setAllowedHeaders(List.of("Content-Type", "Authorization", "X-Session"));
    var config = new UrlBasedCorsConfigurationSource();
    config.registerCorsConfiguration("/**", cors);
    // Los recursos usan Bearer. Refresh y logout exigen cookie SameSite y cabecera no simple.
    return http.csrf(c -> c.disable())
        .cors(c -> c.configurationSource(config))
        .sessionManagement(c -> c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            a ->
                a.dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**")
                    .permitAll()
                    .requestMatchers(
                        org.springframework.http.HttpMethod.POST,
                        "/api/auth/login",
                        "/api/auth/registro",
                        "/api/auth/refresh",
                        "/api/auth/logout")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(
            o ->
                o.jwt(j -> {})
                    .authenticationEntryPoint(
                        (req, res, e) -> error(res, 401, "Sesión inválida o vencida")))
        .exceptionHandling(
            c ->
                c.accessDeniedHandler((req, res, e) -> error(res, 403, "Sin permiso"))
                    .authenticationEntryPoint(
                        (req, res, e) -> error(res, 401, "Debes iniciar sesión")))
        .build();
  }
}
