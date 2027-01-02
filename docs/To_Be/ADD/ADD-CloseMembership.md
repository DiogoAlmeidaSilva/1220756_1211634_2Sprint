## Close Membership

### Requisitos e ASRs

#### Requirements and Classification

##### Non-functional requirements (ASRs)

- **Disponibilidade — tolerância a falhas (ASR-AVAIL)**
  O fecho de uma inscrição envolve três serviços: o leitor (Readers), os empréstimos (Lending) e a conta de acesso (Users). A indisponibilidade do Lending, do Users ou do *message broker* não pode impedir o bibliotecário de pedir o fecho, nem fazer com que o pedido se perca. O processo continua quando o serviço recuperar.

- **Consistência entre serviços e réplicas**
  A conta só pode ser desativada depois de se verificar que o leitor não tem empréstimos ativos, mesmo que um empréstimo esteja a ser registado noutra réplica. O processo não pode terminar a meio: ou o leitor fica ativo com a conta ativa, ou fica fechado com a conta desativada.

- **Compatibilidade (ASR-COMPAT)**
  O Readers, o Lending e o Users são desenvolvidos e instalados em separado. Uma alteração incompatível nas mensagens que os ligam deve ser detetada pelos testes, antes da instalação. Os clientes existentes da API não são afetados.

- **Desempenho e elasticidade (ASR-PERF, ASR-ELAST)**
  O pedido não espera pelos outros serviços, e o trabalho pendente fica em filas. Assim, cada serviço pode ser escalado de forma independente.

- **Testabilidade**
  O processo completo, incluindo recusas, repetições e várias réplicas, deve poder ser testado automaticamente, sem instalar o *broker* nem as bases de dados.

##### Functional requirements

- **US2: Fechar a inscrição de um leitor e desativar a sua conta**
  Como bibliotecário, quero fechar a inscrição de um leitor e desativar a respetiva conta de utilizador, através de um único pedido. O processo deve verificar que o leitor não tem empréstimos ativos, fechar a inscrição e desativar a conta, preservando o histórico de empréstimos.

  Critérios de aceitação:
  - Um leitor com empréstimos ativos mantém a inscrição e a conta, e o motivo da recusa pode ser consultado.
  - Um leitor sem empréstimos ativos fica com a inscrição fechada e a conta desativada.
  - Desde o início do processo, o leitor não pode fazer novos empréstimos nem alterar os seus dados. Se o fecho for recusado, volta a poder.
  - O leitor e os seus empréstimos anteriores não são apagados.
  - Um pedido repetido não causa um segundo efeito.

##### Design constraints

| ID | Constraint | Source |
|---|---|---|
| RD-1 | A operação é feita com um único pedido, e só por bibliotecários. | Enunciado do projeto |
| RD-2 | O histórico de empréstimos é preservado. | Enunciado do projeto |
| RD-3 | Arquitetura de microserviços com CQRS: Readers, Lending e Users têm serviços de *command* e de *query* separados. | Sistema atual |
| RD-4 | Cada réplica tem a sua base de dados. Não há acesso à base de dados de outro serviço. | Sistema atual |
| RD-5 | A comunicação entre serviços e entre réplicas é assíncrona, por RabbitMQ. | Sistema atual |
| RD-6 | *Stack* existente: Java 21, Spring Boot 3.2.5. | Sistema atual |
| RD-7 | O sistema segue a estratégia SOA da empresa, com *API-led connectivity* (ASR-API-LED). | Enunciado do projeto |

##### Classification

| Requirement                                   | Severity | Probability / Frequency | Priority |
|-----------------------------------------------|:--------:|:-----------------------:|:--------:|
| Disponibilidade — tolerância a falhas         | High     | Sometimes               | 4        |
| Consistência entre serviços e réplicas        | High     | Sometimes               | 4        |
| Compatibilidade                               | High     | Sometimes               | 4        |
| Desempenho e elasticidade                     | Medium   | Seldom                  | 2        |
| Testabilidade                                 | Medium   | Often                   | 3        |
| US2: Fechar a inscrição e desativar a conta   | High     | Sometimes               | 4        |

