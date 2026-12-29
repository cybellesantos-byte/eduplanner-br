package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.Aula;
import br.com.sistemaacademico.dto.GradeSemanal;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.repository.AulaRepository;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** A grade de aulas: os horários fixos da semana, de todas as disciplinas juntas. */
public class GradeService {

    public static final int LIMITE_DE_AULAS = 100;
    public static final int TAMANHO_DA_SALA = 40;

    private static final String[] NOMES = {
            "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"};
    private static final String AULA_NAO_ENCONTRADA = "Aula não encontrada.";

    private final DisciplinaService disciplinaService;
    private final AulaRepository repository;

    public GradeService(DisciplinaService disciplinaService, AulaRepository repository) {
        this.disciplinaService = disciplinaService;
        this.repository = repository;
    }

    /** Todas as aulas, já marcando as que batem de horário. */
    public List<Aula> listar(Long usuarioId) {
        List<Aula> aulas = repository.listar(usuarioId);

        return aulas.stream()
                .map(aula -> aula.comConflito(aulas.stream().anyMatch(aula::bateCom)))
                .toList();
    }

    /** As aulas de um dia (1 = segunda ... 7 = domingo). */
    public List<Aula> doDia(Long usuarioId, int diaSemana) {
        return listar(usuarioId).stream().filter(a -> a.diaSemana() == diaSemana).toList();
    }

    public GradeSemanal semana(Long usuarioId) {
        List<Aula> aulas = listar(usuarioId);
        List<GradeSemanal.Dia> dias = new ArrayList<>();

        // Segunda a sexta sempre aparecem; sábado e domingo, só se houver aula.
        for (int numero = 1; numero <= 7; numero++) {
            int dia = numero;
            List<Aula> doDia = aulas.stream().filter(a -> a.diaSemana() == dia).toList();

            if (numero <= 5 || !doDia.isEmpty()) {
                dias.add(new GradeSemanal.Dia(numero, NOMES[numero - 1], doDia));
            }
        }

        List<GradeSemanal.Linha> linhas = aulas.stream()
                .sorted((a, b) -> a.inicio().equals(b.inicio())
                        ? a.fim().compareTo(b.fim())
                        : a.inicio().compareTo(b.inicio()))
                .map(Aula::horario)
                .distinct()
                .map(horario -> new GradeSemanal.Linha(horario, dias.stream()
                        .map(dia -> dia.aulas().stream().filter(a -> a.horario().equals(horario)).toList())
                        .toList()))
                .toList();

        return new GradeSemanal(dias, linhas, aulas.size(), aulas.stream().anyMatch(Aula::conflito));
    }

    public void cadastrar(Long usuarioId, String disciplina, String dia, String inicio, String fim, String sala) {
        Dados dados = validar(null, usuarioId, disciplina, dia, inicio, fim, sala);

        if (repository.listar(usuarioId).size() >= LIMITE_DE_AULAS) {
            throw new ValidationException("A grade já tem " + LIMITE_DE_AULAS + " aulas, que é o máximo.");
        }

        repository.salvar(dados.disciplinaId, dados.dia, dados.inicio, dados.fim, dados.sala);
    }

    public void atualizar(Long id, Long usuarioId, String disciplina, String dia, String inicio, String fim,
                          String sala) {
        Dados dados = validar(id, usuarioId, disciplina, dia, inicio, fim, sala);

        if (!repository.atualizar(id, usuarioId, dados.disciplinaId, dados.dia, dados.inicio, dados.fim,
                dados.sala)) {
            throw new NotFoundException(AULA_NAO_ENCONTRADA);
        }
    }

    public void excluir(Long id, Long usuarioId) {
        if (!repository.excluir(id, usuarioId)) {
            throw new NotFoundException(AULA_NAO_ENCONTRADA);
        }
    }

    private Dados validar(Long aulaId, Long usuarioId, String disciplina, String dia, String inicio, String fim, String sala) {
        long disciplinaId = numero(disciplina, "Escolha a disciplina.");
        // Dá "não encontrada" se a disciplina é de outra pessoa.
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        long diaSemana = numero(dia, "Escolha o dia da semana.");
        if (diaSemana < 1 || diaSemana > 7) {
            throw new ValidationException("Escolha o dia da semana.");
        }

        LocalTime comeca = hora(inicio, "Informe a hora de início.");
        LocalTime termina = hora(fim, "Informe a hora do fim.");
        if (!termina.isAfter(comeca)) {
            throw new ValidationException("A aula precisa terminar depois de começar.");
        }

        recusarHorarioOcupado(aulaId, usuarioId, (int) diaSemana, comeca, termina);

        String limpa = sala == null || sala.isBlank() ? null : sala.trim();
        if (limpa != null && limpa.length() > TAMANHO_DA_SALA) {
            throw new ValidationException("A sala pode ter no máximo " + TAMANHO_DA_SALA + " letras.");
        }

        return new Dados(disciplinaId, (int) diaSemana, comeca, termina, limpa);
    }

    /** Duas aulas no mesmo dia não podem ocupar o mesmo horário (terminar às 20:40 e começar às 20:40 pode). */
    private void recusarHorarioOcupado(Long aulaId, Long usuarioId, int dia, LocalTime comeca, LocalTime termina) {
        repository.listar(usuarioId).stream()
                .filter(outra -> !outra.id().equals(aulaId))
                .filter(outra -> outra.diaSemana() == dia
                        && comeca.isBefore(outra.fim())
                        && termina.isAfter(outra.inicio()))
                .findFirst()
                .ifPresent(outra -> {
                    throw new ValidationException("Esse horário bate com a aula de " + outra.disciplina()
                            + " (" + NOMES[dia - 1] + ", " + outra.horario() + "). Escolha outro horário.");
                });
    }

    private static long numero(String valor, String mensagem) {
        try {
            return Long.parseLong(valor == null ? "" : valor.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(mensagem);
        }
    }

    private static LocalTime hora(String valor, String mensagem) {
        try {
            return LocalTime.parse(valor == null ? "" : valor.trim()).withSecond(0).withNano(0);
        } catch (DateTimeParseException e) {
            throw new ValidationException(mensagem);
        }
    }

    private record Dados(long disciplinaId, int dia, LocalTime inicio, LocalTime fim, String sala) {
    }
}
