# Sistema de Ingressos

Projeto Java Web com Maven, Tomcat 10.1 e PostgreSQL.

O backend implementa carrinho com reservas temporárias no PostgreSQL, controle
de concorrência, idempotência, pedidos, pagamento simulado e emissão de ingressos.
Inclui QR code demonstrativo, sem cobrança real, para a apresentação acadêmica.

Para integrar a tela de eventos, importar `assets/js/compra-api.js` e chamar
`compra.adicionarAoCarrinho(tipoIngressoId, quantidade)`. Disponibilidade e reserva
são verificadas em uma única transação. O login deve integrar
`SessaoHttp.iniciarAutenticada(request, usuarioId)` após validar as credenciais.
As telas de login, eventos e carrinho continuam a cargo dos respectivos integrantes.

A fábrica JDBC `DatabaseConfig` já está disponível. Copie `.envexample` para `.env`
(se necessário) e preencha `DB_URL`, `DB_USER` e `DB_PASSWORD`. O `.env` local está
ignorado pelo Git. No Tomcat, configure `APP_ENV_FILE` com o caminho absoluto do
arquivo ou a opção JVM `-Dapp.env.file=...`.

Execute `banco.sql` em um banco vazio e gere o WAR com `mvn package`.
Para testes Java, use `mvn test`; para o módulo JavaScript,
`node --test src/test/js/compra-api.test.mjs`. Os testes com PostgreSQL exigem
`TEST_DB_URL`, `TEST_DB_USER` e `TEST_DB_PASSWORD` de um banco exclusivo para testes.

Consulte [documentacao.md](documentacao.md) para configurar o ambiente, integrar
login e telas, usar as rotas HTTP e executar a suíte de integração.
