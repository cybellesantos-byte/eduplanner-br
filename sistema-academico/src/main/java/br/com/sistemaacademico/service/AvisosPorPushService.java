package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.Notificacao;
import br.com.sistemaacademico.push.ConfiguracaoAvisos;
import br.com.sistemaacademico.repository.AssinaturaPushRepository;
import br.com.sistemaacademico.repository.EnvioDeAvisoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * O aviso diário por notificação no aparelho: uma vez por dia, depois da hora configurada, manda a
 * cada pessoa que ativou o push um resumo do que o sino mostraria (tarefas atrasadas ou vencendo,
 * eventos de hoje e amanhã). Usa a MESMA regra do sino ({@link NotificacaoService}), então só
 * avisa do que a pessoa ligou em Configurações.
 *
 * Regras:
 *  - no máximo UM envio por pessoa por dia (registrado no banco, vale mesmo se o sistema reiniciar);
 *  - sem nada a avisar, não manda nada (e não gasta a vez do dia: se algo surgir à tarde, ainda avisa);
 *  - se nenhum aparelho recebeu, tenta de novo no próximo ciclo, até {@value #MAXIMO_DE_TENTATIVAS} vezes;
 *  - o "resumo da semana" só entra nas segundas-feiras;
 *  - um erro com uma pessoa não impede as outras.
 */
public class AvisosPorPushService {

    private static final Logger logger = LoggerFactory.getLogger(AvisosPorPushService.class);

    static final int MAXIMO_DE_TENTATIVAS = 3;
    static final int DIAS_DE_REGISTRO_GUARDADOS = 7;

    private final NotificacaoService notificacaoService;
    private final PushService pushService;
    private final AssinaturaPushRepository assinaturas;
    private final EnvioDeAvisoRepository envios;
    private final ConfiguracaoAvisos configuracao;

    public AvisosPorPushService(
            NotificacaoService notificacaoService,
            PushService pushService,
            AssinaturaPushRepository assinaturas,
            EnvioDeAvisoRepository envios,
            ConfiguracaoAvisos configuracao
    ) {
        this.notificacaoService = notificacaoService;
        this.pushService = pushService;
        this.assinaturas = assinaturas;
        this.envios = envios;
        this.configuracao = configuracao;
    }

    /**
     * Um ciclo do agendador.
     *
     * @param agora data e hora no fuso do sistema
     * @return quantas pessoas receberam o aviso neste ciclo
     */
    public int executar(LocalDateTime agora) {
        if (!pushService.disponivel() || agora.getHour() < configuracao.hora()) {
            return 0;
        }

        LocalDate hoje = agora.toLocalDate();
        int recebidas = 0;

        for (Long usuarioId : assinaturas.listarUsuariosComAssinatura()) {
            try {
                if (processar(usuarioId, hoje)) {
                    recebidas++;
                }
            } catch (RuntimeException erro) {
                logger.error("Falha no aviso diário. UsuarioId={}, Erro={}", usuarioId, erro.getClass().getSimpleName());
            }
        }

        envios.apagarAnterioresA(hoje.minusDays(DIAS_DE_REGISTRO_GUARDADOS));

        if (recebidas > 0) {
            logger.info("Avisos diários enviados. Pessoas={}", recebidas);
        }

        return recebidas;
    }

    private boolean processar(Long usuarioId, LocalDate hoje) {
        List<Notificacao> avisos = avisosDeHoje(usuarioId, hoje);

        if (avisos.isEmpty()) {
            return false;
        }

        if (!envios.reservar(usuarioId, hoje, MAXIMO_DE_TENTATIVAS)) {
            return false; // já recebeu hoje, ou já tentou demais
        }

        int entregues = pushService.enviar(usuarioId, "EduPlanner", montarCorpo(avisos), "/notificacoes");

        if (entregues > 0) {
            envios.marcarEntregue(usuarioId, hoje);
            return true;
        }

        return false;
    }

    /** O que vale avisar por push hoje: tudo do sino, menos o resumo da semana fora das segundas e semana vazia. */
    List<Notificacao> avisosDeHoje(Long usuarioId, LocalDate hoje) {
        boolean segunda = hoje.getDayOfWeek() == DayOfWeek.MONDAY;

        return notificacaoService.listar(usuarioId).stream()
                .filter(aviso -> !"resumo".equals(aviso.getTipo())
                        || (segunda && !aviso.getDetalhe().startsWith("Nenhuma")))
                .sorted(Comparator.comparingInt(aviso -> gravidade(aviso.getNivel())))
                .toList();
    }

    /** Um aviso: ele mesmo. Vários: o mais grave e quantos mais há. */
    static String montarCorpo(List<Notificacao> avisos) {
        Notificacao primeiro = avisos.get(0);

        if (avisos.size() == 1) {
            return primeiro.getTitulo() + " — " + primeiro.getDetalhe();
        }

        int outros = avisos.size() - 1;

        return "Você tem " + avisos.size() + " avisos: " + primeiro.getTitulo()
                + " e mais " + outros + (outros == 1 ? " aviso" : " avisos") + ".";
    }

    private static int gravidade(String nivel) {
        return switch (nivel) {
            case "erro" -> 0;
            case "alerta" -> 1;
            default -> 2;
        };
    }
}
