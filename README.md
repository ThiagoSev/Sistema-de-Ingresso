# Sistema de Ingressos

Projeto Java Web com Maven, Tomcat 10.1 e PostgreSQL.

A estrutura inicial contém somente os esqueletos das classes do carrinho e os
arquivos reservados para as views de carrinho, login e componentes compartilhados.
As funcionalidades ainda não estão implementadas.

A fábrica JDBC `DatabaseConfig` já está disponível. Copie `.envexample` para `.env`
(se necessário) e preencha `DB_URL`, `DB_USER` e `DB_PASSWORD`. O `.env` local está
ignorado pelo Git. No Tomcat, configure `APP_ENV_FILE` com o caminho absoluto do
arquivo ou a opção JVM `-Dapp.env.file=...`.

Consulte [documentacao.md](documentacao.md) para entender a arquitetura, configurar
o ambiente, gerar o WAR e continuar o desenvolvimento em equipe.
