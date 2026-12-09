# 11 · Fases 6 e 7: tópicos, decisores e o nosso CountDownLatch

O documento de trabalho das fases 6 e 7, no mesmo formato do [10-fases-4-e-5](10-fases-4-e-5.md): **o que o enunciado pede, porque é que estas fases existem, como se ligam ao que já fizemos, quem faz o quê, o que cada um entrega ao outro e o que cada um tem de perceber.**

> **Regra deste documento: só o que o enunciado pede.** Cada tarefa aponta para a frase do enunciado (versão 4, 2 nov 2026) ou dos slides que a justifica. Onde o enunciado não é claro, a decisão fica marcada como **dúvida para o professor** (secção 10), e não se resolve a inventar.

## 0. Onde estamos (9 dez)

| O quê | Quem | Estado |
|---|---|---|
| Fase 4: F9, F10 (servidor) · C7, C8 (ligar e registar) | os dois | ✅ na `main` (PRs 14 a 18) |
| Fase 5: F11, F12 (servidor) · C9, C10, C11 (enviar, receber, cliente de teste) | os dois | ✅ na `main` (PRs 19 e 20) |
| Correção: sincronização só onde há recurso partilhado (`BrokerConnection`) | Fredson, revisto pelo Celso | ✅ na `main` (PR 21) |
| **Ponto 1** (fase 4) e **Ponto 2** (fase 5), com as janelas no VS Code | os dois | ⬜ **se ainda não foram feitos, fazer antes do Ponto 3** |
| **F13** `Topic` e `TopicManager` | Fredson | ✅ na `main` (PR 22) |
| **F14** `TopicDispatcher`; o `ClientHandler` passa a publicar e a subscrever | Fredson | ⬜ a seguir |
| **C12** decisor da luz; apagar o `OrderTestClient` | **Celso** | ⬜ **pode começar já** (ver a secção 5) |

**Celso: a tua próxima tarefa é o C12.** Não precisas de esperar pelo F14 para o escrever: usa a `BrokerConnection` que já tens (secção 5). Para o testar de ponta a ponta precisas do F14 na `main`.

## 1. O que o enunciado pede

| Fase | O enunciado diz | Em palavras simples |
|---|---|---|
| **6** | *"Troca simples de eventos: desenvolver uma versão básica do sistema de encaminhamento de eventos em que existe apenas um atuador, um decisor e um sensor, para teste inicial das funcionalidades de manutenção e encaminhamento de eventos."* | Os eventos deixam de ser entregues "na hora" e passam a ir para **filas por tópico**. Aparece o primeiro **decisor a sério**. Teste: 1 sensor, 1 decisor, 1 atuador. |
| **7** | *"Processamento das consultas dos eventos: aplicação do CountDownLatch desenvolvido na gestão das consultas dos eventos em cada tópico."* | Um evento só sai da fila quando **todos os subscritores confirmarem** que o consumiram, ou ao fim de um tempo limite. Contamos as confirmações com o **nosso** latch. |

As frases que definem **como** se faz:

| Onde | Frase | O que obriga |
|---|---|---|
| Enunciado, 1 | *"Os eventos são separados no servidor por tópicos, que são agrupamentos de eventos de um mesmo tema a ser tratado."* | `Topic` e `TopicManager` |
| Enunciado, 1 | *"os clientes sensores apenas publicam eventos do tipo Sensor, os decisores consomem do tipo Sensor e publicam do tipo Highlevel, e os atuadores apenas consomem eventos Highlevel."* | quem publica e quem subscreve cada tópico |
| Enunciado, 1 | *"os atuadores devem subscrever um tópico e uma área adequados para receber os eventos relacionados com o(s) dispositivo(s) que estão a controlar."* | subscrição por tópico **e** área |
| Enunciado, 1 | *"o evento é publicado numa fila para ser consumido pelos clientes interessados no seu tópico correspondente (decisores ou atuadores), e só é consumido quando chega à cabeça desta fila."* | uma **fila FIFO** por tópico; só a cabeça é entregue |
| Enunciado, 1 | *"O evento só deve ser removido da fila quando todos os clientes subscritos no tópico correspondente confirmarem o seu consumo, ou após um tempo de espera po pré-definido."* | confirmações de consumo + tempo limite (fase 7) |
| Enunciado, 1 | *"O servidor avança para o próximo evento disponível em cada tópico quando o evento à cabeça da fila é considerado consumido. Em caso de esgotamento da fila, os clientes atuadores esperam até que haja novo evento disponível."* | cada tópico avança ao seu ritmo; fila vazia → **esperar sem gastar CPU** (`wait`) |
| Enunciado, 1.1 | *"publica-as como eventos nos tópicos correspondentes, para serem consumidos pelos clientes decisores e atuadores, além de gerir as filas associadas a cada tópico"* | o servidor publica e gere as filas |
| Enunciado, 2.2 | *"O consumo do evento por cada cliente deve ser registado pelo servidor, com o auxílio de um CountDownLatch. Só após todos os clientes terem consultado o evento é que o servidor disponibilizará o próximo evento do tópico."* | o latch conta os consumos de cada evento |
| Enunciado, 2.2 | a API: `ModifiedCountdownLatch(int count)`, `synchronized void countdown()`, `synchronized void await(int waitPeriod) throws InterruptedException` | **API imposta**: nomes e assinaturas exatamente assim |
| Enunciado, 2 | *"Todos os mecanismos de coordenação devem ser desenvolvidos pelo próprio grupo, não devendo ser usados os equivalentes disponibilizados nas bibliotecas padrão do Java."* | **nada** de `BlockingQueue`, `CountDownLatch` do Java, `ExecutorService`… |
| Slides | Decisor: *"Reage a leituras recebidas dos sensores"*; exemplo: acender as luzes *"sempre que a iluminação está abaixo de 500lux"* | o primeiro decisor: a luz, com 500 lux |
| Enunciado, 1.2 | os exemplos de automação: luz, ventilação (*"apenas se não estiver já em algum dos modos aquecimento ou arrefecimento"*), rega e temperatura | os 4 decisores |

### O que NÃO fazemos (porque o enunciado não pede nestas fases)

- **Confirmação de execução** (`ReceptionConfirmationMessage`, OK/NOK): é a **fase 8, extra**. Não confundir com a confirmação de **consumo** da fase 7.
- **GUI no servidor:** os slides dizem que é opcional (*"o servidor pode funcionar sem GUI"*).
- **Coleções e sincronizadores de `java.util.concurrent`:** a fila e o latch são nossos.

## 2. Porque é que estas fases existem

Na fase 5, uma ordem é entregue **no momento** em que chega, pela thread de quem a enviou. Isso chega para provar que os eventos viajam, mas não é um *message broker*:

- **Não há ordem garantida:** duas ordens seguidas podem chegar a lâmpadas diferentes por ordens diferentes.
- **Quem envia fica preso** enquanto entrega a todos.
- **Não há confirmação:** o servidor não sabe se a lâmpada consumiu a ordem.
- **As leituras dos sensores não vão para ninguém:** ainda não há decisores.

A fase 6 resolve as três primeiras com **filas por tópico** e uma **thread por tópico** que entrega pela ordem. A fase 7 acrescenta a **confirmação de consumo**, contada pelo latch. É aqui que estão os conceitos mais importantes da cadeira: **produtor-consumidor**, **monitores com `wait`/`notifyAll`** e **sincronização com tempo limite**.

## 3. A ligação com o que já existe

