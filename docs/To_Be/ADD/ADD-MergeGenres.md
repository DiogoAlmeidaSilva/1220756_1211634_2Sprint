## Merge Genres

### Requisitos e ASRs

#### Requirements and Classification

##### Non-functional requirements (ASRs)

- **Disponibilidade — tolerância a falhas (ASR-AVAIL)**
  A fusão de géneros envolve dados de dois serviços: os livros (Books) e os interesses dos leitores (Readers). A indisponibilidade do Readers ou do *message broker* não pode impedir o bibliotecário de fundir os géneros, nem fazer com que a alteração dos interesses se perca. A parte em falta é concluída quando o serviço recuperar, sem intervenção do bibliotecário.

- **Consistência entre serviços e réplicas**
  Cada serviço tem várias réplicas e cada réplica tem a sua base de dados. Depois de uma fusão, os livros e os interesses de todas as réplicas devem convergir para o género de destino, mesmo que os eventos cheguem repetidos, atrasados ou por ordens diferentes. Uma alteração feita por um utilizador não pode ser apagada pela fusão.

- **Compatibilidade (ASR-COMPAT)**
  O Books e o Readers são desenvolvidos e instalados em separado. Uma alteração incompatível no evento que os liga deve ser detetada pelos testes, antes da instalação. Os clientes existentes da API não são afetados.

- **Desempenho e elasticidade (ASR-PERF, ASR-ELAST)**
  O pedido de fusão não espera pelo Readers nem pelas outras réplicas, e o trabalho pendente fica em filas. Assim, cada serviço pode ser escalado de forma independente.

- **Testabilidade**
  O comportamento com várias réplicas deve poder ser testado automaticamente, sem instalar o *broker* nem as bases de dados.

##### Functional requirements

- **US1: Fundir um género redundante noutro género existente**
  Como bibliotecário, quero consolidar um género redundante noutro género existente, através de um único pedido, para que a classificação do catálogo e os interesses dos leitores se mantenham consistentes.

  Critérios de aceitação:
  - Todos os livros do género redundante passam para o género de destino.
  - Nos interesses dos leitores, o género redundante é substituído pelo de destino, sem repetições.
  - O género redundante deixa de poder ser usado em livros e interesses.
  - Os dois géneros têm de existir e de ser diferentes.
  - Repetir o mesmo pedido não altera nada.

##### Design constraints

| ID | Constraint | Source |
|---|---|---|
| RD-1 | A operação é feita com um único pedido, e só por bibliotecários. | Enunciado do projeto |
| RD-2 | Arquitetura de microserviços com CQRS: Books e Readers têm serviços de *command* e de *query* separados. | Sistema atual |
| RD-3 | Cada réplica tem a sua base de dados: PostgreSQL no Books Command e MySQL no Readers Command. Não há acesso à base de dados de outro serviço. | Sistema atual |
| RD-4 | A comunicação entre serviços e entre réplicas é assíncrona, por RabbitMQ. | Sistema atual |
| RD-5 | *Stack* existente: Java 21, Spring Boot 3.2.5. | Sistema atual |
| RD-6 | O sistema segue a estratégia SOA da empresa, com *API-led connectivity* (ASR-API-LED). | Enunciado do projeto |

##### Classification

| Requirement                                   | Severity | Probability / Frequency | Priority |
|-----------------------------------------------|:--------:|:-----------------------:|:--------:|
| Disponibilidade — tolerância a falhas         | High     | Sometimes               | 4        |
| Consistência entre serviços e réplicas        | High     | Sometimes               | 4        |
| Compatibilidade                               | High     | Sometimes               | 4        |
| Desempenho e elasticidade                     | Medium   | Seldom                  | 2        |
| Testabilidade                                 | Medium   | Often                   | 3        |
| US1: Fundir um género redundante              | High     | Seldom                  | 3        |

#### ASR

##### Cenário I: Fundir géneros com o serviço de leitores indisponível

###### Quality Attribute Scenario

