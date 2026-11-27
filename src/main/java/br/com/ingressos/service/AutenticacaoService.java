package br.com.ingressos.service;

import br.com.ingressos.config.ConnectionFactory;
import br.com.ingressos.config.DatabaseConfig;
import br.com.ingressos.config.Transacoes;
import br.com.ingressos.dao.UsuarioDAO;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

public class AutenticacaoService {
    private final Transacoes transacoes;
    private final UsuarioDAO usuarios = new UsuarioDAO();

    public AutenticacaoService() { this(DatabaseConfig::getConnection); }
    public AutenticacaoService(ConnectionFactory conexoes) { transacoes = new Transacoes(conexoes); }

    public long entrar(String emailInformado, String senha) throws SQLException {
        String email = normalizarEmail(emailInformado);
        if (senha == null || senha.length() > 128) throw credenciaisInvalidas();
        return transacoes.executar(connection -> {
            UsuarioDAO.Credencial credencial = usuarios.buscarPorEmail(connection, email);
            boolean senhaValida = SenhaHasher.verificar(senha,
                    credencial == null ? null : credencial.senhaHash());
            if (credencial == null || !senhaValida) throw credenciaisInvalidas();
            return credencial.usuarioId();
        });
    }

    public long entrarGoogle(String googleSubInformado, String emailInformado, String nomeInformado) throws SQLException {
        String googleSub = googleSubInformado == null ? "" : googleSubInformado.strip();
        RegraNegocioException.exigir(!googleSub.isBlank() && googleSub.length() <= 255,
                "Não foi possível validar a conta Google.");
        String email = normalizarEmail(emailInformado);
        String nome = nomeInformado == null ? "" : nomeInformado.strip().replaceAll("\\s+", " ");
        if (nome.isBlank()) nome = email.substring(0, email.indexOf('@'));
        if (nome.length() > 120) nome = nome.substring(0, 120);
        final String nomeFinal = nome;
        try {
            return transacoes.executar(connection -> {
                Long usuarioId = usuarios.buscarIdPorGoogleSub(connection, googleSub);
                if (usuarioId != null) return usuarioId;
                if (usuarios.emailExiste(connection, email)) {
                    throw RegraNegocioException.conflito("CONTA_LOCAL_EXISTENTE",
                            "Este e-mail já possui cadastro. Entre com sua senha e vincule o Google nas configurações da conta.");
                }
                return usuarios.criarGoogle(connection, email, nomeFinal, googleSub);
            });
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw RegraNegocioException.conflito("CONTA_GOOGLE_EXISTENTE", "Esta conta Google já está vinculada a outro cadastro.");
            }
            throw exception;
        }
    }

    public long cadastrar(String nomeInformado, String emailInformado, String cpfInformado,
                          LocalDate nascimento, String senha, String confirmacao) throws SQLException {
        String nome = validarNome(nomeInformado);
        String email = normalizarEmail(emailInformado);
        String cpf = validarCpf(cpfInformado);
        validarNascimento(nascimento);
        validarSenha(senha);
        RegraNegocioException.exigir(senha.equals(confirmacao), "As senhas não coincidem.");
        String senhaHash = SenhaHasher.gerar(senha);
        try {
            return transacoes.executar(connection -> {
                if (usuarios.emailExiste(connection, email)) {
                    throw RegraNegocioException.conflito("EMAIL_JA_CADASTRADO", "Este e-mail já está cadastrado. Entre ou use outro e-mail.");
                }
                if (usuarios.cpfExiste(connection, cpf)) {
                    throw RegraNegocioException.conflito("CPF_JA_CADASTRADO", "Este CPF já está vinculado a uma conta.");
                }
                return usuarios.criar(connection, email, nome, cpf, nascimento, senhaHash);
            });
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw RegraNegocioException.conflito("DADOS_JA_CADASTRADOS", "Este e-mail ou CPF já está cadastrado.");
            }
            throw exception;
        }
    }

    private String normalizarEmail(String email) {
        String valor = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        RegraNegocioException.exigir(valor.length() <= 255
                        && valor.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"),
                "Informe um e-mail válido.");
        return valor;
    }

    private String validarNome(String nome) {
        String valor = nome == null ? "" : nome.strip().replaceAll("\\s+", " ");
        RegraNegocioException.exigir(!valor.isBlank() && valor.length() <= 120
                        && valor.codePoints().noneMatch(Character::isISOControl),
                "Informe seu nome completo (até 120 caracteres).");
        return valor;
    }

    private String validarCpf(String cpf) {
        RegraNegocioException.exigir(cpf != null && cpf.matches("[0-9.\\-\\s]+"), "Informe um CPF válido.");
        String digitos = cpf.replaceAll("\\D", "");
        RegraNegocioException.exigir(digitos.length() == 11 && !digitos.matches("(\\d)\\1{10}"), "Informe um CPF válido.");
        int primeiro = digitoCpf(digitos, 9, 10);
        int segundo = digitoCpf(digitos, 10, 11);
        RegraNegocioException.exigir(primeiro == digitos.charAt(9) - '0'
                        && segundo == digitos.charAt(10) - '0', "Informe um CPF válido.");
        return digitos;
    }

    private int digitoCpf(String cpf, int tamanho, int pesoInicial) {
        int soma = 0;
        for (int indice = 0; indice < tamanho; indice++) {
            soma += (cpf.charAt(indice) - '0') * (pesoInicial - indice);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }

    private void validarNascimento(LocalDate nascimento) {
        if (nascimento != null) {
            RegraNegocioException.exigir(nascimento.isBefore(LocalDate.now(ZoneId.of("America/Sao_Paulo"))),
                    "A data de nascimento deve estar no passado.");
        }
    }

    private void validarSenha(String senha) {
        RegraNegocioException.exigir(senha != null && senha.length() >= 8 && senha.length() <= 128,
                "A senha deve ter entre 8 e 128 caracteres.");
    }

    private RegraNegocioException credenciaisInvalidas() {
        return new RegraNegocioException(401, "CREDENCIAIS_INVALIDAS", "E-mail ou senha inválidos.");
    }
}
