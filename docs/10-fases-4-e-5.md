# 10 · Fases 4 e 5: servidor, ligação e troca de eventos

O documento de trabalho das fases 4 e 5: **o que o enunciado pede, porque é que estas fases existem, como se ligam ao que já fizemos, quem faz o quê, o que cada um entrega ao outro e o que cada um tem de perceber.** Os passos de cada classe estão no comentário no topo dela, na branch `docs/fases-4-5-esqueletos`. **Ler a classe inteira antes de começar.**

> **Regra deste documento: só o que o enunciado pede.** Cada tarefa abaixo aponta para a frase do enunciado (versão 4, 2 nov 2026) ou dos slides que a justifica. Se não houver frase, não se faz. As dúvidas vão para o professor (ver o fim), não se resolvem a inventar.

## 1. O que o enunciado pede

| Fase | O enunciado diz | Em palavras simples |
|---|---|---|
| **4** | *"Criação do servidor e ligação inicial dos clientes: desenvolver uma funcionalidade inicial de ligação no modelo cliente-servidor."* | Há um programa servidor. Cada aparelho, ao arrancar, liga-se a ele e regista-se. |
| **5** | *"Troca de eventos entre clientes e servidor: desenvolvimento das classes necessárias ao envio de eventos, através de canais de objetos, e sua aplicação na comunicação entre o servidor e clientes."* | Os eventos que já existem passam a viajar pela rede, nos dois sentidos: sensor → servidor e servidor → atuador. |

As frases que definem **como** se faz:

| Onde | Frase | O que obriga |
|---|---|---|
| Enunciado, 1.1 | *"Cada cliente deve ter uma thread dedicada no servidor, que gere as interações com ele, incluindo (mas não limitado a) envio e receção de eventos."* | `ClientHandler`: uma thread por cliente |
| Enunciado, 1.2 | *"No arranque do cliente, este liga-se automaticamente ao servidor, indicando o seu tipo e a área da casa onde opera"* | `BrokerConnection`: ligar no arranque, sem botão |
| Enunciado, 2.1 | *"o cliente inscreve-se no servidor, que criará para ele um identificador de dispositivo, que deve ser único em todo o sistema."* | o **servidor** cria o id, e ele não se pode repetir |
| Enunciado, 2.1 | *"A área da casa, bem como o tipo de cliente devem ser enviados ao servidor aquando da ligação inicial. Se o tipo não existir a ligação é recusada."* | o `RegistrationEvent` é a primeira coisa enviada; tipo inválido → fechar a ligação |
| Enunciado, 1 | *"os clientes sensores apenas publicam eventos do tipo Sensor, os decisores consomem do tipo Sensor e publicam do tipo Highlevel, e os atuadores apenas consomem eventos Highlevel."* | o servidor verifica quem envia o quê |
| Enunciado, 2 | *"Todos os mecanismos de coordenação devem ser desenvolvidos pelo próprio grupo, não devendo ser usados os equivalentes disponibilizados nas bibliotecas padrão do Java."* | nada de `java.util.concurrent`: só `synchronized`, `wait` e `notifyAll` |
| Slides | *"Cada cliente apenas conhece o servidor a que se liga"* | os aparelhos não falam entre si |
| Slides | *"o servidor pode funcionar sem GUI"* | o servidor escreve na consola |
| Slides | *"após recebido o pedido, passa a estar estabelecida uma ligação conceptual entre o cliente e o servidor, em ambos os sentidos."* | depois do registo, o mesmo socket serve para enviar e para receber |
| Slides | *"comunicam com o servidor através de sockets, usando canais de objetos."* | `Socket`, `ObjectOutputStream` e `ObjectInputStream` |

### O que NÃO fazemos (porque o enunciado não pede)

