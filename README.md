# Sistema de Ingressos

Projeto acadêmico desenvolvido para a disciplina de **Desenvolvimento de Sistemas Web 2**.
O sistema de venda de ingressos para eventos utiliza Java Web com Maven, Tomcat 10.1
e PostgreSQL.

O backend implementa carrinho com reservas temporárias no PostgreSQL, controle
de concorrência, idempotência, pedidos, pagamento simulado e emissão de ingressos.
Inclui QR code demonstrativo, sem cobrança real, para a apresentação acadêmica.

Para integrar a tela de eventos, importar `assets/js/compra-api.js` e chamar
`compra.adicionarAoCarrinho(tipoIngressoId, quantidade)`. Disponibilidade e reserva
são verificadas em uma única transação. O login deve integrar
`SessaoHttp.iniciarAutenticada(request, usuarioId)` após validar as credenciais.
A tela do carrinho está disponível em `/meu-carrinho` (por exemplo,
`http://localhost:8080/sistema-ingressos/meu-carrinho`). O acesso à tela e à consulta
é público: visitantes veem o carrinho vazio, sem necessidade de login ou banco.
Com uma sessão autenticada, a API permite consultar ingressos, ajustar quantidades, remover reservas
e criar um pedido com pagamento simulado pendente. A rota `/carrinho` continua
retornando JSON. As telas de login e eventos continuam a cargo dos respectivos integrantes;
os links para explorar eventos apontam para a raiz da aplicação.

## Pré-requisitos

- JDK 17 ou superior, com `JAVA_HOME` configurado.
- Maven 3.6.3 ou superior, disponível no `PATH`.
- PostgreSQL em execução, com um usuário autorizado a criar o banco e suas tabelas.
- Acesso à internet na primeira execução para baixar as dependências e o Tomcat 10.1.
- Cliente `psql` no `PATH` para executar os comandos de banco abaixo.
- Node.js, caso queira executar os testes JavaScript (opcional).

## Instalação e execução

Os comandos a seguir usam PowerShell no Windows. Abra o terminal na pasta do
projeto, onde estão `pom.xml` e `banco.sql`.

### 1. Verificar as ferramentas

```powershell
java -version
mvn -version
psql --version
```

### 2. Criar e preparar o banco de dados

Substitua `seu_usuario` pelo usuário do PostgreSQL. Informe a senha quando solicitada.

```powershell
psql -h localhost -U seu_usuario -d postgres -c "CREATE DATABASE sistema_ingressos;"
psql -h localhost -U seu_usuario -d sistema_ingressos -v ON_ERROR_STOP=1 -f banco.sql
```

Execute `banco.sql` apenas em um banco vazio. Ele cria as tabelas e não é executado
automaticamente pela aplicação. Também é possível criar o banco e executar o
script pelo pgAdmin.

### 3. Configurar a conexão

Se o arquivo `.env` ainda não existir, copie o modelo:

```powershell
Copy-Item -LiteralPath .envexample -Destination .env
```

Edite o `.env` com as credenciais do banco:

```dotenv
DB_URL=jdbc:postgresql://localhost:5432/sistema_ingressos
DB_USER=seu_usuario
DB_PASSWORD="sua_senha"
```

O `.env` local está ignorado pelo Git. Mantenha-o na raiz do projeto, fora de
`src/main/resources` e `src/main/webapp`. Variáveis de ambiente do processo têm
prioridade sobre os valores do arquivo.

### 4. Compilar e iniciar pelo Maven (recomendado)

```powershell
mvn clean package cargo:run
```

O Maven baixa as dependências, executa os testes Java e gera o arquivo
`target/sistema-ingressos.war`. O plugin Cargo baixa o Tomcat 10.1 automaticamente,
prepara sua configuração em `target/cargo/`, publica o WAR e inicia o servidor na
porta 8080. Não é necessário instalar o Tomcat manualmente. O projeto não possui
Maven Wrapper.

O Cargo informa ao Tomcat o caminho absoluto do `.env` da raiz do projeto pela
propriedade JVM `app.env.file`; não é necessário definir `APP_ENV_FILE` nesse fluxo.
Para usar outro arquivo de configuração:

```powershell
mvn package cargo:run "-Dapp.env.file=C:/caminho/configuracao/.env"
```

O terminal exibe os logs e permanece ocupado enquanto o servidor estiver em
execução. Para encerrá-lo, pressione `Ctrl+C`. Após alterar código Java, encerre o
servidor e execute o comando novamente. O `cargo:run` sozinho não recompila o projeto.

Se a porta 8080 estiver ocupada, escolha outra e ajuste a URL de acesso:

```powershell
mvn package cargo:run "-Dcargo.servlet.port=8081"
```

### 5. Alternativa: publicar em um Tomcat instalado manualmente

Para usar uma instalação própria do Tomcat 10.1, ajuste o caminho abaixo. Execute
os comandos na mesma janela do PowerShell, ainda na raiz do projeto e com o
servidor anterior encerrado:

```powershell
$tomcatDir = "C:\apache-tomcat-10.1"
$env:APP_ENV_FILE = (Resolve-Path -LiteralPath .env).Path
mvn clean package
Copy-Item -LiteralPath target/sistema-ingressos.war -Destination "$tomcatDir\webapps\sistema-ingressos.war"
& "$tomcatDir\bin\catalina.bat" run
```

O terminal exibe os logs e permanece ocupado enquanto o servidor estiver em
execução. Para encerrá-lo, pressione `Ctrl+C`.

Se o Tomcat for executado como serviço do Windows, configure `APP_ENV_FILE` com o
caminho absoluto do `.env` no próprio serviço e reinicie-o. Outra opção é definir
a propriedade JVM `-Dapp.env.file=C:/caminho/projeto/.env`.

### 6. Acessar a aplicação

Com o Tomcat iniciado na porta padrão, abra a tela do carrinho:

[http://localhost:8080/sistema-ingressos/meu-carrinho](http://localhost:8080/sistema-ingressos/meu-carrinho)

A raiz `http://localhost:8080/sistema-ingressos/` pode retornar 404 porque ainda não
há página inicial. A API em `/sistema-ingressos/carrinho` retorna JSON; sem login,
a consulta retorna um carrinho vazio. Operações de compra exigem sessão autenticada. O fluxo completo
de compra depende da integração do login e do catálogo de eventos descrita acima.

## Testes

Para executar os testes Java:

```powershell
mvn test
```

Para executar os testes do módulo JavaScript, com Node.js instalado:

```powershell
node --test src/test/js/compra-api.test.mjs
```

Os testes com PostgreSQL exigem `TEST_DB_URL`, `TEST_DB_USER` e `TEST_DB_PASSWORD`
de um banco exclusivo para testes. Consulte a documentação abaixo para preparar
esse ambiente.

Consulte [documentacao.md](documentacao.md) para configurar o ambiente, integrar
login e telas, usar as rotas HTTP e executar a suíte de integração.
