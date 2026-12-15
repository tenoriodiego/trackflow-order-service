# TrackFlow - Order Service

Microsserviço responsável pelo gerenciamento de clientes, endereços e pedidos da plataforma TrackFlow, incluindo o acompanhamento do status e o histórico de movimentações.

## Tecnologias

- Java 21
- Spring Boot 4.1.1
- Spring MVC
- Spring Security
- Spring OAuth2 Resource Server
- Spring Boot Actuator
- Spring Data JPA
- Hibernate
- PostgreSQL
- Flyway
- Maven
- JUnit 5
- Mockito
- Docker
- Render
- Neon PostgreSQL

## Responsabilidades

- Cadastro e consulta de clientes.
- Cadastro e consulta de endereços.
- Criação e consulta de pedidos.
- Atualização e cancelamento de pedidos por meio do gerenciamento de status.
- Registro e consulta do histórico de movimentações.
- Identificação do usuário responsável pela criação dos pedidos a partir do JWT.
- Garantia de isolamento dos pedidos por usuário autenticado.

## Arquitetura

O Order Service é responsável pelas operações relacionadas a clientes, endereços e pedidos.

A autenticação e o gerenciamento de usuários são responsabilidades do Auth Service. O Order Service atua como Resource Server e valida os tokens JWT recebidos nas requisições protegidas, sem consultar diretamente o banco de dados do Auth Service.

O identificador do usuário é extraído do claim `userId` do JWT. Dessa forma, o serviço consegue aplicar o controle de acesso aos pedidos sem manter dependência direta com o banco de dados de autenticação.

## Configuração local

1. Clone o repositório.
2. Configure o Java 21.
3. Configure o PostgreSQL.
4. Crie o banco `trackflow_orders`.
5. Copie `.env.example` para `.env`.
6. Configure no `.env` as credenciais do banco e o segredo JWT compatível com o Auth Service.

O Flyway executa automaticamente as migrations localizadas em:

`src/main/resources/db/migration`

### Variáveis de ambiente

As principais configurações utilizadas pela aplicação são:

| Variável | Descrição |
|---|---|
| `DB_URL` | URL JDBC de conexão com PostgreSQL |
| `DB_USERNAME` | Usuário do banco de dados |
| `DB_PASSWORD` | Senha do banco de dados |
| `JWT_SECRET` | Segredo compartilhado para validação dos tokens JWT |
| `PORT` | Porta disponibilizada pelo ambiente de hospedagem |

Não versione arquivos `.env` ou credenciais reais no repositório.

## Executando a aplicação

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Porta padrão local: `8081`.

## Monitoramento

A aplicação utiliza Spring Boot Actuator para disponibilizar o health check:

| Método | Endpoint | Acesso | Descrição |
|---|---|---|---|
| GET | `/actuator/health` | Público | Verifica a saúde da aplicação |

Resposta esperada quando a aplicação está saudável:

```json
{
  "status": "UP"
}
```

Somente o endpoint `health` é exposto pela interface web do Actuator. Os detalhes internos de saúde não são exibidos.

## Testes

Windows:

```powershell
.\mvnw.cmd clean verify
```

Linux/macOS:

```bash
./mvnw clean verify
```

Consulte o [TESTING.md](TESTING.md) para os detalhes dos testes, cenários cobertos e procedimentos de validação em produção.

## Modelo de domínio

O Order Service gerencia as operações logísticas e o acompanhamento das remessas.

### Entidades

- **Customer:** cliente responsável pela remessa.
- **Address:** endereço de origem ou destino.
- **Order:** informações principais do pedido e código de rastreamento.
- **OrderStatusHistory:** registro histórico das alterações de status do pedido.

### Ciclo de vida do pedido

- `CREATED`
- `COLLECTED`
- `IN_TRANSIT`
- `OUT_FOR_DELIVERY`
- `DELIVERED`
- `CANCELLED`

### Persistência

- PostgreSQL para armazenamento relacional.
- Spring Data JPA para operações de persistência.
- Flyway para versionamento do banco de dados.
- UUID como estratégia de chave primária das entidades.
- `created_by` utiliza `BIGINT` para armazenar o identificador numérico do usuário responsável, obtido do claim `userId` do JWT.

### Tabelas do banco de dados

- `customers`
- `addresses`
- `orders`
- `order_status_history`

## Camada de serviços e regras de negócio

A aplicação possui serviços responsáveis pela execução das regras de negócio:

- **CustomerService:** cadastro e consulta de clientes, com verificação de documentos duplicados.
- **AddressService:** cadastro e consulta de endereços reutilizáveis.
- **OrderService:** criação, consulta, paginação e atualização de pedidos.
- **TrackingCodeGenerator:** geração de códigos de rastreamento no formato `TF-XXXXXXXXXXXX`.

### Regras de negócio

- Todo pedido deve possuir um cliente, endereço de origem e endereço de destino existentes.
- Cada pedido recebe um código de rastreamento único.
- Todo pedido começa com o status `CREATED`.
- A criação do pedido registra automaticamente a primeira movimentação no histórico.
- Alterações de status devem respeitar a sequência permitida.
- Cada alteração válida gera um novo registro no histórico.
- Os pedidos podem ser consultados por usuário, com paginação.
- O campo `createdBy` armazena o identificador numérico (`Long`) do usuário responsável, extraído do claim `userId` do JWT.
- O cliente não informa o usuário responsável por meio do cabeçalho `X-User-Id`; essa identificação vem do token autenticado.
- Consultas e alterações de pedidos são limitadas ao usuário autenticado.
- Um pedido pertencente a outro usuário não pode ser consultado ou alterado por meio de seu identificador ou código de rastreamento.

