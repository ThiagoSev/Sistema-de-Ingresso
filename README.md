# Sistema de Ingressos

Aplicação Java Web para eventos e venda de ingressos. O projeto usa Java 17, Maven,
Tomcat 10.1, JSP e PostgreSQL.

O sistema reúne cadastro e login local, autenticação com Google, catálogo de eventos,
calendário pessoal e carrinho com reservas temporárias.
O catálogo público lista os eventos publicados com ingressos disponíveis e permite
adicioná-los ao carrinho, que continua usando as APIs de compra existentes.

## Como executar no IntelliJ

1. Abra a pasta do projeto pelo `pom.xml` e aguarde o IntelliJ importar o Maven.
2. Configure o JDK 17. O projeto compila com Java 17, conforme `maven.compiler.release`.
3. Configure o PostgreSQL e preencha o arquivo `.env` na raiz. Ele não deve ser
   enviado ao Git.
4. Se o banco ainda não existe, crie `sistema_ingressos` e execute `banco.sql` nele.
   Para um banco existente, aplique as migrações pendentes de `database/migrations`.
5. Para iniciar o Tomcat instalado em `C:\Apps\apache-tomcat-10.1.61`, execute a
   classe `br.com.ingressos.IniciarTomcat` no IntelliJ. Para outra instalação,
   configure a opção de VM `-Dtomcat.home=C:\caminho\do\tomcat`. O Tomcat precisa
   ter o WAR publicado em `webapps` e o caminho de `APP_ENV_FILE` configurado no
   ambiente ou em `bin\setenv.bat`.

O IntelliJ abre `/sistema-ingressos/login`. A raiz `/sistema-ingressos/` redireciona
para o catálogo de eventos. Depois de autenticar, a confirmação aparece por três
segundos e o navegador segue para `/eventos`. O cabeçalho compartilhado conecta as
páginas de Eventos, Calendário e Meu carrinho.
   Essa classe apenas inicia o Tomcat: ela não gera nem atualiza o WAR. Para aplicar
   alterações, gere-o com `mvn package` e atualize o arquivo em `webapps`. O Tomcat
   abre em um processo separado; para encerrá-lo, execute `bin\shutdown.bat`.

A aplicação fica disponível em `http://localhost:8080/sistema-ingressos`. Acesse
`/` ou `/eventos` para explorar o catálogo, `/login` para autenticar e
`/meu-carrinho` para abrir o carrinho. Os eventos e tipos de ingresso exibidos vêm
do PostgreSQL; publique eventos futuros e cadastre seus tipos no banco para que
apareçam no catálogo.

## Configuração local

Copie `.envexample` para `.env` e configure:

```env
DB_URL=jdbc:postgresql://localhost:5432/sistema_ingressos
DB_USER=postgres
DB_PASSWORD=sua_senha_local
GOOGLE_CLIENT_ID=seu_client_id
GOOGLE_CLIENT_SECRET=seu_client_secret
GOOGLE_REDIRECT_URI=http://localhost:8080/sistema-ingressos/google/callback
```

No Tomcat iniciado pelo IntelliJ, `APP_ENV_FILE` deve apontar para o caminho
absoluto do `.env`. Também é possível usar a propriedade JVM
`-Dapp.env.file=C:/caminho/do/projeto/.env`. O arquivo `.env` está ignorado pelo Git;
nunca coloque nele credenciais reais e depois faça commit.

Para Google, crie um cliente OAuth do tipo **Web application** no Google Cloud
Console e cadastre a URI de callback acima exatamente. Em implantação externa, use
uma URI HTTPS pública e idêntica à cadastrada no cliente OAuth.

## Fluxo de cadastro e login

### Conta local

As páginas são servidas pelo `AutenticacaoServlet`:

- `GET/POST /cadastro` mostra e processa o formulário.
- `GET/POST /login` mostra e valida as credenciais.
- `POST /logout` encerra a sessão.

O formulário inclui token CSRF associado à sessão. O serviço
`AutenticacaoService` normaliza o e-mail, valida nome, CPF, data de nascimento e
senha, verifica duplicidades e persiste o novo usuário numa transação.
`SenhaHasher` armazena senha como hash PBKDF2 com sal aleatório; a senha original
nunca é gravada. Ao concluir cadastro ou login, `SessaoHttp.iniciarAutenticada`
renova o identificador da sessão e grava o ID do usuário nela.

### Conta Google

O botão nas telas aponta para `GET /google/login`. O fluxo é OAuth 2.0 Authorization
Code com OpenID Connect:

1. `GoogleOAuthServlet` cria `state` e `nonce` aleatórios e guarda-os na sessão.
2. O navegador é enviado ao Google para escolher uma conta e autorizar os escopos
   `openid`, `email` e `profile`.
3. Em `/google/callback`, o servidor compara o `state`, troca o código por tokens e
   `GoogleOAuthService` verifica o ID token, sua audiência, assinatura e validade.
   O `nonce` precisa corresponder ao da sessão e o e-mail deve estar verificado.