#### ASR

##### Cenário I: Fechar uma inscrição com outro serviço indisponível

###### Quality Attribute Scenario

| Element | Statement |
| :--- | :--- |
| **Stimulus** | É pedido o fecho da inscrição de um leitor. |
| **Stimulus Source** | Um bibliotecário. |
| **Environment** | O Readers Command está a funcionar. O Lending Command, o Users Command ou o RabbitMQ estão indisponíveis. |
| **Artifact** | `MembershipService`, `MembershipClosureRetrier` e `Outbox` do Readers Command, e as filas `LMS.lendings.membership-closures` e `LMS.users.reader-accounts`. |
| **Response** | O Readers Command guarda o estado e o pedido na mesma transação e responde ao bibliotecário. O pedido espera na *outbox* ou na fila. Quando o serviço recupera, o processo continua a partir do passo em que ficou. |
| **Response Measure** | O pedido responde 202 sem depender dos outros serviços; nenhum pedido aceite se perde; o processo termina sem um novo pedido, em menos de 90 s depois de todos os serviços estarem disponíveis. A exceção conhecida está em L3. |

##### Cenário II: Empréstimo registado durante o fecho

###### Quality Attribute Scenario

| Element | Statement |
| :--- | :--- |
| **Stimulus** | É registado um empréstimo para um leitor quase ao mesmo tempo que é pedido o fecho da sua inscrição. |
| **Stimulus Source** | Dois bibliotecários, com pedidos atendidos por serviços e réplicas diferentes. |
| **Environment** | Funcionamento normal, com duas ou mais réplicas do Lending Command, antes de terem trocado os eventos. |
| **Artifact** | `MembershipClosureService`, `MembershipClosureScheduler` e `LendingCommandService` do Lending Command. |
| **Response** | O Lending bloqueia primeiro os novos empréstimos do leitor e só decide depois de receber os que outras réplicas já tinham aceitado. Se houver um empréstimo ativo, recusa o fecho. |
| **Response Measure** | Nenhuma conta é desativada enquanto o leitor tiver um empréstimo ativo, desde que os eventos entre réplicas cheguem em menos de 5 s (L2); depois de o bloqueio chegar a uma réplica, os novos empréstimos são recusados com 403. |

##### Cenário III: Evoluir as mensagens do processo de forma independente

###### Quality Attribute Scenario

| Element | Statement |
| :--- | :--- |
| **Stimulus** | O formato ou a *routing key* de uma das mensagens do fecho é alterado. |
| **Stimulus Source** | Um programador do Readers, do Lending ou do Users. |
| **Environment** | Desenvolvimento, com os três serviços compilados, testados e instalados em separado. |
| **Artifact** | As cinco mensagens do processo e os contratos Pact entre o Readers Command, o Lending Command e o Users Command. |
| **Response** | Se a alteração for incompatível, os testes de contrato falham e indicam a diferença. Se for compatível, como um campo novo, os testes passam e nenhum serviço precisa de ser alterado. |
| **Response Measure** | Todas as alterações incompatíveis experimentadas (campo renomeado no produtor, campo renomeado no consumidor, *routing key* diferente e tipo de dados incompatível) fazem falhar os testes, sem ser preciso executar os serviços em conjunto. |

#### Assumptions and limitations

##### Assumptions

1. É aceitável que o bibliotecário receba 202 e consulte o resultado no leitor pouco depois, porque a verificação pertence a outro serviço.
2. Um empréstimo ativo é um empréstimo que ainda não foi devolvido, mesmo que esteja dentro do prazo.
3. Um fecho concluído é definitivo: não existe uma operação para reabrir a inscrição.
4. Desativar a conta significa impedir o início de sessão. A conta não é apagada.

##### Limitations