- **Não há resposta ao registo.** O enunciado só fala do pedido. O servidor cria o id e guarda-o; o cliente não o recebe. Recusar é fechar a ligação. (Chegou a existir um `RegistrationReplyEvent` no plano: **foi retirado**.)
- **Não há tópicos nem filas** nestas fases. São da fase 6.
- **Não há decisores a sério.** São da fase 6.
- **Não há latch.** É da fase 7.

## 2. Porque é que estas fases existem

Até à fase 3, cada aparelho era um programa **isolado**: o sensor escrevia o evento na consola e as lâmpadas aplicavam ordens simuladas no `main`. Faltava o centro do projeto: o **message broker**, o servidor por onde passa tudo.

- **A fase 4 cria o centro e as ligações.** Sem ela não há sistema distribuído: há 8 programas que não se conhecem.
- **A fase 5 põe os eventos a viajar.** Sem ela, a ligação existe mas não leva nada.
- É aqui que entra **a concorrência a sério**: o servidor atende vários clientes **ao mesmo tempo**, cada um na sua thread, a partilhar dados (o contador de ids, a lista de clientes). É a matéria das aulas de threads e de `synchronized`.
- As fases 6, 7 e 8 (tópicos, latch, confirmações) assentam todas nisto. Se a fase 4 e a 5 estiverem bem, o resto é acrescentar.

## 3. A ligação com as fases 1 a 3

Nada do que fizemos se deita fora. Cada peça já estava preparada para isto:

| O que já existe | Fase | Para que serve agora |
|---|---|---|
| `Event implements Serializable` | 2 | os eventos podem ser transformados em bytes e enviados pelo socket. O IscotTests já testa a "ida e volta" num stream de objetos: é exatamente o que o socket vai fazer. |
| `RegistrationEvent` (área + tipo) | 2 | é a primeira mensagem de cada cliente (2.1). Já existe e não muda. |
| O pacote `iscot.common` | 2 | os eventos estão num pacote comum porque **o cliente e o servidor têm de ter as mesmas classes** para a desserialização funcionar. |
| `args[0]` e `args[1]` (`localhost 8080`) | 1 | até agora não eram usados. Agora são o endereço e o porto do servidor. |
| O callback dos sensores (`System.out.println(evento)`) | 3 | passa a ser `send(evento)`: o evento vai para o servidor em vez da consola. |
| `aplicarOrdem(...)` nos 4 atuadores | 3 | as ordens simuladas do `main` saem, e quem chama o `aplicarOrdem` passa a ser a thread que recebe da rede. Foi por isto que o separámos. |
| `ActionHistory` e os ícones com `invokeLater` | 1 e 3 | já são seguros quando chamados por outra thread que não a do Swing. A thread recetora pode usá-los sem mudar nada. |

## 4. Como tudo se liga

```text
   PROGRAMA DE CADA APARELHO                       PROGRAMA DO SERVIDOR (um só)
  ┌──────────────────────────┐                   ┌──────────────────────────────────────┐
  │ Light / LightSensor / …  │                   │ Server            (thread main)      │
  │   └─ BrokerConnection    │ ── socket TCP ──► │   accept() em ciclo; ids únicos      │
  │        (Celso)           │                   │   (Fredson)                          │
  └──────────────────────────┘                   │                                      │
                                                 │ ClientHandler #1  (thread própria)   │
         … um por aparelho …                     │ ClientHandler #2  (thread própria)   │
                                                 │   lê o registo e os eventos;         │
                                                 │   envia ao seu cliente (Fredson)     │
                                                 └──────────────────────────────────────┘
```

**O registo, passo a passo** (fase 4):