| O que já existe | Fase | Para que serve agora |
|---|---|---|
| O registo (tipo + área) | 4 | decide **automaticamente** que tópico cada cliente subscreve (ver a secção 4) |
| A thread por cliente (`ClientHandler`) | 4 | passa a **publicar** no tópico certo, em vez de entregar diretamente |
| As regras de quem publica o quê | 5 | mantêm-se: só o tópico de destino muda |
| O `send` `synchronized` | 5 | passa a ser chamado pela thread **do tópico** (o dispatcher) |
| A lista de clientes e o `forwardToActuators` | 5 | **saem**: substituídos pelos subscritores de cada tópico |
| A thread recetora (C9) e o `aplicarOrdem` | 5 | os decisores e os atuadores continuam a receber da mesma maneira |
| O `OrderTestClient` (C11) | 5 | **sai**: o decisor a sério toma o lugar dele |
| A hierarquia `SensorEvent` / `HighLevelOrderEvent` | 2 | diz em que **canal** cada evento é publicado (polimorfismo) |

## 4. Como tudo se liga

**O que é um tópico (decisão do plano):** o par **(canal, área)**. O canal é o **tipo dos eventos** publicados, o mesmo que `Event.getType()` devolve: **SENSOR** (as leituras) ou **DECIDER** (as ordens de alto nível). Ex.: (SENSOR, LivingRoom), (DECIDER, Garden).
- Porquê assim: o registo só leva **tipo e área** (enunciado, 2.1). Com isso, o servidor sabe sozinho o que cada cliente subscreve, sem mensagens novas:
  - um **DECIDER** da sala subscreve **(SENSOR, LivingRoom)**;
  - um **ACTUATOR** da sala subscreve **(DECIDER, LivingRoom)**;
  - um **SENSOR** não subscreve nada (só publica).
- Consequência: todos os atuadores da sala recebem todas as ordens da sala, e cada aparelho ignora as que não são para si (a `Light` ignora uma ordem de ventilação). Ver a dúvida 1 da secção 10.

```text
 SENSOR de luz ──publica──► (SENSOR, LivingRoom): [320 lux][150 lux] ──dispatcher──► DECISOR da luz
                                                                                       │ decide (< 500 lux)
 DECISOR ───────publica──► (DECIDER, LivingRoom):   [acender]          ──dispatcher──► candeeiro, teto
                                                                         (fase 7: espera as 2 confirmações)
```

**O caminho de um evento (fase 6):**
1. O sensor envia a leitura; o seu `ClientHandler` publica-a no tópico **(SENSOR, área)** (põe-na no fim da fila).
2. O `TopicDispatcher` desse tópico (uma thread só para ele) estava à espera com `wait()`; acorda, olha para a **cabeça** da fila e envia-a a cada subscritor.
3. Na fase 6, avança logo para a seguinte. **Na fase 7, espera pelas confirmações** com o latch, e só depois tira a cabeça e avança.

**O caminho de uma confirmação (fase 7):**
1. O cliente recebe o evento (thread recetora), consome-o e envia ao servidor uma confirmação de consumo.
2. O `ClientHandler` desse cliente recebe-a e faz `countdown()` no latch do evento atual do tópico.
3. Quando o latch chega a 0 (ou o tempo acaba), o `await` do dispatcher volta, a cabeça sai da fila e o próximo evento é entregue.

## 5. Quem faz o quê

Mantém-se a divisão: **o Fredson faz o servidor (`iscot.server`), o Celso faz os clientes (`iscot.client`).** O latch fazem-no os dois **em separado** e comparam (é a classe mais perguntada na discussão).

### Fase 6 · Fredson: tópicos e entrega

| # | Branch | Classe | O que faz | Pronta quando |
|---|---|---|---|---|
| F13 ✅ | `feature/topicos` (PR 22) | `Topic` | fila FIFO de eventos + lista de subscritores. É um **monitor**: `publish` acrescenta e faz `notifyAll`; quem espera pela cabeça faz `wait()` **dentro de um `while`** enquanto a fila está vazia | publicar acorda quem espera; a fila mantém a ordem |
| F13 ✅ | `feature/topicos` (PR 22) | `TopicManager` | um `HashMap` "CANAL-ÁREA" → `Topic`, criado quando é preciso; `topicFor(evento)` dá o tópico de um evento | dois handlers a pedir o mesmo tópico ao mesmo tempo recebem **o mesmo** (check-then-act → `synchronized`) |
| F14 | `feature/dispatcher` | `TopicDispatcher` | **uma thread por tópico**: espera pela cabeça, envia-a a uma **cópia** dos subscritores (sem cadeado na mão), tira-a e passa à seguinte | os eventos chegam **pela ordem** em que foram publicados |
| F14 | `feature/dispatcher` | `ClientHandler` e `Server` | ao registar, subscrever o tópico certo; publicar em vez de entregar; ao sair, deixar de subscrever (`finally`); **sai** o `forwardToActuators` e a lista de clientes | Ponto 3 (secção 6) |