- **L1 — *Token* ainda válido.** Um *token* emitido antes do fecho continua válido até expirar (10 horas). Entretanto, o Readers recusa as alterações ao leitor (409) e o Lending recusa novos empréstimos (403), mas as consultas continuam possíveis.
- **L2 — Janela de verificação.** O Lending espera 5 segundos pelos empréstimos das outras réplicas. Se um evento demorar mais do que isso, por exemplo por falha de uma réplica, o fecho pode ser aprovado com um empréstimo ativo. O tempo é configurável (`lms.membership.verification-delay-ms`).
- **L3 — Perda da réplica que recebeu o pedido.** Só essa réplica do Readers trata as respostas e repete os pedidos. Se se perder definitivamente, o leitor fica bloqueado até o bibliotecário repetir o pedido noutra réplica.
- **L4 — Leitores sem identificador de conta.** Os leitores cuja conta não foi criada com o registo são identificados pelo *username*. Se este tiver sido alterado no Users, a conta pode não ser encontrada e o fecho termina sem a desativar, com um aviso nos registos.
- **L5 — Edição simultânea da conta.** Se um administrador editar a mesma conta noutra réplica do Users antes de esta receber a desativação, a edição pode voltar a ativá-la.
- **L6 — Erros permanentes.** Um pedido que um serviço não consiga ler vai para a *dead letter queue* e é repetido a cada minuto, sem limite. O leitor fica bloqueado até o erro ser corrigido.
- **L7 — Versões misturadas.** As réplicas com uma versão anterior não conhecem os novos estados da inscrição. Não devem ser pedidos fechos até todas as réplicas estarem atualizadas.

---

### Desenho arquitetural

#### Tactics

Na funcionalidade **Close Membership**, o Readers Command coordena os três serviços e guarda em que passo está cada fecho. A disponibilidade resulta de responder antes de o processo terminar e de repetir os pedidos sem resposta. A consistência resulta de bloquear o leitor antes de verificar os empréstimos e de só desativar a conta depois dessa verificação. As táticas aplicadas são **Process Coordination**, **Semantic Lock**, **Delayed Verification**, **Transactional Outbox and Retry**, **Idempotent Processing**, **Fault Isolation** e **Contract Verification**, descritas a seguir.

##### Process Coordination

###### Implementation

- **Coordinator**: `MembershipService`, no Readers Command, recebe o pedido, envia um comando a cada serviço e decide o passo seguinte com a resposta.
- **Persisted state**: o estado da inscrição indica o passo: `ACTIVE`, `CLOSING` (à espera do Lending), `DISABLING_ACCOUNT` (à espera do Users) e `CLOSED`.
- **Order of the steps**: o único passo que pode ser recusado é o primeiro. Depois da aprovação do Lending, o processo só pode avançar.
- **Compensation**: se o Lending recusar, a inscrição volta a `ACTIVE`, com o motivo em `closureRefusal`.

###### Example

- Um leitor tem um livro por devolver. O pedido responde 202, o Lending recusa, e o leitor volta a `ACTIVE` com o motivo «Reader has active lendings». A conta nunca chega a ser desativada.

---

##### Semantic Lock

###### Implementation

- **Blocked in Readers**: fora do estado `ACTIVE`, as alterações aos dados do leitor respondem 409.
- **Blocked in Lending**: cada réplica guarda uma cópia do estado da inscrição e recusa novos empréstimos com 403 enquanto este não for `ACTIVE`.
- **State sent with the request**: o pedido de verificação inclui o estado da inscrição, pelo que o bloqueio não depende de `READER_UPDATED` chegar primeiro.

###### Example

- Um bibliotecário tenta registar um empréstimo para um leitor em `CLOSING`. Recebe 403, e o número de empréstimos ativos não aumenta durante a verificação.

---

##### Delayed Verification

###### Implementation

- **First check**: ao receber o pedido, o Lending recusa logo se já conhecer um empréstimo ativo.
- **Second check**: caso contrário, guarda o pedido e volta a verificar 5 segundos depois (`MembershipClosureScheduler`), para incluir empréstimos aceites por outras réplicas antes de saberem do fecho.
- **Queue barrier**: antes de decidir, a réplica processa todos os eventos que já estavam na sua fila.

###### Example