### Fluxo de status

`CREATED → COLLECTED → IN_TRANSIT → OUT_FOR_DELIVERY → DELIVERED`

O pedido também pode ser cancelado enquanto estiver em `CREATED` ou `COLLECTED`.

## API REST

O Order Service disponibiliza endpoints REST para gerenciamento de clientes, endereços e pedidos.

### Clientes

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/customers` | Cadastrar cliente |
| GET | `/api/customers/{id}` | Consultar cliente por ID |

### Endereços

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/addresses` | Cadastrar endereço |
| GET | `/api/addresses/{id}` | Consultar endereço por ID |

### Pedidos

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/orders` | Criar pedido |
| GET | `/api/orders/{id}` | Consultar pedido por ID |
| GET | `/api/orders/tracking/{trackingCode}` | Consultar pedido pelo código de rastreamento |
| GET | `/api/orders` | Listar pedidos do usuário com paginação |
| PATCH | `/api/orders/{id}/status` | Atualizar status do pedido |
| GET | `/api/orders/{id}/history` | Consultar histórico de movimentações |

### Autenticação e autorização

Os endpoints protegidos utilizam autenticação JWT validada pelo Spring Security Resource Server.

Na criação e na listagem de pedidos, o Order Service obtém o identificador do usuário autenticado a partir do claim `userId` do token. Esse valor é armazenado em `createdBy` como `Long`.

Nas operações individuais, o identificador do usuário autenticado também é utilizado como critério de consulta. Isso garante que um usuário não consiga acessar ou modificar pedidos de outro usuário.

O comportamento esperado para um pedido inexistente ou pertencente a outro usuário é HTTP `404 Not Found`, evitando revelar a existência de recursos de terceiros.

O endpoint `/actuator/health` é público para permitir verificações de saúde da aplicação. A documentação Swagger também permanece acessível conforme a configuração de segurança da aplicação.

### Paginação

Os endpoints de listagem aceitam os parâmetros:

- `page`: número da página, iniciando em zero.
- `size`: quantidade de registros por página, entre 1 e 100.

### Validação e tratamento de erros

A API utiliza Jakarta Bean Validation para validar os dados recebidos e `GlobalExceptionHandler` para padronizar as respostas de erro.

Os erros incluem timestamp, código HTTP, descrição, mensagem, caminho da requisição e, quando aplicável, os campos que falharam na validação.

## Deploy e infraestrutura

O serviço está publicado no Render, utilizando PostgreSQL hospedado no Neon.

### Ambiente de produção

- **Hospedagem da aplicação:** Render.
- **Banco de dados:** Neon PostgreSQL.
- **Containerização:** Docker com build multi-stage.
- **Java:** Eclipse Temurin 21.
- **Perfil Spring:** `prod`.
- **Migrações:** Flyway.
- **Validação do schema:** Hibernate com `ddl-auto=validate`.

### Build Docker

O Dockerfile utiliza duas etapas:

1. **Build:** imagem Maven com Eclipse Temurin 21 para compilar e empacotar a aplicação.
2. **Runtime:** imagem Eclipse Temurin 21 JRE para executar o JAR gerado.

Durante o build, o Maven utiliza um espelho do Maven Central hospedado no Google Cloud Storage:

`https://maven-central.storage-download.googleapis.com/maven2/`

Esse espelho foi configurado para contornar uma falha de resolução de dependências do Maven Central observada no ambiente de build do Render.

### Variáveis de produção

O ambiente de produção utiliza variáveis de ambiente para configurar:

- `SPRING_PROFILES_ACTIVE=prod`
- `PORT`
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `JWT_SECRET`

Os valores sensíveis são configurados diretamente no ambiente de hospedagem e não devem ser armazenados no repositório.

### Validação em produção

Após o deploy, foram realizados testes utilizando o ambiente publicado:

- Verificação do health check.
- Validação da autenticação JWT.
- Verificação do acesso aos endpoints protegidos.
- Testes das operações de pedidos.
- Verificação do isolamento de pedidos por usuário.

Os testes realizados em produção foram concluídos com sucesso.

## Progresso do desenvolvimento

- [x] Estrutura inicial do projeto.
- [x] Configuração do Maven e PostgreSQL.
- [x] Configuração do Flyway e migration inicial do domínio.
- [x] Entidades do domínio.
- [x] Enumeração dos status do pedido.
- [x] Repositórios JPA.
- [x] Serviços e regras de negócio.
- [x] Endpoints REST.
- [x] Validação dos DTOs e tratamento padronizado de erros.
- [x] Integração com JWT e Spring Security Resource Server.
- [x] Isolamento de pedidos por usuário autenticado.
- [x] Testes unitários e de persistência.
- [x] Testes de validação da API.
- [x] Testes de segurança e autorização.
- [x] Health check com Spring Boot Actuator.
- [x] Containerização com Docker.
- [x] Deploy no Render.
- [x] Banco de dados PostgreSQL no Neon.
- [x] Validação das operações em produção.
- [ ] Integração com RabbitMQ.

## Próximos passos

- Integração com o Delivery Service.
- Implementação de eventos para atualização de pedidos.
- Integração com RabbitMQ para comunicação assíncrona.
- Integração com o Notification Service.
- Evolução da observabilidade e monitoramento.

