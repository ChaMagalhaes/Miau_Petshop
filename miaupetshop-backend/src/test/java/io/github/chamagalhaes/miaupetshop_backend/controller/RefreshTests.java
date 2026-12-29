package io.github.chamagalhaes.miaupetshop_backend.controller;

import com.jayway.jsonpath.JsonPath;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilPapel;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilRepository;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.UsuarioRepository;
import io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.TokenService;
import io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.refresh.RefreshTokenService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sem @Transactional de propósito: o reuso só é punido se a exclusão for confirmada
// no banco (noRollbackFor), e uma transação em volta do teste esconderia essa falha
@SpringBootTest
@AutoConfigureMockMvc
class RefreshTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PerfilRepository perfilRepository;
    @Autowired
    private RefreshTokenService refreshTokenService;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> criados = new ArrayList<>();
    private UUID idUsuario;
    private String refreshToken;

    @BeforeEach
    void iniciarSessao() {
        idUsuario = criarUsuario();
        refreshToken = refreshTokenService.gerarRefreshToken(idUsuario);
    }

    // Os refresh tokens saem junto, pelo ON DELETE CASCADE
    @AfterEach
    void apagarUsuarios() {
        usuarioRepository.deleteAllById(criados);
    }

    @Test
    @DisplayName("Token válido devolve um JWT do usuário e um refresh token novo, que também renova")
    void renovacaoComSucesso() throws Exception {
        var resposta = renovar(refreshToken)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String jwt = JsonPath.read(resposta, "$.token");
        String novo = JsonPath.read(resposta, "$.refreshToken");

        assertThat(tokenService.verificarToken(jwt)).isEqualTo(idUsuario);
        assertThat(novo).isNotBlank().isNotEqualTo(refreshToken);
        renovar(novo).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Reuso de token devolve 401 e encerra todas as sessões do usuário")
    void reusoEncerraTodasAsSessoes() throws Exception {
        var outraSessao = refreshTokenService.gerarRefreshToken(idUsuario);
        var novo = renovarComSucesso(refreshToken);

        renovar(refreshToken).andExpect(status().isUnauthorized());

        assertThat(tokensNoBanco(idUsuario)).isZero();
        renovar(novo).andExpect(status().isUnauthorized());
        renovar(outraSessao).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Reuso de token não afeta as sessões de outros usuários")
    void reusoNaoAfetaOutrosUsuarios() throws Exception {
        var tokenDeOutro = refreshTokenService.gerarRefreshToken(criarUsuario());
        renovarComSucesso(refreshToken);

        renovar(refreshToken).andExpect(status().isUnauthorized());

        renovar(tokenDeOutro).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Duas renovações simultâneas do mesmo token: só uma funciona")
    void renovacoesSimultaneas() throws Exception {
        Callable<Integer> renovacao = () -> renovar(refreshToken).andReturn().getResponse().getStatus();
        var respostas = new ArrayList<Integer>();

        try (var executor = Executors.newFixedThreadPool(2)) {
            for (var resultado : executor.invokeAll(List.of(renovacao, renovacao))) {
                respostas.add(resultado.get());
            }
        }

        assertThat(respostas).containsExactlyInAnyOrder(200, 401);
    }

    @Test
    @DisplayName("Token expirado devolve 401")
    void tokenExpirado() throws Exception {
        jdbc.update("UPDATE refresh_tokens SET expira_em = now() - interval '1 minute' WHERE usuario_id = ?", idUsuario);

        renovar(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token desconhecido devolve 401")
    void tokenDesconhecido() throws Exception {
        renovar("token-que-nunca-existiu").andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Conta desativada não renova a sessão")
    void contaDesativada() throws Exception {
        jdbc.update("UPDATE usuarios SET conta_ativa = false WHERE id = ?", idUsuario);

        renovar(refreshToken).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @DisplayName("Requisição sem refresh token devolve 400 e aponta o campo")
    @ValueSource(strings = {"{}", "{\"refreshToken\": \"\"}", "{\"refreshToken\": \"   \"}"})
    void semToken(String json) throws Exception {
        enviar(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.refreshToken").isNotEmpty());
    }

    private UUID criarUsuario() {
        var perfil = perfilRepository.findByPapel(PerfilPapel.CLIENTE).orElseThrow();
        // O refresh não usa a senha, então o hash não precisa ser real
        var id = usuarioRepository.save(new Usuario(
                "Cliente Teste", "refresh-" + UUID.randomUUID() + "@teste.com", "hash", perfil)).getId();
        criados.add(id);
        return id;
    }

    private int tokensNoBanco(UUID idUsuario) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE usuario_id = ?", Integer.class, idUsuario);
    }

    private String renovarComSucesso(String token) throws Exception {
        var resposta = renovar(token)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.refreshToken");
    }

    private ResultActions renovar(String token) throws Exception {
        return enviar("{\"refreshToken\": \"%s\"}".formatted(token));
    }

    private ResultActions enviar(String json) throws Exception {
        return mockMvc.perform(post("/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
