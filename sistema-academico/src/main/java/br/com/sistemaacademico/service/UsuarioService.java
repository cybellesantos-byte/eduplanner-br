package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AtualizarSenhaRequest;
import br.com.sistemaacademico.dto.UsuarioRequest;
import br.com.sistemaacademico.dto.UsuarioResponse;
import br.com.sistemaacademico.dto.PreferenciasNotificacao;
import br.com.sistemaacademico.enums.CorDoTema;
import br.com.sistemaacademico.enums.ModoDoTema;
import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Usuario;
import br.com.sistemaacademico.repository.UsuarioRepository;
import br.com.sistemaacademico.security.CodificadorSenha;
import br.com.sistemaacademico.validator.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;

public class UsuarioService {

    private static final Logger logger =
            LoggerFactory.getLogger(UsuarioService.class);

    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    private ConfirmacaoDeEmailService confirmacao;

    /** Com envio de e-mail ligado, o endereço novo só vale depois de confirmado. */
    public void usarConfirmacao(ConfirmacaoDeEmailService confirmacao) {
        this.confirmacao = confirmacao;
    }

    public UsuarioResponse cadastrar(UsuarioRequest request) {
        UsuarioValidator.validarCadastro(request);

        String email = normalizarEmail(request.getEmail());

        logger.info("Iniciando cadastro de usuário.");

        verificarEmailDisponivel(email);

        Usuario usuario = criarUsuario(request, email);
        Usuario usuarioSalvo = usuarioRepository.salvar(usuario);

        logger.info(
                "Usuário cadastrado com sucesso. UsuarioId={}",
                usuarioSalvo.getId()
        );

        return criarResponse(usuarioSalvo);
    }

    public UsuarioResponse buscarPorId(Long id) {
        logger.info("Buscando usuário por ID. UsuarioId={}", id);

        Usuario usuario = buscarUsuarioOuLancarException(id);

        logger.info("Usuário encontrado. UsuarioId={}", usuario.getId());

        return criarResponse(usuario);
    }
    public UsuarioResponse atualizar(Long id, UsuarioRequest request) {
        validarAtualizacaoPerfil(request);

        logger.info("Iniciando atualização de usuário. UsuarioId={}", id);

        Usuario usuario = buscarUsuarioOuLancarException(id);
        String email = normalizarEmail(request.getEmail());

        if (!usuario.getEmail().equalsIgnoreCase(email)) {
            // A senha vem ANTES de qualquer outra conferência: quem só tem a sessão (um navegador
            // esquecido aberto) não pode trocar o e-mail para depois pedir "esqueci a senha" nele,
            // nem descobrir por aqui quais e-mails já estão cadastrados.
            exigirSenhaAtual(
                    usuario,
                    request.getSenhaAtual(),
                    "Informe a sua senha atual para trocar o e-mail."
            );

            if (confirmacao != null && confirmacao.ativo()) {
                confirmacao.pedirTroca(id, request.getNome().trim(), usuario.getEmail(), email,
                        usuarioRepository.existePorEmail(email));
                // a conta continua com o e-mail antigo até o link ser aberto
                email = usuario.getEmail();

            } else if (usuarioRepository.existePorEmail(email)) {
                logger.warn(
                        "Tentativa de atualização com e-mail já cadastrado. UsuarioId={}",
                        id
                );
                throw new ConflictException("Email já cadastrado.");
            }
        }

        usuario.setNome(request.getNome().trim());
        usuario.setEmail(email);

        usuarioRepository.atualizar(usuario);

        logger.info("Usuário atualizado com sucesso. UsuarioId={}", id);

        return criarResponse(usuario);
    }

    public void atualizarSenha(Long id, AtualizarSenhaRequest request) {
        AtualizarSenhaValidator.validar(request);

        logger.info("Iniciando atualização de senha. UsuarioId={}", id);

        Usuario usuario = buscarUsuarioOuLancarException(id);

        if (!CodificadorSenha.verificar(request.getSenhaAtual(), usuario.getSenha())) {
            logger.warn(
                    "Tentativa de atualização de senha com senha atual inválida. UsuarioId={}",
                    id
            );

            throw new UnauthorizedException("Senha atual inválida.");
        }

        if (CodificadorSenha.verificar(request.getNovaSenha(), usuario.getSenha())) {
            throw new ValidationException("A nova senha precisa ser diferente da atual.");
        }

        // Também registra o instante da troca: os tokens de login emitidos
        // antes dele deixam de valer.
        usuarioRepository.atualizarSenha(
                id,
                CodificadorSenha.gerarHash(request.getNovaSenha())
        );

        logger.info("Senha atualizada com sucesso. UsuarioId={}", id);
    }

    /**
     * Desativa a conta. Exige a senha de hoje: um clique numa sessão esquecida não pode trancar a conta.
     * A pessoa volta pela recuperação de senha (o link no e-mail prova que a conta é dela).
     */
    public void desativar(Long id, String senhaAtual) {
        logger.info("Iniciando desativação de usuário. UsuarioId={}", id);

        Usuario usuario = buscarUsuarioOuLancarException(id);

        exigirSenhaAtual(
                usuario,
                senhaAtual,
                "Informe a sua senha para desativar a conta."
        );

        usuarioRepository.desativar(id);

        logger.info("Usuário desativado com sucesso. UsuarioId={}", id);
    }

    /** Apaga a conta e todos os dados dela. Exige a senha de hoje: não tem volta. */
    public void excluir(Long id, String senhaAtual) {
        Usuario usuario = buscarUsuarioOuLancarException(id);

        exigirSenhaAtual(
                usuario,
                senhaAtual,
                "Informe a sua senha para excluir a conta."
        );

        usuarioRepository.excluir(id);

        logger.info("Conta excluída a pedido da pessoa. UsuarioId={}", id);
    }

