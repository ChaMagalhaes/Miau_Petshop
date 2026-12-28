package io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao;

import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.AutenticacaoRequest;
import io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto.AutenticacaoResponse;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.TokenService;
import io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.refresh.RefreshTokenService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Objects;

@Service
public class AutenticacaoService {
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;

    public AutenticacaoService(AuthenticationManager authenticationManager,
                               TokenService tokenService,
                               RefreshTokenService refreshTokenService) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
    }

    public AutenticacaoResponse login(AutenticacaoRequest dados) {
        var email = dados.email().trim().toLowerCase(Locale.ROOT);
        var credenciais = UsernamePasswordAuthenticationToken.unauthenticated(email, dados.senha());
        var autenticacao = authenticationManager.authenticate(credenciais);
        var usuario = (Usuario) Objects.requireNonNull(autenticacao.getPrincipal());

        return new AutenticacaoResponse(
                tokenService.gerarToken(usuario.getId()),
                refreshTokenService.gerarRefreshToken(usuario.getId())
        );
    }

    public AutenticacaoResponse renovar(String refreshToken) {
        var renovacao = refreshTokenService.renovar(refreshToken);

        return new AutenticacaoResponse(
                tokenService.gerarToken(renovacao.usuario().getId()),
                renovacao.refreshToken());
    }

    public void logout(String refreshToken) {
        refreshTokenService.revogar(refreshToken);
    }

}
