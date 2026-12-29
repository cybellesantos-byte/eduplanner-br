package br.com.sistemaacademico.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * As versões que realmente chegam ao sistema (já com tudo o que as outras bibliotecas puxam de carona).
 *
 * Uma dependência pode trazer de volta, sem avisar, uma versão antiga e com falhas conhecidas (foi assim que o
 * Jackson, o BouncyCastle e o jose4j ficaram para trás). Este teste olha o .jar que de fato foi carregado.
 */
@DisplayName("Dependências: nenhuma versão com falha conhecida volta sem querer")
class DependenciasSegurasTest {

    private static final Pattern VERSAO_NO_NOME_DO_JAR = Pattern.compile("-(\\d+)\\.(\\d+)(?:\\.(\\d+))?[.-]");

    /** A versão está escrita no nome do .jar de onde a classe foi carregada, por exemplo "jose4j-0.9.6.jar". */
    private static int[] versaoDoJarDe(Class<?> classe) throws Exception {
        Path jar = Path.of(classe.getProtectionDomain().getCodeSource().getLocation().toURI());
        String nome = jar.getFileName().toString();

        Matcher m = VERSAO_NO_NOME_DO_JAR.matcher(nome);
        assertTrue(m.find(), "não achei a versão no nome do jar: " + nome);

        return new int[]{
                Integer.parseInt(m.group(1)),
                Integer.parseInt(m.group(2)),
                m.group(3) == null ? 0 : Integer.parseInt(m.group(3))
        };
    }

    private static void exigirNoMinimo(String biblioteca, Class<?> classe, int maior, int menor, int correcao)
            throws Exception {
        int[] v = versaoDoJarDe(classe);

        boolean ok = v[0] > maior
                || (v[0] == maior && v[1] > menor)
                || (v[0] == maior && v[1] == menor && v[2] >= correcao);

        assertTrue(ok, biblioteca + " voltou para " + v[0] + "." + v[1] + "." + v[2]
                + ": o mínimo seguro é " + maior + "." + menor + "." + correcao);
    }

    @Test
    @DisplayName("Jackson: 2.21.7 ou mais novo (corrige os avisos de negação de serviço do 2.21.4)")
    void jackson() throws Exception {
        exigirNoMinimo("jackson-databind", com.fasterxml.jackson.databind.ObjectMapper.class, 2, 21, 7);
        exigirNoMinimo("jackson-core", com.fasterxml.jackson.core.JsonFactory.class, 2, 21, 7);
    }

    @Test
    @DisplayName("Jackson 3 (o que o Flyway usa): 3.1.8 ou mais novo")
    void jackson3DoFlyway() throws Exception {
        exigirNoMinimo("tools.jackson databind", tools.jackson.databind.ObjectMapper.class, 3, 1, 8);
    }

    @Test
    @DisplayName("BouncyCastle: 1.85 ou mais novo (criptografia do push)")
    void bouncyCastle() throws Exception {
        exigirNoMinimo("bcprov", org.bouncycastle.jce.provider.BouncyCastleProvider.class, 1, 85, 0);
    }

    @Test
    @DisplayName("jose4j: 0.9.6 ou mais novo (assina o token VAPID do push)")
    void jose4j() throws Exception {
        exigirNoMinimo("jose4j", org.jose4j.jws.JsonWebSignature.class, 0, 9, 6);
    }

    @Test
    @DisplayName("Netty e async-http-client (de 2019, vindos do web-push) não estão no sistema: nada os usa")
    void nettyEAsyncHttpClientForam_excluidos() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("org.asynchttpclient.AsyncHttpClient"));
        assertThrows(ClassNotFoundException.class, () -> Class.forName("io.netty.handler.codec.http.HttpObjectDecoder"));
    }

    @Test
    @DisplayName("O leitor de versão enxerga versões antigas (se ele não visse, os testes acima nunca falhariam)")
    void leitorDeVersao() {
        Matcher m = VERSAO_NO_NOME_DO_JAR.matcher("bcprov-jdk18on-1.78.1.jar");
        assertTrue(m.find());
        assertEquals("1", m.group(1));
        assertEquals("78", m.group(2));
        assertEquals("1", m.group(3));

        Matcher m2 = VERSAO_NO_NOME_DO_JAR.matcher("jackson-databind-2.21.4.jar");
        assertTrue(m2.find());
        assertEquals("21", m2.group(2));
        assertEquals("4", m2.group(3));
    }
}
