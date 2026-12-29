package br.com.sistemaacademico.config;

import br.com.sistemaacademico.exception.RepositoryException;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Junta vários passos de gravação numa transação só: ou todos valem, ou nenhum.
 *
 * <pre>
 * Transacao.executar(() -> {
 *     repositorioA.salvar(...);
 *     repositorioB.salvar(...);   // se falhar aqui, o passo A é desfeito
 * });
 * </pre>
 *
 * Como funciona: dentro do bloco, {@code DatabaseConnection.getConnection()} entrega SEMPRE a mesma
 * conexão (com o commit adiado). Os repositórios não precisam saber disso: eles continuam abrindo e
 * "fechando" a conexão como sempre, mas o fechamento é ignorado até o fim do bloco.
 *
 * A conexão só é aberta quando alguém realmente a pede. Por isso um serviço testado com repositórios
 * de mentira (Mockito) pode usar {@code Transacao} sem precisar de banco.
 *
 * Se já existe uma transação aberta nesta thread, o bloco simplesmente participa dela.
 */
public final class Transacao {

    private static final ThreadLocal<Escopo> ATUAL = new ThreadLocal<>();

    private Transacao() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void executar(Runnable passos) {
        executar(() -> {
            passos.run();
            return null;
        });
    }

    public static <T> T executar(Supplier<T> passos) {
        if (ATUAL.get() != null) {
            return passos.get();
        }

        Escopo escopo = new Escopo();
        ATUAL.set(escopo);

        try {
            T resultado = passos.get();
            escopo.confirmar();
            return resultado;

        } catch (RuntimeException | Error e) {
            escopo.desfazer();
            throw e;

        } finally {
            ATUAL.remove();
            escopo.fechar();
        }
    }

    /** A conexão da transação em andamento, ou {@code null} se não há nenhuma. Uso interno. */
    static Connection conexaoDaTransacao() throws SQLException {
        Escopo escopo = ATUAL.get();

        return escopo == null ? null : escopo.conexao();
    }

    private static final class Escopo {

        private Connection real;
        private Connection protegida;

        Connection conexao() throws SQLException {
            if (protegida == null) {
                real = DatabaseConnection.abrirConexaoDoPool();
                real.setAutoCommit(false);
                protegida = semFechamento(real);
            }

            return protegida;
        }

        void confirmar() {
            if (real == null) {
                return;
            }

            try {
                real.commit();
            } catch (SQLException e) {
                desfazer();
                throw new RepositoryException("Erro ao confirmar a transação.", e);
            }
        }

        void desfazer() {
            if (real == null) {
                return;
            }

            try {
                real.rollback();
            } catch (SQLException ignorada) {
                // a conexão já está comprometida; fechar logo em seguida a descarta do mesmo jeito
            }
        }

        void fechar() {
            if (real == null) {
                return;
            }

            try {
                real.setAutoCommit(true);
                real.close();
            } catch (SQLException ignorada) {
                // nada a fazer: o pool descarta conexões quebradas
            }
        }

        /** A mesma conexão, mas com {@code close()} sem efeito (quem fecha é o fim da transação). */
        private static Connection semFechamento(Connection conexao) {
            InvocationHandler tratador = (proxy, metodo, argumentos) -> {
                if ("close".equals(metodo.getName())) {
                    return null;
                }

                try {
                    return metodo.invoke(conexao, argumentos);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            };

            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class},
                    tratador
            );
        }
    }
}
