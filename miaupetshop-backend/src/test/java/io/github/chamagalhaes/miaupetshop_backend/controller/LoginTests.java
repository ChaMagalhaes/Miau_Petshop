package io.github.chamagalhaes.miaupetshop_backend.controller;

import com.jayway.jsonpath.JsonPath;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilPapel;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilRepository;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.UsuarioRepository;
import io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoginTests {

    private static final String SENHA = "senha-de-teste-123";

    // Único por teste, para não colidir com dados já existentes no banco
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

    private Usuario usuario;

    @BeforeEach
    void criarUsuario() {
        var perfil = perfilRepository.findByPapel(PerfilPapel.CLIENTE).orElseThrow();

        usuario = usuarioRepository.saveAndFlush(
                new Usuario("Cliente Teste", email, passwordEncoder.encode(SENHA), perfil));
    }

    @Test
    @DisplayName("Credenciais corretas devolvem um JWT do usuário e um refresh token")
    void loginComSucesso() throws Exception {
        var resposta = login(email, SENHA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(resposta, "$.token");
        assertThat(tokenService.verificarToken(token)).isEqualTo(usuario.getId());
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
        ReflectionTestUtils.setField(usuario, "contaAtiva", false);
        usuarioRepository.saveAndFlush(usuario);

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

    private ResultActions login(String email, String senha) throws Exception {
        return mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "senha": "%s"}
                        """.formatted(email, senha)));
    }
}
