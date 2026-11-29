# Documentação do Sistema de Ingressos

## 1. Escopo implementado

O backend de compra usa Java 17, Jakarta Servlet 6, Tomcat 10.1 e PostgreSQL.
Estão implementados carrinho com reservas persistentes, alteração e remoção de itens,
expiração, finalização de pedido, pagamento simulado, emissão de ingressos e QR
demonstrativo. Gson 2.13.2 serializa JSON e ZXing 3.5.3 gera o QR localmente.

Cadastro, login e logout estão implementados em `/cadastro`, `/login` e `/logout`.
O login e o cadastro com Google usam OpenID Connect Authorization Code em
`/google/login` e `/google/callback`. Configure `GOOGLE_CLIENT_ID`,
`GOOGLE_CLIENT_SECRET` e `GOOGLE_REDIRECT_URI` no ambiente ou `.env`. No Google
Cloud Console, crie um cliente OAuth para aplicação Web e cadastre a URL de
callback exata; em desenvolvimento, o padrão é
`http://localhost:8080/sistema-ingressos/google/callback`. Em produção, use HTTPS.
O token de identidade tem assinatura, emissor, validade e audiência verificados
no servidor; o `state` e o `nonce` são aleatórios e de uso único. Contas locais
com o mesmo e-mail não são vinculadas automaticamente. Para banco existente,
aplique `database/migrations/002_login_google.sql`; `banco.sql` já inclui as
alterações para uma instalação nova.
O catálogo de eventos (`/eventos`), a API pública de leitura (`/api/eventos`) e o
calendário pessoal (`/calendario`) estão integrados às telas de compra e autenticação.
A API de compra exige uma sessão autenticada; não há endpoint público para escolher
um usuário.
A vitrine pública lista eventos futuros publicados com tipos de ingresso disponíveis;
cadastro e gerenciamento de eventos permanecem fora deste fluxo. Adicionar ingressos
ao carrinho exige uma sessão autenticada; não há endpoint público para escolher um usuário.

## 2. Configuração e execução

1. Instalar JDK 17 ou superior, Maven 3.6.3 ou superior e PostgreSQL.
   O Cargo baixa o Tomcat 10.1 automaticamente na primeira execução.
2. Criar um banco vazio e executar `banco.sql`, por exemplo:

   ```powershell
   psql -U seu_usuario -d sistema_ingressos -v ON_ERROR_STOP=1 -f banco.sql
   ```

   Para um banco criado antes dos índices de autenticação, confira e elimine possíveis
   e-mails ou CPFs duplicados após normalização e execute uma vez
   `database/migrations/001_autenticacao.sql`.

   O script é uma criação inicial, executada em transação. Não é uma migração para
   bancos existentes, nem é executado automaticamente pela aplicação. IDs são
   automáticos; omiti-los nas inserções. Se forem informados IDs manualmente em
   seeds, também será necessário ajustar as sequências correspondentes.

3. Se o `.env` ainda não existir, copiar o modelo:

   ```powershell
   Copy-Item -LiteralPath .envexample -Destination .env
   ```

4. Preencher somente no arquivo local:

   ```dotenv
   DB_URL=jdbc:postgresql://localhost:5432/sistema_ingressos
   DB_USER=seu_usuario
   DB_PASSWORD="sua_senha"
   ```

   Usuário e senha ficam nas próprias chaves, fora da URL. Preservar aspas em
   senhas com espaços ou `#`; a senha não é aparada. Não usar interpolação
   `${OUTRA_VARIAVEL}`. Variáveis do processo têm prioridade sobre o arquivo,
   inclusive quando estiverem vazias; valores obrigatórios vazios causam erro.

5. No fluxo com Cargo, o `pom.xml` já passa o caminho absoluto do `.env` da raiz
   para o Tomcat pela propriedade JVM `app.env.file`. Para usar outro arquivo,
   adicionar `"-Dapp.env.file=C:/caminho/projeto/.env"` ao comando Maven.

6. Compilar, gerar o WAR e iniciar o Tomcat:

   ```powershell
   mvn clean package cargo:run
   ```

7. Acessar `http://localhost:8080/sistema-ingressos/` para abrir o catálogo ou
   `/meu-carrinho` para abrir o carrinho.
   O Cargo publica o WAR no contexto `/sistema-ingressos` e mantém o servidor
   ativo até `Ctrl+C`. Para outra porta, adicionar `"-Dcargo.servlet.port=8081"`.
   Após alterar código Java, encerrar e executar o comando novamente.

