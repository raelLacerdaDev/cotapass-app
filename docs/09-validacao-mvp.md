# Etapa 9 — Validação do MVP

## Ambiente

A rodada de validação de 29/11/2026 usa builds Debug, um emulador Android separado e um simulador de iPhone de testes. Use o [guia de build](build.md) para preparar o projeto. Selecione uma foto sintética que já esteja na biblioteca local do dispositivo. O scanner dessa versão sugere dados de demonstração e permite revisar os campos antes de gravar.

## Roteiro de regressão

1. Em Ajustes, alterne entre Claro e Escuro. Defina Terrestre como modalidade padrão e escolha BRL. Em Moeda e PTAX, informe `5,20` sem data e tente salvar. Confira o erro, selecione a data de referência e salve. USD pode ser selecionado para verificar os totais sem uma segunda linha de câmbio.
2. Em Nova viagem, tente salvar sem início. Confira a mensagem, informe título, destino e início, e salve. Minha viagem deve mostrar US$ 500,00 de limite para a entrada terrestre.
3. Selecione uma foto e salve uma nota de US$ 600,01 em **Entra na cota**. Cadastre uma segunda nota de US$ 150,00 em **Uso pessoal isento**. O resumo deve mostrar compras de US$ 750,01, excedente de US$ 100,01 e imposto estimado de US$ 50,01. Com a taxa manual de 5,20, o equivalente do imposto é R$ 260,05.
4. Abra Detalhes da nota para a compra de US$ 600,01. Confira a foto e selecione **Uso pessoal isento**. O impacto deve indicar que o imposto muda de US$ 50,01 para US$ 0,00. Volte ao resumo para conferir que o rascunho foi descartado. Abra o detalhe novamente, reaplique a classificação e salve. A cota usada deve ficar em zero e o total de uso pessoal em US$ 750,01.
5. Aplique uma busca que esconda as notas. Abra **Resumo Declaração e-DBV** e **Compartilhar .txt**. Confira que o arquivo contém as duas notas, o total de US$ 750,01 e imposto estimado de US$ 0,00. Feche o seletor nativo e o modal. Confirme a volta para Minha viagem.
6. Encerre o processo e reabra o app sem desinstalar. Busque a viagem, confira o total, a classificação e a foto. Em Ajustes, confira tema, modalidade, moeda e taxa. Abra o Guia Alfandegário pelo menu. A leitura do conteúdo embarcado funciona com a rede desligada. Os links externos dependem de conexão.
7. Repita os pontos essenciais com texto ampliado. Abra viagem, nota e Ajustes na ordem anunciada pelo leitor de tela. Confira os rótulos de busca, foto, barra de progresso, ação de exportar e mensagens de validação.

## Arquitetura e conceitos KMP aplicados

A suíte compartilhada exercita o cálculo em centavos, gravação e observação no Room, dados do DataStore e transições dos ViewModels. Os testes de interface validam as ligações que o código compartilhado não executa sozinho, como a navegação, o seletor de fotos, a árvore de acessibilidade e o compartilhamento. Reabrir o processo verifica a persistência que um simples retorno de tela não exercita.

### 1. Área de toque em SwiftUI

Arquivo `iosApp/iosApp/NightSky.swift`, estilo `NightSkyTextButtonStyle`.

| Trecho | O que acontece |
| --- | --- |
| `configuration.label` | Preserva o rótulo e o papel de botão da ação SwiftUI. |
| `.frame(minWidth: 44, minHeight: 44)` | Amplia o espaço disponível para tocar, inclusive quando o texto é curto. |
| `.contentShape(Rectangle())` | Dá a toda a região retangular a mesma área de interação. |
| `.foregroundStyle(.tint)` e `.opacity(...)` | Usa o tom do contexto e mostra os estados pressionado e desabilitado. |