### O que o F13 já tem (está na `main`)

| Classe | Método | O que faz |
|---|---|---|
| `Topic` | `publish(evento)` | põe no fim da fila e faz `notifyAll` (produtor) |
| `Topic` | `waitForHead()` | espera com `wait()` num `while` enquanto a fila está vazia; devolve a cabeça **sem a tirar** (consumidor) |
| `Topic` | `removeHead()` | tira a cabeça: na fase 6 logo a seguir a entregar; na fase 7, depois das confirmações |
| `Topic` | `subscribe` / `unsubscribe` / `subscribersSnapshot()` | quem recebe; a cópia serve para enviar sem o cadeado na mão |
| `TopicManager` | `getTopic(canal, área)` | procura no `HashMap`; se não existir, cria. `synchronized`, porque é um check-then-act |
| `TopicManager` | `topicFor(evento)` | o tópico de um evento: (`getType()`, `getArea()`) |

Testado no `IscotTests` (secção 6, 86 verificações): FIFO, espera com a fila vazia, 10 threads × 1000 publicações sem perdas e 10 threads a pedir o mesmo tópico (todas recebem o mesmo).

### Fase 6 · Celso: decisores

| # | Branch | Classe | O que faz | Pronta quando |
|---|---|---|---|---|
| C12 | `feature/decisor-luz` | decisor da luz (nome a combinar, ex.: `LightingDecider`) | regista-se como `DECIDER` da sua área; recebe as leituras (thread recetora); se a luz estiver **abaixo de 500 lux**, envia "acender", senão "apagar" (slides) | com 1 sensor, 1 decisor e 1 lâmpada: baixar o slider acende a lâmpada |
| C12 | `feature/decisor-luz` | `OrderTestClient` | **apagar** (era temporário) | — |
| C13 | `feature/decisores` | os outros 3 decisores | ventilação (humidade do ar), rega (humidade do solo) e temperatura (ar condicionado), conforme os exemplos de 1.2 | cada automação de 1.2 funciona |

**O C12 em concreto (Celso).** É um aparelho como os outros, mas sem janela, e usa só o que já existe:
1. `BrokerConnection.connect(endereço, porto, área, Type.DECIDER)`: liga-se e regista-se como decisor da sua área (com o F14, o servidor inscreve-o logo no tópico das leituras dessa área).
2. `connection.startReceiving(evento -> ...)`: a thread recetora entrega-lhe as leituras.
3. No callback: se for uma `LightSensorEvent`, decide com o limiar dos slides (`getLight() < 500` → acender; senão → apagar) e faz `connection.send(new AreaLightingOrderEvent(área, acender))`.
4. Sugestão: enviar só quando a decisão **muda** (de acender para apagar ou ao contrário), para não encher a fila das ordens com ordens iguais.
5. O `send` é chamado só pela thread recetora, por isso não precisa de cadeado (é a regra do PR 21: sincronização só onde há recurso partilhado).
6. Apagar o `OrderTestClient` e a configuração "10 Cliente de teste" do VS Code, que eram temporários.

### Fase 7 · os dois: o latch e as confirmações

