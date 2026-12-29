package br.com.sistemaacademico.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Prepara o banco de dados quando o sistema liga, usando o Flyway.
 *
 * - Banco vazio: executa todas as migrações, na ordem (V1, V2, ...).
 * - Banco que já tinha as tabelas, mas nunca usou o Flyway: marca a versão 1
 *   como "já aplicada" (linha de base) e executa só as migrações seguintes.
 * - Banco já controlado pelo Flyway: executa apenas as migrações novas.
 *
 * Se qualquer migração falhar, o sistema não liga.
 */
public final class MigracaoBanco {

    private static final Logger logger =
            LoggerFactory.getLogger(MigracaoBanco.class);

    static final String LOCAL_DAS_MIGRACOES = "classpath:db/migration";

    /** O estado que os bancos antigos já têm corresponde à V1. */
    static final String VERSAO_DA_LINHA_DE_BASE = "1";

    private MigracaoBanco() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void executar() {
        executar(DatabaseConnection.getDataSource());
    }

    static void executar(DataSource dataSource) {

        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations(LOCAL_DAS_MIGRACOES)
                .baselineOnMigrate(true)
                .baselineVersion(VERSAO_DA_LINHA_DE_BASE)
                .load();

        MigrateResult resultado = flyway.migrate();
        trancarTabelaDoFlyway(dataSource);

        logger.info(
                "Banco pronto. Migrações aplicadas agora: {}. Versão atual: {}.",
                resultado.migrationsExecuted,
                versaoAtual(flyway)
        );
    }

    /** A segunda tranca (RLS) da tabela do Flyway não cabe numa migração: ele a mantém ocupada enquanto migra. */
    private static void trancarTabelaDoFlyway(DataSource dataSource) {
        try (Connection conexao = dataSource.getConnection();
             Statement statement = conexao.createStatement()) {
            statement.execute("ALTER TABLE flyway_schema_history ENABLE ROW LEVEL SECURITY");
            if (!conexao.getAutoCommit()) {
                conexao.commit();
            }
        } catch (SQLException erro) {
            throw new IllegalStateException("Não foi possível proteger a tabela de controle do banco.", erro);
        }
    }

    private static String versaoAtual(Flyway flyway) {
        MigrationInfo atual = flyway.info().current();

        if (atual == null || atual.getVersion() == null) {
            return "nenhuma";
        }

        return atual.getVersion().getVersion();
    }
}