1. O aparelho faz `new Socket("localhost", 8080)`. No servidor, o `accept()` acorda, cria um `ClientHandler` para esse socket e arranca-o com `start()`. O `Server` volta logo ao `accept()`.
2. **Os dois lados** criam primeiro o `ObjectOutputStream` (com `flush()`) e **só depois** o `ObjectInputStream`. Ao contrário, ficavam os dois à espera um do outro: **deadlock**.
3. O aparelho envia `new RegistrationEvent(area, tipo)`.
4. O `ClientHandler` lê-o (`readObject()` bloqueia até chegar), valida o tipo e pede ao `Server` um id único (`synchronized`). Escreve na consola do servidor, por exemplo `[LivingRoom-ACTUATOR-3] registado`.
5. Se o tipo não existir (`DWC`, que o professor diz que "pode ser ignorado"), o servidor escreve o motivo e **fecha a ligação**.

**A troca de eventos** (fase 5):

- **Sensor → servidor:** o sensor envia o seu `SensorEvent`; o `ClientHandler` dele recebe-o e escreve-o na consola do servidor.
- **Servidor → atuador:** o servidor envia uma ordem ao atuador; a thread recetora do aparelho chama o `aplicarOrdem` que já existe.
- Para provar o sentido servidor → atuador **antes** da fase 6, o servidor entrega cada ordem recebida aos atuadores da mesma área, e um cliente de teste (C11) faz de decisor. **Isto é só para testar a fase 5** e é substituído pelos tópicos na fase 6.

## 5. Quem faz o quê

**O Fredson faz o servidor (`iscot.server`). O Celso faz os clientes (`iscot.client`).** São os dois lados do mesmo socket. Com os contratos do Ponto 0 combinados, cada um escreve a sua parte sem esperar pelo outro.

### Fredson: o servidor

| # | Branch | Classe | O que faz | Pronta quando | Estado |
|---|---|---|---|---|---|
| F9 | `feature/server` | `Server` | `main` com o porto; `ServerSocket`; `accept()` em ciclo; um `ClientHandler` com `start()` por cliente; `nextDeviceId` `synchronized` | aceita vários clientes ao mesmo tempo; ids nunca repetidos (teste: 10 threads × 1000 ids) | **feito, a entrar por pull request** |
| F10 | `feature/client-handler-registo` | `ClientHandler`, parte 1 (fase 4) | streams pela ordem certa; ler o `RegistrationEvent`; validar o tipo; pedir o id; recusar = fechar | os 8 aparelhos aparecem na consola do servidor com ids diferentes; `DWC` é recusado e o servidor continua | por fazer |
| F11 | `feature/client-handler-eventos` | `ClientHandler`, parte 2 (fase 5) + lista de clientes no `Server` | ciclo de leitura; validar quem envia o quê (enunciado, 1); entregar as ordens aos atuadores da mesma área | as leituras dos sensores aparecem no servidor; as ordens do C11 chegam às lâmpadas certas | por fazer |
| F12 | `feature/client-handler-eventos` | `ClientHandler`, parte 3 | `send` `synchronized`; `finally` que tira o cliente da lista e fecha o socket | fechar um aparelho não deita o servidor abaixo | por fazer |

### Celso: os clientes

| # | Branch | Classe | O que faz | Pronta quando | Estado |
|---|---|---|---|---|---|
| C7 | `feature/broker-registo` | `BrokerConnection`, parte 1 (fase 4) | abrir o `Socket` com `args[0]` e `args[1]`; streams pela ordem certa; enviar o `RegistrationEvent`; sem servidor, mensagem clara | regista-se num servidor a correr; sem servidor não há stack trace | por fazer |
| C8 | `feature/broker-registo` | os 8 aparelhos | logo a seguir a ler a área, criar a `BrokerConnection` e registar (nos ficheiros do professor, é onde estão os `TODO`) | os 8 aparecem na consola do servidor | por fazer |
| C9 | `feature/broker-eventos` | `BrokerConnection`, parte 2 (fase 5) | `send` `synchronized`; thread recetora que entrega os eventos ao aparelho por um callback; ligação caída → mensagem clara | envia e recebe sem misturar bytes | por fazer |
| C10 | `feature/broker-eventos` | sensores e atuadores | sensores: `println` → `send`; atuadores: saem as ordens simuladas, e a thread recetora chama o `aplicarOrdem` | o sensor envia; as lâmpadas aplicam ordens vindas da rede | por fazer |
| C11 | `feature/cliente-teste-ordens` | `iscot.test.OrderTestClient` | regista-se como `DECIDER` e envia ordens de luz com pausas. **Ferramenta de teste**, sai na fase 6 | as duas lâmpadas da sala acendem e apagam; uma lâmpada da cozinha não reage | por fazer |