| # | Branch | Quem | Classe | O que faz |
|---|---|---|---|---|
| F15 | `feature/latch` | **os dois, em separado**; fica a melhor versão | `ModifiedCountdownLatch` | a API do enunciado: o contador começa em `count`; `countdown()` desce 1 e, ao chegar a 0, faz `notifyAll`; `await(waitPeriod)` espera **até o contador chegar a 0 ou acabar o tempo** (com `wait(tempoQueFalta)` num `while`) |
| F16 | `feature/latch-dispatcher` | Fredson | `TopicDispatcher` e `ClientHandler` | por cada cabeça: criar o latch com o **número de subscritores**, enviar, `await(tempo limite)`, e só depois tirar a cabeça. Uma confirmação recebida faz `countdown()` no latch do evento atual desse tópico |
| C14 | `feature/confirmacao-consumo` | Celso | evento de confirmação de consumo (nome e conteúdo a combinar: ver a dúvida 2) e `BrokerConnection` | depois de consumir um evento, o cliente envia a confirmação |
| C15 | `feature/testes-latch` | Celso | `IscotTests` | testes do latch (desce até 0, `await` volta; tempo limite cumprido) e um teste de carga (10 threads × 1000 publicações: nada se perde, ordem mantida por tópico) |

## 6. O roteiro

```mermaid
flowchart TD
  F5["FASE 5 FECHADA<br/>F11/F12 na main · C9, C10, C11 · Pontos 1 e 2"]
  F5 --> P0["PONTO 0 · juntos<br/>combinar os contratos das fases 6 e 7"]
  P0 --> F13["Fredson · F13<br/>Topic e TopicManager"]
  F13 --> F14["Fredson · F14<br/>TopicDispatcher; ClientHandler publica e subscreve"]
  P0 --> C12["Celso · C12<br/>decisor da luz; sai o OrderTestClient"]
  F14 -- "ENTREGA H" --> P3["PONTO 3 · juntos<br/>teste da fase 6"]
  C12 -- "ENTREGA I" --> P3
  P3 --> C13["Celso · C13<br/>os outros 3 decisores"]
  P3 --> F15["os dois · F15<br/>ModifiedCountdownLatch (cada um o seu; comparar)"]
  F15 --> F16["Fredson · F16<br/>latch no dispatcher"]
  F15 --> C14["Celso · C14 e C15<br/>confirmação de consumo; testes do latch"]
  F16 -- "ENTREGA J" --> P4["PONTO 4 · juntos<br/>teste da fase 7"]
  C14 -- "ENTREGA K" --> P4
  C13 --> P4
```

### Ponto 0 · Juntos, antes de começar (cerca de 30 min)

| Contrato | Proposta | Porque importa |
|---|---|---|
| O que é um tópico | (canal, área); canal = SENSOR ou DECIDER (o `getType()` do evento) | o registo só leva tipo e área |
| Quem subscreve o quê | DECIDER → (SENSOR, a sua área); ACTUATOR → (DECIDER, a sua área); SENSOR → nada | automático no registo |
| Em que tópico se publica | `SensorEvent` → (SENSOR, área do evento); `HighLevelOrderEvent` → (DECIDER, área do evento) | o mesmo polimorfismo da fase 5 |
| Confirmação de consumo | classe, campos e quando se envia (dúvida 2) | o C14 e o F16 dependem disto |
| Tempo limite do latch | um valor numa constante (o plano propõe 5 s) | o enunciado fala de um tempo de espera pré-definido |
| O limiar do decisor da luz | 500 lux (slides) | o exemplo do professor |
| Bibliotecas | nada de `java.util.concurrent` | enunciado, 2 |

Registar o que ficou combinado em [03-decisoes](03-decisoes.md).

### Etapa B · Fase 6 (até qua 10 dez)

| Fredson | Celso |
|---|---|
| F13 `Topic` e `TopicManager` ✅ | C12 decisor da luz; apagar o `OrderTestClient` |
| F14 `TopicDispatcher`; o `ClientHandler` publica e subscreve → **ENTREGA H** | → **ENTREGA I** |

### Ponto 3 · Juntos, teste da fase 6