Para publicação manual, gerar o WAR com `mvn package` e copiar
`target/sistema-ingressos.war` para o Tomcat 10.1. Nesse caso, definir `APP_ENV_FILE`
com o caminho absoluto do `.env` no ambiente do Tomcat, ou usar a opção JVM
`-Dapp.env.file=...`. Em um serviço Windows, configurar no próprio serviço.
A ordem é: propriedade JVM → `APP_ENV_FILE` → `.env` no diretório de execução.

Não há Maven Wrapper ou servidor embutido. O Cargo gerencia uma instalação local
do Tomcat e sua configuração em `target/cargo/`. A raiz do contexto redireciona para `/eventos`. O cabeçalho compartilhado permite
navegar entre catálogo, calendário e carrinho. `/meu-carrinho` abre a tela sem exigir
login; a inclusão e a alteração de reservas exigem uma sessão autenticada.
`GET /carrinho` sem login retorna um carrinho vazio em JSON, sem consultar o banco.
As JSPs em `WEB-INF` não são acessíveis diretamente.

O `.env` não pode ser colocado em `src/main/resources` ou `src/main/webapp`.
`DatabaseConfig` abre uma conexão independente a cada chamada; o responsável
deve fechá-la. Configuração inválida lança `IllegalStateException`; falha de
conexão lança `SQLException`. O timeout de conexão é de dez segundos.
A fábrica não cria banco, tabelas, usuários ou pool de conexões.

## 3. Organização do backend

| Componente | Papel |
| --- | --- |
| `EventoServlet`, `EventoDAO` | Catálogo público de eventos futuros publicados e ingressos disponíveis |
| `ExecutarSistema` | Inicializa o build e o Tomcat via Maven/Cargo |
| `AutenticacaoServlet` | Formulários de cadastro, login e logout com proteção CSRF |
| `AutenticacaoService`, `SenhaHasher`, `UsuarioDAO` | Validação de dados, hash de senha e acesso a contas |
| `CarrinhoServlet`, `PedidoServlet` | Rotas JSON e imagem PNG |
| `ApiServlet`, `SessaoHttp` | Autenticação por sessão, CSRF, leitura e erros HTTP |
| `CarrinhoService` | Adição, consulta, quantidade e remoção |
| `PedidoService` | Finalização, consulta, listagem e cancelamento |
| `PagamentoService` | Aprovação/recusa simulada e emissão atômica |
| `ExpiracaoService`, `ExpiracaoListener` | Expiração em lotes e agendamento |
| `ContextoCompra`, `Transacoes` | Conexão única, ordem de bloqueios, commit/rollback |
| `EstoqueDAO`, `ReservaDAO`, `PedidoDAO`, `PagamentoDAO`, `IngressoDAO` | SQL parametrizado na conexão do serviço |
| `IdempotenciaDAO` | Hash da entrada e persistência/releitura da resposta |
| `model` | Retratos imutáveis do carrinho e do pedido |
| `assets/js/compra-api.js` | Métodos prontos para integração das telas |

Os DAOs não abrem nem fecham a conexão recebida. Statements e resultados usam
`try-with-resources`. Não guardar carrinhos ou conexões em campos estáticos ou
campos mutáveis compartilhados de Servlets.

## 4. Integração com o login

As telas HTML usam `GET/POST /login`, `GET/POST /cadastro` e `POST /logout`. Cadastro
bem-sucedido inicia a sessão automaticamente. Após validar a senha, o Servlet chama
`SessaoHttp.iniciarAutenticada` para renovar o ID da sessão e definir `usuarioId`.
Senhas de 8 a 128 caracteres são armazenadas com PBKDF2-HMAC-SHA256 e sal aleatório.
E-mail é normalizado para minúsculas; CPF é validado e salvo como 11 dígitos. Os dois
campos têm índices únicos por valor normalizado no banco.

Depois de validar as credenciais, o login inicia a sessão assim:

```java
SessaoHttp.iniciarAutenticada(request, usuario.getId());
```

Esse método renova o ID da sessão, grava `usuarioId` como `Long` e descarta o
token CSRF anterior. Nunca chamá-lo antes da validação de senha.
A API obtém a identidade exclusivamente da sessão; não aceita `usuarioId` no corpo.

No logout por POST em `/logout`, a sessão é invalidada após validar o token CSRF.
As reservas ficam no banco até remoção, cancelamento
do pedido ou expiração; novo login do mesmo usuário pode recuperá-las.

### Calendário pessoal

