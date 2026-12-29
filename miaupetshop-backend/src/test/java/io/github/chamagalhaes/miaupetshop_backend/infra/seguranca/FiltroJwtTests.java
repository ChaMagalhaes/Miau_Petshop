package io.github.chamagalhaes.miaupetshop_backend.infra.seguranca;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilPapel;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilRepository;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sem @Transactional de propósito: o filtro roda fora de transação, e uma em volta do
// teste esconderia um erro ao carregar os perfis (LAZY) do usuário
@SpringBootTest
@AutoConfigureMockMvc
@Import(FiltroJwtTests.RotaProtegida.class)
class FiltroJwtTests {

    private static final String ROTA = "/teste/rota-protegida";
    private static final String EMISSOR = "miaupetshop";

    // Existe só neste teste: devolve quem o filtro autenticou
    @RestController
    static class RotaProtegida {
        record Autenticado(UUID id, List<String> permissoes) {
        }

        @GetMapping(ROTA)
        Autenticado quemSou(Authentication autenticacao) {
            var usuario = (Usuario) autenticacao.getPrincipal();
            return new Autenticado(usuario.getId(), autenticacao.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList());
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PerfilRepository perfilRepository;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private JdbcTemplate jdbc;
    @Value("${api.security.token.secret}")
    private String segredo;

    private UUID idUsuario;

    @BeforeEach
    void criarUsuario() {
        var perfil = perfilRepository.findByPapel(PerfilPapel.CLIENTE).orElseThrow();
        // O filtro não usa a senha, então o hash não precisa ser real
        idUsuario = usuarioRepository.save(new Usuario(
                "Cliente Teste", "jwt-" + UUID.randomUUID() + "@teste.com", "hash", perfil)).getId();
    }

    @AfterEach
    void apagarUsuario() {
        // Não falha se o próprio teste já apagou o usuário
        jdbc.update("DELETE FROM usuarios WHERE id = ?", idUsuario);
    }

    @Test
    @DisplayName("Token válido autentica o usuário com o perfil dele")
    void tokenValido() throws Exception {
        acessar("Bearer " + tokenService.gerarToken(idUsuario))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idUsuario.toString()))
                .andExpect(jsonPath("$.permissoes.length()").value(1))
                .andExpect(jsonPath("$.permissoes[0]").value("ROLE_CLIENTE"));
    }

    @Test
    @DisplayName("Sem token, a rota protegida devolve 401")
    void semToken() throws Exception {
        mockMvc.perform(get(ROTA)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @DisplayName("Cabeçalho malformado devolve 401")
    @ValueSource(strings = {"Bearer ", "Bearer nao-e-um-jwt", "Bearer a.b.c", "Basic dXN1YXJpbzpzZW5oYQ=="})
    void cabecalhoMalformado(String cabecalho) throws Exception {
        acessar(cabecalho).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token válido sem o prefixo Bearer devolve 401")
    void semPrefixo() throws Exception {
        acessar(tokenService.gerarToken(idUsuario)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token assinado com outro segredo devolve 401")
    void assinaturaDeOutroSegredo() throws Exception {
        var outro = Algorithm.HMAC256("outro-segredo-com-mais-de-32-bytes-de-tamanho");

        acessarCom(EMISSOR, idUsuario.toString(), daquiA(600), outro).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token sem assinatura (alg none) devolve 401")
    void semAssinatura() throws Exception {
        acessarCom(EMISSOR, idUsuario.toString(), daquiA(600), Algorithm.none()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token expirado devolve 401")
    void tokenExpirado() throws Exception {
        acessarCom(EMISSOR, idUsuario.toString(), daquiA(-60), algoritmoReal()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token de outro emissor devolve 401")
    void outroEmissor() throws Exception {
        acessarCom("outro-sistema", idUsuario.toString(), daquiA(600), algoritmoReal())
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token cujo dono não é um UUID devolve 401")
    void donoInvalido() throws Exception {
        acessarCom(EMISSOR, "nao-e-um-uuid", daquiA(600), algoritmoReal()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Conta desativada perde o acesso na hora, mesmo com token válido")
    void contaDesativada() throws Exception {
        var token = tokenService.gerarToken(idUsuario);
        acessar("Bearer " + token).andExpect(status().isOk());

        jdbc.update("UPDATE usuarios SET conta_ativa = false WHERE id = ?", idUsuario);

        acessar("Bearer " + token).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token de usuário apagado devolve 401")
    void usuarioApagado() throws Exception {
        var token = tokenService.gerarToken(idUsuario);
        usuarioRepository.deleteById(idUsuario);

        acessar("Bearer " + token).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Token inválido não bloqueia rota pública")
    void rotaPublicaComTokenInvalido() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer nao-e-um-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"qualquer\"}"))
                .andExpect(status().isNoContent());
    }

    private Algorithm algoritmoReal() {
        return Algorithm.HMAC256(segredo);
    }

    private Instant daquiA(long segundos) {
        return Instant.now().plusSeconds(segundos);
    }

    private ResultActions acessarCom(String emissor, String dono, Instant expiraEm, Algorithm algoritmo) throws Exception {
        return acessar("Bearer " + JWT.create()
                .withIssuer(emissor)
                .withSubject(dono)
                .withExpiresAt(expiraEm)
                .sign(algoritmo));
    }

    private ResultActions acessar(String cabecalho) throws Exception {
        return mockMvc.perform(get(ROTA).header(HttpHeaders.AUTHORIZATION, cabecalho));
    }
}