| Element | Statement |
| :--- | :--- |
| **Stimulus** | É pedida a fusão de um género redundante noutro género existente. |
| **Stimulus Source** | Um bibliotecário. |
| **Environment** | O Books Command está a funcionar. O Readers Command ou o RabbitMQ estão indisponíveis. |
| **Artifact** | `GenreMergeService` e `Outbox` do Books Command, a fila `LMS.readers.genre-merges`, e `GenreMergeListener` e `GenreMergeService` do Readers Command. |
| **Response** | O Books Command altera os livros e guarda os eventos na mesma transação, e responde ao bibliotecário. Os eventos esperam na *outbox* ou na fila. Quando o serviço recupera, os interesses são atualizados. |
| **Response Measure** | O pedido responde 200 sem depender do Readers; nenhuma fusão confirmada se perde; os interesses são atualizados sem um novo pedido, em menos de 30 s depois de o Readers e o RabbitMQ estarem disponíveis, para um género com até 500 livros. |

##### Cenário II: Alterações simultâneas em réplicas diferentes

###### Quality Attribute Scenario

| Element | Statement |
| :--- | :--- |
| **Stimulus** | Uma réplica funde um género enquanto outra réplica recebe uma alteração relacionada: a edição de um livro ou leitor desse género, ou a fusão oposta (A em B e B em A). |
| **Stimulus Source** | Dois utilizadores, com pedidos atendidos por réplicas diferentes. |
| **Environment** | Funcionamento normal, com duas ou mais réplicas, antes de terem trocado os eventos. |
| **Artifact** | `GenreMergeService`, `ChangeStamp`, `CatalogReplicationService` e `ReaderReplicationService`. |
| **Response** | Cada réplica aplica as alterações pela ordem em que as recebe e resolve os conflitos com a mesma regra. A edição do utilizador é mantida com o género novo e, entre duas fusões opostas, fica a mais antiga. |
| **Response Measure** | Depois de trocados os eventos, todas as réplicas têm o mesmo género em cada livro e leitor; a edição do utilizador é preservada; nenhum livro ou interesse fica num género fundido. As exceções conhecidas estão em L1, L2 e L4. |

##### Cenário III: Evoluir o evento de fusão de forma independente

###### Quality Attribute Scenario

| Element | Statement |
| :--- | :--- |
| **Stimulus** | O formato ou a *routing key* do evento `GENRE_MERGED` é alterado. |
| **Stimulus Source** | Um programador do Books ou do Readers. |
| **Environment** | Desenvolvimento, com os dois serviços compilados, testados e instalados em separado. |
| **Artifact** | O evento `GENRE_MERGED` e o contrato Pact entre o Readers Command (consumidor) e o Books Command (produtor). |
| **Response** | Se a alteração for incompatível, os testes de contrato falham e indicam o campo em causa. Se for compatível, como um campo novo, os testes passam e nenhum serviço precisa de ser alterado. |
| **Response Measure** | Todas as alterações incompatíveis experimentadas (campo renomeado no produtor, campo renomeado no consumidor, *routing key* diferente e tipo de dados incompatível) fazem falhar os testes, sem ser preciso executar os dois serviços em conjunto. |

#### Assumptions and limitations

##### Assumptions

1. É aceitável que os interesses dos leitores mudem pouco depois dos livros (consistência eventual), porque o enunciado pede consistência e não simultaneidade.
2. Uma fusão é definitiva: não existe uma operação para a desfazer.
3. As fusões são raras e feitas por poucos bibliotecários.
4. Os dois géneros têm de existir; a fusão não cria o género de destino.

##### Limitations

- **L1 — Mesmo género fundido em destinos diferentes.** Se duas réplicas fundirem A em B e A em C quase ao mesmo tempo, todas guardam a fusão mais antiga, mas os livros e interesses já movidos pela outra ficam no destino dela. A correção é manual.
- **L2 — Edição simultânea perdida em casos raros.** Uma edição ainda não recebida pode perder-se se duas fusões alterarem entretanto o mesmo livro ou leitor, ou se os relógios das réplicas estiverem desacertados.
- **L3 — Transação longa.** Uma fusão altera todos os livros do género numa só transação, e esses livros ficam bloqueados para escrita até ao fim. Além disso, a *outbox* envia até 50 eventos por segundo e `GENRE_MERGED` é o último: com muitos livros, os interesses demoram mais a mudar.
- **L4 — *Dead letter queue* manual.** Uma fusão que o Readers não consiga gravar vai para `LMS.readers.dlq` e fica registada como erro. Os interesses mantêm o género antigo até alguém a tratar.
- **L5 — Versões misturadas.** Depois de uma fusão, uma réplica nova com a versão anterior a esta funcionalidade pode não conseguir copiar os dados iniciais. Não devem ser feitas fusões até todas as réplicas estarem atualizadas.
- **L6 — Fusão durante o arranque.** Uma fusão pedida enquanto uma réplica com o perfil `bootstrap` arranca pode causar um *deadlock*. A solução é repetir o pedido ou reiniciar a réplica.