Tipos no registo: sensores → `SENSOR`; `Light`, `Ventilator`, `AirConditioner`, `Irrigation` → `ACTUATOR`; o cliente de teste → `DECIDER`. O tipo é fixo em cada programa, como no código base do professor.

## 6. O roteiro

```mermaid
flowchart TD
  P0["PONTO 0 · juntos<br/>combinar os contratos"]
  P0 --> F9["Fredson · F9<br/>Server (feito)"]
  P0 --> C7["Celso · C7 e C8<br/>BrokerConnection: ligar e registar;<br/>os 8 aparelhos registam-se"]
  F9 --> F10["Fredson · F10<br/>ClientHandler: registo"]
  F10 -- "ENTREGA D" --> P1
  C7 -- "ENTREGA E" --> P1["PONTO 1 · juntos<br/>teste da fase 4"]
  P1 --> F11["Fredson · F11 e F12<br/>ClientHandler: eventos e envio seguro"]
  P1 --> C9["Celso · C9 e C10<br/>BrokerConnection: enviar e receber;<br/>sensores enviam, atuadores recebem"]
  C9 --> C11["Celso · C11<br/>cliente de teste de ordens"]
  F11 -- "ENTREGA F" --> P2["PONTO 2 · juntos<br/>teste da fase 5"]
  C11 -- "ENTREGA G" --> P2
```

### Ponto 0 · Juntos, antes de começar (cerca de 30 min)

Combinar os contratos, para cada um poder escrever a sua parte sem esperar pelo outro:

| Contrato | Valor combinado | Porque importa |
|---|---|---|
| Porto | `8080` | os aparelhos já recebem `localhost 8080 <área>` |
| Ordem dos streams | **primeiro** `ObjectOutputStream` + `flush()`, **depois** `ObjectInputStream`, nos dois lados | evita o deadlock do cabeçalho |
| Primeiro objeto enviado | um `RegistrationEvent` (área + tipo) | enunciado, 2.1 |
| Resposta ao registo | **nenhuma**; recusa = o servidor fecha a ligação | o enunciado não prevê resposta |
| Tipos válidos | `SENSOR`, `DECIDER`, `ACTUATOR`; `DWC` é recusado | enunciado, 2.1; o professor diz que o `DWC` "pode ser ignorado" |
| Envio | `send` `synchronized`, nos dois lados | duas threads a escrever no mesmo stream misturam os bytes |
| Bibliotecas | nada de `java.util.concurrent` | enunciado, 2 |

Registar o que ficou combinado em [03-decisoes](03-decisoes.md).

### Etapa 1 · Fase 4, em separado (até dom 30 nov)

| Fredson | Celso |
|---|---|
| F9 `Server` (feito) | C7 `BrokerConnection`: ligar e registar |
| F10 `ClientHandler`: registo → **ENTREGA D** | C8 os 8 aparelhos registam-se → **ENTREGA E** |

O Celso pode começar já: escreve contra o contrato do Ponto 0 e testa assim que a ENTREGA D estiver na `main`.

### Ponto 1 · Juntos, teste da fase 4

- [ ] `git pull` da `main` nos dois PCs; compila; `09 Testes` todo OK.
- [ ] `00 Servidor`, depois o cenário da sala (sensor de luz e as duas lâmpadas): aparecem 3 ids diferentes na consola do servidor.
- [ ] Os 8 aparelhos ao mesmo tempo: 8 ids diferentes.
- [ ] Um registo `DWC`: o servidor recusa, fecha essa ligação e continua a aceitar os outros.
- [ ] Um aparelho sem o servidor ligado: mensagem clara, sem stack trace.
- [ ] Lançar um segundo servidor: "porto ocupado".
- [ ] **O Celso explica o `Server` e o `ClientHandler`; o Fredson explica a `BrokerConnection`.**

