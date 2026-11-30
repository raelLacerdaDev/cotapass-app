# Interface nativa de lançamento

## Arquitetura e conceitos KMP aplicados

A interface usa o protótipo React fornecido como referência visual. Android apresenta as telas em Jetpack Compose com Navigation 3. iOS usa SwiftUI com NavigationStack. Os ViewModels compartilhados fornecem os dados e recebem as ações das telas.

| Tela | Interface |
| --- | --- |
| Minhas Viagens | Busca em cápsula, capas ilustrativas para destinos correspondentes, indicador de cota e ação de nova viagem. |
| Minha viagem | Cartão de cota em destaque, barra de progresso, imposto estimado, filtros e cartões com a foto dos comprovantes salvos. |
| Scanner | Visor para a foto, câmera e galeria, progresso da leitura e revisão manual. |
| Detalhes da nota | Comprovante, painel de valores, classificação e simulação do impacto na cota. |
| Ajustes | Seções para moeda e PTAX, aparência, modalidade, alertas e guia. |

A barra inferior reúne **Viagens**, **Resumo** e **Ajustes**. Ela aparece nos destinos principais. O resumo usa a viagem escolhida durante a sessão ou a primeira viagem disponível na lista. Sem viagens, orienta a voltar à lista. Scanner e detalhe entram na pilha da viagem e voltam ao mesmo resumo. Nova viagem, Moeda e PTAX, Novo filtro personalizado, Guia Alfandegário e Resumo Declaração e-DBV abrem como folhas.

O pacote de ícones fornece a marca para o launcher Android e o catálogo iOS. As capas são ilustrativas e só aparecem para destinos correspondentes. Destinos sem capa usam um fundo Night Sky. A lista de notas usa a foto que o viajante salvou. Os dados de exemplo e controles de demonstração pertencem à apresentação de referência.

## Análise de snippets linha a linha

### 1. Navegação principal e rotas de trabalho

Arquivos `androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/trips/TripsNavigation.kt` e `iosApp/iosApp/ContentView.swift`.

| Trecho | O que acontece |
| --- | --- |
| `activeTripId` | Guarda a seleção atual para a aba Resumo. O seletor confere se a viagem ainda existe. |
| `SelectedTrip(id)` ou `.selected(id)` | Abre o resumo tipado com o ID escolhido. O ViewModel observa os dados atuais pelo Room. |
| `EmptySummary` ou `.emptySummary` | Oferece uma ação para abrir a lista quando ainda não há uma viagem disponível. |
| `primaryScreen` e a seleção da barra no Compose | Ligam o estado selecionado à rota ativa. A barra ocupa espaço próprio nos destinos com rolagem. Scanner e detalhe usam a tela inteira. |
| `ReceiptScanner(tripId, ...)` e `.receiptDetail(...)` | Empilham uma rota de trabalho, preservando o retorno ao resumo. |

### 2. Proporção da cota e prévia da nota

Arquivos `shared/src/commonMain/kotlin/com/cotapass/core/database/ReceiptDao.kt` e `shared/src/commonMain/kotlin/com/cotapass/feature/receipts/ui/TripReceiptsViewModel.kt`.

| Trecho | O que acontece |
| --- | --- |
| `observeQuotaTotals(ReceiptCategory.QUOTA)` | Observa uma projeção agrupada por viagem. A consulta inclui apenas compras sujeitas à cota. |
| `combine(repository.observeAll(), quotaUsage)` | Recalcula os cartões sempre que as viagens ou as classificações das notas mudam. |
| `quotaLimitUsdCents` | Fornece o mesmo limite usado pelo resumo. A proporção serve à barra gráfica. O imposto é calculado em centavos inteiros no domínio. |
| `readPreview(id)` | Pede ao repositório a foto da nota vinculada à viagem ativa. A interface carrega a prévia ao compor o cartão e usa dimensões menores na lista. |
| `QuotaMetric` | Permite destacar os valores por seu significado, mantendo os rótulos atuais para o extrato e para os leitores de tela. |

## Onde consultar na documentação oficial

