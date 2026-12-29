package io.github.chamagalhaes.miaupetshop_backend.controller;

import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.AutenticacaoService;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.AutenticacaoRequest;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.AutenticacaoResponse;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.RefreshRequest;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.CadastroUsuarioService;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.dto.DadosCadastroUsuarioRequest;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.dto.UsuarioCadastroResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AutenticacaoController {

    private final AutenticacaoService autenticacaoService;
    private final CadastroUsuarioService cadastroUsuarioService;

    public AutenticacaoController(AutenticacaoService autenticacaoService, CadastroUsuarioService cadastroUsuarioService) {
        this.autenticacaoService = autenticacaoService;
        this.cadastroUsuarioService = cadastroUsuarioService;
    }

    //TODO: Fazer verificar número de tentativas por IP
    @PostMapping("/login")
    public ResponseEntity<AutenticacaoResponse> login(@RequestBody @Valid AutenticacaoRequest dados) {
        return ResponseEntity.ok(autenticacaoService.login(dados));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AutenticacaoResponse> refresh(@RequestBody @Valid RefreshRequest dados) {
        return ResponseEntity.ok(autenticacaoService.renovar(dados.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody @Valid RefreshRequest dados) {
        autenticacaoService.logout(dados.refreshToken());
        return ResponseEntity.noContent().build();
    }

    //TODO: Fazer que após o cadastro já retornar os tokens para já estar logado
    @PostMapping("/cadastro")
    public ResponseEntity<UsuarioCadastroResponse> cadastrar(@RequestBody @Valid DadosCadastroUsuarioRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cadastroUsuarioService.cadastrar(dados));
    }
}