`GET /calendario` exige uma sessão autenticada e lê o ID pelo mesmo atributo
`SessaoHttp.USUARIO_ID` (`usuarioId`) utilizado pelo login. O parâmetro opcional
`mes=yyyy-MM` navega entre o mês atual e o mês do último evento futuro. A tela
mensal é montada no servidor e mostra eventos de ingressos emitidos para o usuário,
com pedidos pagos e eventos publicados ainda não encerrados. Datas são apresentadas
no fuso `America/Sao_Paulo`. Os botões do calendário levam ao catálogo `/eventos`,
e os links dos dias rolam até o cartão do evento na lista de próximos eventos.

O catálogo `/eventos` carrega seus dados de `/api/eventos`; a seleção de um tipo de
ingresso usa `assets/js/compra-api.js` e, após adicionar, leva à tela `/meu-carrinho`.
O cabeçalho compartilhado oferece navegação para Eventos, Calendário e Meu carrinho.
O cookie de sessão é HttpOnly e a aplicação usa somente cookies para rastrear sessões.

## 5. Método para a tela de eventos

Usar um módulo JavaScript no mesmo domínio da aplicação. Exemplo em uma JSP:

```html
<script type="module">
  import { criarApiCompra } from "${pageContext.request.contextPath}/assets/js/compra-api.js";

  const compra = criarApiCompra("${pageContext.request.contextPath}");

  // No evento de clique, depois de obter o tipo e a quantidade selecionados:
  async function adicionar(tipoIngressoId, quantidade) {
    const resultado = await compra.adicionarAoCarrinho(tipoIngressoId, quantidade);
    // Atualizar contador, total e prazo usando resultado.
    return resultado;
  }
</script>
```

A tela só chama `adicionarAoCarrinho`. O backend consulta o evento, verifica
disponibilidade e grava a reserva em uma única transação.
Passar IDs e quantidades como números. Não consultar estoque separadamente como
condição para adicionar: o saldo exibido em uma página pode mudar a qualquer instante.

O método busca CSRF automaticamente e cria uma chave UUID por adição intencional.
Se a rede falhar no envio ou na leitura da resposta, faz uma única repetição com a
mesma chave e corpo. Erros HTTP de negócio e JSON inválido não são repetidos.

Desabilitar o botão enquanto a chamada estiver pendente: cliques independentes geram
novas chaves e representam novas adições. Para uma repetição manual, gerar e manter
a chave da tentativa:

```javascript
const chave = crypto.randomUUID();
await compra.adicionarAoCarrinho(tipoIngressoId, quantidade, chave);
// Se necessário, repetir com os mesmos argumentos e a mesma chave.
```

Também estão disponíveis `consultarCarrinho()`, `alterarQuantidade(reservaId, quantidade)`,
`removerItem(reservaId)`, `finalizarPedido(totalEsperado, formaPagamento, chaveOpcional)`,
`consultarPedido(pedidoId)`, `listarPedidos()`, `cancelarPedido(pedidoId)`,
`simularPagamento(pedidoId, resultado)` e `qrCodeUrl(pedidoId)`.

Os erros do módulo têm `message`, `codigo` e `status`. Exibir mensagens como texto
(`textContent`), não como HTML. Em 401, direcionar para o login da equipe.

## 6. Contratos HTTP

As rotas abaixo são relativas ao contexto. `GET /carrinho` e `GET /carrinho/csrf`
aceitam visitantes sem login; a consulta anônima retorna um carrinho vazio e o token
é exclusivo da sessão do visitante. As demais rotas exigem login.
POST, PUT e DELETE exigem `X-CSRF-Token`. Corpos devem usar
`Content-Type: application/json`, com exatamente os campos documentados.
Adição e finalização também exigem `Idempotency-Key: <UUID>`.

| Método | Rota | Corpo / resposta |
| --- | --- | --- |
| GET | `/api/eventos` | `[{id,nome,descricao,inicio,fim,cidade,estado,tiposIngresso:[{id,descricao,preco,disponiveis}]}]` |
| GET | `/carrinho/csrf` | `{"csrfToken":"..."}` |
| GET | `/carrinho` | `{itens, total}` |
| POST | `/carrinho/itens` | `{"tipoIngressoId":12,"quantidade":2}` |
| PUT | `/carrinho/itens/{reservaId}` | `{"quantidade":3}`; quantidade absoluta |
| DELETE | `/carrinho/itens/{reservaId}` | Sem corpo; devolve carrinho |
| POST | `/pedidos` | `{"totalEsperado":25.00,"formaPagamento":1}` |
| GET | `/pedidos` | Até 100 pedidos do usuário, mais recentes primeiro |
| GET | `/pedidos/{pedidoId}` | Pedido, itens, pagamento e ingressos |
| POST | `/pedidos/{pedidoId}/cancelamento` | Sem corpo; cancela pedido pendente |
| POST | `/pedidos/{pedidoId}/pagamento-simulado` | `{"resultado":"APROVADO"}` ou `{"resultado":"RECUSADO"}` |
| GET | `/pedidos/{pedidoId}/qrcode` | PNG demonstrativo para pedido pendente |