---

### Desenho arquitetural

#### Tactics

Na funcionalidade **Merge Genres**, a disponibilidade resulta de separar no tempo o pedido do bibliotecário e a atualização dos leitores. A consistência resulta de tornar os eventos seguros contra perda, repetição e troca de ordem, e a compatibilidade de verificar o contrato entre os serviços. As táticas aplicadas são **Asynchronous Communication**, **Transactional Outbox**, **Idempotent Processing**, **Conflict Resolution**, **Resource Locking**, **Fault Isolation** e **Contract Verification**, descritas a seguir.

##### Asynchronous Communication

###### Implementation

- **Events between services**: o Books Command publica `BOOK_UPDATED` por cada livro alterado e, no fim, `GENRE_MERGED`, na *exchange* `LMS.books`.
- **Shared queue**: o Readers Command recebe as fusões na fila durável `LMS.readers.genre-merges`. A fila é partilhada pelas suas réplicas e só uma a lê de cada vez (*single active consumer*), pelo que cada fusão é tratada uma única vez.
- **Queue declared on both sides**: o Books Command também declara essa fila, para que nenhuma fusão se perca se o Readers Command nunca tiver arrancado.
- **Propagation in Readers**: a réplica que trata a fusão publica `READER_UPDATED` por cada leitor alterado e depois `GENRE_MERGED`, na *exchange* `LMS.readers`, para as restantes réplicas e para o Readers Query.

###### Example

- Com o Readers Command parado, o bibliotecário recebe 200 e os livros mudam de género. A fusão espera na fila e os interesses são atualizados quando o Readers Command arranca.

---

##### Transactional Outbox

###### Implementation

- **Same transaction**: `GenreMergeService.merge` marca o género, altera os livros e guarda os eventos na tabela `OUTBOX_EVENT`, numa só transação.
- **Later delivery**: `OutboxRelay` envia os eventos pendentes, por ordem, e só os apaga depois de o RabbitMQ confirmar a receção.

###### Example

- Se o RabbitMQ estiver em baixo no momento da fusão, os livros mudam à mesma e os eventos ficam na *outbox* até poderem ser enviados. Se a transação falhar, não muda nenhum livro nem é publicado nenhum evento.

---

##### Idempotent Processing

###### Implementation

- **Repeated requests**: se a mesma fusão já tiver sido feita, o pedido responde 200 com 0 livros alterados e não publica eventos.
- **Repeated events**: uma réplica ignora uma fusão que já aplicou.
- **Merged genre kept (*tombstone*)**: o género redundante não é apagado. Guarda o nome do género que o substituiu (`mergedInto`), a data (`mergedAt`) e a réplica onde a fusão foi pedida (`mergedBy`).
- **Late events**: `findOrCreate` traduz o nome de um género já fundido para o género atual, seguindo as fusões encadeadas.

###### Example

- Um evento `BOOK_CREATED` com o género «Fantasia» chega depois da fusão de «Fantasia» em «Romance». O livro é criado em «Romance», e «Fantasia» não volta a aparecer.

---

##### Conflict Resolution

###### Implementation

- **Opposite merges**: entre A em B e B em A, todas as réplicas mantêm a mais antiga, comparando `mergedAt` e, em caso de empate, `mergedBy`.
- **Merge and user edit**: a fusão aumenta a versão do livro ou do leitor, mas mantém a data da última alteração feita por um utilizador (`ChangeStamp.mergedBy`). Em caso de empate de versão, ganha a edição.
- **Leftovers moved by each replica**: ao receber uma fusão, cada réplica move apenas os livros ou leitores que ainda tem no género redundante.

###### Example

- A réplica 2 altera o título de um livro e, antes de o evento chegar, a réplica 1 funde o género desse livro. A edição prevalece, a réplica 2 move o livro ao receber a fusão, e as duas ficam com o título novo e o género novo.

---

##### Resource Locking

###### Implementation

