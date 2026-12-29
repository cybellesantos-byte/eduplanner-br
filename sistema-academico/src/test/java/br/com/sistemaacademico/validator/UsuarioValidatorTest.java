package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.UsuarioRequest;
import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes unitários do UsuarioValidator")
class UsuarioValidatorTest {

    private static final String NOME_VALIDO = "Maria José";
    private static final String EMAIL_VALIDO = "maria@email.com";
    private static final String SENHA_VALIDA = "Senha@123";

    @Test
    @DisplayName("Deve validar cadastro quando todos os dados forem válidos")
    void deveValidarCadastroQuandoDadosForemValidos() {
        UsuarioRequest request = criarRequestValido();

        assertDoesNotThrow(() -> UsuarioValidator.validarCadastro(request));
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando request for nulo")
    void deveLancarExceptionQuandoRequestForNulo() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> UsuarioValidator.validarCadastro(null));

        assertEquals("Dados do usuário são obrigatórios.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "A", "Jo"})
    @DisplayName("Deve lançar ValidationException quando nome for inválido")
    void deveLancarValidationExceptionQuandoNomeForInvalido(String nomeInvalido) {
        UsuarioRequest request = criarRequest(nomeInvalido, EMAIL_VALIDO, SENHA_VALIDA);

        assertThrows(ValidationException.class,
                () -> UsuarioValidator.validarCadastro(request));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "email-invalido", "maria@", "@email.com", "maria.com"})
    @DisplayName("Deve lançar ValidationException quando email for inválido")
    void deveLancarValidationExceptionQuandoEmailForInvalido(String emailInvalido) {
        UsuarioRequest request = criarRequest(NOME_VALIDO, emailInvalido, SENHA_VALIDA);

        assertThrows(ValidationException.class,
                () -> UsuarioValidator.validarCadastro(request));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "123", "senha123", "SENHA123", "Senha", "Senha123"})
    @DisplayName("Deve lançar ValidationException quando senha for inválida")
    void deveLancarExceptionQuandoSenhaForInvalida(String senhaInvalida) {
        UsuarioRequest request = criarRequest(NOME_VALIDO, EMAIL_VALIDO, senhaInvalida);

        assertThrows(ValidationException.class,
                () -> UsuarioValidator.validarCadastro(request));
    }

    private UsuarioRequest criarRequestValido() {
        return criarRequest(NOME_VALIDO, EMAIL_VALIDO, SENHA_VALIDA);
    }

    private UsuarioRequest criarRequest(
            String nome,
            String email,
            String senha
    ) {
        return new UsuarioRequest(nome, email, senha);
    }
}