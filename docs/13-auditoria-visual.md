# Auditoria visual do CotaPass

## Referência e método

O código da pasta exportada do Google AI Studio e os arquivos `prototipo-light.png` e `prototipo-dark.png` definem a referência. Cada moldura em `App.tsx` mede 375 × 812 px. As capturas fornecidas têm escala 2× e a área interna de cada moldura mede aproximadamente 351 × 788 px lógicos. As áreas do sistema são desenhadas pelo Android ou iOS. Os dados de Orlando, Lisboa e Ciudad del Este foram usados somente nos ambientes de teste.

| Tela | Divergência observada na implementação anterior | Correção aplicada |
| --- | --- | --- |
| Minhas Viagens | Cabeçalho sem subtítulo, divisor de duas curvas, ação sem ícone, cartão sem estado de seleção e percentual à direita | Fraunces de 26, subtítulo, divisor de cinco ondas, cápsula com ícone, borda de seleção e capa com metadados. Anel à esquerda com valores reais à direita. |
| Minha Viagem | Barra de progresso fina, imposto em tipografia de título, ações extras dentro do herói e filtros sem contagem | Herói com borda e gradiente de três cores, barra de 12, aviso terracota com inspeção no estado excedido, bloco de imposto e contagem nos filtros. Fotos das notas com selo e ícone de exclusão. |
| Adicionar Nota | Câmera e galeria como ações separadas, formulário escondido até escolher uma foto, ação de salvar depois do formulário | Visor tracejado com câmera e galeria dentro do mesmo painel, formulário e classificação visíveis, ação principal fixa no rodapé. A prévia recortada e o feixe aparecem após a seleção. |
| Detalhes da Nota | Cabeçalho duplicado, foto grande em uma moldura ao redor, painéis separados e ação de salvar rolável | Loja centralizada no cabeçalho, voltar e excluir laterais, divisor ondulado, arco de 200 × 190, painel único com divisores internos, rodapé fixo com salvar e exportar. |
| Ajustes | Grupos com títulos dentro dos cartões, consulta PTAX no primeiro bloco, aparência com seletor genérico | Subtítulo e divisor, cabeçalhos externos em caixa-alta, linhas com ícone, texto e valor, opções de viagem em controle segmentado e interruptores de aparência e alerta. A consulta oficial e o tema do sistema continuam disponíveis após os grupos. |

### Tokens extraídos do protótipo

| Elemento | Tokens |
| --- | --- |
| Fundo e cartões | Claro `#F8F6F0` e `#EFECE4`. Escuro `#121720` e `#1B2330`. Cartão selecionado `#DCE8F7` ou `#172B47`. |
| Ação e texto | `#1B365D` no claro e `#8AB8F0` no escuro. Tipografia principal `#10233E` ou `#EDF2F8`. Texto de apoio `#4A5565` ou `#A6B4C8`. |
| Herói do Resumo | Claro `#DCE8F7 → #E2ECFA → #E8F0FA`. Escuro `#172B47 → #15253D → #121D2F`. Contorno azul translúcido. |
| Alertas | Terracota `#E5B8A8` e `#5E2816`, variante de fundo escuro `#75402D`. Atenção de cota em dourado. |
| Tipografia | Fraunces semibold para títulos de 26 e valor principal de 31. Plus Jakarta Sans para rótulos, campos e navegação. Os controles acompanham o tamanho de texto do sistema. |
| Geometria | Margens de 16, busca de 40 na referência, capas de 98 e 92, raio de 22 nos cartões, 24 no herói, 20 no visor, 16 nas linhas de ajustes. |
| Movimento | Progresso com duração de 500 ms. Feixe com ciclo de 2,8 s durante a leitura. Folhas e retorno mantêm as transições de plataforma. |

O app registra o total pago e o equivalente em USD. Esses valores ocupam o painel do Scanner. A classificação e o impacto vêm do domínio e a imagem do comprovante vem do armazenamento local. O status visual da viagem é derivado das datas e a seleção vem da rota ativa. Os botões de demonstração, a barra externa do mostruário e as barras de sistema desenhadas pelo React pertencem à apresentação web.