- A réplica 2 aceita um empréstimo no instante em que a réplica 1 recebe o pedido de fecho. O evento chega à réplica 1 durante a espera e o fecho é recusado.

---

##### Transactional Outbox and Retry

###### Implementation

- **Same transaction**: cada serviço grava o novo estado e a mensagem seguinte na tabela `OUTBOX_EVENT`, numa só transação. `OutboxRelay` envia-a depois e só a apaga quando o RabbitMQ confirmar.
- **Queues declared on both sides**: o Readers também declara as filas do Lending e do Users, para que nenhum pedido se perca se esses serviços nunca tiverem arrancado.
- **Retry**: `MembershipClosureRetrier` volta a enviar o pedido que não teve resposta em 60 segundos.

###### Example

- O Users é executado numa réplica que ainda não recebeu a conta do leitor. Não responde, para não confirmar algo que não fez. O Readers repete o pedido um minuto depois e a conta é desativada.

---

##### Idempotent Processing

###### Implementation

- **Closure identifier**: cada pedido do bibliotecário tem um `closureId`, incluído em todas as mensagens. Uma resposta a um pedido já substituído é ignorada.
- **Repeated answers**: uma segunda aprovação não altera nada, e uma recusa que chegue depois da aprovação é ignorada.
- **Repeated commands**: desativar uma conta já desativada não a altera e volta a responder.
- **Account identifier**: a conta é identificada pelo `accountId`, que não muda, e não pelo *username*.
- **Independent version**: a inscrição tem a sua própria versão (`ChangeStamp`). Uma edição do leitor noutra réplica não desfaz o fecho.

###### Example

- O bibliotecário repete o pedido quando a conta já está a ser desativada. O Readers não volta a consultar o Lending e repete apenas o comando para o Users.

---

##### Fault Isolation

###### Implementation

- **Single active consumer**: as filas do Lending e do Users são partilhadas pelas réplicas de cada serviço e só uma as lê de cada vez, pelo que cada pedido é tratado por uma única réplica.
- **Dead letter queue**: uma mensagem inválida é separada, para não bloquear as seguintes.
- **Temporary failures**: uma falha temporária, como a perda da ligação à base de dados, devolve a mensagem à fila.

###### Example

- Um pedido de fecho sem `closureId` é posto de parte pelo Lending, e o pedido seguinte é tratado normalmente.

---

##### Contract Verification

###### Implementation

Cada consumidor define o contrato de que precisa, e cada produtor verifica-o com uma cópia guardada no seu repositório.

| Mensagem | Produtor | Consumidor |
|---|---|---|
| `MEMBERSHIP_CLOSURE_REQUESTED` | Readers | Lending |
| `MEMBERSHIP_CLOSURE_APPROVED` | Lending | Readers |
| `MEMBERSHIP_CLOSURE_REFUSED` | Lending | Readers |
| `READER_ACCOUNT_DISABLE_REQUESTED` | Readers | Users |
| `READER_ACCOUNT_DISABLED` | Users | Readers |

- **Consumer**: `MembershipCDCDefinitionTest` (Readers e Lending) e `ReaderAccountCDCDefinitionTest` (Users) só geram o contrato se o *listener* real conseguir ler a mensagem.
- **Provider**: `MembershipProducerCDCIT` (Readers e Lending) e `ReaderAccountProducerCDCIT` (Users) executam a lógica real e comparam a mensagem guardada na *outbox* com o contrato, sem precisar de um Pact Broker. As classes `…FromPactBrokerCDCIT` fazem o mesmo com os contratos publicados no broker.
- **Tolerant reader**: os consumidores ignoram campos que não conhecem.

###### Example

- Se o Readers renomear `accountId`, o teste do produtor falha e indica que esse campo falta.

---

#### Patterns

