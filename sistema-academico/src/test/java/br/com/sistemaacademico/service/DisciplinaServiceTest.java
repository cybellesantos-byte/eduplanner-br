package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.DisciplinaDashboardResponse;
import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import br.com.sistemaacademico.exception.ConflictException;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários do DisciplinaService")
class DisciplinaServiceTest {

    @Mock
    private DisciplinaRepository disciplinaRepository;

    @InjectMocks
    private DisciplinaService disciplinaService;

    private static final Long DISCIPLINA_ID = 1L;
    private static final Long USUARIO_ID = 10L;
    private static final Long OUTRO_USUARIO_ID = 99L;

    private static final String NOME_DISCIPLINA =
            "Programação Orientada a Objetos";

    private static final String PROFESSOR = "Rodrigo Silva";
    private static final Integer CARGA_HORARIA = 60;
    private static final Integer TOTAL_AULAS = 30;
    private static final Integer FALTAS_INICIAIS = 0;

    private static final String NOME_ATUALIZADO =
            "Estrutura de Dados";

    private static final String PROFESSOR_ATUALIZADO =
            "Ana Souza";

    private static final Integer CARGA_HORARIA_ATUALIZADA = 80;
    private static final Integer TOTAL_AULAS_ATUALIZADO = 40;

    @Test
    @DisplayName("Deve cadastrar disciplina quando dados forem válidos")
    void deveCadastrarDisciplinaQuandoDadosForemValidos() {

        mockarSalvarDisciplina(criarDisciplinaValida());

        DisciplinaResponse response =
                disciplinaService.cadastrar(
                        criarRequestValido(),
                        USUARIO_ID
                );

        assertEquals(DISCIPLINA_ID, response.getId());
        assertEquals(NOME_DISCIPLINA, response.getNome());
        assertEquals(PROFESSOR, response.getProfessor());
        assertEquals(CARGA_HORARIA, response.getCargaHoraria());
        assertEquals(TOTAL_AULAS, response.getTotalAulas());
        assertEquals(FALTAS_INICIAIS, response.getFaltas());
        assertEquals(100.0,
                response.getPercentualFrequencia());

        verify(disciplinaRepository,
                times(1)).salvar(any(Disciplina.class));
    }

