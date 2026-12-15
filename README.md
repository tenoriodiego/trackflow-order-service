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

## Responsabilidades

- Cadastro e consulta de clientes.
- Cadastro e consulta de endereços.
- Criação e consulta de pedidos.
- Atualização e cancelamento de pedidos por meio do gerenciamento de status.
- Registro e consulta do histórico de movimentações.
- Identificação do usuário responsável pela criação dos pedidos a partir do JWT.
- Controle de acesso aos pedidos, garantindo que cada usuário acesse somente os próprios registros.

## Arquitetura

O Order Service é responsável pelas operações relacionadas a clientes, endereços e pedidos.

A autenticação e o gerenciamento de usuários são responsabilidades do Auth Service. O Order Service atua como Resource Server e valida os tokens JWT recebidos nas requisições protegidas, sem consultar diretamente o banco de dados do Auth Service.

A validação dos tokens é realizada localmente pelo Spring Security, utilizando o algoritmo HS256 e o segredo compartilhado entre os serviços.

## Configuração local

1. Clone o repositório.
2. Configure o Java 21.
3. Configure o PostgreSQL.
4. Crie o banco `trackflow_orders`.
5. Copie `.env.example` para `.env`.
6. Configure no `.env` as credenciais do banco e o segredo JWT compatível com o Auth Service.

O Flyway executa automaticamente as migrations localizadas em `src/main/resources/db/migration`.

## Executando a aplicação

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Porta padrão: `8081`.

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

Consulte o [TESTING.md](TESTING.md) para os detalhes dos testes e dos requisitos de execução.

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
- Consultas e operações individuais sobre pedidos são restritas ao usuário responsável pela criação.
- A identificação do proprietário é aplicada também às consultas por ID, código de rastreamento e histórico, além das atualizações de status.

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

Na criação de pedidos, o Order Service obtém o identificador do usuário autenticado a partir do claim `userId` do token. Esse valor é armazenado em `createdBy` como `Long`.

Nas consultas e operações individuais sobre pedidos, o identificador do usuário autenticado também é utilizado para validar a propriedade do registro.

O acesso a pedidos pertencentes a outros usuários não é permitido. Quando o pedido não existe ou não pertence ao usuário autenticado, a API retorna `404 Not Found`, evitando expor informações sobre registros de terceiros.

O endpoint `/actuator/health` é público para permitir verificações de saúde da aplicação. A documentação Swagger também permanece acessível conforme a configuração de segurança da aplicação.

### Respostas de autenticação e autorização

| Código HTTP | Situação |
|---|---|
| `401 Unauthorized` | Requisição sem token válido ou sem autenticação |
| `403 Forbidden` | Token autenticado com claim `userId` ausente ou inválido |
| `404 Not Found` | Pedido inexistente ou pertencente a outro usuário |

### Paginação

Os endpoints de listagem aceitam os parâmetros:

- `page`: número da página, iniciando em zero.
- `size`: quantidade de registros por página, entre 1 e 100.

### Validação e tratamento de erros

A API utiliza Jakarta Bean Validation para validar os dados recebidos e `GlobalExceptionHandler` para padronizar as respostas de erro.

Os erros incluem timestamp, código HTTP, descrição, mensagem, caminho da requisição e, quando aplicável, os campos que falharam na validação.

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
- [x] Isolamento dos pedidos por usuário autenticado.
- [x] Testes unitários e de persistência.
- [x] Testes de validação da API.
- [x] Testes de segurança dos endpoints.
- [x] Health check com Spring Boot Actuator.
- [x] Deploy.
- [ ] Integração com RabbitMQ.