- [ ] `09 Testes` OK nos dois PCs.
- [ ] **1 sensor de luz, 1 decisor da luz, 1 lâmpada**, todos da sala (é o teste que a fase 6 pede): baixar o slider abaixo de 500 → a lâmpada acende; subir → apaga.
- [ ] Mexer o slider várias vezes depressa: as ordens chegam **pela mesma ordem**.
- [ ] Uma lâmpada da cozinha ligada ao mesmo tempo **não** reage.
- [ ] Fechar a lâmpada a meio: o servidor continua.
- [ ] **Cada um explica a parte do outro** (o Celso o `Topic` e o dispatcher; o Fredson o decisor).

### Etapa C · Fase 7 (até sex 12 dez)

| Fredson | Celso |
|---|---|
| F15 o **seu** `ModifiedCountdownLatch` | F15 o **seu** `ModifiedCountdownLatch` |
| comparar as duas versões; fica a melhor | |
| F16 latch no dispatcher e `countdown` no `ClientHandler` → **ENTREGA J** | C13 os outros 3 decisores |
| | C14 confirmação de consumo; C15 testes do latch → **ENTREGA K** |

### Ponto 4 · Juntos, teste da fase 7 (até sáb 13 dez; entrega no Moodle a 14 dez, 09:00)

- [ ] O cenário dos slides: sensor de luz, decisor e **duas** lâmpadas da sala. A ordem só sai da fila quando as **duas** confirmarem (ver na consola do servidor: latch 2 → 1 → 0).
- [ ] **Fechar uma lâmpada a meio:** o tópico **avança ao fim do tempo limite**, não fica parado para sempre.
- [ ] O tópico da sala e o do jardim avançam **cada um ao seu ritmo**.
- [ ] As 4 automações de 1.2 a funcionar.
- [ ] Testes do latch e de carga OK.
- [ ] **Cada um explica a parte do outro**, e os dois explicam o latch.

## 7. As entregas entre nós

Continua a regra: **uma entrega só conta quando o pull request está na `main` e o outro foi avisado.**

| Entrega | De → para | O que entrega | Fica desbloqueado |
|---|---|---|---|
| **H** | Fredson → Celso | F13 e F14: tópicos e dispatcher | o decisor recebe leituras através do tópico |
| **I** | Celso → Fredson | C12: o decisor da luz | Ponto 3 |
| **J** | Fredson → Celso | F16: o latch no dispatcher | as confirmações passam a contar |
| **K** | Celso → Fredson | C14 e C15: confirmações e testes | Ponto 4 |

**Se uma entrega atrasar:** o Celso pode testar o decisor com o servidor da fase 5 (ele envia ordens como o `OrderTestClient`). O Fredson pode testar os tópicos com clientes mínimos, fora do repositório, como nos F10 a F12.

## 8. O que cada um tem de perceber