## Arquitetura e guia de estudo

O estado de seleção e os tokens ficam na apresentação nativa. O ViewModel de Viagens combina a projeção do Room, as viagens e as preferências. O mesmo cálculo de cota fornece saldo e imposto, e a projeção formata os valores para apresentação. A rota do detalhe encaminha a exclusão ao MVI existente e usa o extrato do Resumo ao abrir a folha de exportação.

### Trechos linha a linha

| Trecho | Efeito |
| --- | --- |
| `combine(repository.observeAll(), quotaUsage, preferences)` | A lista recebe três fluxos. Alterar a PTAX ou reclassificar uma nota atualiza os cartões. |
| `TripQuota(limit, usedCents, 0)` | Reusa o cálculo de saldo e imposto para o total sujeito à cota do cartão. O total isento não entra nessa projeção. |
| `quota.excess.toDouble() / usedCents` | Divide apenas o desenho do anel, mantendo separadas a parcela dentro da cota e a parcela excedida. |
| `state.phase == ScannerPhase.READING` | Mostra o feixe apenas enquanto o OCR executa. |
| `safeAreaInset(edge: .bottom)` no SwiftUI e coluna com espaço ponderado em Compose | Reservam área para as ações fixas. Os dados continuam roláveis em tamanhos de texto ampliados. |
| `state.canReview` | Habilita a edição depois que o MVI abre a revisão. A apresentação do painel na espera usa o mesmo rascunho, com edição bloqueada. |

**Documentação oficial.** Android Developers, **Jetpack Compose > App layout > Layout containers**, **Animation > Customize animations**, **Accessibility > API defaults**. Apple Developer, **SwiftUI > safeAreaInset**, **UnevenRoundedRectangle** e **EnvironmentValues.accessibilityReduceMotion**.

**Pergunta de entrevista.** Como aproximar uma tela KMP de uma referência visual sem duplicar regras de cota e conversão em SwiftUI e Compose?

**Resposta modelo.** Eu exporia valores calculados e estados explícitos na apresentação compartilhada. As UIs traduziriam o estado em cor, forma e movimento com tokens equivalentes. A comparação visual usaria a mesma viagem, os mesmos recibos e capturas normalizadas na mesma escala. As regras de cálculo teriam testes independentes da renderização.

## Validação visual

Três rodadas de capturas compararam tela a tela os temas claro e escuro. Na primeira, o Android quebrou o título de Viagens e posicionou o limite da cota em outra linha. O teclado ainda ocupava a captura de Viagens no iOS. As rodadas seguintes ajustaram as medidas, fecharam o teclado antes da captura e conferiram o recorte do comprovante, a faixa de filtros e o rodapé. A miniatura do iOS ganhou um contêiner com dimensões estáveis enquanto lê o arquivo, para que a tarefa de carregamento possa começar mesmo antes da imagem aparecer.

O Android foi executado com viewport de 351 × 788 dp, correspondente à parte interna da moldura de referência. O iPhone simulado executou em 402 × 874 pt. As capturas iOS foram normalizadas para 351 × 788 no painel comparativo. Os insets reais afetam o deslocamento vertical em cada plataforma.

O extrato e-DBV abriu a partir do detalhe. O teste iOS abriu e cancelou a confirmação de exclusão. No Android, o roteiro acionou a inspeção dos itens de cota, percorreu a faixa horizontal e abriu o formulário de filtro. A compilação Android e os 28 testes do KMP passaram. As capturas documentam o estado excedido do Resumo e o estado inicial do Scanner. O movimento foi reproduzido a partir do código da referência. A conferência quadro a quadro da animação e a comparação visual dos demais modais ficam fora destas capturas.

As diferenças de conteúdo nos painéis vêm das preferências do ambiente de teste e dos campos que o aplicativo registra. No Scanner, as duas colunas mostram o valor original e o equivalente em USD. No detalhe, o selo identifica o comprovante salvo. A busca de Viagens aparece com o termo usado para selecionar as três viagens do cenário entre as demais viagens de teste.