| Fonte | Seção e termos de busca |
| --- | --- |
| Android Developers | **Navigation 3**, seções sobre back stack e Dialog scenes. Busque `NavDisplay`, `NavKey` e `DialogSceneStrategy`. |
| Android Developers | **Bottom sheets**. Busque `ModalBottomSheet` e `rememberModalBottomSheetState`. |
| Apple Developer | **NavigationStack**, **View.safeAreaInset** e **View.presentationDragIndicator**. |
| Apple Developer | **App icons** e **Configuring your app icon**. Busque `AppIcon` e **Asset catalog**. |
| Touchlab SKIE | **Flows**. Busque `AsyncSequence` e `for await`. |

## Desafio de entrevista técnica

**Pergunta.** Como garantir que os cartões de viagem atualizem a proporção da cota após reclassificar uma nota, sem carregar todas as fotos ou duplicar a regra do imposto?

**Resposta modelo.** Eu observaria uma consulta agrupada da categoria que entra na cota e combinaria a projeção com as viagens. Reutilizaria o teto do domínio para calcular a proporção gráfica. O cálculo do imposto continuaria no resumo. As fotos seriam carregadas separadamente, apenas nas linhas que precisam exibi-las.

## Validação

```sh
./gradlew :androidApp:assembleDebug :shared:iosSimulatorArm64Test :shared:compileKotlinIosArm64
```

Os 28 testes compartilhados passaram. O roteiro no emulador Android e no simulador iOS percorreu as três abas, o detalhe da nota, o visor do scanner e as folhas de nova viagem, moeda, guia e extrato. A inspeção visual conferiu as capas, os indicadores de cota e a navegação inferior.

## Comparação visual com o protótipo

A referência desta revisão é a pasta exportada do Google AI Studio. O layout, as variantes e os estados vêm de `src/App.tsx`. A tipografia, a animação do visor e o tratamento de movimento reduzido vêm de `index.html` e `src/index.css`. As capturas do React foram feitas em uma cópia temporária. A moldura de apresentação web mede 375 × 812 px. O mostruário alterna entre uma fileira e várias linhas a partir do breakpoint de 2020 px, mantendo as dimensões de cada moldura. No aplicativo, a interface ocupa a área útil definida pelo sistema, usa 16 dp/pt de margem lateral nas telas principais e centraliza o conteúdo em uma coluna de até 600 dp/pt em janelas largas.

| Tela ou modal | Comparação e decisões |
| --- | --- |
| Minhas Viagens | Título editorial, ação de criação, divisor ondulado e busca em cápsula. As capas ficam mais baixas e recebem destino e período, com uma ação de exclusão independente. O medidor lê a cota real e o cartão mantém o título informado na criação. |
| Minha viagem | Voltar e abrir o scanner ficam no cabeçalho junto ao título. O destino aparece em cápsula com rolagem junto ao conteúdo. O herói usa gradiente de três cores, valor utilizado em destaque, barra de cota e imposto. Os valores complementares, a origem e a data da cotação ficam sob **Ver valores e cotação**. Busca e filtros em cápsulas ficam à frente dos cartões de notas. |
| Scanner | O visor tem superfície neutra na espera e fundo escuro com cantos azuis após selecionar a foto. O feixe de 2,8 s ocupa a fase de leitura. O texto de progresso, o cancelamento, a câmera, a galeria e a revisão são interações nativas. |
| Detalhes da nota | O arco enquadra a foto preservando a leitura do comprovante real. Os botões de classificação exibem qual opção foi escolhida. Os painéis de total e impacto usam os valores da nota e do cálculo existente. |
| Ajustes | Grupos de moeda, aparência, viagem, alertas e guia. A consulta oficial, a data e a última atualização ficam em uma seção expansível nos ajustes. O tema padrão do sistema continua disponível. |
| Nova viagem | Folha com título, destino, modalidade, moeda e seleção de datas nos controles nativos. Rolagem e área de teclado preservam as ações do formulário. |
| Novo filtro | A folha parte do botão **+** na faixa horizontal e mantém os campos de palavra-chave e mínimo em USD. O botão permanece visível durante a rolagem horizontal. O filtro criado volta selecionado no resumo. |
| Moeda e PTAX | A folha preserva a escolha de moeda de exibição, a cotação manual e sua data. Ganha margem lateral alinhada às telas. |
| Guia Alfandegário | Folha rolável com as regras publicadas, links oficiais e data de revisão do conteúdo. |
| Resumo Declaração e-DBV | Prévia com os dados registrados e a ação de compartilhar o TXT no sistema. O atalho vive no resumo da viagem. |

