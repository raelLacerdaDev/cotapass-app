# Relatório de validação · 30/11/2026

**Base de comparação.** A linha de base foi capturada com o aplicativo instalado antes das mudanças desta auditoria. O teste usou dados de laboratório no Room, a busca “Pixel” e a viagem Orlando com três notas. Android e iOS têm preferências de câmbio próprias. Os totais em USD correspondem. A presença de equivalência em reais depende da cotação local. Os quatro PNGs do usuário foram comparados com as implementações e com a composição das mesmas folhas em App.tsx.

## Galerias verificáveis

Cada galeria reúne capturas reais redimensionadas proporcionalmente para leitura. A ordem das telas é Viagens, Resumo, Detalhe, Scanner e Ajustes. Nas galerias claras de modais a ordem é Nova viagem, PTAX, e-DBV, Guia, Filtro e Nova viagem com teclado.

| Superfície | Antes | Depois |
| --- | --- | --- |
| Android claro · 351 × 788 dp | [Cinco telas](screenshots/before/android-light.webp) | [Cinco telas](screenshots/after/android-light.webp) |
| Android escuro | [Cinco telas](screenshots/before/android-dark.webp) | [Cinco telas](screenshots/after/android-dark.webp) |
| iOS claro · 402 × 874 pt | [Cinco telas](screenshots/before/ios-light.webp) | [Cinco telas](screenshots/after/ios-light.webp) |
| iOS escuro | [Cinco telas](screenshots/before/ios-dark.webp) | [Cinco telas](screenshots/after/ios-dark.webp) |
| Android · folhas claras e teclado | [Antes](screenshots/before/android-modais.webp) | [Depois](screenshots/after/android-modais.webp) |
| iOS · folhas claras e teclado | [Antes](screenshots/before/ios-modais.webp) | [Depois](screenshots/after/ios-modais.webp) |

**Iteração visual.** Na primeira execução modificada, a e-DBV iOS ainda abria em altura grande, com uma lacuna extensa até Compartilhar. Na segunda, a folha iniciou a 68% da altura disponível, mantendo destino, três rubricas e ação no mesmo quadro. A expansão apresenta o texto integral e abre a altura grande. O filtro Android recebeu a mesma largura de ação dos outros formulários. Em fonte ampliada, a mensagem de início obrigatório entrava parcialmente abaixo da dobra. A terceira intervenção passou a solicitar rolagem até o aviso ao validar Nova viagem. [Comparação com o PNG fornecido e extrato expandido](screenshots/after/declaracao.webp) · [Formulário com fonte ampliada](screenshots/after/texto-ampliado.webp)

## Execução

| Verificação | Resultado e escopo |
| --- | --- |
| Build Android e análise estática | assembleDebug e lintDebug passaram. Lint registrou 0 erros e 43 avisos sobre versões, recursos, ícones e uma verificação de API obsoleta. testDebugUnitTest informou NO-SOURCE. |
| Compartilhado | iosSimulatorArm64Test executou 28 testes. compileKotlinIosArm64 passou. Há cobertura de Room, preferências, filtros, cota, PTAX e recibos. |
| Android em execução | ADB e árvore UI Automator no AVD CotaPassStage6. Seleção de viagem, cinco telas, filtros horizontais, abertura/fechamento de folhas, teclado, resumo e expansão. Nova viagem e PTAX responderam ao Voltar. |
| SwiftUI em execução | Build e XCUITest sobre a fonte do projeto em target de teste temporário, simulador iOS 26.3. Cinco telas nos dois temas, cinco folhas claras, digitação, expansão da e-DBV e cancelamento da exclusão da nota. |
| Fonte ampliada e erro | Android 360 × 800 dp, escala 1,40. iOS na categoria de acessibilidade XXXL. Nova viagem foi aberta, rolada, validada sem data e cancelada. O teste XCTest aplicou auditoria de texto cortado, região de toque e descrição na tela inicial desse formulário. O teste funcional confere a mensagem na árvore. |
| Sem rede e vazio | Wi-Fi e dados do AVD foram desativados para a tentativa de atualizar PTAX. A UI mostrou falha e manteve o valor oficial anterior, com data do boletim. A busca por uma viagem inexistente mostrou o estado sem resultados. O roteiro restaurou a conectividade ao terminar. [Capturas Android](screenshots/after/offline.webp) |

## Estados e cobertura residual

- **Em execução:** foco de campo e teclado, seleção de aba e filtro, claro/escuro, foto presente, scanner aguardando foto, retorno, erro de validação e busca vazia. O documento de visão geral descreve confirmação de remoção de filtro por inspeção do código.
- **Revisão estática:** carregamento de Room e preferências, imagens parcialmente carregadas, gravação desabilitada durante operação, mensagens de sucesso, revisão manual após falha de OCR, política de cache e fechamento protegido durante gravação. As suítes do módulo compartilhado exercitam estados sem verificar a fala ou a renderização de cada transição.
- **Fora da amostra:** iPad e tablets Android, orientação horizontal, aparelho físico, conforto com uma mão, gestos interativos de retorno interrompidos, vibração, leitor de tela com áudio, teclado físico e uso simultâneo das preferências de contraste/movimento. Os relatórios de plataforma distinguem observação direta e inspeção.
- **Reprodução:** os comandos do projeto estão no [guia de build](../build.md). Para repetir a inspeção visual, abra uma viagem com cota excedida e três notas, abra o Scanner, retorne, abra uma nota com foto e seu resumo e-DBV. Visite Ajustes, PTAX e Guia. Repita em cada tema, registre a mesma posição de rolagem e faça um percurso adicional abrindo Nova viagem e o filtro com teclado e fonte ampliada.

A auditoria avalia a versão de desenvolvimento e os cenários descritos. O próximo teste de produto deve observar uma pessoa localizar o valor tributável, identificar a origem da conversão e exportar a nota com VoiceOver ou TalkBack, registrando a sequência de foco e qualquer tarefa que exija ajuda.

## Verificações complementares

As cinco folhas também foram percorridas com o tema escuro. No Android, a janela em foco depois de Compartilhar foi a ChooserActivityLauncher do sistema. No iOS, o primeiro roteiro de câmera esperava indisponibilidade de hardware. O simulador apresentou a condição real de permissão desativada. A execução seguinte verificou a mensagem de acesso desativado e que o seletor de foto permanecia habilitado. A última coluna da galeria iOS mostra esse estado. [Android escuro](screenshots/after/android-modais-escuros.webp) · [iOS escuro e permissão](screenshots/after/ios-modais-escuros.webp)

Na repetição com fonte ampliada, a mensagem de data inicial obrigatória ficou integralmente legível nas duas capturas. A auditoria XCTest foi amostral, limitada a três tipos de verificação em um formulário. A revisão do compartilhamento nesta etapa verificou a abertura do seletor Android e a prévia no iOS. O envio a um aplicativo externo não fez parte do roteiro.