Todas as operações JSON bem-sucedidas retornam 200. CSRF também é devolvido no
cabeçalho `X-CSRF-Token`. Respostas não devem ser armazenadas em cache.
Não há CORS para outro domínio.

Exemplo do retorno de adicionar:

```json
{
  "reservaId": 31,
  "tipoIngressoId": 12,
  "quantidadeReservada": 2,
  "precoUnitario": 12.50,
  "subtotal": 25.00,
  "expiraEm": "2026-10-24T16:15:00Z",
  "totalCarrinho": 25.00
}
```

Datas usam ISO 8601 UTC; a interface converte para o fuso de exibição.
Valores monetários são calculados com `BigDecimal` e serializados como números.

| Status HTTP | Situação |
| --- | --- |
| 400 | Quantidade, campos, número ou chave inválidos |
| 401 | Ausência de autenticação |
| 403 | CSRF ausente ou inválido |
| 404 | Rota, tipo, reserva ou pedido inexistente/não pertencente ao usuário |
| 409 | Estoque insuficiente, evento indisponível, prazo vencido, total alterado ou chave reutilizada |
| 413 / 415 | Corpo acima de 8192 caracteres / formato diferente de JSON |
| 503 | Falha de configuração, conexão, timeout ou operação JDBC |
| 500 | Erro inesperado |

Erros retornam `{"codigo":"...","mensagem":"..."}`, sem detalhes internos do banco.
Não enviar preços unitários, status ou dados de cartão nos pedidos.

## 7. Reservas, concorrência e idempotência

- Reserva padrão: 15 minutos. O construtor de `CarrinhoService` permite injetar
  outro prazo positivo de até uma hora.
- Quantidade: de 1 a 10 por reserva/tipo. Uma nova adição soma ao item existente,
  sem renovar seu prazo. Este é um limite da reserva, não um limite vitalício de compras.
- Somente eventos PUBLICADOS e com início futuro permitem adicionar/finalizar/pagar.
- O banco é a fonte de verdade; sessão e memória da Servlet não guardam estoque.
- Saldo = capacidade − ingressos emitidos − reservas ATIVAS com prazo futuro.
- Reservas concluídas não entram na soma; seus ingressos emitidos ocupam estoque.
- Cada transação de alteração usa READ COMMITTED, bloqueia usuário, eventos por ID e tipos por ID.
  A consulta do saldo ocorre em comando separado após adquirir os bloqueios.
- O bloqueio do usuário serializa adições e finalizações entre abas/sessões.
  Os bloqueios de evento/tipo coordenam usuários concorrentes.
- Qualquer implementação futura de alteração de capacidade, cancelamento de evento
  ou emissão deverá respeitar a mesma ordem de bloqueios. Não editar o estoque
  diretamente sem coordenar essas operações.
- A transação tem timeout de espera por bloqueio de 5 segundos e de comando de 15 segundos.

`operacao_idempotente` salva o hash normalizado e a resposta de sucesso na mesma
transação da reserva/pedido. Repetir a chave com a mesma entrada devolve a resposta
original; com outra entrada, retorna `CHAVE_REUTILIZADA` (409).
A resposta repetida é histórica: para saber o estado atual após pagamento ou
expiração, consultar novamente o carrinho/pedido.
Não há limpeza automática dessas chaves nesta versão.

`ExpiracaoListener` executa lotes de até 100 usuários a cada 30 segundos.
O saldo ignora reservas vencidas mesmo antes da rotina executar. Operações de
alteração do usuário também atualizam suas expirações; se uma operação falhar, sua transação
inteira é revertida e a rotina poderá efetivar a expiração depois.
Consultar o carrinho apenas filtra reservas vencidas, sem atualizar estados nem
adquirir os bloqueios de compra.
O agendador é encerrado no undeploy. Para desabilitá-lo em um teste de servidor,
usar `-Dapp.expiracao.habilitada=false`.

## 8. Finalização e apresentação acadêmica

Finalizar revalida evento, estoque e total. `totalEsperado` confirma o valor visto
na tela, sem substituir o total calculado no banco. Em `TOTAL_ALTERADO`, consultar
o carrinho e pedir nova confirmação ao usuário antes de tentar novamente.

