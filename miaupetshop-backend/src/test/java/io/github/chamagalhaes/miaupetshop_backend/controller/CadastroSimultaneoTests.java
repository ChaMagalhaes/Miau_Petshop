package io.github.chamagalhaes.miaupetshop_backend.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

// Separado do CadastroTests porque não pode ter @Transactional: cada requisição roda em
// outra thread e confirma a própria transação, então a limpeza é feita à mão
@SpringBootTest
@AutoConfigureMockMvc
class CadastroSimultaneoTests {

    private final String email = "simultaneo-" + UUID.randomUUID() + "@teste.com";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void apagarUsuario() {
        jdbc.update("DELETE FROM usuarios WHERE email = ?", email);
    }

    @Test
    @DisplayName("Dois cadastros simultâneos com o mesmo e-mail: um é criado e o outro recebe 409")
    void mesmoEmail() throws Exception {
        Callable<Integer> cadastro = () -> mockMvc.perform(post("/auth/cadastro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nomeCompleto": "Cliente Teste", "email": "%s", "senha": "senha-de-teste-123"}
                                """.formatted(email)))
                .andReturn().getResponse().getStatus();
        var respostas = new ArrayList<Integer>();

        try (var executor = Executors.newFixedThreadPool(2)) {
            for (var resultado : executor.invokeAll(List.of(cadastro, cadastro))) {
                respostas.add(resultado.get());
            }
        }

        assertThat(respostas).containsExactlyInAnyOrder(201, 409);
    }
}
