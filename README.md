# fiap-mecanica-execucao

Microsserviço de execução e produção da oficina mecânica: fila, diagnóstico, reparo, insumos e estoque. Participa da saga da
ordem de serviço (OS): recebe comandos do Atendimento pelo RabbitMQ e responde com eventos.

## Tecnologias

Java 21, Spring Boot 4, MongoDB 8, RabbitMQ 4, OpenTelemetry, JUnit 5, Testcontainers, ArchUnit, JaCoCo, Docker e GitHub Actions.

## Arquitetura

Clean Architecture/Hexagonal em `com.fiap.mecanica.execucao`, com as regras de dependência verificadas por ArchUnit:

- `domain`: execução, itens, estoque e eventos, sem framework;
- `application`: casos de uso e portas de entrada e saída;
- `adapter`: controllers, consumidor do RabbitMQ, persistência MongoDB, outbox e cliente REST do Cadastro;
- `infrastructure`: configuração do Spring.

```mermaid
flowchart LR
  M[Mecânico] -->|REST| E[Execução]
  A[Atendimento] -->|GET /estoque/id| E
  A -->|mecanica.comandos| Q[[execucao.comandos]] --> E
  E -->|outbox → mecanica.eventos| A
  E -->|GET /servicos/id| C[Cadastro]
  E --> B[(MongoDB)]
```

O serviço tem banco próprio (`mecanica_execucao`), e nenhum outro microsserviço o acessa.

| Coleção | Conteúdo | Chave única e índices |
|---|---|---|
| `execucoes` | uma por OS | `_id` = `osId`; índice `fila` (`situacao`, `abertaEm`) |
| `estoques` | um por insumo | `_id` = `insumoId` |
| `mensagens_processadas` | comandos já tratados | `_id` = `id` da mensagem |
| `outbox` | eventos a publicar e publicados | `_id` = `id` da mensagem; índice `pendentes` (`publicadaEm`, `criadaEm`) |
| `outbox_trava` | réplica que está publicando | `_id` fixo |

O estado, a reserva, a mensagem processada e o evento são gravados na mesma transação, e por isso o MongoDB precisa ser um
replica set. Conflito transitório de escrita repete a transação até 10 vezes.

## APIs

| Rota | Acesso |
|---|---|
| `GET /execucoes?situacao=` | `MECANICO`; sem o filtro, traz as execuções em andamento |
| `GET /execucoes/{osId}` | `MECANICO` e `ATENDENTE` |
| `PATCH /execucoes/{osId}/diagnostico/iniciar` | `MECANICO` |
| `POST /execucoes/{osId}/diagnostico` | `MECANICO`; corpo `{servicos[{servico,quantidade}], insumos[{insumo,quantidade}], observacoes}` |
| `PATCH /execucoes/{osId}/reparo/iniciar` | `MECANICO` |
| `POST /execucoes/{osId}/reparo/concluir` | `MECANICO` |
| `POST /execucoes/{osId}/reparo/falhar` | `MECANICO`; corpo `{motivo}` |
| `GET /estoque` e `GET /estoque/{idInsumo}` | público |
| `POST /estoque`, `PUT /estoque/{idInsumo}`, `PATCH /estoque/insumo/{idInsumo}`, `DELETE /estoque/{idInsumo}`, `PUT /estoque/{idInsumo}/reativar` | `ADMIN`, `ATENDENTE` e `MECANICO` |

`ADMIN` também acessa tudo o que `MECANICO` e `ATENDENTE` acessam. O Swagger fica em `http://localhost:8083/swagger-ui.html`.

## Mensagens

| Comando recebido | Efeito | Evento publicado |
|---|---|---|
| `execucao.abrir` | coloca a OS na fila | nenhum; repetido após o diagnóstico, `execucao.diagnostico-concluido` |
| `execucao.reservar-insumos` | baixa todos os insumos ou nenhum | `execucao.insumos-reservados` ou `execucao.insumos-insuficientes` |
| `execucao.liberar-reparo` | libera a OS com insumos reservados | nenhum; repetido após o reparo, `execucao.reparo-concluido` ou `execucao.reparo-falhou` |
| `execucao.cancelar` | encerra e devolve a reserva, exceto após falha no reparo | `execucao.cancelada` |

As ações do mecânico publicam `execucao.diagnostico-iniciado`, `execucao.diagnostico-concluido`, `execucao.reparo-concluido` e
`execucao.reparo-falhou`.

- Mensagem com `id` já processado é descartada. Comando novo sobre etapa concluída publica de novo o mesmo resultado.
- Comando fora de ordem é registrado em log e descartado.
- Uma falha é tentada 5 vezes antes de ir para `execucao.comandos.dlq`. Mensagem inválida ou de versão desconhecida vai direto.
- O evento só é marcado como publicado depois da confirmação do broker e se houver fila de destino.

## Execução local

```bash
docker compose up -d --build
curl http://localhost:8083/actuator/health/readiness
```

O diagnóstico com serviços consulta o Cadastro, que o Compose procura em `http://host.docker.internal:8081`. O painel do RabbitMQ
fica em `http://localhost:15673` (`mecanica`/`mecanica`) e permite publicar comandos em `mecanica.comandos`. A porta AMQP não é
publicada no host: para rodar pela IDE, use um RabbitMQ próprio em `localhost:5672`.

| Variável | Descrição | Padrão local |
|---|---|---|
| `MONGODB_URI` | Conexão com o MongoDB, com `replicaSet=rs0` | `localhost:27018/mecanica_execucao` |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | Conexão com o RabbitMQ | `localhost`, `5672`, `mecanica`, `mecanica` |
| `CADASTRO_SERVICE_URL` | Endereço do Cadastro | `http://localhost:8081` |
| `JWT_SECRET` | Segredo HS256, com no mínimo 32 bytes, igual em todos os serviços | valor de desenvolvimento |
| `JWT_ISSUER`, `JWT_EXPIRATION_SECONDS` | Emissor e validade do token interno | `http://localhost:8086`, `3600` |
| `OUTBOX_INTERVALO` | Intervalo de publicação dos eventos | `1s` |
| `OBSERVABILITY_EXPORT_ENABLED`, `OTLP_ENDPOINT`, `NEW_RELIC_LICENSE_KEY`, `DEPLOYMENT_ENVIRONMENT` | Exportação de métricas e traces | desligada |

## Kubernetes e deploy

Os manifests ficam em [`k8s/`](k8s), com overlays `local`, `homologacao` e `producao`. A plataforma compartilhada (Kong, RabbitMQ,
bancos e secrets) está em [`fiap-mecanica-k8s-infra`](https://github.com/FIAP-Mechanics/fiap-mecanica-k8s-infra), que também
sobe a stack completa em um cluster local com `scripts/kind-local.sh`.

- `ci.yml`: em todo PR, build, testes, cobertura mínima, análise no SonarQube Cloud (se `SONAR_TOKEN` existir) e build da imagem.
- `deploy.yml`: push em `homologacao` ou `main` testa, publica a imagem no GHCR e faz o deploy no EKS do ambiente correspondente.

## Testes

```bash
./mvnw verify
```

Os testes de integração sobem MongoDB e RabbitMQ com Testcontainers e exigem Docker. O build falha com menos de 80% de cobertura
de linhas ou de branches. Cobertura medida em 24/12/2026: 98,6% de linhas e 93,3% de branches. O relatório fica em
`target/site/jacoco/index.html`.
