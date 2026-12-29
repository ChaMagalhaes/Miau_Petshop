package io.github.chamagalhaes.miaupetshop_backend.domain.usuario;

import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilPapel;
import io.github.chamagalhaes.miaupetshop_backend.domain.perfil.PerfilRepository;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.dto.DadosCadastroUsuarioRequest;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.dto.UsuarioCadastroResponse;
import jakarta.transaction.Transactional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class CadastroUsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PerfilRepository perfilRepository;
    private final PasswordEncoder passwordEncoder;

    public CadastroUsuarioService(UsuarioRepository usuarioRepository, PerfilRepository perfilRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.perfilRepository = perfilRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UsuarioCadastroResponse cadastrar(DadosCadastroUsuarioRequest dados) {
        if(usuarioRepository.existsByEmail(dados.email())) {
            throw new EmailJaCadastradoException();
        }

        var perfil = perfilRepository.findByPapel(PerfilPapel.CLIENTE)
                .orElseThrow(() -> new IllegalStateException(("Perfil CLIENTE não encontrado no banco de dados")));

        var usuario = new Usuario(
                dados.nomeCompleto(),
                dados.email(),
                passwordEncoder.encode(dados.senha()),
                perfil
        );

        try {
            return UsuarioCadastroResponse.de(usuarioRepository.saveAndFlush(usuario));
        }catch(DataIntegrityViolationException e) {
            // Dois cadastros simultâneos podem passar pelo existsByEmail; o banco decide
            if (e.getCause() instanceof ConstraintViolationException causa
                    && "uk_usuarios_email".equals(causa.getConstraintName())) {
                throw new EmailJaCadastradoException();
            }
            throw e;
        }
    }
}
