package io.github.chamagalhaes.miaupetshop_backend.controller;

import com.auth0.jwt.JWT;
import com.jayway.jsonpath.JsonPath;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilPapel;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilRepository;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.UsuarioRepository;
import io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.TokenService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sem @Transactional de propósito: o login roda fora de transação, e uma em volta do
// teste esconderia um erro ao carregar os perfis (LAZY) do usuário
@SpringBootTest
@AutoConfigureMockMvc
class LoginTests {

    private static final String SENHA = "senha-de-teste-123";

    private final String email = "login-" + UUID.randomUUID() + "@teste.com";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PerfilRepository perfilRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private JdbcTemplate jdbc;

    private UUID idUsuario;

    @BeforeEach
    void criarUsuario() {
        var perfil = perfilRepository.findByPapel(PerfilPapel.CLIENTE).orElseThrow();

        idUsuario = usuarioRepository.save(
                new Usuario("Cliente Teste", email, passwordEncoder.encode(SENHA), perfil)).getId();
    }

    // Os refresh tokens saem junto, pelo ON DELETE CASCADE
    @AfterEach
    void apagarUsuario() {
        if (idUsuario != null) {
            usuarioRepository.deleteById(idUsuario);
        }
    }

    @Test
    @DisplayName("Credenciais corretas devolvem um JWT do usuário e um refresh token")
    void loginComSucesso() throws Exception {
        var resposta = login(email, SENHA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(resposta, "$.token");
        assertThat(tokenService.verificarToken(token)).isEqualTo(idUsuario);
    }

    @Test
    @DisplayName("O JWT vale 10 minutos e o refresh token, 3 dias")
    void validadeDosTokens() throws Exception {
        var agora = Instant.now();
        var resposta = login(email, SENHA)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(resposta, "$.token");
        var expiracaoDoRefresh = jdbc.queryForObject(
                "SELECT expira_em FROM refresh_tokens WHERE usuario_id = ?", OffsetDateTime.class, idUsuario);

        assertThat(JWT.decode(token).getExpiresAtAsInstant())
                .isCloseTo(agora.plus(Duration.ofMinutes(10)), within(30, ChronoUnit.SECONDS));
        assertThat(expiracaoDoRefresh.toInstant())
                .isCloseTo(agora.plus(Duration.ofDays(3)), within(30, ChronoUnit.SECONDS));
    }

    @Test
    @DisplayName("Login apaga os refresh tokens expirados do usuário e mantém os válidos")
    void loginLimpaTokensExpirados() throws Exception {
        login(email, SENHA).andExpect(status().isOk());
        jdbc.update("UPDATE refresh_tokens SET expira_em = now() - interval '1 minute' WHERE usuario_id = ?", idUsuario);

        login(email, SENHA).andExpect(status().isOk());
        login(email, SENHA).andExpect(status().isOk());

        assertThat(contarTokens("expira_em <= now()")).isZero();
        assertThat(contarTokens("expira_em > now()")).isEqualTo(2);
    }

    @Test
    @DisplayName("E-mail em maiúsculas entra na mesma conta")
    void loginIgnoraMaiusculasNoEmail() throws Exception {
        login(email.toUpperCase(), SENHA).andExpect(status().isOk());
    }

    @Test
    @DisplayName("E-mail com espaços nas pontas entra na mesma conta")
    void loginIgnoraEspacosNoEmail() throws Exception {
        login("  " + email + "  ", SENHA).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Senha errada devolve 401 sem corpo")
    void senhaErrada() throws Exception {
        login(email, "outra-senha-qualquer")
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(""));
    }

    @Test
    @DisplayName("E-mail inexistente responde igual a senha errada, sem revelar quem tem conta")
    void emailInexistente() throws Exception {
        login("nao-existe-" + email, SENHA)
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(""));
    }

    @Test
    @DisplayName("Conta desativada não entra, mesmo com a senha certa")
    void contaDesativada() throws Exception {
        jdbc.update("UPDATE usuarios SET conta_ativa = false WHERE id = ?", idUsuario);

        login(email, SENHA).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "{2} inválido: email=\"{0}\", senha=\"{1}\"")
    @DisplayName("Campos inválidos devolvem 400 e apontam o campo")
    @CsvSource({
            "'', senha-de-teste-123, email",
            "sem-arroba, senha-de-teste-123, email",
            "cliente@teste.com, '', senha"
    })
    void camposInvalidos(String emailInformado, String senha, String campo) throws Exception {
        login(emailInformado, senha)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros." + campo).isNotEmpty());
    }

    private int contarTokens(String condicao) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE usuario_id = ? AND " + condicao, Integer.class, idUsuario);
    }

    private ResultActions login(String email, String senha) throws Exception {
        return mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "senha": "%s"}
                        """.formatted(email, senha)));
    }
}