- **Saga (orchestration)**: uma sequência de transações locais, coordenada pelo Readers Command, com compensação se o Lending recusar.
- **Semantic Lock**: o estado da inscrição impede alterações enquanto a *saga* não termina.
- **Transactional Outbox**: os dados e as mensagens são gravados na mesma transação e as mensagens são enviadas depois.
- **CQRS**: o pedido é tratado pelos serviços de *command*; o resultado é consultado no Readers Query.
- **Database per Service**: nenhum serviço acede à base de dados de outro. O Lending guarda uma cópia do estado da inscrição.
- **Idempotent Consumer**: receber a mesma mensagem duas vezes tem o mesmo efeito que recebê-la uma.
- **Dead Letter Queue**: as mensagens que não podem ser tratadas são separadas das restantes.
- **Consumer-Driven Contract**: o consumidor define o contrato e o produtor verifica que o cumpre.

---

#### Architectural alternatives and rationale

##### Architectural Decision: Coordenar o fecho de uma inscrição entre três serviços

###### Step 1 — Identify Architectural Drivers

Os drivers principais foram a **consistência entre serviços e réplicas**, a **disponibilidade** e a **compatibilidade**.
O sistema precisava de:

* Com um único pedido, verificar dados do Lending e alterar dados do Readers e do Users.
* Permitir que o Lending recuse o fecho, sem deixar efeitos nos outros serviços.
* Aceitar o pedido mesmo com o Lending, o Users ou o RabbitMQ indisponíveis, sem o perder.
* Impedir que um novo empréstimo escape à verificação.
* Saber em que passo está cada fecho e mostrar o resultado ao bibliotecário.

###### Step 2 — Generate Architectural Alternatives

| Alternative | Description | Pros | Cons |
|---|---|---|---|
| **A1 — Chamadas síncronas (REST)** | O Readers Command consulta o Lending e chama o Users por HTTP, antes de responder. | Simples de compreender. O bibliotecário recebe logo o resultado. | O pedido falha se um dos serviços estiver em baixo. Uma falha a meio deixa a inscrição fechada e a conta ativa, ou o contrário. Um empréstimo ainda a caminho entre réplicas escapa à verificação. |
| **A2 — Transação distribuída (2PC)** | Um coordenador confirma a alteração nas três bases de dados ao mesmo tempo. | Consistência imediata. | Exige que todos estejam disponíveis e bloqueia dados em três serviços. Junta bases de dados que deviam ser independentes. |
| **A3 — Coreografia por eventos** | O Readers publica o pedido, o Lending reage e publica a aprovação, e o Users reage à aprovação do Lending. | Sem coordenador. Usa a infraestrutura existente. | O processo fica repartido por três serviços. O Users passa a depender de eventos do Lending. É difícil saber em que passo está um fecho. |
| **A4 — *Saga* orquestrada com *outbox* (Implemented)** | O Readers Command envia um comando a cada serviço, guarda o estado do processo e compensa se o Lending recusar. | Estado do processo visível. O Lending e o Users não se conhecem. Permite repetir e recusar. | Mais mensagens e mais estados. Consistência eventual. O fecho depende de o Readers continuar disponível. |

###### Step 3 — Evaluate Based on Quality Attributes

| Attribute | A1 | A2 | A3 | A4 (Chosen) |
|---|---|---|---|---|
| **Disponibilidade** | ❌ Depende dos três serviços | ❌ Depende de todos | ✅ O pedido só depende do Readers | ✅ O pedido só depende do Readers |
| **Consistência** | ❌ Falha a meio deixa diferenças | ✅ Imediata | ⚠ Eventual, difícil de acompanhar | ⚠ Eventual, com estado e compensação |
| **Compatibilidade / Independência** | ⚠ Readers acoplado a duas APIs | ❌ Bases de dados acopladas | ⚠ Users depende de eventos do Lending | ✅ Cada serviço só conhece o Readers |
| **Desempenho** | ⚠ Soma das latências | ❌ Bloqueios nos três serviços | ✅ Não espera pelos outros | ✅ Não espera pelos outros |
| **Testabilidade** | ⚠ Exige simular dois serviços | ❌ Exige as três bases de dados | ⚠ Regras repartidas por três serviços | ✅ Processo testado num só serviço |
| **Complexidade** | ✅ Baixa | ❌ Alta | ⚠ Média | ⚠ Média a alta |

###### Step 4 — Chosen Tactic