### Etapa 2 · Fase 5, em separado (até sáb 6 dez, com a fase 6)

| Fredson | Celso |
|---|---|
| F11 `ClientHandler`: ciclo de eventos, validação, entrega aos atuadores da área | C9 `BrokerConnection`: `send` e thread recetora |
| F12 envio seguro e saída limpa → **ENTREGA F** | C10 sensores enviam, atuadores recebem |
| | C11 cliente de teste de ordens → **ENTREGA G** |

### Ponto 2 · Juntos, teste da fase 5

- [ ] Mexer o slider do sensor de luz: a leitura aparece na consola do servidor.
- [ ] Servidor + 2 lâmpadas da sala + `10 Cliente de teste de ordens`: as duas lâmpadas acendem e apagam ao mesmo tempo, com histórico.
- [ ] Uma lâmpada da cozinha ligada ao mesmo tempo **não** reage.
- [ ] Fechar uma lâmpada a meio: o servidor continua.
- [ ] Já não há ordens simuladas no `main` de nenhum atuador.
- [ ] **Cada um explica duas classes do outro.**

## 7. As entregas entre nós

Continua a regra das fases 1 a 3: **uma entrega só conta quando o pull request está na `main` e o outro foi avisado.**

| Entrega | De → para | O que entrega | Fica desbloqueado |
|---|---|---|---|
| **D** | Fredson → Celso | F9 e F10: um servidor que aceita e regista clientes | o Celso testa a `BrokerConnection` contra um servidor a sério |
| **E** | Celso → Fredson | C7 e C8: os 8 aparelhos registam-se | o Fredson testa o F10 com aparelhos reais; Ponto 1 |
| **F** | Fredson → Celso | F11 e F12: o servidor recebe eventos e entrega as ordens | as lâmpadas reagem a ordens da rede |
| **G** | Celso → Fredson | C9, C10 e C11: aparelhos que enviam e recebem; o cliente de teste | Ponto 2; a seguir, a fase 6 |

**Se uma entrega atrasar:** quem espera não fica parado. O Celso pode testar a `BrokerConnection` com o `Server` da branch `feature/server`. O Fredson pode testar o `ClientHandler` com um cliente mínimo (um `Socket` que envia um `RegistrationEvent`).

## 8. O que cada um tem de perceber

Os dois têm de saber explicar **tudo** na discussão final, não só a sua parte.