    /** Confere a senha de hoje. Em branco é pedido incompleto (400); errada é recusada (401). */
    private void exigirSenhaAtual(Usuario usuario, String senhaInformada, String mensagemSeVazia) {
        if (senhaInformada == null || senhaInformada.isBlank()) {
            throw new ValidationException(mensagemSeVazia);
        }

        if (!CodificadorSenha.verificar(senhaInformada, usuario.getSenha())) {
            logger.warn(
                    "Senha atual inválida ao confirmar uma ação sensível. UsuarioId={}",
                    usuario.getId()
            );

            throw new UnauthorizedException("Senha atual inválida.");
        }
    }

    private Usuario buscarUsuarioOuLancarException(Long id) {
        return usuarioRepository.buscarPorId(id)
                .orElseThrow(() -> {
                    logger.warn("Usuário não encontrado. UsuarioId={}", id);
                    return new NotFoundException("Usuário não encontrado.");
                });
    }

    private void verificarEmailDisponivel(String email) {
        if (usuarioRepository.existePorEmail(email)) {
            logger.warn(
                    "Tentativa de cadastro com e-mail já cadastrado."
            );

            throw new ConflictException("Email já cadastrado.");
        }
    }

    private void validarAtualizacaoPerfil(UsuarioRequest request) {
        if (request == null) {
            throw new ValidationException("Dados do usuário são obrigatórios.");
        }

        NomeValidator.validar(request.getNome());
        EmailValidator.validar(request.getEmail());
    }

    private Usuario criarUsuario(
            UsuarioRequest request,
            String email
    ) {
        LocalDateTime agora = Agora.agora();

        String senhaCriptografada =
                CodificadorSenha.gerarHash(request.getSenha());

        Usuario usuario = new Usuario(
                null,
                request.getNome().trim(),
                email,
                senhaCriptografada,
                true,
                agora,
                agora
        );

        usuario.setTemaCor(escolherTemaNoCadastro(request.getTemaCor()));
        usuario.setTemaModo(escolherModoNoCadastro(request.getTemaModo()));

        return usuario;
    }

    /** Sem cor informada vale o padrão (azul); uma cor que não existe é recusada. */
    private String escolherTemaNoCadastro(String pedido) {
        if (pedido == null || pedido.isBlank()) {
            return CorDoTema.PADRAO.valor();
        }

        return validarTema(pedido);
    }

    /** Sem modo informado vale o padrão (seguir o computador); um modo que não existe é recusado. */
    private String escolherModoNoCadastro(String pedido) {
        if (pedido == null || pedido.isBlank()) {
            return ModoDoTema.PADRAO.valor();
        }

        return validarModo(pedido);
    }

    private String validarModo(String pedido) {
        String valor = pedido.trim();

        if (!ModoDoTema.valida(valor)) {
            throw new ValidationException(
                    "Modo do tema inválido. Escolha um dos modos oferecidos."
            );
        }

        return valor;
    }

    private String validarTema(String pedido) {
        String valor = pedido.trim();

        if (!CorDoTema.valida(valor)) {
            throw new ValidationException(
                    "Cor do tema inválida. Escolha uma das cores oferecidas."
            );
        }

        return valor;
    }

    /**
     * Troca a cor do tema da conta. Devolve o valor gravado, que é o que a sessão
     * e as telas passam a usar.
     */
    /** Quais avisos a pessoa quer ver no sino. */
    public PreferenciasNotificacao preferenciasDeNotificacao(Long id) {
        Usuario usuario = buscarUsuarioOuLancarException(id);

        return new PreferenciasNotificacao(
                usuario.isNotifTarefas(),
                usuario.isNotifEventos(),
                usuario.isNotifResumo()
        );
    }

    public PreferenciasNotificacao atualizarPreferenciasDeNotificacao(
            Long id,
            boolean tarefas,
            boolean eventos,
            boolean resumo
    ) {
        buscarUsuarioOuLancarException(id);

        usuarioRepository.atualizarPreferenciasDeNotificacao(id, tarefas, eventos, resumo);

        logger.info(
                "Preferências de notificação atualizadas. UsuarioId={}, Tarefas={}, Eventos={}, Resumo={}",
                id, tarefas, eventos, resumo
        );

        return new PreferenciasNotificacao(tarefas, eventos, resumo);
    }

    public String atualizarTemaCor(Long id, String pedido) {
        if (pedido == null || pedido.isBlank()) {
            throw new ValidationException("Escolha uma cor.");
        }

        String valor = validarTema(pedido);

        buscarUsuarioOuLancarException(id);
        usuarioRepository.atualizarTemaCor(id, valor);

        logger.info("Cor do tema atualizada. UsuarioId={}, Cor={}", id, valor);

        return valor;
    }

    /**
     * Troca o modo claro/escuro da conta. Devolve o valor gravado, que é o que a
     * sessão e as telas passam a usar.
     */
    public String atualizarTemaModo(Long id, String pedido) {
        if (pedido == null || pedido.isBlank()) {
            throw new ValidationException("Escolha um modo.");
        }

        String valor = validarModo(pedido);

        buscarUsuarioOuLancarException(id);
        usuarioRepository.atualizarTemaModo(id, valor);

        logger.info("Modo do tema atualizado. UsuarioId={}, Modo={}", id, valor);

        return valor;
    }

    private UsuarioResponse criarResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.isAtivo(),
                usuario.getTemaCor(),
                usuario.getTemaModo()
        );
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase();
    }

}