O pedido guarda preços em `item_pedido`; mudanças futuras no catálogo não alteram
a compra. Todas as reservas do pedido recebem o primeiro prazo de expiração entre
elas. Não há extensão automática de prazo no checkout.

Itens vinculados saem do carrinho editável e permanecem reservados no pedido.
Enquanto o pedido estiver pendente, não é possível adicionar o mesmo tipo novamente;
cancelar o pedido libera os itens para uma nova tentativa.

O pagamento é sempre SIMULADO, independentemente da forma escolhida
(1 PIX, 2 crédito, 3 débito, 4 boleto). Não são solicitados dados bancários.
Na tela de apresentação, mostrar “Pagamento simulado — sem cobrança real”.

Exemplo de fluxo:

```javascript
const carrinho = await compra.consultarCarrinho();
const pedido = await compra.finalizarPedido(carrinho.total, 1);

// Exibir a imagem acompanhada de “QR demonstrativo — sem valor financeiro”.
imagemQr.src = compra.qrCodeUrl(pedido.pedidoId);

// Botão explícito “Simular aprovação”:
const pago = await compra.simularPagamento(pedido.pedidoId, "APROVADO");
// pago.ingressos contém os ingressos emitidos.
```

O QR contém somente `DEMONSTRACAO_SEM_VALOR_FINANCEIRO|PEDIDO=<id>`.
Lê-lo não aprova o pedido; a confirmação é uma chamada separada da simulação.
Apenas o dono autenticado pode consultar o QR ou simular o pagamento.

A aprovação grava ingressos, pagamento aprovado, pedido pago e reservas concluídas
na mesma transação. Repetições não emitem novamente. A recusa cancela o pedido e
libera reservas. O cancelamento explícito cancela pagamentos pendentes. Expiração
também cancela a tentativa pendente. Pagamentos após expiração são recusados.
Cancelamento/estorno de pedidos já pagos não faz parte desta entrega acadêmica.

Estados mantêm os códigos do SQL:

| Registro | Estados |
| --- | --- |
| Pedido | 1 pendente; 2 pago; 3 cancelado; 4 expirado |
| Reserva | 1 ativa; 2 concluída; 3 expirada; 4 cancelada |
| Pagamento | 1 pendente; 2 aprovado; 3 recusado; 4 cancelado; 5 estornado |

## 9. Testes

Testes sem PostgreSQL:

```powershell
mvn test
node --test src/test/js/compra-api.test.mjs
```

Testes de integração ficam desabilitados quando `TEST_DB_URL` não está definida.
Para executá-los, apontar para um PostgreSQL dedicado a testes, com usuário que possa
criar schemas:

```powershell
$env:TEST_DB_URL = 'jdbc:postgresql://localhost:5432/ingressos_teste'
$env:TEST_DB_USER = 'usuario_teste'
$env:TEST_DB_PASSWORD = 'senha_local'
mvn verify
```

Cada classe cria um schema aleatório `teste_compra_<uuid>`, aplica `banco.sql`,
trunca apenas suas tabelas entre testes e remove seu schema ao terminar.
Os testes não carregam o `.env`. Usar exclusivamente um banco de testes.

A suíte cobre disputa pelo último ingresso em conexões simultâneas, repetição
concorrente de chamadas, propriedade das reservas/pedidos, expiração, cancelamento,
preços, falha na emissão com rollback, confirmação duplicada, transporte das Servlets,
CSRF, validação JSON e geração/decodificação do QR. Os testes das Servlets usam
dublês de request/response; não iniciam um Tomcat.

## 10. Continuação pela equipe

- Login/cadastro: implementados com CPF, e-mail único, hash de senha e sessão autenticada.
- Eventos: cadastrar/publicar eventos e tipos; usar `compra-api.js` no botão de compra.
- Telas: renderizar carrinho, erros, contador de expiração, pedido e simulação.
- Calendário: consultar os ingressos emitidos do usuário.
- Infraestrutura futura: migrações incrementais e pool de conexões, se necessários.

## Referências

- [Bloqueios no PostgreSQL](https://www.postgresql.org/docs/current/explicit-locking.html)
- [Isolamento no PostgreSQL](https://www.postgresql.org/docs/current/transaction-iso.html)
- [Tomcat 10.1 e Jakarta](https://tomcat.apache.org/migration-10.1.html)
- [pgJDBC](https://jdbc.postgresql.org/documentation/use/)
- [Gson](https://github.com/google/gson/blob/main/UserGuide.md)
- [ZXing](https://github.com/zxing/zxing)
