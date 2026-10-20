-- Example: a small e-commerce schema
CREATE TABLE usuario (
    id BIGINT PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    nomeCompleto VARCHAR(120),
    dataCriacao TIMESTAMP NOT NULL,
    cpf VARCHAR(13) UNIQUE,
    senha text,
    dataNascimento timestamp
);

CREATE TABLE endereco (
    id BIGINT PRIMARY KEY,
    pais varchar(80) NOT NULL,
    estado VARCHAR(80),
    cidade varchar(100) NOT NULL,
    bairro text,
    rua text,
    numero text,
    complemento text,
    cep varchar(14)
);

CREATE TABLE empresa (
  id BIGINT PRIMARY KEY,
  cnpj VARCHAR(15) NOT NULL UNIQUE,
  razaoSocial VARCHAR(200) NOT NULL,
 endereco BIGINT REFERENCES endereco(id)
);

CREATE TABLE tipoIngresso (
    id BIGINT PRIMARY KEY,
    idEvento BIGINT NOT NULL REFERENCES evento(id),
    descricao VARCHAR(100) NOT NULL,
    preco DECIMAL(10,2) NOT NULL,
    quantidade INT NOT NULL
);

CREATE TABLE evento (
    id BIGINT PRIMARY KEY,
    idEndereco BIGINT REFERENCES endereco(id),
    idEmpresa BIGINT REFERENCES empresa(id),

    nome VARCHAR(200) NOT NULL,
    descricao TEXT,

    idadeMinima INT NOT NULL,

    dataHoraInicio TIMESTAMP NOT NULL,
    dataHoraFim TIMESTAMP,

    status VARCHAR(30) NOT NULL,
    dataCriacao TIMESTAMP NOT NULL
);
CREATE TABLE pedido (
    id BIGINT PRIMARY KEY,
    idUsuario BIGINT NOT NULL REFERENCES usuario(id),
    dataHora TIMESTAMP NOT NULL,
    valorTotal DECIMAL(10,2) NOT NULL,
    status VARCHAR(30) NOT NULL
);

CREATE TABLE pagamento (
    id BIGINT PRIMARY KEY,
    idPedido BIGINT NOT NULL REFERENCES pedido(id),
    formaPagamento VARCHAR(30) NOT NULL,
    valor DECIMAL(10,2) NOT NULL,
    dataHora TIMESTAMP,
    status VARCHAR(30) NOT NULL
);


CREATE TABLE ingresso (
    id BIGINT PRIMARY KEY,
    idDono BIGINT NOT NULL REFERENCES usuario(id),
    idTipoIngresso BIGINT NOT NULL REFERENCES tipoIngresso(id),
    idPedido BIGINT NOT NULL REFERENCES pedido(id),

    codigo VARCHAR(100) NOT NULL UNIQUE,
    utilizado BOOLEAN NOT NULL DEFAULT FALSE,
    dataEmissao TIMESTAMP NOT NULL
);