| Conceito | Onde aparece | O que é preciso saber dizer |
|---|---|---|
| Produtor-consumidor | `Topic` | os `ClientHandler` **produzem** (publicam), a fila é o **recurso partilhado**, o dispatcher **consome** |
| Monitor | `Topic`, `ModifiedCountdownLatch` | um objeto com estado partilhado em que **todos** os acessos são `synchronized`, e onde as threads podem esperar por uma condição |
| `wait()` e `notifyAll()` | `Topic`, latch | `wait()` **larga o cadeado** e adormece até alguém fazer `notifyAll()`; ao acordar, volta a apanhar o cadeado. Só se chamam com o cadeado na mão (senão `IllegalMonitorStateException`) |
| `wait` **dentro de `while`**, nunca de `if` | `Topic`, latch | a thread pode acordar sem a condição ser verdadeira (outra thread apanhou o evento primeiro, ou um *spurious wakeup*). Ao acordar, volta a verificar |
| `notifyAll` vs `notify` | `Topic`, latch | `notify` acorda **uma** thread qualquer, que pode não ser a certa; `notifyAll` acorda todas e cada uma verifica a sua condição |
| Esperar sem gastar CPU | dispatcher com a fila vazia | `wait()` em vez de um ciclo a perguntar "já há?" (*busy waiting*) |
| Espera com tempo limite | `await(waitPeriod)` | `wait(tempoQueFalta)` num `while`, recalculando o tempo que falta a cada volta (`System.currentTimeMillis()`) |
| `InterruptedException` | `wait`, `await` | o que é uma interrupção e porque não se pode ignorar em silêncio |
| CountDownLatch | o nosso latch | um contador que começa em N; quem espera fica parado até chegar a 0. Porque o fazemos nós (enunciado, 2) |
| Check-then-act | `TopicManager` | "se o tópico não existe, cria-o" tem de ser atómico, senão duas threads criavam dois tópicos iguais |
| Uma thread por tópico | `TopicDispatcher` | cada tópico avança ao seu ritmo: uma lâmpada lenta da sala não atrasa o jardim |
| *Head-of-line blocking* | um tópico | dentro do **mesmo** tópico, um subscritor lento atrasa os eventos seguintes; é o preço da ordem FIFO, e o tempo limite limita-o |
| Não enviar com o cadeado na mão | dispatcher | percorrer uma **cópia** dos subscritores, como na fase 5 |
| Deadlock | dispatcher, `Topic`, `send` | nunca segurar dois cadeados ao mesmo tempo, ou segurá-los sempre pela mesma ordem; nunca ficar à espera de rede com um cadeado que outra thread precisa para nos desbloquear (o caso do `close()` do PR 21) |
| Sincronização só no recurso partilhado | servidor sim, cliente não | aula 04: *"A coordenação é sempre feita no recurso partilhado!"*. No servidor, o contador, a lista e o `out` de cada cliente são partilhados; em cada aparelho, cada coisa é usada por uma só thread |

Para estudar: Oracle Java Tutorials, *Concurrency* (secções *Guarded Blocks* e *Synchronization*); a documentação de `Object.wait` e `Object.notifyAll`.

## 9. Método de trabalho (o mesmo de sempre)

As regras de [09-tarefas-e-git](09-tarefas-e-git.md) e de [10-fases-4-e-5](10-fases-4-e-5.md) continuam iguais:

1. **Uma tarefa = uma branch = um pull request.** Os nomes das branches estão nas tabelas da secção 5.
2. **Ninguém faz push nem merge para a `main`.** Tudo entra por pull request, revisto pelo outro.
3. **Quem revê tem de conseguir explicar o código.**
4. **Antes de começar e antes de abrir o pull request: `git pull` da `main`.**
5. **Não mexer nos ficheiros do professor**, exceto os `TODO`.
6. **Não fazer o que não foi pedido.** Se o enunciado não diz, pergunta-se ao professor.
7. Mensagens de commit: `Classe: o que faz`, no presente, em português.

## 10. Dúvidas para o professor

Não se decidem sozinhas: registar a resposta em [07-duvidas](07-duvidas.md).

1. **O que é um tópico, e como se subscreve.** O enunciado diz que *"os atuadores devem subscrever um tópico e uma área adequados"*, mas o registo só leva tipo e área. Assumimos tópico = (canal, área) e subscrição automática no registo (todos os atuadores da área recebem as ordens da área, e cada um ignora as que não são para si). Está correto, ou espera uma mensagem de subscrição?
2. **A confirmação de consumo (fase 7).** O enunciado diz que os clientes *"confirmarem o seu consumo"*, mas não define a mensagem. Criamos uma classe própria para a confirmação de consumo, ou usamos a `ReceptionConfirmationMessage` (que o enunciado apresenta como extra da fase 8, para a execução)?
3. **Confirmações atrasadas.** Se uma confirmação chegar depois do tempo limite, já com outro evento à cabeça, não pode contar para esse. A confirmação deve levar a identificação do evento?
4. **Cliente que sai a meio.** Se um subscritor se desligar enquanto o latch espera por ele, o servidor deve descontá-lo logo, ou esperar pelo tempo limite?
5. **O tempo de espera pré-definido.** Há um valor esperado, ou fica à nossa escolha (numa constante)?
6. **Decisores por área.** Um decisor regista-se numa área (o registo obriga a isso). Está certo cada decisor tratar só da sua área?