Na lista de viagens, `AnyLayout` troca a disposição horizontal pela vertical nos tamanhos de acessibilidade. A ordem das ações permanece a mesma. [Apple Human Interface Guidelines — Buttons](https://developer.apple.com/design/human-interface-guidelines/buttons)

### 2. Semântica em Compose

Arquivos `androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/receipts/TripReceipts.kt` e `androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/trips/TripsScreens.kt`.

| Trecho | O que acontece |
| --- | --- |
| `LinearProgressIndicator(progress = { ... })` | O componente mantém a informação semântica do progresso e atualiza a barra a partir do estado compartilhado. |
| `semantics { contentDescription = "Proporção da cota usada" }` | Acrescenta o nome que identifica o significado da barra. |
| `LiveRegionMode.Polite` | Marca mensagens de erro para anúncio em uma pausa do leitor de tela. |
| `Modifier.fillMaxWidth().then(announcement)` | Acrescenta a região viva apenas quando o aviso é um erro. |

## Onde consultar na documentação oficial

| Fonte | Seção e termos de busca |
| --- | --- |
| Android Developers | **Test your app's accessibility**, seções **UI Automator Viewer** e **Automated testing**. Busque `semantics tree` e `TalkBack`. |
| Android Developers | **Semantics in Compose**, seção **Alerts and pop-ups**. Busque `liveRegion` e `LiveRegionMode.Polite`. |
| Apple Developer | **Performing accessibility audits for your app**, seção **Add audits to your UI tests**. Busque `XCUIApplication.performAccessibilityAudit(for:_:)`. |
| Apple Developer | **Performing accessibility testing for your app**. Busque `Larger Accessibility Sizes` e `VoiceOver`. |
| JetBrains Kotlin Multiplatform | **Test your multiplatform app** e **Direct integration**. Busque `iosSimulatorArm64Test` e `embedAndSignAppleFrameworkForXcode`. |

## Desafio de entrevista técnica

**Pergunta.** Todos os testes KMP passaram, mas a nota parece salva ao voltar da tela e desaparece ao reiniciar o app. Como investigaria?

**Resposta modelo.** Eu reproduziria a sequência no app instalado e encerraria o processo depois de receber a confirmação de gravação. Conferiria separadamente a linha no Room, a referência e o arquivo da foto e o estado que o ViewModel reconstrói pelo fluxo. Um teste com repositório fake cobre a transição MVI. Um teste com Room e arquivos reais cobre a persistência. O teste nativo de reabertura exercita também o caminho de armazenamento e a configuração de plataforma.

## Resultado da rodada

| Cenário | Android | iOS |
| --- | --- | --- |
| Build e testes | APK Debug compilado. | Projeto Xcode compilado para simulador iOS 26.3. O alvo compartilhado do iPhone ARM64 também compilou. |
| Viagem, recibos e fotos | Viagem terrestre com dois recibos. A foto de um comprovante foi conferida após encerrar e reabrir o app. | Viagem terrestre com recibo de demonstração de US$ 24,90. A viagem, a categoria e a foto foram verificadas após encerrar e reabrir. |
| Reclassificação, totais e extrato | Duas notas totalizaram US$ 750,01. Imposto estimado baixou de US$ 50,01 para US$ 0,00. Conferimos o `.txt`, a lista filtrada e o compartilhamento nativo. | US$ 24,90 passaram da cota para uso pessoal. Conferimos o total, o conteúdo apresentado no modal e o arquivo no seletor nativo. |
| Preferências, erros e retorno | Claro e Escuro, modalidade padrão, BRL e cotação de 5,20. Validamos início ausente, valor zero na nota e cotação sem data. Voltar pelo sistema descartou uma reclassificação ainda em rascunho. | Claro e Escuro, modalidade padrão, USD e erro de início ausente. Retorno após salvar, fechar o seletor e excluir a nota. |
| Funcionamento offline | Ajustes, notas, resumo, extrato e reabertura em modo avião, com Wi‑Fi e dados móveis desativados e sem rede padrão. | Persistência local, leitura do guia, seleção de foto da biblioteca local e exportação testadas no simulador. A indisponibilidade de rede do aparelho fica para a rodada em iPhone físico. |
| Acessibilidade | Conferência da árvore de acessibilidade, dos rótulos de progresso e foto e do detalhe com texto ampliado a 150%. | Auditoria em Minhas Viagens e Ajustes, além de busca e acesso a Ajustes em tamanho de acessibilidade. Após a correção, a checagem da tela de viagens deixou de apontar ações pequenas e o rótulo cortado. |

A suíte compartilhada passou com **18 testes**. Conferimos nas capturas de Ajustes as cores Night Sky de fundo `#F8F6F0` e `#121720` em cada plataforma. O seletor recebeu um arquivo local. O roteiro termina antes de enviar dados a outro app.

A inspeção teve escopo de desenvolvimento. Ainda é preciso percorrer o roteiro com TalkBack e VoiceOver. A auditoria do resumo iOS excedeu o tempo do XCTest, então a cobertura dessa tela veio das interações e verificações de conteúdo. Voz e ordem de navegação com VoiceOver exigem aparelho físico. [Android Developers — Test your app's accessibility](https://developer.android.com/guide/topics/ui/accessibility/testing) · [Apple Developer — Performing accessibility testing for your app](https://developer.apple.com/documentation/accessibility/performing-accessibility-testing-for-your-app)
