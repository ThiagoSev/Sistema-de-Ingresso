package br.com.ingressos.service;

public class RegraNegocioException extends RuntimeException {
    private final int statusHttp;
    private final String codigo;

    public RegraNegocioException(int statusHttp, String codigo, String mensagem) {
        super(mensagem);
        this.statusHttp = statusHttp;
        this.codigo = codigo;
    }

    public int getStatusHttp() { return statusHttp; }
    public String getCodigo() { return codigo; }

    public static RegraNegocioException conflito(String codigo, String mensagem) {
        return new RegraNegocioException(409, codigo, mensagem);
    }

    public static void exigir(boolean condicao, String mensagem) {
        if (!condicao) throw new RegraNegocioException(400, "PARAMETROS_INVALIDOS", mensagem);
    }
}
