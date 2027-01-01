# Deployment do Readers

Cada réplica é um projeto Docker Compose com a aplicação e o seu próprio MySQL. O Traefik envia as leituras para o Query e as escritas para o Command. O Traefik e o RabbitMQ são comuns a todos os serviços do ambiente e estão em `devops/infrastructure`; o `deploy.sh` arranca-os se for preciso.

| Ficheiro | Função |
|---|---|
| `command-replica.yml`, `query-replica.yml` | Uma réplica: aplicação e MySQL |
| `deploy.sh` | Lança uma imagem réplica a réplica, repõe a anterior se falhar (ou retira a réplica, se for nova) e ajusta o número de réplicas |
| `smoke-test.sh` | Confirma, através do Traefik, que o serviço responde e exige token |
| `env/*.env` | Número de réplicas de cada ambiente |
| `command.jenkinsfile`, `query.jenkinsfile` | Pipelines, uma por serviço |

| Ambiente | API | Gestão do RabbitMQ (só na própria máquina) |
|---|---|---|
| dev | 8171 | 15681 |
| staging | 8172 | 15682 |
| prod | 8173 | 15683 |

## Correr localmente

```bash
(cd lms-reader-command && mvn package -DskipTests && docker build -t lms-reader-command:local .)
(cd lms-reader-query && mvn package -DskipTests && docker build -t lms-reader-query:local .)

export DB_PASSWORD=... RABBITMQ_USER=... RABBITMQ_PASSWORD=...
bash devops/readers/deploy.sh command dev
bash devops/readers/deploy.sh query dev
```

O Command vai primeiro: uma base de dados nova do Query só fica pronta depois de receber os dados de um Command.

Para mudar o número de réplicas: `bash devops/readers/deploy.sh query dev <imagem> 3`. Ao retirar uma réplica do Command, o script espera que ela envie os eventos pendentes. Os volumes ficam guardados.

## Jenkins

- Um job por pipeline, com o *Script Path* `devops/readers/command.jenkinsfile` ou `devops/readers/query.jenkinsfile`.
- Ferramentas: `Maven3.9.11` e `JDK21`. A máquina precisa do Docker com o plugin Compose instalado para todo o sistema: a pipeline usa uma configuração própria do Docker e não vê os plugins instalados em `~/.docker`.
- Só a branch `main` faz deployment. A produção espera por uma aprovação.

| Credencial | Tipo | Conteúdo |
|---|---|---|
| `ghcr` | Username with password | Utilizador e token do GitHub com `write:packages` |
| `lms-readers-db` | Secret text | Password do MySQL |
| `lms-rabbitmq` | Username with password | Utilizador e password do RabbitMQ |

As passwords do MySQL e do RabbitMQ são definidas quando os volumes são criados. Mudar depois a credencial no Jenkins não altera as que já existem.
