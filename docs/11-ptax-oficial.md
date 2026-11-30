# Pós-MVP — PTAX oficial e cache offline

## Arquitetura e conceitos KMP aplicados

Em **Ajustes → PTAX oficial USD/BRL**, selecione a data e toque em **Atualizar PTAX**. O seletor começa em hoje no fuso de Brasília. A consulta é acionada pelo usuário. O app mostra a taxa de venda, a data do boletim efetivamente usado e a última atualização no horário de Brasília.

O cliente Ktor usa OkHttp no Android e Darwin no iOS. Cada módulo de plataforma registra seu engine no Koin. `PtaxApi` constrói e interpreta a requisição em `commonMain`. O serviço público do Banco Central fornece o histórico diário em `CotacaoDolarPeriodo`. A consulta seleciona a cotação de venda e ordena os resultados do período pelo horário do boletim em ordem decrescente, pedindo uma linha. Se a data escolhida ainda estiver sem fechamento, a primeira linha válida é o fechamento anterior. A consulta começa em julho de 1994 para o período em real. [Banco Central do Brasil — Dólar comercial (venda e compra), cotações diárias](https://dadosabertos.bcb.gov.br/dataset/dolar-americano-usd-todos-os-boletins-diarios) · [Documentação do serviço PTAX](https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/documentacao) · [Ktor — Client engines](https://ktor.io/docs/client-engines.html)

As datas da consulta são tratadas em Kotlin compartilhado. No Android, o build usa desugaring para disponibilizar `java.time` também nas APIs 24 e 25. [Android Developers — Java 8+ API desugaring support](https://developer.android.com/studio/write/java8-support#library-desugaring)

O DataStore grava o último boletim consultado com sucesso, inclusive quando a consulta é histórica. A cotação manual continua disponível no modal **Moeda e PTAX**. Os fluxos do resumo observam as preferências e aplicam esta prioridade para BRL:

1. Última PTAX oficial salva.
2. Cotação manual USD/BRL, se ainda não houver cache oficial.
3. USD, com uma mensagem de indisponibilidade do equivalente em reais, quando não houver taxa.

Uma falha de rede, erro HTTP, resposta inválida ou período sem fechamento preserva os dados anteriores e o horário da última atualização. A moeda EUR continua usando sua taxa manual própria. As notas mantêm os valores em USD gravados na revisão. O resumo usa a PTAX como referência de apresentação.

## Análise de snippets linha a linha

### 1. Buscar e interpretar o fechamento

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/settings/data/PtaxApi.kt`.

| Trecho | O que acontece |
| --- | --- |
| `client.get(PTAX_PERIOD)` | A camada de dados consulta o host público por HTTPS. As datas aliased do OData usam o formato `MM-dd-yyyy` do serviço. |
| `encodedParameters.append("%24select", ...)` | Solicita apenas o valor de venda e o horário do boletim, mantendo a identificação desses campos independente de outros valores do JSON. |
| `encodedParameters.append("%24orderby", "dataHoraCotacao%20desc")` | Ordena pelo boletim mais recente. O BCB aceitou o espaço como `%20` na consulta do projeto. |
| `encodedParameters.append("%24top", "1")` | Pede apenas a primeira linha daquele intervalo. Para domingo, o intervalo inclui a sexta-feira e pode retornar o fechamento dela. |
| `check(response.status.value in 200..299)` | Respostas HTTP sem sucesso chegam ao fluxo de falha. Um array vazio, por sua vez, representa ausência de fechamento. |
| `LocalDate.parse(rawDate.take(10))` | Usa a data civil informada no boletim e valida se ela pertence ao intervalo solicitado. |
| `parts[2].trimEnd('0')` e `padEnd(4, '0')` | Leem a representação decimal sem passar por `Double`. Por exemplo, a resposta `5.54300` vira o inteiro `55_430` na escala utilizada pelo app. |

### 2. Preservar o cache quando uma atualização falha

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/settings/data/DataStoreOfficialPtaxRepository.kt`.

| Trecho | O que acontece |
| --- | --- |
| `source.closingOnOrBefore(...) ?: return null` | A fonte retorna o fechamento ou informa ausência. Em ambos os caminhos de falha ou ausência, a operação termina antes da edição. |
| `OfficialPtaxQuote(..., now().toEpochMilliseconds())` | Guarda separadamente a data do boletim e o instante em que a consulta foi concluída. O relógio injetável permite testar os dois valores. |
| `store.edit { ... }` | Grava taxa, data e atualização em uma única transação. As chaves de moeda, tema, EUR e cotação manual ficam intactas. |
| `Preferences.officialPtaxQuote()` | Reconstrói a cotação usando as três chaves. Uma instalação que só tem os campos manuais continua funcional. |
| `AppPreferences.brlRate` | Resolve a prioridade entre cache oficial e taxa manual. A mesma regra acompanha o resumo por `Flow`. |

## Onde consultar na documentação oficial

| Fonte | Seção e termos de busca |
| --- | --- |
| Banco Central do Brasil | **Dólar comercial (venda e compra) — cotações diárias**, seção **Dados e recursos**. Busque **Cotação do Dólar por período** e **PTAX v1**. |
| Ktor | **Client engines**, seção **Add an engine dependency**. Busque **OkHttp** e **Darwin**. |
| Ktor | **Timeout** e **Testing**. Busque `HttpTimeout`, `MockEngine` e `respond`. |
| Android Developers | **DataStore**, seções **Read from DataStore** e **Write to DataStore**. Busque `Preferences`, `data` e `edit`. |
| Kotlin | **kotlinx.serialization.json** e **kotlinx-datetime**. Busque `parseToJsonElement`, `JsonPrimitive.content` e `toLocalDateTime`. |

## Desafio de entrevista técnica

**Pergunta.** A pessoa consulta a PTAX no domingo, fecha o app e tenta atualizar na segunda-feira sem rede. Que dados você guardaria e como garantiria uma exibição consistente?

**Resposta modelo.** Eu persistiria em uma transação a taxa de venda, a data efetiva do boletim e o instante da consulta bem-sucedida. A interface exibiria os dois horários com rótulos distintos. Se a próxima consulta falhasse, o cache seria preservado com seu horário original. O app usaria a cotação manual enquanto não houvesse cache oficial.

## Verificação

```sh
./gradlew :androidApp:assembleDebug :shared:iosSimulatorArm64Test :shared:compileKotlinIosArm64
```

A consulta real no emulador Android e no simulador iOS retornou o boletim de **27/11/2026** ao atualizar para **29/11/2026**. Os dois apps mostraram a data da última atualização, mantiveram o cache após reabrir e aplicaram a taxa ao resumo. No Android, forcei nova consulta em modo avião e conferi a preservação do cache e da cotação manual. A suíte KMP passou com **28 testes**. A reabertura do DataStore, a falha HTTP, a resposta vazia e o fallback manual estão entre os cenários cobertos.
