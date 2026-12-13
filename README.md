# IscoT · message broker para domótica

Projeto de Programação Concorrente e Distribuída (ISCTE, 2026/27). Grupo: Fredson Munguambe (111825) e Celso Mourinho (111914).

Sensores, decisores e atuadores ligam-se apenas ao servidor IscoT. Os sensores publicam leituras,
os decisores consomem as leituras da sua área e publicam ordens, e os atuadores consomem as ordens
da sua área. Cada par (tipo de evento, área) é um tópico com fila FIFO. No servidor só há uma thread por
cliente (`ClientHandler`): quem publica nunca espera; o `ClientHandler` de cada consumidor envia o
evento da cabeça ao seu cliente, recebe a confirmação, desce o `ModifiedCountdownLatch` desse
evento e espera pelos outros consumidores, com um prazo comum de 5 segundos. O primeiro a sair
da espera remove o evento da fila.

## Requisitos

JDK 8 ou superior, e Eclipse ou VS Code (com o Extension Pack for Java). Sem bibliotecas externas.

## Correr

As configurações estão em `launch/` (Eclipse: Run › Run Configurations) e em `.vscode/launch.json`
(VS Code: Run and Debug, Ctrl+Shift+D). Arrancar primeiro o servidor. Cada cliente recebe 4 argumentos: `endereço porto área tipo`. Áreas: `Kitchen`, `WC`,
`LivingRoom`, `BedRoom`, `Garden`. Tipos: `SENSOR`, `DECIDER`, `ACTUATOR`; o tipo tem de ser o da
aplicação (uma lâmpada é `ACTUATOR`), e um tipo que não existe é recusado.

| Configuração | Classe | Argumentos |
|---|---|---|
| 00 Servidor | `iscot.server.Server` | `8080` |
| 01 Sensor luz LivingRoom | `iscot.client.LightSensor` | `localhost 8080 LivingRoom SENSOR` |
| 02 Sensor temperatura LivingRoom | `iscot.client.TemperatureSensor` | `localhost 8080 LivingRoom SENSOR` |
| 03 Sensor humidade ar LivingRoom | `iscot.client.HumiditySensor` | `localhost 8080 LivingRoom SENSOR` |
| 04 Sensor humidade solo Garden | `iscot.client.GroundMoistureSensor` | `localhost 8080 Garden SENSOR` |
| 05 Lampada LivingRoom | `iscot.client.Light` | `localhost 8080 LivingRoom ACTUATOR` |
| 06 Ventilador LivingRoom | `iscot.client.Ventilator` | `localhost 8080 LivingRoom ACTUATOR` |
| 07 Ar condicionado LivingRoom | `iscot.client.AirConditioner` | `localhost 8080 LivingRoom ACTUATOR` |
| 08 Rega Garden | `iscot.client.Irrigation` | `localhost 8080 Garden ACTUATOR` |
| 09 Testes | `iscot.test.IscotTests` | nenhum |
| 10 Decisor luz LivingRoom | `iscot.client.LightingDecider` | `localhost 8080 LivingRoom DECIDER` |
| 11 Decisor ventilacao LivingRoom | `iscot.client.VentilationDecider` | `localhost 8080 LivingRoom DECIDER` |
| 12 Decisor temperatura LivingRoom | `iscot.client.TemperatureDecider` | `localhost 8080 LivingRoom DECIDER` |
| 13 Decisor rega Garden | `iscot.client.IrrigationDecider` | `localhost 8080 Garden DECIDER` |

Limiares dos decisores: luz abaixo de 500 lux liga a iluminação; humidade do ar acima de 60 % liga
a ventilação; humidade do solo abaixo de 30 % liga a rega; abaixo de 18 °C aquecimento, acima de
25 °C frio, entre os dois desligado.

## Estrutura

```text
src/iscot/
├── enums/        Areas, Type, AirConditioningMode (código base)
├── client/gui/   ícones e SensorControl (código base)
├── client/       sensores, atuadores, decisores, BrokerConnection e ActionHistory
├── common/       hierarquia de eventos e ConsumptionConfirmation
├── server/       Server, ClientHandler, Topic, TopicManager, ModifiedCountdownLatch
└── test/         IscotTests
```
