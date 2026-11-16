package br.com.ingressos.model;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class EventoCalendario {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DIA_DO_MES = DateTimeFormatter.ofPattern("d", PT_BR);
    private static final DateTimeFormatter MES_ABREVIADO = DateTimeFormatter.ofPattern("MMM", PT_BR);
    private static final DateTimeFormatter DATA_COMPLETA =
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", PT_BR);
    private static final DateTimeFormatter DATA_CURTA = DateTimeFormatter.ofPattern("d/MM", PT_BR);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", PT_BR);

    private final long id;
    private final String nome;
    private final int idadeMinima;
    private final ZonedDateTime dataHoraInicio;
    private final ZonedDateTime dataHoraFim;
    private final String local;
    private final Map<String, Integer> ingressosPorTipo = new LinkedHashMap<>();
    private long diasParaInicio;

    /**
     * @param dataHoraFim 
     * @param local       
     */
    public EventoCalendario(long id, String nome, int idadeMinima, ZonedDateTime dataHoraInicio,
                            ZonedDateTime dataHoraFim, String local) {
        this.id = id;
        this.nome = nome;
        this.idadeMinima = idadeMinima;
        this.dataHoraInicio = dataHoraInicio;
        this.dataHoraFim = dataHoraFim;
        this.local = local;
    }

    public void adicionarIngressos(String tipoIngresso, int quantidade) {
        ingressosPorTipo.merge(tipoIngresso, quantidade, Integer::sum);
    }

    public long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public int getIdadeMinima() {
        return idadeMinima;
    }

    public ZonedDateTime getDataHoraInicio() {
        return dataHoraInicio;
    }

    /** Pode ser {@code null}. */
    public ZonedDateTime getDataHoraFim() {
        return dataHoraFim;
    }

    /** Pode ser {@code null}. */
    public String getLocal() {
        return local;
    }

    public Map<String, Integer> getIngressosPorTipo() {
        return Collections.unmodifiableMap(ingressosPorTipo);
    }

    public int getQuantidadeIngressos() {
        return ingressosPorTipo.values().stream().mapToInt(Integer::intValue).sum();
    }

    public long getDiasParaInicio() {
        return diasParaInicio;
    }

    public void setDiasParaInicio(long diasParaInicio) {
        this.diasParaInicio = diasParaInicio;
    }

    public String getDia() {
        return DIA_DO_MES.format(dataHoraInicio);
    }

    public String getMesAbreviado() {
        return semPonto(MES_ABREVIADO.format(dataHoraInicio));
    }

    public String getDataFormatada() {
        return DATA_COMPLETA.format(dataHoraInicio);
    }

    public String getInicioIso() {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(dataHoraInicio);
    }

    public String getHoraInicio() {
        return HORA.format(dataHoraInicio);
    }

    
    public String getHorario() {
        if (dataHoraFim == null) {
            return getHoraInicio();
        }
        if (dataHoraFim.toLocalDate().equals(dataHoraInicio.toLocalDate())) {
            return getHoraInicio() + " às " + HORA.format(dataHoraFim);
        }
        return getHoraInicio() + " até " + DATA_CURTA.format(dataHoraFim)
                + " às " + HORA.format(dataHoraFim);
    }

    public String getClassificacao() {
        return idadeMinima <= 0 ? "Livre" : idadeMinima + " anos";
    }

    public String getContagemRegressiva() {
        if (diasParaInicio < 0) {
            return "Em andamento";
        }
        if (diasParaInicio == 0) {
            return "Hoje";
        }
        if (diasParaInicio == 1) {
            return "Amanhã";
        }
        return "Em " + diasParaInicio + " dias";
    }

    private static String semPonto(String texto) {
        return texto.endsWith(".") ? texto.substring(0, texto.length() - 1) : texto;
    }
}
