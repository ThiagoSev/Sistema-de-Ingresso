# Documentação do Sistema de Ingressos

## 1. Escopo desta base

O sistema terá autenticação, catálogo de eventos, calendário do usuário e carrinho.
Esta entrega prepara a estrutura para o trabalho em equipe e cria somente as
classes relacionadas ao carrinho, sem atributos, métodos de negócio ou rotas.
A infraestrutura agora inclui `DatabaseConfig`, uma fábrica JDBC com leitura de
credenciais do ambiente ou de um arquivo `.env` externo ao WAR.

As JSPs de carrinho, login, cabeçalho e rodapé são arquivos reservados: ainda não
contêm interface funcional. Login, eventos, calendário, persistência e finalização
de compra serão implementados posteriormente pelos respectivos responsáveis.

## 2. Tecnologias e compatibilidade

| Tecnologia | Configuração inicial |
| --- | --- |
| Java | JDK 17 ou superior; compilação com `release` 17 |
| Maven | 3.6.3 ou superior; empacotamento WAR |
| Tomcat | Linha 10.1.x, executada com JDK 17 ou superior neste projeto |
| Servlet | Jakarta Servlet 6.0, fornecido pelo Tomcat |
| Views | JSP, processadas pelo Tomcat, com JSTL (Jakarta Tags 3.0: `jakarta.tags.core`) |
| Banco | PostgreSQL, com fábrica de conexões JDBC disponível |
| Driver JDBC | pgJDBC 42.7.14, incluído no WAR pelo Maven |
| Configuração local | dotenv-java 3.2.0, com prioridade para variáveis de ambiente |
| Testes | JUnit Jupiter 5.11.4 e Maven Surefire |
| Codificação | UTF-8 para fontes, requisições e respostas |

Usar imports `jakarta.servlet.*`, compatíveis com o Tomcat escolhido. Não misturar
com exemplos antigos que utilizam `javax.servlet.*`. A dependência Servlet tem
escopo `provided`: participa da compilação, mas não é incluída no WAR porque o
Tomcat já a fornece. O driver PostgreSQL tem escopo `runtime`.

O Tomcat não está embutido na aplicação. Não há servidor Spring Boot. As
configurações são carregadas quando `DatabaseConfig.getConnection()` é chamado;
nenhuma conexão é aberta automaticamente ao iniciar a aplicação.

## 3. Estrutura de pastas

```text
sistemaIngressos/
├── pom.xml
├── README.md
├── documentacao.md
├── .gitignore
├── .envexample                       # Modelo versionado, sem credenciais reais
├── .env                              # Credenciais locais, ignoradas pelo Git
├── banco.sql                         # Esboço existente, preservado
├── database/
│   ├── migrations/                    # Alterações versionadas do esquema
│   └── seeds/                         # Dados de desenvolvimento
└── src/
    ├── main/
    │   ├── java/br/com/ingressos/
    │   │   ├── config/
    │   │   │   └── DatabaseConfig.java # Leitura do .env e abertura de conexões
    │   │   ├── controller/
    │   │   │   ├── CalendarioServlet.java
    │   │   │   └── CarrinhoServlet.java
    │   │   ├── dao/
    │   │   │   └── CalendarioDAO.java  # Acesso ao PostgreSQL (demais DAOs: futuros)
    │   │   ├── filter/                # Filtros futuros de autenticação
    │   │   ├── model/
    │   │   │   ├── Calendario.java
    │   │   │   ├── DiaCalendario.java
    │   │   │   ├── EventoCalendario.java
    │   │   │   ├── Carrinho.java
    │   │   │   └── ItemCarrinho.java
    │   │   └── service/
    │   │       ├── CalendarioService.java
    │   │       └── CarrinhoService.java
    │   ├── resources/                 # Recursos de classpath, sem credenciais
    │   └── webapp/
    │       ├── assets/
    │       │   ├── css/               # calendario.css
    │       │   ├── js/
    │       │   └── images/
    │       └── WEB-INF/
    │           ├── web.xml
    │           └── views/
    │               ├── calendario.jsp
    │               ├── carrinho.jsp
    │               ├── login.jsp
    │               └── components/
    │                   ├── header.jsp
    │                   └── footer.jsp
    └── test/
        ├── java/br/com/ingressos/
        │   ├── config/
        │   │   └── DatabaseConfigTest.java
        │   └── service/
        └── resources/
```

