package io.github.chamagalhaes.miaupetshop_backend.controller;

import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilPapel;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilRepository;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.UsuarioRepository;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sem @Transactional de propósito: o teste confere que o próprio logout confirma a exclusão no banco
@SpringBootTest
@AutoConfigureMockMvc
class LogoutTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PerfilRepository perfilRepository;
    @Autowired
    private RefreshTokenService refreshTokenService;
    @Autowired
    private JdbcTemplate jdbc;

    private UUID idUsuario;
    private String refreshToken;

    @BeforeEach
    void iniciarSessao() {
        var perfil = perfilRepository.findByPapel(PerfilPapel.CLIENTE).orElseThrow();
        // O logout não usa a senha, então o hash não precisa ser real
        idUsuario = usuarioRepository.save(new Usuario(
                "Cliente Teste", "logout-" + UUID.randomUUID() + "@teste.com", "hash", perfil)).getId();
        refreshToken = refreshTokenService.gerarRefreshToken(idUsuario);
    }

    // Os refresh tokens saem junto, pelo ON DELETE CASCADE
    @AfterEach
    void apagarUsuario() {
        if (idUsuario != null) {
            usuarioRepository.deleteById(idUsuario);
        }
    }

    @Test
    @DisplayName("Logout devolve 204 sem corpo e o refresh token deixa de valer")
    void logoutComSucesso() throws Exception {
        logout(refreshToken)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(tokensNoBanco()).isZero();
        renovar(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Logout encerra só a sessão informada, sem derrubar outros dispositivos")
    void mantemOutrasSessoes() throws Exception {
        var outroDispositivo = refreshTokenService.gerarRefreshToken(idUsuario);

        logout(refreshToken).andExpect(status().isNoContent());

        // Usar o token encerrado não pode contar como reuso, que derrubaria tudo
        renovar(refreshToken).andExpect(status().isUnauthorized());
        renovar(outroDispositivo).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Repetir o logout também devolve 204")
    void logoutRepetido() throws Exception {
        logout(refreshToken).andExpect(status().isNoContent());
        logout(refreshToken).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Token desconhecido devolve 204, sem revelar se existia, e não encerra nenhuma sessão")
    void tokenDesconhecido() throws Exception {
        logout("token-que-nunca-existiu").andExpect(status().isNoContent());

        assertThat(tokensNoBanco()).isEqualTo(1);
    }

    @Test
    @DisplayName("Token expirado também é apagado")
    void tokenExpirado() throws Exception {
        jdbc.update("UPDATE refresh_tokens SET expira_em = now() - interval '1 minute' WHERE usuario_id = ?", idUsuario);

        logout(refreshToken).andExpect(status().isNoContent());

        assertThat(tokensNoBanco()).isZero();
    }

    @ParameterizedTest
    @DisplayName("Requisição sem refresh token devolve 400 e aponta o campo")
    @ValueSource(strings = {"{}", "{\"refreshToken\": \"\"}", "{\"refreshToken\": \"   \"}"})
    void semToken(String json) throws Exception {
        enviar("/auth/logout", json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.refreshToken").isNotEmpty());
    }

    private int tokensNoBanco() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE usuario_id = ?", Integer.class, idUsuario);
    }

    private ResultActions logout(String token) throws Exception {
        return enviar("/auth/logout", "{\"refreshToken\": \"%s\"}".formatted(token));
    }

    private ResultActions renovar(String token) throws Exception {
        return enviar("/auth/refresh", "{\"refreshToken\": \"%s\"}".formatted(token));
    }

    private ResultActions enviar(String rota, String json) throws Exception {
        return mockMvc.perform(post(rota)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
