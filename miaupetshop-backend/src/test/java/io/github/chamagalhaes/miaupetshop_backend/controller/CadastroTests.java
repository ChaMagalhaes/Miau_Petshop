package io.github.chamagalhaes.miaupetshop_backend.controller;

import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CadastroTests {

    private static final String NOME = "Cliente Teste";
    private static final String SENHA = "senha-de-teste-123";

    // Único por teste, para não colidir com dados já existentes no banco
    private final String email = "cadastro-" + UUID.randomUUID() + "@teste.com";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Cadastro válido devolve 201 com os dados do usuário, sem a senha")
    void cadastroComSucesso() throws Exception {
        cadastrar(NOME, email, SENHA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$.id").value(usuarioSalvo().getId().toString()))
                .andExpect(jsonPath("$.nomeCompleto").value(NOME))
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    @DisplayName("Usuário é gravado ativo, como CLIENTE e com a senha em hash")
    void gravaUsuario() throws Exception {
        cadastrar(NOME, email, SENHA).andExpect(status().isCreated());

        var usuario = usuarioSalvo();
        assertThat(usuario.isEnabled()).isTrue();
        assertThat(usuario.getPassword()).isNotEqualTo(SENHA);
        assertThat(passwordEncoder.matches(SENHA, usuario.getPassword())).isTrue();
        assertSomenteCliente(usuario);
    }

    @Test
    @DisplayName("Perfil enviado na requisição é ignorado")
    void naoPermiteEscolherPerfil() throws Exception {
        enviar("""
                {"nomeCompleto": "%s", "email": "%s", "senha": "%s",
                 "papel": "ADMIN", "perfis": ["ADMIN"]}
                """.formatted(NOME, email, SENHA))
                .andExpect(status().isCreated());

        assertSomenteCliente(usuarioSalvo());
    }

    @Test
    @DisplayName("Nome e e-mail são gravados sem espaços nas pontas, e o e-mail em minúsculas")
    void normalizaDados() throws Exception {
        cadastrar("  " + NOME + "  ", "  " + email.toUpperCase() + "  ", SENHA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nomeCompleto").value(NOME))
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    @DisplayName("E-mail já cadastrado devolve 409, mesmo com maiúsculas diferentes")
    void emailRepetido() throws Exception {
        cadastrar(NOME, email, SENHA).andExpect(status().isCreated());

        cadastrar("Outra Pessoa", email.toUpperCase(), SENHA)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Este e-mail já está cadastrado"));
    }

    @ParameterizedTest
    @DisplayName("Nomes com acento, apóstrofo, hífen e abreviação são aceitos")
    @ValueSource(strings = {"José da Conceição", "Joana D'Ávila", "Ana-Clara Souza", "João P. Silva"})
    void nomesValidos(String nome) throws Exception {
        cadastrar(nome, email, SENHA).andExpect(status().isCreated());

        assertThat(usuarioSalvo().getNomeCompleto()).isEqualTo(nome);
    }

    @ParameterizedTest
    @DisplayName("Senhas nos limites de 15 e 64 caracteres são aceitas")
    @ValueSource(ints = {15, 64})
    void senhaNosLimites(int tamanho) throws Exception {
        cadastrar(NOME, email, "a".repeat(tamanho)).andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("Campos inválidos devolvem 400, apontam só o campo errado e não gravam nada")
    @MethodSource
    void camposInvalidos(String caso, String campo, String valor) throws Exception {
        long antes = usuarioRepository.count();

        cadastrar(
                campo.equals("nomeCompleto") ? valor : NOME,
                campo.equals("email") ? valor : email,
                campo.equals("senha") ? valor : SENHA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.length()").value(1))
                .andExpect(jsonPath("$.erros." + campo).isNotEmpty());

        assertThat(usuarioRepository.count()).isEqualTo(antes);
    }

    static Stream<Arguments> camposInvalidos() {
        return Stream.of(
                Arguments.of("nome vazio", "nomeCompleto", ""),
                Arguments.of("nome com 1 letra", "nomeCompleto", "A"),
                Arguments.of("nome com 129 letras", "nomeCompleto", "a".repeat(129)),
                Arguments.of("nome com números", "nomeCompleto", "Cliente 123"),
                Arguments.of("e-mail vazio", "email", ""),
                Arguments.of("e-mail sem arroba", "email", "cliente.teste.com"),
                Arguments.of("e-mail sem ponto no domínio", "email", "cliente@teste"),
                Arguments.of("e-mail com mais de 128 caracteres", "email",
                        "a@" + "b".repeat(60) + "." + "c".repeat(60) + "." + "d".repeat(10)),
                Arguments.of("senha vazia", "senha", ""),
                Arguments.of("senha com 14 caracteres", "senha", "a".repeat(14)),
                Arguments.of("senha com 65 caracteres", "senha", "a".repeat(65)),
                Arguments.of("senha com 40 caracteres e 80 bytes", "senha", "é".repeat(40))
        );
    }

    private Usuario usuarioSalvo() {
        return usuarioRepository.findByEmail(email).orElseThrow();
    }

    private void assertSomenteCliente(Usuario usuario) {
        assertThat(usuario.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_CLIENTE");
    }

    private ResultActions cadastrar(String nome, String email, String senha) throws Exception {
        return enviar("""
                {"nomeCompleto": "%s", "email": "%s", "senha": "%s"}
                """.formatted(nome, email, senha));
    }

    private ResultActions enviar(String json) throws Exception {
        return mockMvc.perform(post("/auth/cadastro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