Foi adotada a abordagem ***Saga* orquestrada com *outbox***:

* `ReaderController` recebe `POST /api/readers/{year}/{seq}/closure` e responde 202, com o endereço onde o resultado pode ser consultado.
* `MembershipService` (Readers Command) muda a inscrição para `CLOSING` e guarda `READER_UPDATED` e `MEMBERSHIP_CLOSURE_REQUESTED` na *outbox*, numa só transação.
* `MembershipClosureService` (Lending Command) bloqueia o leitor, verifica os empréstimos e responde `MEMBERSHIP_CLOSURE_APPROVED` ou `MEMBERSHIP_CLOSURE_REFUSED`.
* Se for recusado, o Readers Command volta a pôr a inscrição em `ACTIVE`, com o motivo. Se for aprovado, muda-a para `DISABLING_ACCOUNT` e envia `READER_ACCOUNT_DISABLE_REQUESTED`.
* `UserCommandService` (Users Command) desativa a conta, informa as restantes réplicas e o Users Query com `USER_DELETED`, e responde `READER_ACCOUNT_DISABLED`.
* O Readers Command muda a inscrição para `CLOSED`. Nem o leitor nem os empréstimos são apagados.

![Diagrama de Sequência – Close Membership](../sequenceDiagram/SD-CloseMembership.svg)

###### Step 5 — Mapping to Quality Attributes

* **Disponibilidade:** o pedido só depende do Readers Command e da sua base de dados. A *outbox* protege da falha do RabbitMQ, as filas duráveis protegem da falha do Lending e do Users, e a repetição protege de um pedido sem resposta.
* **Consistência:** a conta só é desativada depois da aprovação do Lending, e a aprovação não pode ser desfeita. O leitor é bloqueado antes da verificação. As exceções são L2, L4 e L5.
* **Compatibilidade:** o endpoint é novo, e a inscrição é um campo novo que os clientes existentes podem ignorar. As cinco mensagens são protegidas por contratos.
* **Desempenho e elasticidade:** a duração do pedido não depende dos outros serviços. A duração total inclui sempre os 5 segundos de espera do Lending. O efeito sob carga não foi medido.
* **Testabilidade:** os testes de cada serviço simulam as respostas dos outros, com um *broker* e bases de dados em memória.
* **API-led connectivity:** a operação é exposta pelo serviço que é dono do leitor. O cliente não precisa de saber que participam outros dois serviços. Falta encaminhar o novo endpoint na *gateway*.

###### Step 6 — Impact and Trade-offs

* **Pros:** pedido disponível sem o Lending e o Users, estado visível, recusa sem efeitos nos outros serviços e serviços independentes entre si.
* **Cons:** mais estados e mais mensagens. O Readers Command conhece o processo todo, e o bibliotecário tem de consultar o resultado depois.
* **Trade-off:** troca-se uma resposta imediata por disponibilidade e por uma verificação mais segura. O fecho demora sempre mais de 5 segundos, mas não é uma operação urgente, e desativar a conta de um leitor com livros por devolver seria mais grave.

###### Step 7 — Future Evolution

* Invalidar os *tokens* já emitidos quando a conta é desativada (L1).
* Permitir que outra réplica do Readers assuma um fecho interrompido (L3).
* Limitar o número de repetições e avisar o bibliotecário (L6).
* Permitir reabrir uma inscrição fechada.

---

##### Outras decisões

