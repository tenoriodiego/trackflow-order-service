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
| `OrderServiceTest` | Criação de pedido, cliente inexistente, colisão de código e transições de status |

### Executar os testes unitários da Etapa 3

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

Os testes utilizam o PostgreSQL configurado para a aplicação e o contexto transacional de testes do Spring. As alterações realizadas em cada teste são revertidas ao final da transação.

## Testes da API e validações

A etapa de API REST inclui testes dos DTOs utilizando Jakarta Bean Validation.

| Classe | Cenários |
|---|---|
| `ApiValidationTest` | Rejeição de cliente com nome vazio e e-mail inválido |
| `ApiValidationTest` | Rejeição de pedido sem os identificadores obrigatórios |

### Executar os testes de validação

Windows:

```powershell
.\mvnw.cmd -Dtest=ApiValidationTest test
```

Linux/macOS:

```bash
./mvnw -Dtest=ApiValidationTest test
```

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
- [ ] Executar `./mvnw clean verify` (ou `.\mvnw.cmd clean verify` no Windows).
- [ ] Confirmar que todas as migrations do Flyway foram aplicadas sem erro.
- [ ] Confirmar que os testes unitários, de persistência e de validação passaram.
- [ ] Iniciar a aplicação e verificar `GET /actuator/health`.
- [ ] Confirmar que o health check responde sem JWT.
- [ ] Confirmar que os endpoints protegidos continuam exigindo JWT.