    @Test
    @DisplayName("Deve salvar disciplina com usuário autenticado e faltas zeradas")
    void deveSalvarDisciplinaComUsuarioAutenticadoEFaltasZeradas() {

        mockarSalvarDisciplina(criarDisciplinaValida());

        disciplinaService.cadastrar(
                criarRequestValido(),
                USUARIO_ID
        );

        ArgumentCaptor<Disciplina> captor =
                ArgumentCaptor.forClass(Disciplina.class);

        verify(disciplinaRepository).salvar(captor.capture());

        Disciplina disciplinaCapturada = captor.getValue();

        assertEquals(USUARIO_ID,
                disciplinaCapturada.getUsuarioId());

        assertEquals(FALTAS_INICIAIS,
                disciplinaCapturada.getFaltas());

        assertEquals(NOME_DISCIPLINA,
                disciplinaCapturada.getNome());

        assertEquals(PROFESSOR,
                disciplinaCapturada.getProfessor());

        assertEquals(CARGA_HORARIA,
                disciplinaCapturada.getCargaHoraria());

        assertEquals(TOTAL_AULAS,
                disciplinaCapturada.getTotalAulas());
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com usuário inválido")
    void deveLancarValidationExceptionAoCadastrarComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        disciplinaService.cadastrar(
                                criarRequestValido(),
                                null
                        )
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve listar disciplinas do usuário")
    void deveListarDisciplinasDoUsuario() {

        mockarListagemPorUsuario(criarDisciplinaValida());

        List<DisciplinaResponse> responses =
                disciplinaService.listarPorUsuario(
                        USUARIO_ID
                );

        assertEquals(1, responses.size());
        assertEquals(DISCIPLINA_ID,
                responses.get(0).getId());

        assertEquals(NOME_DISCIPLINA,
                responses.get(0).getNome());

        verify(disciplinaRepository,
                times(1)).listarPorUsuarioId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve retornar lista vazia ao listar disciplinas de usuário sem disciplinas")
    void deveRetornarListaVaziaAoListarDisciplinasDeUsuarioSemDisciplinas() {

        when(disciplinaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of());

        List<DisciplinaResponse> responses =
                disciplinaService.listarPorUsuario(
                        USUARIO_ID
                );

        assertTrue(responses.isEmpty());

        verify(disciplinaRepository,
                times(1)).listarPorUsuarioId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar com usuário inválido")
    void deveLancarValidationExceptionAoListarComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> disciplinaService.listarPorUsuario(0L)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve buscar disciplina por ID quando pertencer ao usuário")
    void deveBuscarDisciplinaPorIdQuandoPertencerAoUsuario() {

        mockarDisciplinaValida();

        DisciplinaResponse response =
                disciplinaService.buscarPorId(
                        DISCIPLINA_ID,
                        USUARIO_ID
                );

        assertEquals(DISCIPLINA_ID, response.getId());
        assertEquals(NOME_DISCIPLINA, response.getNome());

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar disciplina inexistente")
    void deveLancarNotFoundExceptionAoBuscarDisciplinaInexistente() {

        mockarDisciplinaInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> disciplinaService.buscarPorId(
                        DISCIPLINA_ID,
                        USUARIO_ID
                )
        );

        assertEquals("Disciplina não encontrada.",
                exception.getMessage());

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar disciplina de outro usuário")
    void deveLancarNotFoundExceptionAoBuscarDisciplinaDeOutroUsuario() {

        mockarDisciplinaDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> disciplinaService.buscarPorId(
                        DISCIPLINA_ID,
                        USUARIO_ID
                )
        );

        assertEquals(
                "Disciplina não encontrada.",
                exception.getMessage()
        );

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve atualizar disciplina quando pertencer ao usuário")
    void deveAtualizarDisciplinaQuandoPertencerAoUsuario() {

        Disciplina disciplina = criarDisciplinaValida();

        mockarDisciplinaValida(disciplina);

        DisciplinaResponse response =
                disciplinaService.atualizar(
                        DISCIPLINA_ID,
                        criarRequestAtualizacaoValido(),
                        USUARIO_ID
                );

        assertEquals(NOME_ATUALIZADO, response.getNome());
        assertEquals(PROFESSOR_ATUALIZADO, response.getProfessor());
        assertEquals(CARGA_HORARIA_ATUALIZADA,
                response.getCargaHoraria());
        assertEquals(TOTAL_AULAS_ATUALIZADO,
                response.getTotalAulas());

        verify(disciplinaRepository,
                times(1)).atualizar(disciplina);
    }

    @Test
    @DisplayName("Deve atualizar disciplina com dados tratados")
    void deveAtualizarDisciplinaComDadosTratados() {

        mockarDisciplinaValida();

        disciplinaService.atualizar(
                DISCIPLINA_ID,
                criarRequestAtualizacaoComEspacos(),
                USUARIO_ID
        );

        ArgumentCaptor<Disciplina> captor =
                ArgumentCaptor.forClass(Disciplina.class);

        verify(disciplinaRepository).atualizar(captor.capture());

        Disciplina disciplinaCapturada = captor.getValue();

        assertEquals(NOME_ATUALIZADO,
                disciplinaCapturada.getNome());

        assertEquals(PROFESSOR_ATUALIZADO,
                disciplinaCapturada.getProfessor());

        assertEquals(CARGA_HORARIA_ATUALIZADA,
                disciplinaCapturada.getCargaHoraria());

        assertEquals(TOTAL_AULAS_ATUALIZADO,
                disciplinaCapturada.getTotalAulas());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar disciplina inexistente")
    void deveLancarNotFoundExceptionAoAtualizarDisciplinaInexistente() {

        mockarDisciplinaInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> disciplinaService.atualizar(
                        DISCIPLINA_ID,
                        criarRequestAtualizacaoValido(),
                        USUARIO_ID
                )
        );

        assertEquals("Disciplina não encontrada.",
                exception.getMessage());

        verify(disciplinaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar disciplina de outro usuário")
    void deveLancarNotFoundExceptionAoAtualizarDisciplinaDeOutroUsuario() {

        mockarDisciplinaDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> disciplinaService.atualizar(
                        DISCIPLINA_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals(
                "Disciplina não encontrada.",
                exception.getMessage()
        );

        verify(disciplinaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve excluir disciplina quando pertencer ao usuário")
    void deveExcluirDisciplinaQuandoPertencerAoUsuario() {

        mockarDisciplinaValida();

        disciplinaService.excluir(DISCIPLINA_ID, USUARIO_ID);

        verify(disciplinaRepository,
                times(1)).excluir(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir disciplina inexistente")
    void deveLancarNotFoundExceptionAoExcluirDisciplinaInexistente() {

        mockarDisciplinaInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> disciplinaService.excluir(
                        DISCIPLINA_ID,
                        USUARIO_ID
                )
        );

        assertEquals("Disciplina não encontrada.",
                exception.getMessage());

        verify(disciplinaRepository, never()).excluir(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir disciplina de outro usuário")
    void deveLancarNotFoundExceptionAoExcluirDisciplinaDeOutroUsuario() {

        mockarDisciplinaDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> disciplinaService.excluir(
                        DISCIPLINA_ID,
                        USUARIO_ID
                )
        );

        assertEquals(
                "Disciplina não encontrada.",
                exception.getMessage()
        );

        verify(disciplinaRepository, never()).excluir(any());
    }

    @Test
    @DisplayName("Deve atualizar faltas quando valor for válido")
    void deveAtualizarFaltasQuandoValorForValido() {

        Disciplina disciplina = criarDisciplinaValida();

        mockarDisciplinaValida(disciplina);

        DisciplinaResponse response =
                disciplinaService.atualizarFaltas(
                        DISCIPLINA_ID,
                        5,
                        USUARIO_ID
                );

        assertEquals(5, response.getFaltas());
        assertEquals(83.33,
                response.getPercentualFrequencia(),
                0.01);

        verify(disciplinaRepository,
                times(1)).atualizar(disciplina);
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando faltas forem nulas")
    void deveLancarValidationExceptionQuandoFaltasForemNulas() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        disciplinaService.atualizarFaltas(
                                DISCIPLINA_ID,
                                null,
                                USUARIO_ID
                        )
        );

        assertEquals("Quantidade de faltas é obrigatória.",
                exception.getMessage());

        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando faltas forem negativas")
    void deveLancarValidationExceptionQuandoFaltasForemNegativas() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        disciplinaService.atualizarFaltas(
                                DISCIPLINA_ID,
                                -1,
                                USUARIO_ID
                        )
        );

        assertEquals("Quantidade de faltas não pode ser negativa.",
                exception.getMessage());

        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando faltas forem maiores que total de aulas")
    void deveLancarValidationExceptionQuandoFaltasForemMaioresQueTotalAulas() {

        mockarDisciplinaValida();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        disciplinaService.atualizarFaltas(
                                DISCIPLINA_ID,
                                31,
                                USUARIO_ID
                        )
        );

        assertEquals(
                "Faltas não podem ser maiores que o total de aulas.",
                exception.getMessage()
        );

        verify(disciplinaRepository, never()).atualizar(any());
    }
    @Test
    @DisplayName("Deve gerar resumo de disciplinas para o Dashboard")
    void deveGerarResumoDeDisciplinasParaODashboard() {

        Disciplina primeiraDisciplina = criarDisciplinaValida();
        primeiraDisciplina.setTotalAulas(30);
        primeiraDisciplina.setFaltas(3);

        Disciplina segundaDisciplina = new Disciplina(
                2L,
                "Banco de Dados",
                "Maria Silva",
                60,
                20,
                2,
                USUARIO_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(disciplinaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(
                        primeiraDisciplina,
                        segundaDisciplina
                ));

        DisciplinaDashboardResponse response =
                disciplinaService.obterResumoDashboard(
                        USUARIO_ID
                );

        assertEquals(2, response.getTotalDisciplinas());
        assertEquals(2, response.getDisciplinas().size());
        assertEquals(
                90.0,
                response.getFrequenciaMedia(),
                0.01
        );

        verify(disciplinaRepository, times(1))
                .listarPorUsuarioId(USUARIO_ID);
    }

    private void mockarDisciplinaValida() {
        mockarDisciplinaValida(criarDisciplinaValida());
    }

    private void mockarDisciplinaValida(Disciplina disciplina) {
        when(disciplinaRepository.buscarPorId(DISCIPLINA_ID))
                .thenReturn(Optional.of(disciplina));
    }

    private void mockarDisciplinaInexistente() {
        when(disciplinaRepository.buscarPorId(DISCIPLINA_ID))
                .thenReturn(Optional.empty());
    }

    private void mockarDisciplinaDeOutroUsuario() {
        mockarDisciplinaValida(criarDisciplinaDeOutroUsuario());
    }

    private void mockarSalvarDisciplina(Disciplina disciplina) {
        when(disciplinaRepository.salvar(any(Disciplina.class)))
                .thenReturn(disciplina);
    }

    private void mockarListagemPorUsuario(Disciplina disciplina) {
        when(disciplinaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(disciplina));
    }

    private DisciplinaRequest criarRequestValido() {
        return new DisciplinaRequest(
                NOME_DISCIPLINA,
                PROFESSOR,
                CARGA_HORARIA,
                TOTAL_AULAS
        );
    }

    private DisciplinaRequest criarRequestAtualizacaoValido() {
        return new DisciplinaRequest(
                NOME_ATUALIZADO,
                PROFESSOR_ATUALIZADO,
                CARGA_HORARIA_ATUALIZADA,
                TOTAL_AULAS_ATUALIZADO
        );
    }

    private DisciplinaRequest criarRequestAtualizacaoComEspacos() {
        return new DisciplinaRequest(
                " " + NOME_ATUALIZADO + " ",
                " " + PROFESSOR_ATUALIZADO + " ",
                CARGA_HORARIA_ATUALIZADA,
                TOTAL_AULAS_ATUALIZADO
        );
    }

    private Disciplina criarDisciplinaValida() {
        return new Disciplina(
                DISCIPLINA_ID,
                NOME_DISCIPLINA,
                PROFESSOR,
                CARGA_HORARIA,
                TOTAL_AULAS,
                FALTAS_INICIAIS,
                USUARIO_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Disciplina criarDisciplinaDeOutroUsuario() {
        Disciplina disciplina = criarDisciplinaValida();
        disciplina.setUsuarioId(OUTRO_USUARIO_ID);
        return disciplina;
    }

    // ------------------------------------------------ lançar faltas (ajustarFaltas)

    private Disciplina disciplinaComFaltas(int faltas) {
        Disciplina disciplina = criarDisciplinaValida();
        disciplina.setFaltas(faltas);
        return disciplina;
    }

    @Test
    @DisplayName("Lançar uma falta soma 1 ao valor que está no banco")
    void lancarFaltaSomaUm() {
        mockarDisciplinaValida(disciplinaComFaltas(3));
        when(disciplinaRepository.somarFaltas(DISCIPLINA_ID, USUARIO_ID, 1)).thenReturn(true);

        DisciplinaResponse response = disciplinaService.ajustarFaltas(DISCIPLINA_ID, 1, USUARIO_ID);

        assertEquals(4, response.getFaltas());

        // a soma é feita pelo banco (atômica), não lendo e regravando a disciplina inteira
        verify(disciplinaRepository).somarFaltas(DISCIPLINA_ID, USUARIO_ID, 1);
        verify(disciplinaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Se outro pedido mexeu nas faltas ao mesmo tempo, avisa para tentar de novo (409)")
    void faltasAlteradasAoMesmoTempo() {
        mockarDisciplinaValida(disciplinaComFaltas(3));
        when(disciplinaRepository.somarFaltas(DISCIPLINA_ID, USUARIO_ID, 1)).thenReturn(false);

        ConflictException erro = assertThrows(
                ConflictException.class,
                () -> disciplinaService.ajustarFaltas(DISCIPLINA_ID, 1, USUARIO_ID)
        );

        assertEquals("As faltas foram alteradas ao mesmo tempo. Tente de novo.", erro.getMessage());
    }

    @Test
    @DisplayName("Tirar uma falta subtrai 1")
    void tirarFaltaSubtraiUm() {
        mockarDisciplinaValida(disciplinaComFaltas(3));
        when(disciplinaRepository.somarFaltas(DISCIPLINA_ID, USUARIO_ID, -1)).thenReturn(true);

        assertEquals(2, disciplinaService.ajustarFaltas(DISCIPLINA_ID, -1, USUARIO_ID).getFaltas());
    }

    @Test
    @DisplayName("Não deixa as faltas ficarem abaixo de zero")
    void naoTiraAbaixoDeZero() {
        mockarDisciplinaValida(disciplinaComFaltas(0));

        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> disciplinaService.ajustarFaltas(DISCIPLINA_ID, -1, USUARIO_ID)
        );

        assertEquals("As faltas não podem ficar abaixo de zero.", erro.getMessage());
        verify(disciplinaRepository, never()).somarFaltas(any(), any(), anyInt());
    }

    @Test
    @DisplayName("Não deixa as faltas passarem do total de aulas")
    void naoPassaDoTotalDeAulas() {
        mockarDisciplinaValida(disciplinaComFaltas(TOTAL_AULAS));

        assertThrows(
                ValidationException.class,
                () -> disciplinaService.ajustarFaltas(DISCIPLINA_ID, 1, USUARIO_ID)
        );

        verify(disciplinaRepository, never()).somarFaltas(any(), any(), anyInt());
    }

    @Test
    @DisplayName("Chega exatamente no total de aulas (30 de 30) sem erro")
    void chegaNoTotalDeAulas() {
        mockarDisciplinaValida(disciplinaComFaltas(TOTAL_AULAS - 1));
        when(disciplinaRepository.somarFaltas(DISCIPLINA_ID, USUARIO_ID, 1)).thenReturn(true);

        assertEquals(TOTAL_AULAS, disciplinaService.ajustarFaltas(DISCIPLINA_ID, 1, USUARIO_ID).getFaltas());
    }

    @Test
    @DisplayName("Não mexe nas faltas da disciplina de outra pessoa nem de uma que não existe")
    void ajustarFaltasSoDoDono() {
        mockarDisciplinaDeOutroUsuario();
        assertThrows(NotFoundException.class, () -> disciplinaService.ajustarFaltas(DISCIPLINA_ID, 1, USUARIO_ID));

        mockarDisciplinaInexistente();
        assertThrows(NotFoundException.class, () -> disciplinaService.ajustarFaltas(DISCIPLINA_ID, 1, USUARIO_ID));

        verify(disciplinaRepository, never()).somarFaltas(any(), any(), anyInt());
    }
}