Arquivos `.gitkeep` apenas mantêm pastas vazias no Git. Podem ser removidos quando
essas pastas receberem arquivos reais. `target/` será gerada pelo Maven e não deve
ser versionada. A única view de uma funcionalidade alheia ao carrinho reservada
nesta base é `login.jsp`, conforme combinado.

### Responsabilidade de cada camada

| Pacote/pasta | Responsabilidade |
| --- | --- |
| `controller` | Servlets: ler parâmetros, chamar serviços e encaminhar respostas/views. |
| `service` | Regras de negócio, validações e coordenação de operações. |
| `model` | Objetos de domínio, sem dependência das JSPs. |
| `dao` | SQL, parâmetros JDBC e conversão dos resultados em objetos Java. |
| `config` | Leitura do ambiente/.env e criação de conexões JDBC independentes. |
| `filter` | Interceptar requisições, por exemplo para exigir autenticação. |
| `resources` | Recursos de classpath; nunca colocar o .env nesta pasta. |
| `WEB-INF/views` | Apresentação com JSP, sem SQL ou regras de negócio. |
| `assets` | CSS, JavaScript e imagens acessíveis pelo navegador. |
| `database` | Scripts SQL mantidos pela equipe; sem execução automática. |
| `src/test` | Testes futuros, na mesma organização de pacotes das classes. |

Não é necessário criar uma classe em todas as camadas para cada funcionalidade.
O carrinho inicialmente ficará na sessão HTTP, portanto não precisa de um DAO
próprio nem de tabela de carrinho nesta fase.

## 4. Configuração e execução

1. Instalar JDK 17 ou superior, Maven 3.6.3 ou superior, Tomcat 10.1.x e PostgreSQL.
2. Configurar `JAVA_HOME` e o `PATH`; conferir `java -version`, `javac -version`
   e `mvn -version`. A JVM usada pelo Tomcat também deve atender ao requisito.
3. Importar o `pom.xml` como projeto Maven na IDE e selecionar o JDK do projeto.
4. Na raiz do projeto, executar:

   ```powershell
   mvn clean package
   ```

5. Publicar `target/sistema-ingressos.war` na pasta `webapps` da instalação local
   do Tomcat ou configurar essa publicação pela IDE. Iniciar o Tomcat.
6. O contexto esperado, usando porta padrão, será
   `http://localhost:8080/sistema-ingressos/`.

**Estado atual esperado:** ainda não existe rota inicial, welcome file ou Servlet
mapeada. Acessar a raiz pode retornar 404; isso não significa, sozinho, falha de
deploy. Verificar os logs do Tomcat para confirmar a publicação. As JSPs dentro
de `WEB-INF` não são acessíveis diretamente pelo navegador. Ao implementar uma
feature, sua Servlet deverá encaminhar a requisição para a JSP correspondente.

Não existe Maven Wrapper nesta base. O comando depende do Maven instalado ou
disponibilizado pela IDE. Para executar os testes de configuração, usar `mvn test`;
`mvn clean package` também executa os testes antes de gerar o WAR. Os testes
automatizados não exigem um servidor PostgreSQL nem usam as credenciais locais.

### Configuração do PostgreSQL e do .env

1. Criar o banco `sistema_ingressos` no PostgreSQL e um usuário com as permissões
   necessárias. A fábrica apenas conecta; não cria banco, usuário ou tabelas.