- **Exclusive lock on merge**: a fusão bloqueia os dois géneros para escrita (`lockByNames`), sempre pela mesma ordem, para que duas fusões não se bloqueiem uma à outra.
- **Shared lock on use**: criar ou editar um livro ou um leitor bloqueia os géneros usados para leitura, pelo que espera por uma fusão em curso. No Readers Command, os géneros de um leitor são bloqueados pela mesma ordem da fusão (`lockForUse`).
- **Isolation level**: o Readers Command usa `READ_COMMITTED`, para que uma fusão que esperou por um leitor leia os interesses atuais e não os anteriores.

###### Example

- Um leitor regista-se com o interesse «Fantasia» durante a fusão desse género. O registo espera pela fusão e recebe 404 para «Fantasia», em vez de ficar com um género que já não pode ser usado.

---

##### Fault Isolation

###### Implementation

- **Retry once**: um conflito ao gravar, por exemplo um género criado ao mesmo tempo por outra transação, é repetido uma vez.
- **Dead letter queue**: um evento inválido, ou que falhe as duas tentativas, vai para `LMS.readers.dlq`, para não bloquear as fusões seguintes.
- **Temporary failures**: uma falha temporária, como a perda da ligação à base de dados, devolve o evento à fila.

###### Example

- Uma fusão que a base de dados recusa sempre é posta de parte, e a fusão seguinte é tratada normalmente.

---

##### Contract Verification

###### Implementation

- **Consumer**: `ReadersCDCDefinitionTest` define os campos e a *routing key* de que o Readers precisa, e só gera o contrato se o `GenreMergeListener` real conseguir ler a mensagem.
- **Provider**: `GenreMergeProducerCDCIT` executa a lógica real de fusão no Books e compara o evento guardado na *outbox* com uma cópia do contrato, sem precisar de um Pact Broker. `GenreMergeProducerFromPactBrokerCDCIT` faz o mesmo com o contrato publicado no broker.
- **Tolerant reader**: os consumidores ignoram campos que não conhecem.

###### Example

- Se o Books renomear `targetGenre`, o teste do produtor falha e indica que esse campo falta.

---

#### Patterns

- **Event-Driven Choreography**: cada serviço reage aos eventos e altera os seus próprios dados, sem um coordenador central.
- **Transactional Outbox**: os dados e os eventos são gravados na mesma transação e os eventos são enviados depois.
- **CQRS**: o pedido é tratado pelos serviços de *command*; os de *query* atualizam-se com `BOOK_UPDATED` e `READER_UPDATED`.
- **Database per Service**: nenhum serviço acede à base de dados de outro.
- **Idempotent Consumer**: receber o mesmo evento duas vezes tem o mesmo efeito que recebê-lo uma.
- **Tombstone**: o género fundido é mantido, com a indicação do seu substituto.
- **Dead Letter Queue**: as mensagens que não podem ser tratadas são separadas das restantes.
- **Consumer-Driven Contract**: o consumidor define o contrato e o produtor verifica que o cumpre.

---

#### Architectural alternatives and rationale

##### Architectural Decision: Propagar a fusão de géneros entre serviços

###### Step 1 — Identify Architectural Drivers

Os drivers principais foram a **disponibilidade**, a **consistência entre serviços e réplicas** e a **compatibilidade**.
O sistema precisava de:

* Alterar, com um único pedido, dados que pertencem a dois serviços com bases de dados separadas.
* Aceitar o pedido mesmo com o Readers ou o RabbitMQ indisponíveis, sem perder a alteração.
* Fazer convergir todas as réplicas, mesmo com eventos repetidos, atrasados ou por ordens diferentes.
* Manter o Books e o Readers independentes no desenvolvimento e na instalação.

###### Step 2 — Generate Architectural Alternatives

| Alternative | Description | Pros | Cons |
|---|---|---|---|
| **A1 — Chamada síncrona (REST)** | O Books Command altera os livros e chama o Readers Command por HTTP, antes de responder. | Simples de compreender. A resposta já inclui os leitores. | O pedido falha se o Readers estiver em baixo. Se o Readers falhar a meio, os dados ficam inconsistentes. |
| **A2 — Transação distribuída (2PC)** | Um coordenador confirma a alteração nas duas bases de dados ao mesmo tempo. | Consistência imediata. | Exige que todos estejam disponíveis e bloqueia dados nos dois serviços. Junta bases de dados que deviam ser independentes. |
| **A3 — Coreografia por eventos com *outbox* (Implemented)** | O Books Command altera os livros e guarda o evento na mesma transação. O Readers Command reage ao evento e altera os interesses. | O pedido não depende do Readers. Nenhuma fusão confirmada se perde. Usa a infraestrutura existente. | Consistência eventual. Exige tratar repetições, ordem e conflitos. |
| **A4 — *Saga* orquestrada** | Um coordenador envia um comando a cada serviço, guarda o estado do processo e compensa se algum falhar. | Estado do processo visível. Permite desfazer. | Mais um componente e mais mensagens. A compensação não é necessária, porque o Readers não tem regras de negócio para recusar uma fusão. |