| Conceito | Onde aparece | O que é preciso saber dizer |
|---|---|---|
| `ServerSocket` e `accept()` | `Server` | o `accept()` **bloqueia** até um cliente se ligar e devolve um `Socket` só para esse cliente |
| `Socket` | `BrokerConnection`, `ClientHandler` | é o fio entre um cliente e o servidor; serve nos dois sentidos |
| Thread por cliente | `Server`, `ClientHandler` | `accept()` e `readObject()` bloqueiam: com uma só thread, o servidor ficava preso num cliente e não atendia os outros (enunciado, 1.1) |
| `start()` vs `run()` | `Server` | `start()` cria uma thread nova; `run()` correria o handler na thread main e o servidor deixava de aceitar ligações |
| Streams de objetos e serialização | os dois lados | `writeObject` transforma o objeto em bytes; `readObject` cria um objeto novo igual; as classes têm de ser `Serializable` e existir nos dois lados (`iscot.common`) |
| Ordem dos streams e deadlock | os dois lados | o construtor do `ObjectInputStream` espera o cabeçalho do outro lado: se os dois criarem o input primeiro, esperam um pelo outro para sempre |
| Race condition | `Server.nextDeviceId` | `contador++` são três operações (ler, somar, escrever); duas threads podem dar o mesmo id. Sem `synchronized`, o nosso teste perde cerca de 2000 ids em 10000 |
| `synchronized` e monitor | `nextDeviceId`, `send`, lista de clientes | só uma thread de cada vez tem o cadeado do objeto; as outras esperam |
| Estado partilhado vs confinado | `Server` vs `ClientHandler` | o contador e a lista são partilhados (precisam de cadeado); o socket de cada handler só é lido pela sua thread |
| Envio concorrente no mesmo stream | `send` | se duas threads escreverem ao mesmo tempo, os bytes de dois objetos misturam-se (`StreamCorruptedException`) |
| Thread recetora e callback | `BrokerConnection` | o `readObject()` bloqueia: não pode ser a main nem a thread do Swing (a janela congelava); uma thread própria lê e entrega o evento ao aparelho |
| Confinamento ao Swing (`invokeLater`) | `ActionHistory`, ícones | só a thread do Swing mexe na janela; as outras pedem-lhe com `invokeLater` |
| Fim da ligação | os dois lados | quando o outro lado fecha, o `readObject()` lança exceção (`EOFException`, `SocketException`): trata-se num `finally`, sem rebentar |
| Polimorfismo e `instanceof` | `ClientHandler` | o servidor recebe um `Event` e pergunta-lhe o que é, para validar quem envia o quê |

Para estudar: Oracle Java Tutorials, trilhos *Custom Networking* (sockets) e *Concurrency* (threads, `synchronized`, `wait`/`notifyAll`); `ObjectOutputStream` e `ObjectInputStream` na documentação da API.

## 9. Método de trabalho (o mesmo das fases 1 a 3)

As regras de [09-tarefas-e-git](09-tarefas-e-git.md) continuam iguais:

1. **Uma tarefa = uma branch = um pull request.** Os nomes das branches estão nas tabelas da secção 5.
2. **Ninguém faz push para a `main`.** Tudo entra por pull request, revisto pelo outro. Também os documentos e os PDFs.
3. **Quem revê tem de conseguir explicar o código.** Se não consegue, pergunta no pull request antes de aprovar.
4. **Antes de começar e antes de abrir o pull request: `git pull` da `main`.**
5. **Não mexer nos ficheiros do professor** (`iscot.enums`, `iscot.client.gui`), exceto os `TODO` de `HumiditySensor` e `Ventilator`: ligar e registar (fase 4) e, no `Ventilator`, receber do servidor (fase 5).
6. **Não fazer o que não foi pedido.** Se o enunciado não diz, não se faz; pergunta-se ao professor.
7. Mensagens de commit: `Classe: o que faz`, no presente, em português.

O passo a passo de cada tarefa (criar a branch, commit, push, pull request, revisão, merge) é o de [09-tarefas-e-git](09-tarefas-e-git.md), secção "Passo a passo de uma tarefa".

## 10. Dúvidas para o professor

Não se decidem sozinhas: registar a resposta em [07-duvidas](07-duvidas.md).

1. **O tipo como argumento.** O fim da secção 2.1 mostra `java iscot { IP PORT AreaDispositivo TipoDispositivo }`. O tipo deve ser um 4.º argumento? Nós seguimos o código base: um programa por aparelho, com o tipo fixo e 3 argumentos.
2. **O id no cliente (fase 8).** A `ReceptionConfirmationMessage` leva o `deviceId`, enviado pelo atuador. O atuador tem de saber o seu id? Se sim, como o deve receber, se o enunciado não prevê resposta ao registo?
3. **A proibição de `java.util.concurrent`** inclui as coleções concorrentes (por exemplo `ConcurrentHashMap`)? Assumimos que sim.
4. **Envio concorrente.** Para proteger o socket quando várias threads enviam ao mesmo cliente, usamos `send` `synchronized`. É a solução esperada?
