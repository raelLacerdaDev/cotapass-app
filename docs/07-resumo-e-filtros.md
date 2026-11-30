# Etapa 7 — Minha viagem, resumo da cota e filtros

## Arquitetura e conceitos KMP aplicados

A rota **Minha viagem** usa a modalidade da própria viagem. A modalidade padrão de Ajustes continua servindo ao cadastro de novas viagens. A feature `trips` concentra a regra de cota em Kotlin puro. A feature `receipts` reúne a apresentação do resumo com as notas que já observa pelo Room. O ViewModel compartilhado aplica `combine` ao fluxo de notas da viagem, às preferências de exibição e aos filtros salvos. Uma alteração de qualquer fonte gera um novo estado. Uma atualização de dados mantém a busca e a seleção atuais.

O resumo usa todos os valores em USD registrados na viagem. A lista visível calcula um subconjunto do mesmo estado. A busca verifica estabelecimento, moeda original e classificação, ignorando maiúsculas e minúsculas. Ela pode ser combinada com um filtro integrado ou personalizado. Se um filtro personalizado tiver palavra-chave e valor mínimo, ambos precisam corresponder. O limite é inclusivo.

O modal segue MVI. `NewReceiptFilterEvent` descreve as alterações nos campos e a ação de salvar. `NewReceiptFilterState` mantém o rascunho, as mensagens e o bloqueio durante a gravação. O efeito `Saved(id)` sai por `Channel` depois que o DataStore confirma a escrita. A interface fecha o modal e seleciona o filtro pelo ID, inclusive se a emissão do DataStore chegar logo depois. O Compose coleta o estado com `collectAsStateWithLifecycle`. No SwiftUI, cada apresentação do modal tem seu próprio escopo e o SKIE expõe os fluxos ao `for await`, além do efeito tratado com `onEnum(of:)`.

A coleção de filtros é local ao app e pode ser usada em qualquer viagem. Room continua armazenando viagens e notas. Os filtros usam a instância de DataStore Preferences que o Koin já fornece à feature de Ajustes. O tema, a busca e a seleção têm ciclos de vida diferentes. O tema e os filtros salvos persistem no DataStore. A busca e o filtro selecionado pertencem à sessão da rota.

### Regra de cota e câmbio

A Receita Federal estabelece US$ 1.000 de cota para entrada por via aérea ou marítima e US$ 500 para as demais vias. O CotaPass modela as modalidades aérea e terrestre. A alíquota de 50% se aplica ao excedente da cota. A Receita também define condições para bens de uso ou consumo pessoal e limites quantitativos. O app usa a classificação informada na nota e apresenta uma estimativa para bagagem acompanhada. A disponibilidade legal da cota, os limites quantitativos, as regras próprias de lojas francas e a apuração da declaração ficam fora deste cálculo. [Receita Federal — Cota de isenção, Duty Free e bagagem tributável](https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/entrada-no-brasil/cota-de-isencao-duty-free-e-bagagem-tributavel) [Receita Federal — Bens a declarar, tributação e cálculo do imposto](https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/entrada-no-brasil/bens-a-declarar-tributacao-e-calculo-do-imposto)

A soma, o limite, o excedente e o imposto estimado são calculados em centavos de dólar. Um excedente ímpar gera meio centavo de imposto, que o app arredonda para cima nesse caso. A preferência de alerta controla a mensagem inclusiva a partir dos 80%. A barra mostra a proporção usada e tem máximo visual de 100%. O valor do excedente expressa o que passou do limite.

USD permanece visível. Ao escolher BRL, o resumo mostra o equivalente pela PTAX oficial quando há cache. Sem cache, usa a cotação manual. A origem e a data de referência aparecem no resumo, assim como a última atualização da cotação oficial. Ao escolher EUR, usa a taxa manual em euros por US$ 1, configurada separadamente em **Moeda e PTAX**. Se a taxa da moeda escolhida estiver ausente, o equivalente fica indisponível e o app orienta como configurá-la. As taxas têm até quatro casas decimais e ficam disponíveis offline. Uma alteração de taxa só muda a apresentação. O valor em USD confirmado em cada nota permanece registrado. A [integração pós-MVP](11-ptax-oficial.md) explica como a consulta oficial atualiza o resumo.

## Análise de snippets linha a linha