###### Step 3 — Evaluate Based on Quality Attributes

| Attribute | A1 | A2 | A3 (Chosen) | A4 |
|---|---|---|---|---|
| **Disponibilidade** | ❌ Depende do Readers | ❌ Depende de todos | ✅ O pedido só depende do Books | ⚠ Depende do coordenador |
| **Consistência** | ❌ Falha a meio deixa diferenças | ✅ Imediata | ⚠ Eventual, com convergência | ⚠ Eventual, com compensação |
| **Compatibilidade / Independência** | ⚠ Acoplado à API do Readers | ❌ Bases de dados acopladas | ✅ Só o evento é partilhado | ⚠ O coordenador conhece todos |
| **Desempenho** | ⚠ Soma das latências | ❌ Bloqueios nos dois serviços | ✅ Só a transação do Books | ✅ Não espera pelo Readers |
| **Testabilidade** | ⚠ Exige simular o Readers | ❌ Exige as duas bases de dados | ✅ Evento e contrato testados em separado | ⚠ Mais estados a testar |
| **Complexidade** | ✅ Baixa | ❌ Alta | ⚠ Média | ❌ Alta |

###### Step 4 — Chosen Tactic

Foi adotada a abordagem **Coreografia por eventos com *outbox***:

* `GenreController` recebe `POST /api/genres/merge`, com `redundantGenre` e `targetGenre`, e responde com o número de livros alterados.
* `GenreMergeService` (Books Command) marca o género, move os livros e guarda `BOOK_UPDATED` e `GENRE_MERGED` na *outbox*, numa só transação.
* As outras réplicas do Books Command aplicam os mesmos eventos. O Books Query e o Lending recebem `BOOK_UPDATED`, que já conheciam.
* `GenreMergeListener` e `GenreMergeService` (Readers Command) substituem o género nos interesses e publicam `READER_UPDATED` e `GENRE_MERGED` para as restantes réplicas e para o Readers Query.
* Uma réplica nova recebe também as fusões já feitas, com a cópia inicial dos dados.

![Diagrama de Sequência – Merge Genres](../sequenceDiagram/SD-MergeGenres.svg)

###### Step 5 — Mapping to Quality Attributes

* **Disponibilidade:** o pedido só depende do Books Command e da sua base de dados. A *outbox* protege da falha do RabbitMQ, e a fila durável protege da falha do Readers Command.
* **Consistência:** as regras de conflito não dependem da ordem de chegada dos eventos e o género fundido é mantido, pelo que as réplicas convergem. As exceções são L1, L2 e L4.
* **Compatibilidade:** o endpoint é novo e não altera os existentes. O Books Query, o Readers Query e o Lending usam eventos que já conheciam. O evento novo é protegido por um contrato.
* **Desempenho e elasticidade:** a duração do pedido depende do número de livros do género, mas não do número de leitores nem de réplicas. A atualização dos interesses é limitada pelo ritmo da *outbox* (L3). O efeito sob carga não foi medido.
* **Testabilidade:** duas réplicas são executadas no mesmo teste, com um *broker* e bases de dados em memória.
* **API-led connectivity:** a operação é exposta pelo serviço que é dono dos géneros, e os detalhes internos (eventos e réplicas) não aparecem na API. Falta encaminhar `/api/genres` para o Books Command na *gateway*.

###### Step 6 — Impact and Trade-offs

* **Pros:** pedido disponível sem o Readers, nenhuma fusão confirmada perdida, serviços independentes e reutilização da infraestrutura existente.
* **Cons:** mais código para tratar repetições, ordem e conflitos. A lógica de fusão é semelhante nos dois serviços e uma correção tem de ser feita em ambos.
* **Trade-off:** troca-se consistência imediata por disponibilidade. Durante um curto período, os livros já estão no género novo e os interesses ainda não. Uma fusão é rara e não é urgente, pelo que esta diferença temporária é preferível a recusar o pedido.