Os cartões editoriais no tema escuro usam fundo azul-ardósia e texto claro, como na referência. As cores principais são `#F8F6F0` e `#121720` no fundo, `#1B365D` e `#8AB8F0` no destaque e `#E5B8A8` com `#5E2816` nos avisos. Uma instância semibold da Fraunces fornecida aproxima os títulos do peso da referência. O texto usa Plus Jakarta Sans. Ícones de traço são vetores no Android e SF Symbols no iOS. As áreas de toque dos novos controles têm no mínimo 48 dp no Android e 44 pt no iOS. Conteúdo com fonte ampliada pode ocupar mais linhas, e a lista de viagens inteira pode rolar. A navegação e as transições das folhas usam o sistema de cada plataforma.

### Leitura dos trechos desta revisão

**Cabeçalho e filtros do Resumo**

| Linha ou expressão | Efeito |
| --- | --- |
| `NightSkyIconButton(icon: "viewfinder", label: "Adicionar nota")` | Desenha uma ação de cabeçalho compacta e expõe seu propósito aos recursos de acessibilidade. |
| `onAddReceipt(trip.currencyCode)` | Abre a rota de scanner com a moeda da viagem selecionada. O estado e o processamento seguem no ViewModel da rota. |
| `ScrollView(.horizontal)` e `horizontalScroll(rememberScrollState())` | Mantêm as opções em uma faixa, inclusive com texto ampliado ou filtros adicionais. |
| `activeFilterId == nil && filterMode == mode` | Um filtro nativo aparece selecionado quando nenhum filtro personalizado está ativo. A escolha usa a mesma fonte do restante da tela. |
| `accessibilityAddTraits(.isSelected)` e `FilterChip(selected = …)` | Exibem a seleção visual e disponibilizam o mesmo estado na árvore de acessibilidade. |

**Animação do visor**

| Linha ou expressão | Efeito |
| --- | --- |
| `state.phase == ScannerPhase.READING` ou `state?.phase == .reading` | A fase do OCR governa a presença do feixe. Os cantos continuam visíveis na revisão da foto. |
| `tween(1400)` com `RepeatMode.Reverse` | Cada percurso dura 1,4 s. O caminho completo leva 2,8 s e usa a escala de duração da animação do Compose. |
| `TimelineView(.animation)` sob `reading && !reduceMotion` | O SwiftUI atualiza o desenho somente durante a leitura e respeita a preferência Reduzir Movimento. |
| `Canvas` e `accessibilityHidden(true)` | O desenho fica na camada visual. O estado de leitura segue exposto no texto e nos controles do fluxo. |

Na documentação oficial, procure **Jetpack Compose > Accessibility > API defaults > Minimum touch target sizes** e **Jetpack Compose > Animation > Customize animations > infiniteRepeatable**. No Apple Developer, procure **SwiftUI > TimelineView**, **EnvironmentValues.accessibilityReduceMotion** e **Human Interface Guidelines > Buttons**.

**Pergunta de entrevista.** Como você incorporaria a animação de um protótipo a um fluxo de OCR compartilhado entre Android e iOS?

**Resposta modelo.** Eu faria o ViewModel emitir a fase de leitura como parte do estado. Cada UI usaria essa fase para iniciar e encerrar uma animação local, respeitando a opção de reduzir movimento. O cancelamento continuaria sendo um evento do ViewModel. Assim, o desenho comunica o estado real mesmo se a leitura terminar rapidamente, falhar ou for cancelada.

### Resultado da revisão visual

Foram comparadas as cinco telas e as cinco folhas do React com as capturas nativas. A comparação revelou diferenças de peso tipográfico, altura dos cartões e acesso ao scanner e aos filtros. A revisão também corrigiu a área de toque da capa no iOS, que podia interceptar a busca.

A compilação Android e os 28 testes compartilhados passaram. O roteiro Android abriu as telas e folhas e conferiu o acesso aos dados da PTAX. Em 360 dp com fonte a 140%, o roteiro abriu Nova viagem, Resumo e Scanner. No simulador iOS, três testes passaram, cobrindo criação e filtro, Dynamic Type no nível de acessibilidade e navegação com um recibo existente. As capturas nativas usam os dados de teste de cada plataforma.
