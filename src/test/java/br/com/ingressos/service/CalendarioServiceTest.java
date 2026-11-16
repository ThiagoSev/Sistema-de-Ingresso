package br.com.ingressos.service;

import br.com.ingressos.dao.CalendarioDAO;
import br.com.ingressos.model.Calendario;
import br.com.ingressos.model.DiaCalendario;
import br.com.ingressos.model.EventoCalendario;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Hoje, nos testes, é domingo, 8 de novembro de 2026, às 10h em São Paulo.
 */
class CalendarioServiceTest {

    private static final ZoneId FUSO = CalendarioService.FUSO;
    private static final ZonedDateTime AGORA = em(2026, 11, 8, 10, 0);

    private final CalendarioService servico =
            new CalendarioService(new CalendarioDAO(), Clock.fixed(AGORA.toInstant(), FUSO));

    // ---- Grade ----------------------------------------------------------------

    @Test
    void gradeComecaNoDomingoETemSemanasCompletas() {
        Calendario calendario = servico.montar(null, List.of(), AGORA);

        assertEquals("Novembro de 2026", calendario.getTitulo());
        assertEquals(5, calendario.getSemanas().size());
        for (List<DiaCalendario> semana : calendario.getSemanas()) {
            assertEquals(7, semana.size());
            assertEquals(DayOfWeek.SUNDAY, semana.get(0).getData().getDayOfWeek());
        }
        DiaCalendario primeiro = calendario.getSemanas().get(0).get(0);
        assertEquals(LocalDate.of(2026, 11, 1), primeiro.getData());
        assertTrue(primeiro.isDoMesExibido());
    }

    @Test
    void completaSemanasComDiasDosMesesVizinhos() {
        // Dezembro de 2026 começa numa terça e termina numa quinta.
        Calendario calendario = servico.montar("2026-12",
                List.of(evento(1, em(2026, 12, 10, 20, 0), null)), AGORA);

        DiaCalendario primeiro = calendario.getSemanas().get(0).get(0);
        assertEquals(LocalDate.of(2026, 11, 29), primeiro.getData());
        assertFalse(primeiro.isDoMesExibido());

        List<DiaCalendario> ultimaSemana = calendario.getSemanas().get(calendario.getSemanas().size() - 1);
        DiaCalendario ultimo = ultimaSemana.get(6);
        assertEquals(LocalDate.of(2027, 1, 2), ultimo.getData());
        assertFalse(ultimo.isDoMesExibido());
    }

    @Test
    void marcaSomenteOHoje() {
        Calendario calendario = servico.montar(null, List.of(), AGORA);

        List<DiaCalendario> marcados = todosOsDias(calendario).stream().filter(DiaCalendario::isHoje).toList();
        assertEquals(1, marcados.size());
        assertEquals(LocalDate.of(2026, 11, 8), marcados.get(0).getData());
    }

    @Test
    void usaOFusoDeApresentacaoParaDefinirHoje() {
        // 01h30 UTC de 9/11 ainda é noite de 8/11 em São Paulo.
        ZonedDateTime emUtc = ZonedDateTime.of(2026, 11, 9, 1, 30, 0, 0, ZoneId.of("UTC"));
        Calendario calendario = servico.montar(null, List.of(), emUtc);

        DiaCalendario hoje = todosOsDias(calendario).stream().filter(DiaCalendario::isHoje).findFirst().orElseThrow();
        assertEquals(LocalDate.of(2026, 11, 8), hoje.getData());
    }

    // ---- Eventos na grade -----------------------------------------------------

    @Test
    void colocaOEventoNoDiaDoInicio() {
        EventoCalendario show = evento(1, em(2026, 11, 14, 20, 0), em(2026, 11, 14, 23, 0));
        Calendario calendario = servico.montar(null, List.of(show), AGORA);

        assertEquals(List.of(show), dia(calendario, 2026, 11, 14).getEventos());
        assertTrue(dia(calendario, 2026, 11, 13).getEventos().isEmpty());
        assertTrue(dia(calendario, 2026, 11, 15).getEventos().isEmpty());
        assertEquals(1, calendario.getQuantidadeEventosNoMes());
    }

    @Test
    void eventoSemTerminoOcupaSoODiaDeInicio() {
        Calendario calendario = servico.montar(null,
                List.of(evento(1, em(2026, 11, 14, 20, 0), null)), AGORA);

        assertEquals(1, diasComEventos(calendario).size());
    }