###### Step 7 — Future Evolution

* Registar que fusão moveu cada livro e leitor, para eliminar a limitação L1 e permitir desfazer uma fusão.
* Mover os livros por lotes, se os géneros tiverem muitos livros (L3).
* Reprocessar automaticamente a *dead letter queue* (L4).
* Mostrar ao bibliotecário quando os interesses ficaram atualizados.

---

##### Outras decisões

| Alternative | Rationale for selection or rejection |
|---|---|
| Apagar o género redundante. | Rejeitada: um evento atrasado voltava a criá-lo. Escolhido manter o género, marcado como fundido. |
| Publicar só `GENRE_MERGED`, e cada serviço alterar os seus livros. | Rejeitada: obrigava a alterar o Books Query e o Lending. Escolhido publicar também `BOOK_UPDATED` por livro, com o custo de mais mensagens. |
| Publicar os eventos diretamente, sem *outbox*. | Rejeitada: uma falha entre gravar os livros e publicar o evento fazia perder a fusão. |
| Uma fila por réplica do Readers para as fusões vindas do Books. | Rejeitada: todas as réplicas alteravam os mesmos leitores e geravam conflitos. Escolhida uma fila partilhada, com uma réplica ativa de cada vez. |
| Partilhar uma biblioteca com o código da fusão e o evento. | Rejeitada: obrigava a atualizar os dois serviços em conjunto. Escolhido duplicar o código e verificar o evento com um contrato. |
| `DELETE /api/genres/{genre}` com o destino como parâmetro. | Rejeitada: o género não é apagado e o efeito principal é mover livros e interesses. Escolhido `POST /api/genres/merge`, que descreve a operação. |

#### Technical Memos

##### Cenário I: Fundir géneros com o serviço de leitores indisponível

###### Issue

A fusão altera dados de dois serviços, que podem não estar disponíveis ao mesmo tempo.

###### Problem

Se o Books Command chamar o Readers Command durante o pedido, a falha deste impede a fusão ou deixa-a a meio: livros no género novo e interesses no antigo, sem nada que os corrija.

###### Summary of Solution

- Alterar os livros e guardar os eventos na mesma transação, responder logo ao bibliotecário e atualizar os leitores quando o evento for recebido.

###### Factors

- Cada serviço tem a sua base de dados e não há transações comuns.
- O RabbitMQ também pode estar indisponível.
- O Readers não tem regras de negócio que o façam recusar uma fusão.
- Um evento que não possa ser tratado não deve bloquear os seguintes.

###### Solution

- `GenreMergeService.merge` usa a *outbox* para guardar os eventos com os dados. `OutboxRelay` envia-os e espera pela confirmação do RabbitMQ. A fila `LMS.readers.genre-merges` é durável e é declarada pelos dois serviços. O `GenreMergeListener` repete uma vez os conflitos ao gravar e envia para a *dead letter queue* o que não consegue tratar.

###### Motivation

Uma fusão é pouco frequente e não é urgente para os leitores. É preferível aceitar o pedido e completar os interesses depois do que tornar o catálogo dependente do serviço de leitores.

###### Alternatives

1. **Chamada síncrona ao Readers:** simples, mas o pedido falha quando o Readers falha.
2. **Transação distribuída (2PC):** consistência imediata, mas exige que tudo esteja disponível.
3. ***Saga* orquestrada:** útil se algum serviço pudesse recusar a operação, o que não acontece aqui.

###### Pending Issues

- Validar com o *Product Owner* o tempo máximo aceitável até os interesses serem atualizados.
- Quem trata as fusões que forem para a *dead letter queue*?

---

##### Cenário II: Alterações simultâneas em réplicas diferentes

###### Issue

As réplicas aceitam pedidos ao mesmo tempo e só depois trocam os eventos.

###### Problem

Se cada réplica aplicasse os eventos tal como chegam, o resultado dependia da ordem. Duas réplicas podiam ficar com géneros diferentes, um género fundido podia voltar a aparecer, e uma edição confirmada ao utilizador podia ser apagada.

###### Summary of Solution

- Usar regras de conflito que dão o mesmo resultado em qualquer ordem, manter os géneros fundidos e bloquear os géneros enquanto são usados.

###### Factors