### 1. Cálculo em centavos e arredondamento

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/trips/domain/TripQuota.kt`.

| Linhas | O que acontece |
| --- | --- |
| 11–13 | `total` soma os dois grupos com verificação de capacidade. `available` e `excess` retornam zero quando a diferença é negativa. |
| 14 | `excess / 2` dá os centavos inteiros. `excess % 2` acrescenta um centavo quando o resultado exato termina em meio centavo. |
| 15 | O uso é comparado em centavos ao limiar inclusivo de quatro quintos da cota. Isso evita arredondar a porcentagem antes da comparação. |
| 18–20 | A função recebe o modo da viagem e a lista completa de notas. As duas somas começam em zero. |
| 21–27 | Cada nota contribui para um único grupo com o equivalente gravado em USD. Bens marcados como isentos entram no total de compras e ficam fora da base da cota. |
| 28–29 | A modalidade define o limite em centavos. As somas e o limite dão origem ao modelo imutável `TripQuota`. |
| 32–38 | Para exibir outra moeda, o algoritmo separa o valor em blocos de 10.000 centavos e em resto. A mesma escala representa a taxa. A decomposição reduz o risco de exceder `Long` ao multiplicar dois valores grandes antes de dividir. |
| 39–47 | A soma protegida recompõe as partes inteiras. Somar meia unidade da escala antes de dividir arredonda o restante para o centavo mais próximo. Valores fora da faixa são sinalizados para a interface. |

### 2. Persistência atômica e fluxo de filtros

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/receipts/data/DataStoreReceiptFilters.kt`.

| Linhas | O que acontece |
| --- | --- |
| 13–15 | Koin injeta o DataStore. Cada versão emitida por `data` é convertida em uma lista a partir do conjunto de UUIDs. |
| 16–19 | O repositório converte preferências tipadas em modelos imutáveis e ordena pelo nome em minúsculas, com desempate por ID. |
| 21–26 | Uma chamada a `edit` atualiza em conjunto o índice, o nome e a palavra-chave. Uma segunda escrita opera sobre a versão mais recente do índice. |
| 27–29 | O mínimo é gravado como centavos de USD. Ausência do mínimo remove a chave, permitindo distinguir um filtro só por palavra-chave. |
| 32–39 | A exclusão retira ID e campos na mesma transação, preservando as demais preferências do DataStore. |
| 41–45 | O prefixo das chaves identifica o campo e o UUID identifica o filtro. Isso permite nomes repetidos sem sobrescrever registros. |

## Onde consultar na documentação oficial

| Fonte | Seção e termos de busca |
| --- | --- |
| Android Developers | **DataStore**, seções **Read from DataStore** e **Write to DataStore**. Busque `Preferences DataStore`, `edit` e `data`. |
| Android Developers | **Set up DataStore for KMP**, seção **Define the DataStore classes**. Busque `PreferenceDataStoreFactory` e `createWithPath`. |
| Kotlin Coroutines API | **kotlinx.coroutines.flow**, funções **combine** e **StateFlow**. Busque `most recently emitted values` e `conflation`. |
| Touchlab SKIE | **Flows** e **Sealed Classes**. Busque `AsyncSequence` e `onEnum(of:)`. |
| Apple Developer | **SwiftUI**, referências **ProgressView**, **View.sheet(isPresented:onDismiss:content:)** e **View.task(priority:_:)**. Busque apresentação de modal e cancelamento de tarefas associado à view. |

## Desafio de entrevista técnica

**Pergunta.** A aplicação observa notas pelo Room e preferências pelo DataStore. Como impedir que a edição da busca mude o imposto ou que a reconexão da tela dispare novamente a navegação ao fechar um formulário?

**Resposta modelo.** Eu manteria um fluxo com a lista completa para calcular a cota em centavos, independentemente de critérios visuais. A busca derivaria a lista visível a partir do estado publicado, combinada com o filtro selecionado. Usaria `StateFlow` para o estado que a UI precisa reconstruir e um `Channel` para a confirmação consumida uma vez. O efeito seria enviado após a persistência, levando o ID que a rota deve selecionar.

## Verificação automatizada

```sh
./gradlew :androidApp:assembleDebug :shared:iosSimulatorArm64Test
```

Os testes da etapa cobrem as duas modalidades, 80%, o limite exato, arredondamento, exclusão de uso pessoal da base, câmbio e valores extremos. Também cobrem busca com filtros combinados, validação do formulário e reabertura do DataStore.

A suíte KMP passou com 16 testes. O emulador Android confirmou o resumo aéreo, a validação do modal, a persistência do filtro após reabrir o app e sua remoção. No simulador iOS, um teste de interface confirmou o resumo aéreo, a validação e remoção do filtro criado e o fluxo de uma nota com foto. O módulo compartilhado também compilou para iPhone ARM64.