    @Test
    void eventoDeVariosDiasOcupaCadaDiaQueAtravessa() {
        EventoCalendario festival = evento(1, em(2026, 11, 20, 14, 0), em(2026, 11, 22, 2, 0));
        Calendario calendario = servico.montar(null, List.of(festival), AGORA);

        assertEquals(List.of(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 22)),
                diasComEventos(calendario));
        assertEquals(1, calendario.getQuantidadeEventosNoMes());
    }

    @Test
    void terminoExatamenteAMeiaNoiteNaoOcupaODiaSeguinte() {
        EventoCalendario show = evento(1, em(2026, 11, 20, 20, 0), em(2026, 11, 21, 0, 0));
        Calendario calendario = servico.montar(null, List.of(show), AGORA);

        assertEquals(List.of(LocalDate.of(2026, 11, 20)), diasComEventos(calendario));
    }

    @Test
    void eventoQueCruzaOMesApareceSoNosDiasDoMesExibido() {
        EventoCalendario virada = evento(1, em(2026, 11, 29, 22, 0), em(2026, 12, 2, 6, 0));

        Calendario novembro = servico.montar("2026-11", List.of(virada), AGORA);
        assertEquals(List.of(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 30)), diasComEventos(novembro));

        Calendario dezembro = servico.montar("2026-12", List.of(virada), AGORA);
        assertEquals(List.of(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2)), diasComEventos(dezembro));
        // Os dias de novembro que completam a semana de dezembro ficam vazios.
        assertTrue(dia(dezembro, 2026, 11, 30).getEventos().isEmpty());
    }

    @Test
    void limitaOsEventosVisiveisNaCelulaEInformaQuantosFicaramDeFora() {
        List<EventoCalendario> eventos = List.of(
                evento(1, em(2026, 11, 14, 18, 0), null),
                evento(2, em(2026, 11, 14, 20, 0), null),
                evento(3, em(2026, 11, 14, 22, 0), null));
        DiaCalendario dia = dia(servico.montar(null, eventos, AGORA), 2026, 11, 14);

        assertEquals(3, dia.getEventos().size());
        assertEquals(DiaCalendario.LIMITE_VISIVEL, dia.getEventosVisiveis().size());
        assertEquals(1, dia.getQuantidadeOcultos());
    }

    @Test
    void ordenaEventosPorDataEmTodasAsListas() {
        EventoCalendario depois = evento(1, em(2026, 11, 20, 20, 0), null);
        EventoCalendario antes = evento(2, em(2026, 11, 12, 20, 0), null);
        Calendario calendario = servico.montar(null, List.of(depois, antes), AGORA);

        assertEquals(List.of(antes, depois), calendario.getProximosEventos());
    }

    @Test
    void contaSomenteEventosQueTocamOMesExibido() {
        List<EventoCalendario> eventos = List.of(
                evento(1, em(2026, 11, 14, 20, 0), null),
                evento(2, em(2026, 12, 14, 20, 0), null));

        assertEquals(1, servico.montar("2026-11", eventos, AGORA).getQuantidadeEventosNoMes());
        assertEquals(1, servico.montar("2026-12", eventos, AGORA).getQuantidadeEventosNoMes());
        assertEquals(2, servico.montar("2026-12", eventos, AGORA).getProximosEventos().size());
    }

    // ---- Contagem regressiva --------------------------------------------------

    @Test
    void calculaOsDiasParaOInicio() {
        EventoCalendario hoje = evento(1, em(2026, 11, 8, 22, 0), null);
        EventoCalendario amanha = evento(2, em(2026, 11, 9, 0, 30), null);
        EventoCalendario emCinco = evento(3, em(2026, 11, 13, 9, 0), null);
        EventoCalendario emAndamento = evento(4, em(2026, 11, 7, 18, 0), em(2026, 11, 9, 2, 0));
        servico.montar(null, List.of(hoje, amanha, emCinco, emAndamento), AGORA);

        assertEquals("Hoje", hoje.getContagemRegressiva());
        assertEquals("Amanhã", amanha.getContagemRegressiva());
        assertEquals("Em 5 dias", emCinco.getContagemRegressiva());
        assertEquals("Em andamento", emAndamento.getContagemRegressiva());
    }

    // ---- Navegação entre meses ------------------------------------------------

    @Test
    void semEventosNaoHaParaOndeNavegar() {
        Calendario calendario = servico.montar(null, List.of(), AGORA);

        assertNull(calendario.getMesAnterior());
        assertNull(calendario.getMesSeguinte());
        assertTrue(calendario.isMostrandoMesAtual());
        assertEquals(0, calendario.getQuantidadeEventosNoMes());
        assertTrue(calendario.getProximosEventos().isEmpty());
    }

    @Test
    void naoPermiteVoltarAntesDoMesAtualNemAvancarAlemDoUltimoEvento() {
        List<EventoCalendario> eventos = List.of(evento(1, em(2027, 1, 15, 20, 0), null));

        Calendario atual = servico.montar(null, eventos, AGORA);
        assertEquals("Novembro de 2026", atual.getTitulo());
        assertNull(atual.getMesAnterior());
        assertEquals("2026-12", atual.getMesSeguinte());

        Calendario meio = servico.montar("2026-12", eventos, AGORA);
        assertEquals("2026-11", meio.getMesAnterior());
        assertEquals("2027-01", meio.getMesSeguinte());
        assertFalse(meio.isMostrandoMesAtual());

        Calendario ultimo = servico.montar("2027-01", eventos, AGORA);
        assertEquals("2026-12", ultimo.getMesAnterior());
        assertNull(ultimo.getMesSeguinte());

        assertEquals("Novembro de 2026", servico.montar("2026-10", eventos, AGORA).getTitulo());
        assertEquals("Janeiro de 2027", servico.montar("2030-05", eventos, AGORA).getTitulo());
    }

    @Test
    void ignoraMesInvalidoOuVazio() {
        List<EventoCalendario> eventos = List.of(evento(1, em(2027, 1, 15, 20, 0), null));

        for (String invalido : new String[]{null, "", "   ", "abc", "2026-13", "11/2026", "2026-11-05"}) {
            assertEquals("Novembro de 2026", servico.montar(invalido, eventos, AGORA).getTitulo(),
                    "valor: " + invalido);
        }
        assertEquals("Dezembro de 2026", servico.montar(" 2026-12 ", eventos, AGORA).getTitulo());
    }

    // ---- Integração com o DAO (sem banco) -------------------------------------

    @Test
    void consultaOsEventosDoUsuarioInformandoOInstanteEOFuso() throws SQLException {
        List<Object> chamada = new ArrayList<>();
        EventoCalendario show = evento(7, em(2026, 11, 14, 20, 0), null);
        CalendarioDAO daoFalso = new CalendarioDAO() {
            @Override
            public List<EventoCalendario> listarEventosFuturos(long idUsuario, OffsetDateTime agora, ZoneId fuso) {
                chamada.add(idUsuario);
                chamada.add(agora);
                chamada.add(fuso);
                return List.of(show);
            }
        };
        CalendarioService comDaoFalso = new CalendarioService(daoFalso, Clock.fixed(AGORA.toInstant(), FUSO));

        Calendario calendario = comDaoFalso.montarCalendario(42L, "2026-11");

        assertEquals(42L, chamada.get(0));
        assertEquals(AGORA.toOffsetDateTime(), chamada.get(1));
        assertEquals(FUSO, chamada.get(2));
        assertEquals(List.of(show), calendario.getProximosEventos());
    }

    // ---- Auxiliares -----------------------------------------------------------

    private static ZonedDateTime em(int ano, int mes, int dia, int hora, int minuto) {
        return ZonedDateTime.of(ano, mes, dia, hora, minuto, 0, 0, FUSO);
    }

    private static EventoCalendario evento(long id, ZonedDateTime inicio, ZonedDateTime fim) {
        EventoCalendario evento = new EventoCalendario(id, "Evento " + id, 0, inicio, fim, null);
        evento.adicionarIngressos("Pista", 1);
        return evento;
    }

    private static List<DiaCalendario> todosOsDias(Calendario calendario) {
        return calendario.getSemanas().stream().flatMap(List::stream).toList();
    }

    private static DiaCalendario dia(Calendario calendario, int ano, int mes, int dia) {
        LocalDate data = LocalDate.of(ano, mes, dia);
        return todosOsDias(calendario).stream()
                .filter(d -> d.getData().equals(data))
                .findFirst()
                .orElseThrow();
    }

    private static List<LocalDate> diasComEventos(Calendario calendario) {
        return todosOsDias(calendario).stream()
                .filter(d -> !d.getEventos().isEmpty())
                .map(DiaCalendario::getData)
                .toList();
    }
}