2. Um `.env` local foi criado com usuário e senha vazios. Preencher os valores
   reais somente nesse arquivo. Em um novo clone, criar o arquivo a partir do
   modelo versionado (o nome do modelo é exatamente `.envexample`):

   ```powershell
   Copy-Item -LiteralPath .envexample -Destination .env
   ```

   Executar a cópia apenas se o `.env` ainda não existir, evitando sobrescrever
   uma configuração local já preenchida.
3. Ajustar as três chaves obrigatórias:

   ```dotenv
   DB_URL=jdbc:postgresql://localhost:5432/sistema_ingressos
   DB_USER=seu_usuario
   DB_PASSWORD="sua_senha"
   ```

   Substituir os exemplos pelos dados locais. Para senhas com `#` ou espaços,
   manter as aspas. A senha não é aparada pelo código; espaços dentro das aspas
   fazem parte dela. Não usar interpolação como `${OUTRA_VARIAVEL}`: informar os
   valores completos. Usuário e senha devem ficar nas chaves próprias, fora da URL.
4. Definir como o Tomcat encontrará o arquivo. A ordem de escolha é:
   propriedade JVM `app.env.file` → variável de ambiente `APP_ENV_FILE` → `.env`
   no diretório de execução do processo. O caminho pode ser passado explicitamente
   para `getConnection(Path)` e, nesse caso, substitui essa escolha.

   Para iniciar um Tomcat pelo PowerShell, por exemplo:

   ```powershell
   $env:APP_ENV_FILE = 'C:\Users\sever\Documents\codigos\sistemaIngressos\.env'
   & 'C:\Program Files\Apache Software Foundation\Tomcat 10.1\bin\catalina.bat' run
   ```

   Ajustar os caminhos à máquina de cada integrante. Na IDE, adicionar
   `APP_ENV_FILE` ao ambiente da configuração de execução do servidor ou usar
   a opção JVM (preservando as aspas se o caminho contiver espaços):

   ```text
   -Dapp.env.file="C:/caminho/do/projeto/.env"
   ```

   Para um Tomcat executado como serviço do Windows, configurar o ambiente ou as
   opções Java do próprio serviço e reiniciá-lo; uma variável definida apenas no
   terminal não altera o ambiente de um serviço já em execução.

Para as credenciais, `DB_URL`, `DB_USER` e `DB_PASSWORD` definidos no ambiente do
processo têm prioridade sobre os valores do `.env`, individualmente. O arquivo
pode estar ausente se as três chaves forem fornecidas pelo ambiente. Uma variável
de ambiente vazia também tem prioridade e provoca erro de validação; nesse caso,
corrigir/remover a variável no ambiente que inicia o Tomcat.

O `.env` deve ficar fora de `src/main/resources` e `src/main/webapp`, para não ser
incluído no WAR. Ele está ignorado pelo Git; `.envexample` deve ser versionado.

**Banco de dados com o pgAdmin.** O pgAdmin é apenas um cliente do PostgreSQL; o código
não muda. No pgAdmin: (1) criar um banco (botão direito em *Databases* → *Create* →
*Database*, por exemplo `sistema_ingressos`); (2) abrir o *Query Tool* desse banco e
executar o conteúdo de `banco.sql` e, para testar o calendário,
`database/seeds/calendario_dev.sql`; (3) usar o mesmo nome na `DB_URL`, por exemplo
`jdbc:postgresql://localhost:5432/sistema_ingressos`. Atenção: "PostgreSQL 16" (ou
semelhante) que aparece na árvore do pgAdmin é o nome do *servidor*, não de um banco; o
banco padrão se chama `postgres`. Se o nome na URL não existir, o erro é
`database "..." does not exist`.
Não colocar senhas reais no modelo. O modelo antigo `application.properties.example`
foi substituído pelo `.envexample`; a classe não lê arquivos `.properties`.

### Como obter e fechar conexões

Os DAOs poderão usar:

