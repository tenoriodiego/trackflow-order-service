# Testing - TrackFlow Order Service

Este documento descreve como executar os testes do TrackFlow Order Service e quais cenários estão cobertos.

## Executando a suíte completa

Windows:

```powershell
.\mvnw.cmd clean verify
```

Linux/macOS:

```bash
./mvnw clean verify
```

## Requisitos para os testes

- Java 21.
- PostgreSQL em execução.
- Banco `trackflow_orders` criado.
- Variáveis de ambiente configuradas conforme o `.env.example`.

## Testes unitários — camada de serviços

Os testes da camada de serviços utilizam JUnit 5 e Mockito.

| Classe | Cenários testados |
|---|---|
| `CustomerServiceTest` | Cadastro de cliente e rejeição de documento duplicado |
| `AddressServiceTest` | Cadastro de endereço |
| `TrackingCodeGeneratorTest` | Formato e geração dos códigos de rastreamento |
| `OrderServiceTest` | Criação de pedido, cliente inexistente, colisão de código, consultas por proprietário, isolamento entre usuários, transições de status e histórico |

### Executar os testes unitários

Windows:

```powershell
.\mvnw.cmd -Dtest=CustomerServiceTest,AddressServiceTest,TrackingCodeGeneratorTest,OrderServiceTest test
```

Linux/macOS:

```bash
./mvnw -Dtest=CustomerServiceTest,AddressServiceTest,TrackingCodeGeneratorTest,OrderServiceTest test
```

## Testes de persistência

### `OrderPersistenceTest`

Os testes de persistência validam:

- Cadastro de cliente e consulta por documento.
- Persistência de pedido associado a um cliente.
- Relacionamentos com os endereços de origem e destino.
- Status inicial do pedido.
- Criação automática do histórico inicial de status.
- Paginação de pedidos pelo identificador do usuário (`createdBy`).
- Consulta de pedido pelo ID e proprietário.
- Consulta de pedido pelo código de rastreamento e proprietário.
- Restrição de acesso quando o pedido pertence a outro usuário.

Os testes utilizam o PostgreSQL configurado para a aplicação e o contexto transacional de testes do Spring. As alterações realizadas em cada teste são revertidas ao final da transação.

## Testes da API e segurança

### `ApiValidationTest`

A etapa de API REST inclui testes dos DTOs utilizando Jakarta Bean Validation.

| Classe | Cenários |
|---|---|
| `ApiValidationTest` | Rejeição de cliente com nome vazio e e-mail inválido |
| `ApiValidationTest` | Rejeição de pedido sem os identificadores obrigatórios |

### `OrderControllerTest`

Os testes do controller utilizam Spring MVC Test e Spring Security para validar o comportamento HTTP e as regras de autenticação e autorização.

Cenários cobertos:

- Requisição sem autenticação recebe `401 Unauthorized`.
- Usuário autenticado consegue acessar o próprio pedido.
- Usuário autenticado não consegue acessar pedido pertencente a outro usuário.
- A tentativa de acessar pedido de outro usuário retorna `404 Not Found`.
- Token com claim `userId` ausente ou inválido é rejeitado com `403 Forbidden`.
- Validação da integração entre o controller, o Spring Security e a identificação do usuário autenticado.

### Executar os testes de validação

Windows:

```powershell
.\mvnw.cmd -Dtest=ApiValidationTest test
```

Linux/macOS:

```bash
./mvnw -Dtest=ApiValidationTest test
```

### Executar os testes do controller

Windows:

```powershell
.\mvnw.cmd -Dtest=OrderControllerTest test
```

Linux/macOS:

```bash
./mvnw -Dtest=OrderControllerTest test
```

## Autenticação e autorização

O Order Service utiliza Spring Security OAuth2 Resource Server para validar tokens JWT emitidos pelo Auth Service.

O token deve conter o claim `userId` com um identificador numérico válido e positivo.

O identificador é extraído do JWT autenticado e utilizado para:

- Associar o pedido ao usuário durante a criação.
- Restringir a listagem aos pedidos do usuário autenticado.
- Restringir consultas por ID e código de rastreamento.
- Restringir alterações de status.
- Restringir a consulta do histórico de movimentações.

O usuário não pode definir ou alterar o proprietário do pedido por meio de parâmetros da requisição ou do cabeçalho `X-User-Id`.

### Comportamentos HTTP esperados

| Código HTTP | Comportamento |
|---|---|
| `401 Unauthorized` | Requisição sem autenticação válida |
| `403 Forbidden` | Usuário autenticado com claim `userId` inválido |
| `404 Not Found` | Pedido inexistente ou não pertencente ao usuário autenticado |

## Migrations e validação do schema

As migrations do Flyway ficam em:

`src/main/resources/db/migration`

O Flyway executa as migrations automaticamente durante a inicialização da aplicação.

O Hibernate utiliza `ddl-auto=validate` para verificar se os mapeamentos das entidades correspondem ao schema do banco de dados.

## Health check — Actuator

A aplicação disponibiliza o endpoint público:

```http
GET /actuator/health
```

Com a aplicação em execução, acesse:

```text
http://localhost:8081/actuator/health
```

Quando a aplicação estiver saudável, a resposta esperada é:

```json
{
  "status": "UP"
}
```

O endpoint pode ser consultado sem token JWT. A configuração expõe somente o endpoint `health` pela interface web do Actuator e oculta os detalhes internos de saúde.

## Checklist de validação antes do commit

- [ ] Conferir os arquivos e imports alterados.
- [ ] Executar `.\mvnw.cmd compile`.
- [ ] Executar `.\mvnw.cmd -Dtest=ApiValidationTest test`.
- [ ] Executar `.\mvnw.cmd -Dtest=OrderControllerTest test`.
- [ ] Executar `.\mvnw.cmd clean verify`.
- [ ] Confirmar que todas as migrations do Flyway foram aplicadas sem erro.
- [ ] Confirmar que os testes unitários, de persistência, integração, validação e segurança passaram.
- [ ] Iniciar a aplicação e verificar `GET /actuator/health`.
- [ ] Confirmar que o health check responde sem JWT.
- [ ] Confirmar que os endpoints protegidos continuam exigindo JWT.
- [ ] Confirmar que um usuário não consegue consultar ou alterar pedidos de outro usuário.