| Alternative | Rationale for selection or rejection |
|---|---|
| Desativar a conta antes de verificar os empréstimos. | Rejeitada: uma recusa obrigava a reativar a conta. Escolhido verificar primeiro, porque é o único passo que pode ser recusado. |
| Decidir com uma única verificação, ao receber o pedido. | Rejeitada: um empréstimo aceite por outra réplica pouco antes não era visto. Escolhida uma segunda verificação 5 segundos depois. |
| Passar diretamente de `CLOSING` para `CLOSED`. | Rejeitada: um pedido repetido depois da aprovação podia ser recusado, deixando o leitor ativo com a conta desativada. Escolhido o estado intermédio `DISABLING_ACCOUNT`. |
| Identificar a conta pelo *username*. | Rejeitada: pode ser alterado e depois usado por outra pessoa. Escolhido o identificador da conta. O *username* só é usado quando o identificador não é conhecido (L4). |
| Coordenador num serviço próprio. | Rejeitada: mais um serviço para instalar, para um processo que pertence à inscrição do leitor. Escolhido o Readers Command. |
| `DELETE /api/readers/{year}/{seq}`. | Rejeitada: o leitor não é apagado e o fecho pode ser recusado. Escolhido `POST …/closure`, com resposta 202. |
| Apagar o leitor e a conta. | Rejeitada: perdia-se a ligação com o histórico de empréstimos (RD-2). |

#### Technical Memos

##### Cenário I: Fechar uma inscrição com outro serviço indisponível

###### Issue

O fecho depende de três serviços, que podem não estar disponíveis ao mesmo tempo.

###### Problem

Se o Readers Command chamasse os outros serviços durante o pedido, uma falha impedia o fecho ou deixava-o a meio. Se uma mensagem se perdesse, o leitor ficava bloqueado sem ninguém saber porquê.

###### Summary of Solution

- Guardar o estado do processo no Readers, responder logo ao bibliotecário, e enviar e repetir os comandos até haver resposta.

###### Factors

- Cada serviço tem a sua base de dados e não há transações comuns.
- O RabbitMQ também pode estar indisponível.
- O Lending pode recusar o fecho.
- As mensagens podem ser entregues mais do que uma vez.

###### Solution

- `MembershipService` grava o novo estado e o comando seguinte na mesma transação. As filas são duráveis e são declaradas pelo Readers e pelo serviço que as lê. `MembershipClosureRetrier` repete os comandos sem resposta há mais de 60 segundos, o que é seguro porque os dois serviços podem responder várias vezes ao mesmo `closureId`.

###### Motivation

O fecho não é urgente. É preferível aceitar o pedido e terminá-lo depois do que depender de três serviços ao mesmo tempo.

###### Alternatives

1. **Chamadas síncronas:** simples, mas o pedido falha quando um dos serviços falha.
2. **Transação distribuída (2PC):** consistência imediata, mas exige que tudo esteja disponível.
3. **Coreografia:** mantém a disponibilidade, mas nenhum serviço sabe em que passo está o fecho, nem o que deve ser repetido.

###### Pending Issues

- Validar com o *Product Owner* o tempo máximo aceitável até ao fecho.
- Quem é avisado quando um fecho não termina?

---

##### Cenário II: Empréstimo registado durante o fecho

###### Issue

As réplicas do Lending aceitam empréstimos ao mesmo tempo e só depois trocam os eventos.

###### Problem

A réplica que verifica os empréstimos pode ainda não conhecer um que outra réplica acabou de aceitar. O fecho seria aprovado e um leitor com um livro por devolver ficaria sem conta.

###### Summary of Solution

- Bloquear primeiro o leitor e verificar depois de dar tempo para os eventos das outras réplicas chegarem.

###### Factors

- Cada réplica do Lending tem a sua base de dados.
- O bloqueio também demora a chegar às outras réplicas.
- O RabbitMQ não garante um tempo máximo de entrega.
- Recusar um fecho é fácil de corrigir; desativar uma conta por engano não é.

###### Solution

- O Lending grava o bloqueio e o pedido numa só transação. `MembershipClosureScheduler` espera 5 segundos, processa os eventos que já estavam na fila e volta a verificar os empréstimos. Cada réplica recusa novos empréstimos assim que recebe o novo estado da inscrição.

###### Motivation

As réplicas continuam a funcionar de forma independente e o risco fica limitado a um atraso superior a 5 segundos, que é configurável.

###### Alternatives

1. **Perguntar a todas as réplicas antes de decidir:** elimina o risco, mas o fecho deixa de ser possível se uma réplica falhar.
2. **Uma única réplica a aceitar empréstimos:** evita o conflito, mas cria um ponto único de falha.
3. **Verificar só uma vez:** mais rápido, mas não vê os empréstimos que ainda estão a caminho.