```java
import br.com.ingressos.config.DatabaseConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// Dentro de um método do DAO que declara throws SQLException:
try (Connection connection = DatabaseConfig.getConnection();
     PreparedStatement statement = connection.prepareStatement("SELECT 1");
     ResultSet result = statement.executeQuery()) {
    if (result.next()) {
        int valor = result.getInt(1);
        // Usar o resultado sem registrar credenciais ou dados sensíveis.
    }
}
```

Para indicar o arquivo diretamente, usar
`DatabaseConfig.getConnection(Path.of("C:/caminho/do/projeto/.env"))`, importando
`java.nio.file.Path`. Cada chamada abre uma conexão independente via
`DriverManager`; o pgJDBC é descoberto pelo mecanismo JDBC no classpath. Não há
conexão global compartilhada, pool ou método de fechamento separado: fechar a
`Connection` com `try-with-resources`, assim como statements e resultados.

Chaves ausentes/vazias, URL sem o prefixo `jdbc:postgresql:` e arquivo malformado
causam `IllegalStateException` antes da tentativa de conexão. Erros de leitura
do dotenv são apresentados sem reproduzir linhas do arquivo. Falhas JDBC,
incluindo autenticação e indisponibilidade, propagam `SQLException`; a fábrica
nunca retorna `null` para indicar falha. O timeout de estabelecimento é de dez
segundos, não um limite de duração das consultas. Evitar sobrescrevê-lo na URL,
pois parâmetros da URL têm prioridade sobre as propriedades do driver.

Na camada web, tratar falhas com uma mensagem apropriada ao usuário e registrar
o diagnóstico no servidor, sem imprimir o `.env` ou a senha. Para operações com
vários DAOs em uma única transação, o serviço deverá coordenar uma mesma conexão,
com `commit`/`rollback`, em vez de abrir uma por DAO.

Os testes cobrem validação de credenciais, preservação da senha, leitura de um
arquivo explícito, arquivo ausente e proteção das mensagens de erro. A conexão
real depende de PostgreSQL disponível e das credenciais preenchidas; o exemplo
`SELECT 1` acima pode ser usado na verificação local, sem criar uma rota pública
de diagnóstico.

### Estado do esquema SQL

O `banco.sql` existente foi preservado na raiz como referência. Ele ainda não é
uma migração pronta: `tipoIngresso` referencia `evento` antes de sua criação.
O responsável pelo banco deve corrigir a ordem das tabelas antes da execução e
definir geração de IDs, restrições e evolução do esquema. Criar scripts numerados
em `database/migrations/`, por exemplo `001_criacao_inicial.sql`, evitando executar
o esboço e uma migração equivalente em duplicidade. Dados fictícios ficam em
`database/seeds/`. Não foi configurado Flyway ou outro executor de migrações.

## 5. Fluxo da aplicação (a implementar)

```text
Navegador → Filter (se aplicável) → Servlet → Service → DAO → PostgreSQL
                                      ↓        ↓
                                     JSP    Sessão HTTP (carrinho)
                                      ↓
                                HTML para o navegador
```

Em uma consulta, a Servlet deverá obter os dados do serviço, colocá-los em
atributos da requisição e fazer `forward` para `/WEB-INF/views/<tela>.jsp`.
As views poderão compartilhar cabeçalho e rodapé via `jsp:include`.
Links, formulários e assets devem considerar o context path da aplicação.

Em alterações de estado, usar POST e, após sucesso, redirecionar para uma rota
GET (Post/Redirect/Get), evitando repetir a alteração ao atualizar a página.
Usar EL e JSTL (`<%@ taglib prefix="c" uri="jakarta.tags.core" %>`) para renderização;
a dependência JSTL já está no `pom.xml` (adicionada junto com o calendário). Usar
`<c:out>` para escapar qualquer texto vindo do banco. Atenção: o EL do Tomcat 10.1 (EL 5.0)
não lê `record` como propriedade; os modelos exibidos nas JSPs devem ser JavaBeans com getters.

## 6. Continuação do carrinho

