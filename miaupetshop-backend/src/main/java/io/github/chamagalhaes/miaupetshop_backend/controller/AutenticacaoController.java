package io.github.chamagalhaes.miaupetshop_backend.controller;

import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.AutenticacaoService;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.AutenticacaoRequest;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.AutenticacaoResponse;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.RefreshRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AutenticacaoController {

    private final AutenticacaoService autenticacaoService;

    public AutenticacaoController(AutenticacaoService autenticacaoService) {
        this.autenticacaoService = autenticacaoService;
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
}
