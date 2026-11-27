package br.com.ingressos.service;

import br.com.ingressos.dao.CalendarioDAO;
import br.com.ingressos.model.Calendario;
import br.com.ingressos.model.DiaCalendario;
import br.com.ingressos.model.EventoCalendario;

import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Regras do calendário do usuário: quais eventos aparecem, quais meses podem ser
 * navegados e como a grade mensal (domingo a sábado) é montada.
 * Não guarda estado por usuário, portanto uma instância pode ser compartilhada.
 */
public class CalendarioService {

    /** Fuso de apresentação; o banco guarda instantes (TIMESTAMPTZ). */
    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter TITULO_MES =
            DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PT_BR);

    private final CalendarioDAO dao;
    private final Clock clock;

    public CalendarioService() {
        this(new CalendarioDAO(), Clock.system(FUSO));
    }

    CalendarioService(CalendarioDAO dao, Clock clock) {
        this.dao = dao;
        this.clock = clock;
    }

    /**
     * Busca os eventos futuros do usuário e monta o calendário do mês pedido.
     *
     * @param mesSolicitado mês no formato yyyy-MM; vazio ou inválido resulta no mês atual
     * @throws SQLException se a consulta ao banco falhar
     */
    public Calendario montarCalendario(long idUsuario, String mesSolicitado) throws SQLException {
        ZonedDateTime agora = ZonedDateTime.now(clock).withZoneSameInstant(FUSO);
        List<EventoCalendario> eventos =
                dao.listarEventosFuturos(idUsuario, agora.toOffsetDateTime(), FUSO);
        return montar(mesSolicitado, eventos, agora);
    }

    /**
     * Monta o calendário a partir de eventos já carregados (sem acesso ao banco).
     * O mês exibido fica entre o mês atual e o mês do último evento: não há o que
     * mostrar no passado, e meses além do último evento estariam sempre vazios.
     *
     * @param eventos eventos com datas no fuso {@link #FUSO}
     */
    Calendario montar(String mesSolicitado, List<EventoCalendario> eventos, ZonedDateTime agora) {
        LocalDate hoje = agora.withZoneSameInstant(FUSO).toLocalDate();
        YearMonth mesAtual = YearMonth.from(hoje);

        List<EventoCalendario> ordenados = eventos.stream()
                .sorted(Comparator.comparing(EventoCalendario::getDataHoraInicio)
                        .thenComparingLong(EventoCalendario::getId))
                .toList();

        YearMonth ultimoMes = mesAtual;
        for (EventoCalendario evento : ordenados) {
            evento.setDiasParaInicio(
                    ChronoUnit.DAYS.between(hoje, evento.getDataHoraInicio().toLocalDate()));
            YearMonth mesDoFim = YearMonth.from(ultimoDia(evento));
            if (mesDoFim.isAfter(ultimoMes)) {
                ultimoMes = mesDoFim;
            }
        }

        YearMonth mes = limitar(interpretarMes(mesSolicitado, mesAtual), mesAtual, ultimoMes);
        LocalDate primeiroDiaDoMes = mes.atDay(1);
        LocalDate ultimoDiaDoMes = mes.atEndOfMonth();

        Map<LocalDate, List<EventoCalendario>> eventosPorDia = new HashMap<>();
        int eventosNoMes = 0;
        for (EventoCalendario evento : ordenados) {
            LocalDate de = maior(evento.getDataHoraInicio().toLocalDate(), primeiroDiaDoMes);
            LocalDate ate = menor(ultimoDia(evento), ultimoDiaDoMes);
            if (de.isAfter(ate)) {
                continue;
            }
            eventosNoMes++;
            for (LocalDate dia = de; !dia.isAfter(ate); dia = dia.plusDays(1)) {
                eventosPorDia.computeIfAbsent(dia, d -> new ArrayList<>()).add(evento);
            }
        }

        LocalDate inicioDaGrade = primeiroDiaDoMes.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
        LocalDate fimDaGrade = ultimoDiaDoMes.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));

        List<List<DiaCalendario>> semanas = new ArrayList<>();
        List<DiaCalendario> semana = new ArrayList<>(7);
        for (LocalDate dia = inicioDaGrade; !dia.isAfter(fimDaGrade); dia = dia.plusDays(1)) {
            semana.add(new DiaCalendario(dia, YearMonth.from(dia).equals(mes), dia.equals(hoje),
                    eventosPorDia.getOrDefault(dia, List.of())));
            if (semana.size() == 7) {
                semanas.add(List.copyOf(semana));
                semana = new ArrayList<>(7);
            }
        }

        return new Calendario(
                titulo(mes),
                mes.isAfter(mesAtual) ? mes.minusMonths(1).toString() : null,
                mes.isBefore(ultimoMes) ? mes.plusMonths(1).toString() : null,
                mes.equals(mesAtual),
                eventosNoMes,
                List.copyOf(semanas),
                ordenados);
    }

    static YearMonth interpretarMes(String valor, YearMonth padrao) {
        if (valor == null || valor.isBlank()) {
            return padrao;
        }
        try {
            return YearMonth.parse(valor.trim());
        } catch (DateTimeParseException erro) {
            return padrao;
        }
    }

    private static YearMonth limitar(YearMonth mes, YearMonth minimo, YearMonth maximo) {
        if (mes.isBefore(minimo)) {
            return minimo;
        }
        return mes.isAfter(maximo) ? maximo : mes;
    }

    /**
     * Último dia do calendário em que o evento aparece. Sem término (ou com término
     * inválido) vale o dia de início; um término exatamente à meia-noite pertence
     * ao dia anterior.
     */
    private static LocalDate ultimoDia(EventoCalendario evento) {
        ZonedDateTime inicio = evento.getDataHoraInicio();
        ZonedDateTime fim = evento.getDataHoraFim();
        if (fim == null || !fim.isAfter(inicio)) {
            return inicio.toLocalDate();
        }
        return fim.minusNanos(1).toLocalDate();
    }

    private static String titulo(YearMonth mes) {
        String texto = TITULO_MES.format(mes);
        return texto.substring(0, 1).toUpperCase(PT_BR) + texto.substring(1);
    }

    private static LocalDate maior(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDate menor(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }
}
