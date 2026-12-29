package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.EventoRequest;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Evento;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.repository.EventoRepository;
import br.com.sistemaacademico.validator.EventoValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

public class EventoService {

    private static final Logger logger =
            LoggerFactory.getLogger(EventoService.class);

    private static final int LIMITE_EVENTOS_DASHBOARD = 5;

    private final EventoRepository eventoRepository;
    private final DisciplinaRepository disciplinaRepository;

    public EventoService(
            EventoRepository eventoRepository
    ) {
        this(eventoRepository, null);
    }

    public EventoService(
            EventoRepository eventoRepository,
            DisciplinaRepository disciplinaRepository
    ) {
        this.eventoRepository = eventoRepository;
        this.disciplinaRepository = disciplinaRepository;
    }

    /** Os eventos (provas, trabalhos...) ligados a uma disciplina, do mais próximo ao mais distante. */
    public List<EventoResponse> listarPorDisciplina(Long disciplinaId, Long usuarioId) {
        validarUsuarioId(usuarioId);

        return eventoRepository.listarPorUsuario(usuarioId).stream()
                .filter(evento -> disciplinaId != null && disciplinaId.equals(evento.getDisciplinaId()))
                .sorted(Comparator.comparing(Evento::getDataEvento))
                .map(EventoResponse::fromEntity)
                .toList();
    }

    private void validarDisciplinaDoUsuario(Long disciplinaId, Long usuarioId) {
        if (disciplinaId == null) {
            return;
        }

        boolean doUsuario = disciplinaRepository != null
                && disciplinaRepository.buscarPorId(disciplinaId)
                .filter(d -> usuarioId.equals(d.getUsuarioId()))
                .isPresent();

        if (!doUsuario) {
            throw new ValidationException("Disciplina informada não encontrada.");
        }
    }

    public EventoResponse cadastrar(
            EventoRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        EventoValidator.validarCadastro(request);

        Evento evento = criarEvento(
                request,
                usuarioId
        );

        Evento eventoSalvo =
                eventoRepository.salvar(evento);

        logger.info(
                "Evento cadastrado com sucesso. EventoId={}, UsuarioId={}",
                eventoSalvo.getId(),
                usuarioId
        );

        return EventoResponse.fromEntity(
                eventoSalvo
        );
    }

    public List<EventoResponse> listarPorUsuario(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        return eventoRepository
                .listarPorUsuario(usuarioId)
                .stream()
                .map(EventoResponse::fromEntity)
                .toList();
    }

    public List<EventoResponse> eventosDaSemana(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        LocalDate hoje = Agora.hoje();

        LocalDate inicioSemana = hoje.with(
                TemporalAdjusters.previousOrSame(
                        DayOfWeek.MONDAY
                )
        );

        LocalDate fimSemana = hoje.with(
                TemporalAdjusters.nextOrSame(
                        DayOfWeek.SUNDAY
                )
        );

        LocalDateTime inicio =
                inicioSemana.atStartOfDay();

        LocalDateTime fim =
                fimSemana.atTime(
                        LocalTime.MAX
                );

        List<EventoResponse> eventos =
                eventoRepository
                        .listarPorUsuario(usuarioId)
                        .stream()
                        .filter(evento ->
                                evento.getDataEvento() != null
                        )
                        .filter(evento ->
                                !evento.getDataEvento()
                                        .isBefore(inicio)
                        )
                        .filter(evento ->
                                !evento.getDataEvento()
                                        .isAfter(fim)
                        )
                        .sorted(
                                Comparator.comparing(
                                        Evento::getDataEvento
                                )
                        )
                        .limit(LIMITE_EVENTOS_DASHBOARD)
                        .map(EventoResponse::fromEntity)
                        .toList();

        logger.info(
                "Eventos da semana consultados para o Dashboard. UsuarioId={}, Quantidade={}, InicioSemana={}, FimSemana={}",
                usuarioId,
                eventos.size(),
                inicioSemana,
                fimSemana
        );

        return eventos;
    }

    public EventoResponse buscarPorId(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Evento evento = buscarEventoDoUsuario(
                id,
                usuarioId
        );

        return EventoResponse.fromEntity(
                evento
        );
    }

    public EventoResponse atualizar(
            Long id,
            EventoRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Evento evento = buscarEventoDoUsuario(
                id,
                usuarioId
        );

        // A data só precisa estar no futuro se mudou: dá para corrigir o título
        // ou a descrição de um evento que já aconteceu.
        EventoValidator.validarAtualizacao(
                request,
                evento.getDataEvento()
        );

        evento.setTitulo(
                request.getTitulo().trim()
        );

        evento.setDescricao(
                tratarDescricao(
                        request.getDescricao()
                )
        );

        evento.setCategoria(
                request.getCategoria()
                        .trim()
                        .toUpperCase()
        );

        evento.setDataEvento(
                request.getDataEvento()
        );
        validarDisciplinaDoUsuario(request.getDisciplinaId(), usuarioId);
        evento.setDisciplinaId(request.getDisciplinaId());

        Evento eventoAtualizado =
                eventoRepository.atualizar(evento);

        logger.info(
                "Evento atualizado com sucesso. EventoId={}, UsuarioId={}",
                id,
                usuarioId
        );

        return EventoResponse.fromEntity(
                eventoAtualizado
        );
    }

    public void excluir(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Evento evento = buscarEventoDoUsuario(
                id,
                usuarioId
        );

        eventoRepository.excluir(
                evento.getId()
        );

        logger.info(
                "Evento excluído com sucesso. EventoId={}, UsuarioId={}",
                id,
                usuarioId
        );
    }

    private Evento criarEvento(
            EventoRequest request,
            Long usuarioId
    ) {
        validarDisciplinaDoUsuario(request.getDisciplinaId(), usuarioId);

        Evento novo = new Evento(
                null,
                usuarioId,
                request.getTitulo().trim(),
                tratarDescricao(
                        request.getDescricao()
                ),
                request.getCategoria()
                        .trim()
                        .toUpperCase(),
                request.getDataEvento()
        );
        novo.setDisciplinaId(request.getDisciplinaId());
        return novo;
    }

    private Evento buscarEventoDoUsuario(
            Long id,
            Long usuarioId
    ) {
        validarId(
                id,
                "ID do evento é obrigatório."
        );

        Evento evento = eventoRepository
                .buscarPorId(id)
                .orElseThrow(() ->
                        new NotFoundException("Evento não encontrado.")
                );

        if (!evento.getUsuarioId().equals(usuarioId)) {
            logger.warn(
                    "Tentativa de acesso a evento de outro usuário. EventoId={}, UsuarioId={}",
                    id,
                    usuarioId
            );

            throw new NotFoundException("Evento não encontrado.");
        }

        return evento;
    }

    private String tratarDescricao(
            String descricao
    ) {
        if (descricao == null
                || descricao.isBlank()) {
            return null;
        }

        return descricao.trim();
    }

    private void validarUsuarioId(
            Long usuarioId
    ) {
        validarId(
                usuarioId,
                "Usuário autenticado é obrigatório."
        );
    }

    private void validarId(
            Long id,
            String mensagemErro
    ) {
        if (id == null || id <= 0) {
            throw new ValidationException(
                    mensagemErro
            );
        }
    }
}