As quatro classes existentes são esqueletos; até mesmo `CarrinhoServlet` ainda
não possui `@WebServlet`, `doGet`, `doPost` ou acesso à sessão.

Ordem sugerida de implementação:

1. Combinar com o responsável por ingressos/eventos um contrato para consultar
   um **tipo de ingresso** por ID, incluindo preço atual e disponibilidade.
   No esquema existente, a seleção corresponde a `tipoIngresso`, enquanto
   `ingresso` representa um ingresso emitido associado a um pedido.
2. Definir `ItemCarrinho` com ID do tipo de ingresso, quantidade e os dados
   necessários à exibição; usar `BigDecimal` para valores monetários.
3. Definir `Carrinho` com sua coleção de itens e os cálculos necessários.
4. Implementar `CarrinhoService` para adicionar, remover, alterar quantidade,
   validar limites e calcular totais. Não confiar em preços enviados pelo cliente.
5. Implementar a Servlet com GET para exibição e POST para alterações, obtendo
   o carrinho da sessão HTTP e delegando as regras ao serviço.
6. Implementar `carrinho.jsp`, mensagens de validação e estado de carrinho vazio.
7. Testar as regras de quantidade, combinação/remoção de itens e valores totais;
   depois verificar a integração HTTP no Tomcat.

Como convenção inicial a confirmar na implementação, usar rota `/carrinho` e
atributo de sessão `carrinho`. O objeto deve ser individual por sessão; nunca
guardar o carrinho de um usuário em campo de instância da Servlet ou campo
estático, pois a Servlet atende vários usuários.

Adicionar ao carrinho não reserva estoque nem emite ingresso. Na finalização,
o responsável por pedidos deverá revalidar preço e estoque no banco e executar
as alterações necessárias em transação. Definir em equipe se o carrinho exige
login, como será associado ao usuário e o que acontece com ele no logout.

## 7. Continuação das outras funcionalidades

Os nomes abaixo orientam o trabalho dos outros integrantes. A infraestrutura
`DatabaseConfig` já está disponível; as classes das outras features ainda não
foram criadas.

| Funcionalidade | Classes sugeridas | View/integração futura |
| --- | --- | --- |
| Autenticação | `Usuario`, `UsuarioDAO`, `AutenticacaoService`, `LoginServlet`, `LogoutServlet`, `AutenticacaoFilter` | Completar `login.jsp`; definir atributo de sessão do usuário e proteger rotas. |
| Catálogo | `Evento`, `TipoIngresso`, DAOs e serviços correspondentes, `EventoServlet` | Criar `eventos.jsp` e `evento-detalhes.jsp`; disponibilizar consulta de preço/estoque para o carrinho. |
| Calendário | **Implementado** (ver seção 7.1): `CalendarioServlet`, `CalendarioService`, `CalendarioDAO` | `calendario.jsp` mostra os eventos futuros dos ingressos do usuário. |
| Pedidos/compra | Modelos, DAOs e serviços de pedido, pagamento e ingresso | Integrar ao carrinho e à autenticação após definir o fluxo de compra. |
| Infraestrutura | `DatabaseConfig` já implementada | Usar a fábrica nos DAOs; definir migrações e tratamento de falhas nas camadas superiores. |

Para cada feature, seguir a sequência: acordar dados e rotas → criar modelos →
implementar DAO quando necessário → implementar regras no serviço → mapear
Servlet → criar/completar JSP → testar regras e integração.

Combinar previamente os IDs e tipos dos modelos, nomes de atributos de sessão,
contratos entre serviços e mensagens de erro. Usar SQL parametrizado, fechar
recursos JDBC e armazenar somente hashes apropriados de senhas na autenticação.
Manter regras no servidor e escapar dados dinâmicos exibidos nas views.

Os mapeamentos futuros podem usar anotações `@WebServlet` e `@WebFilter`;
evitar duplicar o mesmo mapeamento no `web.xml`. O descritor atual define somente
nome e codificação. Cada integrante deve limitar suas alterações à feature sob
sua responsabilidade e combinar mudanças compartilhadas no POM e no banco.

