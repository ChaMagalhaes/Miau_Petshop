package io.github.chamagalhaes.miaupetshop_backend.controller;

import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dtos.AutenticacaoRequest;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dtos.AutenticacaoResponse;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuarios.Usuario;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AutenticacaoController {

    private final AuthenticationManager authenticationManager;

    public AutenticacaoController(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/login")
    public ResponseEntity<AutenticacaoResponse> post(@RequestBody @Valid AutenticacaoRequest dados) {
        var credenciais = UsernamePasswordAuthenticationToken.unauthenticated(dados.email(), dados.senha());
        var usuario = (Usuario) authenticationManager.authenticate(credenciais).getPrincipal();

        return ResponseEntity.ok(new AutenticacaoResponse(usuario.getNome(), usuario.getEmail()));
    }
}