###### Pending Issues

- Medir o atraso real entre réplicas com RabbitMQ, para confirmar os 5 segundos (L2).
- Invalidar os *tokens* já emitidos (L1).

---

##### Cenário III: Evoluir as mensagens do processo de forma independente

###### Issue

Os três serviços são instalados em separado e dependem das mesmas cinco mensagens.

###### Problem

Uma alteração a uma mensagem num dos serviços compila e passa nos testes desse serviço, mas faz parar o processo em produção. Como a comunicação é assíncrona, o bibliotecário recebe 202 e o leitor fica bloqueado a meio do fecho.

###### Summary of Solution

- O consumidor define o contrato de cada mensagem e o produtor verifica, nos seus testes, que o cumpre.

###### Factors

- Os serviços não partilham código.
- O Readers é produtor de duas mensagens e consumidor de três.
- Testes com os três serviços em conjunto são lentos e obrigam a compilar todos.

###### Solution

- Cada consumidor gera o contrato a partir de um teste que usa o *listener* real. O produtor guarda uma cópia e compara-a com a mensagem produzida pela lógica real. O contrato inclui a *routing key*, porque uma *routing key* errada impede a entrega sem dar erro.

###### Motivation

O erro é detetado nos testes do serviço que o introduz, antes da instalação, e cada serviço continua a poder ser testado sozinho.

###### Alternatives

1. **Testes de integração com os três serviços:** mais próximos da realidade, mas lentos e com os serviços acoplados.
2. **Biblioteca partilhada com as mensagens:** evita diferenças na compilação, mas obriga a atualizar os serviços em conjunto.

###### Pending Issues

- Integrar a verificação dos contratos no *pipeline* e usar o Pact Broker, para que as cópias guardadas nos produtores não fiquem desatualizadas.
- Criar contratos para `READER_UPDATED` (que passou a incluir a inscrição) e `USER_DELETED`.

---

#### Evidence

As experiências usaram H2 e um RabbitMQ em memória, na mesma máquina. Mostram o comportamento da solução, mas não o desempenho nem a disponibilidade em produção.

| Cenário | Experiência | Resultado |
|---|---|---|
| US2 | Readers, Lending, Users e Readers Query reais, com um leitor com um empréstimo ativo | 202; a inscrição voltou a `ACTIVE` com o motivo, e o início de sessão continuou a funcionar |
| US2 | O mesmo leitor, depois de devolver o livro | 202 e `CLOSED` em cerca de 10 s. Início de sessão: 401. Novo empréstimo: 403. Novo pedido: 409. O empréstimo anterior manteve-se |
| US2 | Pedidos inválidos | 401 sem *token*, 403 para leitores, 404 para um leitor inexistente, 409 se a conta ainda estiver a ser criada |
| I | Readers, Users e Readers Query reais, com o Lending Command arrancado só depois do pedido | O pedido respondeu 202 e a inscrição ficou em `CLOSING`, com a conta ativa. Passou a `CLOSED` cerca de 9 s depois de o Lending arrancar, sem novo pedido |
| I | Pedido sem resposta repetido, respostas repetidas e respostas a um pedido já substituído (`MembershipClosureTest` do Readers) | O processo termina uma única vez. Sem o estado `DISABLING_ACCOUNT`, os testes falham |
| I | Conta que ainda não chegou à réplica do Users (`ReaderAccountTest`) | O Users não confirma. Depois de a conta chegar, o pedido repetido desativa-a |
| II | Duas réplicas do Lending, com um empréstimo aceite pouco antes do pedido (`MembershipClosureTest` do Lending) | O fecho é recusado. Sem a segunda verificação, o teste falha |
| II | Edição do leitor noutra réplica durante o fecho | A edição e o fecho são ambos mantidos |
| III | Os cinco contratos verificados no consumidor e no produtor, e depois com cinco alterações incompatíveis: campo renomeado no Readers, no Lending e no Users, *routing key* diferente e tipo de dados incompatível | Passam sem alterações; falham nas cinco |

---
