# Testing - TrackFlow Order Service

Este documento descreve como executar os testes do TrackFlow Order Service, quais cenários estão cobertos e como validar o funcionamento da aplicação após o deploy.

## Executando a suíte completa

Windows:

```powershell
.\mvnw.cmd clean verify
```

Linux/macOS:

```bash
./mvnw clean verify
```

A suíte contempla testes unitários, testes de persistência, validações da API e testes de segurança.

## Requisitos para os testes

- Java 21.
- PostgreSQL em execução.
- Banco `trackflow_orders` criado.
- Variáveis de ambiente configuradas conforme o `.env.example`.
- Segredo JWT configurado quando necessário para os testes de segurança.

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

## Testes de segurança e autorização

Os testes de segurança validam a autenticação JWT e o controle de acesso aos pedidos.

### `OrderControllerTest`

Os cenários cobertos incluem:

- Acesso aos endpoints protegidos sem autenticação.
- Acesso com usuário autenticado.
- Extração do identificador do usuário a partir do claim `userId` do JWT.
- Rejeição de identificadores de usuário inválidos.
- Isolamento dos pedidos por usuário autenticado.
- Impedimento de consulta de pedidos pertencentes a outros usuários.
- Impedimento de atualização de status de pedidos de outros usuários.
- Impedimento de consulta do histórico de pedidos de outros usuários.
- Retorno HTTP `404 Not Found` para pedidos inexistentes ou que não pertencem ao usuário autenticado.
- Tratamento de acesso negado.

### `OrderServiceTest`

Também são validadas as regras de negócio e as operações de consulta e alteração de pedidos considerando o identificador do usuário responsável.

### Regras de autorização

O identificador do usuário é obtido do claim `userId` do JWT e utilizado como critério de consulta nas operações individuais.

O comportamento esperado é:

| Situação | Resposta esperada |
|---|---|
| Requisição sem JWT em endpoint protegido | HTTP 401 |
| Token inválido ou expirado | HTTP 401 |
| Usuário autenticado sem permissão | HTTP 403 |
| Pedido inexistente | HTTP 404 |
| Pedido pertencente a outro usuário | HTTP 404 |
| Pedido pertencente ao usuário autenticado | Operação permitida, conforme as regras de negócio |

O retorno `404` para pedidos de terceiros evita revelar a existência de recursos pertencentes a outros usuários.

## Migrations e validação do schema

As migrations do Flyway ficam em:

`src/main/resources/db/migration`

O Flyway executa as migrations automaticamente durante a inicialização da aplicação.

O Hibernate utiliza:

```properties
spring.jpa.hibernate.ddl-auto=validate
```

Essa configuração verifica se os mapeamentos das entidades correspondem ao schema do banco de dados, sem permitir que o Hibernate altere automaticamente a estrutura das tabelas.

## Health check — Actuator

A aplicação disponibiliza o endpoint público:

```http
GET /actuator/health
```

Ambiente local:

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

## Deploy e ambiente de produção

O serviço está hospedado no Render e utiliza PostgreSQL no Neon.

### Configurações de produção

O ambiente utiliza o perfil:

```text
SPRING_PROFILES_ACTIVE=prod
```

As principais variáveis configuradas no Render são:

| Variável | Finalidade |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Ativa as configurações de produção |
| `PORT` | Porta disponibilizada pelo Render |
| `DB_URL` | URL JDBC do PostgreSQL no Neon |
| `DB_USERNAME` | Usuário do banco |
| `DB_PASSWORD` | Senha do banco |
| `JWT_SECRET` | Segredo para validação dos tokens JWT |

Os valores reais dessas variáveis não devem ser registrados neste documento ou versionados no Git.

### Build Docker

O build de produção utiliza um Dockerfile multi-stage:

- Etapa de build com Maven e Java 21.
- Etapa de execução com Java 21 JRE.
- Empacotamento da aplicação em JAR.

Para resolver uma falha de acesso ao Maven Central no ambiente de build do Render, foi configurado um espelho do repositório:

```text
https://maven-central.storage-download.googleapis.com/maven2/
```

O espelho é configurado no `settings.xml` utilizado durante o build Docker. Essa configuração não altera as dependências declaradas no `pom.xml`.

## Checklist de validação em produção

Após um novo deploy, executar as seguintes verificações:

- [ ] Confirmar que o deploy foi concluído no Render.
- [ ] Confirmar que a aplicação iniciou sem erros.
- [ ] Consultar `GET /actuator/health`.
- [ ] Confirmar que o health check responde sem JWT.
- [ ] Obter um token válido no Auth Service.
- [ ] Confirmar que endpoints protegidos rejeitam requisições sem token.
- [ ] Confirmar que endpoints protegidos aceitam um JWT válido.
- [ ] Testar cadastro e consulta de clientes.
- [ ] Testar cadastro e consulta de endereços.
- [ ] Testar criação e consulta de pedidos.
- [ ] Testar consulta por código de rastreamento.
- [ ] Testar atualização de status e consulta do histórico.
- [ ] Confirmar que um usuário não consegue consultar pedidos de outro usuário.
- [ ] Confirmar que um usuário não consegue atualizar pedidos de outro usuário.

**Status da última validação:** testes das operações em produção realizados com sucesso.

## Checklist antes do commit

- [ ] Conferir os arquivos e imports alterados.
- [ ] Executar `.\mvnw.cmd compile` no Windows.
- [ ] Executar `.\mvnw.cmd -Dtest=ApiValidationTest test`.
- [ ] Executar `.\mvnw.cmd clean verify`.
- [ ] Confirmar que todas as migrations do Flyway foram aplicadas sem erro.
- [ ] Confirmar que os testes unitários, de persistência e de validação passaram.
- [ ] Confirmar que os testes de segurança e autorização passaram.
- [ ] Conferir as alterações no README.md e no TESTING.md.
- [ ] Verificar se nenhum segredo ou arquivo `.env` foi adicionado ao Git.