4. `AutenticacaoService.entrarGoogle` localiza a conta pelo identificador estável
   `sub` do Google. Se for uma identidade nova, cria um usuário sem senha local.
5. A sessão da aplicação é iniciada da mesma forma que no login por senha.

Uma conta local que já usa o mesmo e-mail **não é vinculada automaticamente**.
Isso evita associar identidades sem uma etapa explícita de vinculação.

## Onde está cada parte

| Arquivo | Responsabilidade |
| --- | --- |
| `src/main/java/br/com/ingressos/IniciarTomcat.java` | Ponto de entrada Java que inicia o Tomcat instalado |
| `src/main/java/br/com/ingressos/controller/EventoServlet.java` | Página `/eventos` e API pública do catálogo |
| `src/main/java/br/com/ingressos/dao/EventoDAO.java` | Consulta eventos publicados com estoque disponível |
| `src/main/webapp/WEB-INF/views/eventos.jsp` | Tela de catálogo e detalhes dos eventos |
| `src/main/webapp/assets/js/eventos.js` | Catálogo, seleção de ingressos e integração com o carrinho |
| `src/main/java/br/com/ingressos/controller/AutenticacaoServlet.java` | Rotas, formulários, CSRF, mensagens e fluxo local |
| `src/main/java/br/com/ingressos/controller/EventoServlet.java` | Página do catálogo e API JSON de eventos |
| `src/main/java/br/com/ingressos/dao/EventoDAO.java` | Consulta de eventos e ingressos disponíveis |
| `src/main/java/br/com/ingressos/controller/CalendarioServlet.java` | Página pessoal dos eventos comprados |
| `src/main/java/br/com/ingressos/service/CalendarioService.java` | Montagem do calendário e navegação mensal |
| `src/main/java/br/com/ingressos/controller/GoogleOAuthServlet.java` | Início e callback OAuth do Google |
| `src/main/java/br/com/ingressos/controller/SessaoHttp.java` | Sessão autenticada e proteção CSRF |
| `src/main/java/br/com/ingressos/service/AutenticacaoService.java` | Regras de negócio do cadastro e autenticação |
| `src/main/java/br/com/ingressos/service/GoogleOAuthService.java` | Configuração OAuth, troca do código e validação OIDC |
| `src/main/java/br/com/ingressos/service/SenhaHasher.java` | Hash e verificação segura de senhas locais |
| `src/main/java/br/com/ingressos/dao/UsuarioDAO.java` | Consultas e gravação dos usuários |
| `src/main/java/br/com/ingressos/config/DatabaseConfig.java` | Leitura do `.env`, configuração JDBC e carregamento do driver PostgreSQL |
| `src/main/webapp/WEB-INF/views/login.jsp` | Tela de login e confirmação de autenticação |
| `src/main/webapp/WEB-INF/views/cadastro.jsp` | Tela de cadastro |
| `src/main/webapp/assets/css/auth.css` | Layout responsivo e identidade visual das telas de acesso |
| `src/main/webapp/index.jsp` | Redirecionamento da raiz para o catálogo de eventos |
| `banco.sql` | Esquema completo para banco novo |
| `database/migrations/002_login_google.sql` | Ajustes para suportar usuários Google em banco existente |
| `.envexample` | Modelo local das variáveis de ambiente |

## Banco de dados

`usuario.google_sub` guarda a identidade Google e tem índice único para impedir que
uma mesma conta Google seja ligada a mais de um usuário. `senha_hash` aceita nulo
para contas criadas somente pelo Google. Para instalações novas, `banco.sql` já
contém essas mudanças. Para bancos anteriores, execute
`database/migrations/002_login_google.sql` uma vez. Não execute o script inicial
`banco.sql` sobre banco que já tenha tabelas.

## Outras partes do projeto

O backend também inclui carrinho com reservas temporárias, controle de concorrência,
idempotência, pedidos e emissão imediata de ingressos ao finalizar o carrinho.
As rotas de compra exigem sessão autenticada. Não há etapa de pagamento: o pedido
é concluído e aparece no calendário assim que a finalização termina.

Para gerar o WAR pela linha de comando, use `mvn package`. Os testes Java rodam com
`mvn test`; testes de integração PostgreSQL precisam de um banco de teste exclusivo.
O módulo JavaScript pode ser testado com
`node --test src/test/js/compra-api.test.mjs`.

## Navegação das telas

- `/` redireciona para `/eventos` (catálogo).
- `/eventos` exibe o catálogo; `/api/eventos` fornece os eventos e tipos disponíveis.
- `/calendario` exibe os eventos futuros vinculados aos ingressos do usuário autenticado.
- `/meu-carrinho` exibe a página visual do carrinho; `/carrinho` é a API JSON e não deve ser usada como destino de links de navegação.

O cabeçalho compartilhado define os links para Eventos, Calendário e Meu carrinho. O login grava o ID do usuário em `SessaoHttp.USUARIO_ID` (`usuarioId`), que também é o contrato utilizado pelo calendário.