### 7.1 Calendário do usuário (implementado)

**O que mostra:** um calendário mensal (domingo a sábado) e a lista "Próximos eventos" com os
eventos futuros dos ingressos que o usuário possui. Rota `GET /calendario`, parâmetro opcional
`mes=yyyy-MM`. Sem JavaScript: a grade é montada no servidor (`CalendarioService`).

**Regras da consulta (`CalendarioDAO`):** `ingresso.id_dono` = usuário logado, pedido com status
PAGO (2), evento PUBLICADO (2) e ainda não encerrado (`COALESCE(data_hora_fim, data_hora_inicio)`
maior ou igual a agora). Agrupa por evento e tipo de ingresso. Eventos cancelados, rascunhos,
encerrados ou de pedidos não pagos não aparecem. Não houve alteração no `banco.sql`.

**Comportamentos:** eventos de vários dias ocupam todos os dias que atravessam; um término
exatamente à meia-noite não ocupa o dia seguinte; a navegação vai do mês atual até o mês do
último evento (não há passado nem meses sempre vazios); mês inválido no parâmetro vira o mês atual.
O fuso de apresentação é `America/Sao_Paulo` (`CalendarioService.FUSO`).

**Contrato de sessão (combinar com quem faz o login):** o servlet lê o atributo de sessão
`usuarioId` (um `Long`) definido em `CalendarioServlet.ATRIBUTO_SESSAO_USUARIO_ID`. Sem ele,
redireciona para `/login`. Se o login usar outro nome, ajustar só essa constante. A tela
tem links para `/eventos` (estado vazio), rota do catálogo ainda não implementada.

**Como testar localmente:**

1. Criar o esquema com `banco.sql` e, em seguida, executar `database/seeds/calendario_dev.sql`
   (mostra o ID do usuário de teste; é seguro repetir).
2. Enquanto o login não existe, definir `usuarioId` na sessão por um código temporário
   local (por exemplo, uma servlet descartável que faça
   `request.getSession().setAttribute("usuarioId", 1L)`) e **não versioná-lo**.
3. Abrir `http://localhost:8080/sistema-ingressos/calendario`.
4. `mvn test` executa `CalendarioServiceTest` e `EventoCalendarioTest` (não precisam de banco).

## 8. Sugestões de melhoria

- Adotar um pool de conexões/DataSource (por exemplo, JNDI do Tomcat) quando houver
  requisições concorrentes frequentes, evitando abrir uma conexão física por operação.
- Criar um usuário PostgreSQL específico da aplicação com permissões limitadas,
  em vez de utilizar o superusuário no dia a dia.
- Em implantação, fornecer credenciais pelo ambiente/gerenciador de segredos e
  configurar TLS com validação de certificado conforme o servidor PostgreSQL.
- Automatizar as migrações após revisar o `banco.sql`, para que toda a equipe
  mantenha o mesmo esquema e consiga reproduzir o ambiente.
- Adicionar um teste de integração com PostgreSQL de teste separado, verificando
  `SELECT 1`, autenticação, fechamento de conexões e comportamento transacional.

Essas melhorias estão anotadas para evolução; não foram adicionadas nesta etapa.

## 9. Referências técnicas

- [Tomcat 10.1: compatibilidade com Java e Jakarta](https://tomcat.apache.org/migration-10.1.html)
- [Driver JDBC do PostgreSQL](https://jdbc.postgresql.org/download/)
- [Maven WAR Plugin](https://maven.apache.org/plugins/maven-war-plugin/)
- [Maven Compiler Plugin](https://maven.apache.org/plugins/maven-compiler-plugin/)
- [dotenv-java: leitura do .env e prioridade do ambiente](https://github.com/cdimascio/dotenv-java)
- [pgJDBC: inicialização, conexão e parâmetros](https://jdbc.postgresql.org/documentation/use/)
