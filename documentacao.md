# Documentação do Sistema de Ingressos

## 1. Escopo desta base

O sistema terá autenticação, catálogo de eventos, calendário do usuário e carrinho.
Esta entrega prepara a estrutura para o trabalho em equipe e cria somente as
classes relacionadas ao carrinho, sem atributos, métodos de negócio ou rotas.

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
| Views | JSP, processadas pelo Tomcat |
| Banco | PostgreSQL, acessado futuramente via JDBC |
| Driver JDBC | pgJDBC 42.7.14, incluído no WAR pelo Maven |
| Codificação | UTF-8 para fontes, requisições e respostas |

Usar imports `jakarta.servlet.*`, compatíveis com o Tomcat escolhido. Não misturar
com exemplos antigos que utilizam `javax.servlet.*`. A dependência Servlet tem
escopo `provided`: participa da compilação, mas não é incluída no WAR porque o
Tomcat já a fornece. O driver PostgreSQL tem escopo `runtime`.

O Tomcat não está embutido na aplicação. Não há servidor Spring Boot, conexão com
o banco ou carregamento automático de configurações nesta etapa.

## 3. Estrutura de pastas

```text
sistemaIngressos/
├── pom.xml
├── README.md
├── documentacao.md
├── .gitignore
├── banco.sql                         # Esboço existente, preservado
├── database/
│   ├── migrations/                    # Alterações versionadas do esquema
│   └── seeds/                         # Dados de desenvolvimento
└── src/
    ├── main/
    │   ├── java/br/com/ingressos/
    │   │   ├── config/                # Configuração futura do banco
    │   │   ├── controller/
    │   │   │   └── CarrinhoServlet.java
    │   │   ├── dao/                   # Acesso futuro ao PostgreSQL
    │   │   ├── filter/                # Filtros futuros de autenticação
    │   │   ├── model/
    │   │   │   ├── Carrinho.java
    │   │   │   └── ItemCarrinho.java
    │   │   └── service/
    │   │       └── CarrinhoService.java
    │   ├── resources/
    │   │   └── application.properties.example
    │   └── webapp/
    │       ├── assets/
    │       │   ├── css/
    │       │   ├── js/
    │       │   └── images/
    │       └── WEB-INF/
    │           ├── web.xml
    │           └── views/
    │               ├── carrinho.jsp
    │               ├── login.jsp
    │               └── components/
    │                   ├── header.jsp
    │                   └── footer.jsp
    └── test/
        ├── java/br/com/ingressos/service/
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
| `config` | Leitura futura da configuração e criação/obtenção de conexões. |
| `filter` | Interceptar requisições, por exemplo para exigir autenticação. |
| `resources` | Recursos de classpath e modelos de configuração. |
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
disponibilizado pela IDE. Ainda não há testes automatizados nem biblioteca de
testes; adicioná-los quando houver comportamento a validar.

### Configuração futura do PostgreSQL

O driver está declarado, mas nenhuma conexão é aberta. O arquivo
`application.properties.example` é apenas um modelo, sem leitura automática.

Ao implementar `DatabaseConfig`, combinar com a equipe o uso de `DB_URL`,
`DB_USER` e `DB_PASSWORD` como variáveis de ambiente do processo do Tomcat.
Exemplo de URL: `jdbc:postgresql://localhost:5432/sistema_ingressos`.
Se optarem por arquivo local, implementar a leitura de `application.properties`
e copiar o modelo para esse nome; o arquivo real está ignorado pelo Git.
Não versionar senhas. O banco e as tabelas devem ser criados separadamente.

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
Usar EL e, quando necessário, adicionar Jakarta Tags/JSTL compatível com o Tomcat
para renderização. Não há dependência de JSTL configurada nesta base.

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

Os nomes abaixo são sugestões; esses arquivos ainda
não foram criados.

| Funcionalidade | Classes sugeridas | View/integração futura |
| --- | --- | --- |
| Autenticação | `Usuario`, `UsuarioDAO`, `AutenticacaoService`, `LoginServlet`, `LogoutServlet`, `AutenticacaoFilter` | Completar `login.jsp`; definir atributo de sessão do usuário e proteger rotas. |
| Catálogo | `Evento`, `TipoIngresso`, DAOs e serviços correspondentes, `EventoServlet` | Criar `eventos.jsp` e `evento-detalhes.jsp`; disponibilizar consulta de preço/estoque para o carrinho. |
| Calendário | `CalendarioServlet` e serviço de consulta dos eventos do usuário | Criar `calendario.jsp`; definir se mostra compras, favoritos ou outra relação. |
| Pedidos/compra | Modelos, DAOs e serviços de pedido, pagamento e ingresso | Integrar ao carrinho e à autenticação após definir o fluxo de compra. |
| Infraestrutura | `DatabaseConfig` e conexões JDBC | Definir configuração, migrações e tratamento de falhas de acesso ao banco. |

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

## 8. Referências técnicas

- [Tomcat 10.1: compatibilidade com Java e Jakarta](https://tomcat.apache.org/migration-10.1.html)
- [Driver JDBC do PostgreSQL](https://jdbc.postgresql.org/download/)
- [Maven WAR Plugin](https://maven.apache.org/plugins/maven-war-plugin/)
- [Maven Compiler Plugin](https://maven.apache.org/plugins/maven-compiler-plugin/)