- O sistema já resolve conflitos pela versão e, em caso de empate, pela data da alteração (`ChangeStamp`).
- Uma fusão altera muitos livros e leitores de uma vez, o que aumenta a probabilidade de conflito.
- Os relógios das réplicas podem não estar certos.
- O MySQL e o PostgreSQL têm níveis de isolamento por omissão diferentes.

###### Solution

- Entre fusões opostas, fica a mais antiga. Entre uma fusão e uma edição com a mesma versão, fica a edição, e a réplica que a tem move depois o livro ou leitor. Os nomes antigos são traduzidos por `findOrCreate`. Os géneros são bloqueados sempre pela mesma ordem, e o Readers Command usa `READ_COMMITTED`.

###### Motivation

As réplicas chegam ao mesmo resultado sem terem de comunicar durante o pedido, o que mantém cada uma disponível mesmo que as outras falhem.

###### Alternatives

1. **Uma única réplica a aceitar fusões:** evita os conflitos, mas cria um ponto único de falha.
2. **Bloqueio distribuído entre réplicas:** evita os conflitos, mas a fusão deixa de ser possível se uma réplica ou o serviço de bloqueios falhar.
3. **Ganhar sempre a alteração mais recente:** simples, mas a fusão apagava edições feitas pouco antes.

###### Pending Issues

- Eliminar as limitações L1 e L2.
- Testar a concorrência com MySQL e PostgreSQL reais.

---

##### Cenário III: Evoluir o evento de fusão de forma independente

###### Issue

O Books e o Readers são instalados em separado e dependem do mesmo evento.

###### Problem

Uma alteração ao evento num dos serviços compila e passa nos testes desse serviço, mas faz falhar o outro em produção. Como a comunicação é assíncrona, o bibliotecário recebe 200 e o erro só aparece nos registos do Readers.

###### Summary of Solution

- O consumidor define o contrato do evento e o produtor verifica, nos seus testes, que o cumpre.

###### Factors

- Os dois serviços não partilham código.
- Testes com os dois serviços em conjunto são mais lentos e obrigam a compilar ambos.
- O Pact Broker pode não estar disponível durante os testes.

###### Solution

- O Readers gera o contrato a partir de um teste que usa o *listener* real. O Books guarda uma cópia e compara-a com o evento produzido pela lógica real da fusão. O contrato inclui a *routing key*, porque uma *routing key* errada impede a entrega sem dar erro.

###### Motivation

O erro é detetado nos testes do serviço que o introduz, antes da instalação, e cada serviço continua a poder ser testado sozinho.

###### Alternatives

1. **Testes de integração com os dois serviços:** mais próximos da realidade, mas lentos e com os dois serviços acoplados.
2. **Biblioteca partilhada com o evento:** evita diferenças na compilação, mas obriga a atualizar os serviços em conjunto.

###### Pending Issues

- Integrar a verificação dos contratos no *pipeline* e usar o Pact Broker, para que a cópia guardada no Books não fique desatualizada.
- Criar contratos para `BOOK_UPDATED` (Books Query) e `READER_UPDATED` (Readers Query).

---

#### Evidence

As experiências usaram H2 e um RabbitMQ em memória, na mesma máquina. Mostram o comportamento da solução, mas não o desempenho nem a disponibilidade em produção.

| Cenário | Experiência | Resultado |
|---|---|---|
| US1 | Books e Readers reais, com 4 livros e 1 leitor no género redundante (`POST /api/genres/merge`) | 200 com 4 livros alterados; interesse do leitor atualizado em cerca de 1 s. Pedido repetido: 200 com 0 livros |
| US1 | Pedidos inválidos | 401 sem *token*, 403 para leitores, 400 para géneros iguais ou vazios, 404 para género inexistente ou já fundido |
| I | Readers Command arrancado só depois da fusão | O pedido respondeu 200 e o interesse foi atualizado quando o Readers arrancou |
| II | Duas réplicas de cada serviço: fusão propagada, evento atrasado, edição ainda a caminho e réplica nova (`GenreMergeTest`); fusões opostas no Books | As réplicas convergem. Sem a regra de conflito da edição, o teste respetivo falha |
| III | Contrato verificado no Readers e no Books, e depois com quatro alterações incompatíveis | Passa sem alterações; falha nas quatro |

As experiências com os dois serviços em conjunto (US1 com leitor e Cenário I) foram feitas antes das últimas correções de concorrência. Os testes de cada serviço foram repetidos depois delas.

---
