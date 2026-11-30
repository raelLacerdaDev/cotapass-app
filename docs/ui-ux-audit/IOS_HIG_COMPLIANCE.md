# iOS · avaliação pelas Human Interface Guidelines

Consulta em 30/11/2026 às páginas oficiais e à edição Markdown disponibilizada pela Apple. A versão mínima do projeto é iOS 18.2. O teste de interface usou o simulador iOS 26.3.

| Tema | Decisão e evidência | Alcance |
| --- | --- | --- |
| Folhas e contexto | Uma tarefa por apresentação. O Guia conserva a tela de Ajustes ao fundo. A prévia e-DBV usa uma altura inicial intermediária e permite expansão. Formulários extensos recebem a altura grande. | Abertura/fechamento fotografados. [HIG · Sheets](https://developer.apple.com/design/human-interface-guidelines/sheets) |
| Saída e toque | X com nome Fechar ou Cancelar, dentro de alvo de 44 × 44 pt. O cabeçalho participa da safe area e permanece disponível durante a rolagem. | 44 pt é o tamanho padrão de controle indicado pela tabela atual da HIG para iOS. Ela também distingue o mínimo de 28 pt. [HIG · Accessibility, Mobility](https://developer.apple.com/design/human-interface-guidelines/accessibility#Mobility) |
| Hierarquia e leitura | Fraunces e Plus Jakarta Sans escalam relativamente aos estilos de texto. O corpo do Guia cresce verticalmente. Nova viagem e PTAX trocam segmentos por menu nas categorias de acessibilidade. | Teste de Nova viagem com a maior categoria de acessibilidade. As demais telas precisam de amostragem nessa categoria. [HIG · Typography](https://developer.apple.com/design/human-interface-guidelines/typography) |
| Feedback e foco | Erros disparam anúncio acessível. Formulários têm rótulos persistentes. Campos decimais de PTAX têm foco distinto e Concluir para recolher o teclado. | Identificadores e hierarquia consultados por XCTest. Leitura contínua e retorno exato do foco após fechar aguardam sessão com VoiceOver. [HIG · Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility) |
| Navegação e símbolos | NavigationStack, SF Symbols, seletor de data, sheets de sistema, alertas destrutivos e UIActivityViewController. A barra principal personalizada indica a aba atual por forma, texto e trait de seleção. | O percurso usou botões de retorno. O gesto de borda em telas que ocultam a barra merece verificação física. |
| Aparência, movimento e háptica | Tema do sistema ou preferência explícita, fundo adaptativo, redução do feixe do Scanner e da animação do progresso com Reduce Motion. | Revisão por código. Aparências capturadas. Sem medição de frames ou vibração física. Não há ação que dependa de vibração. |

A altura inicial da e-DBV e a cor terracota são decisões do produto. A Apple orienta escolher a apresentação e os controles considerando contexto, tamanho de texto e facilidade de saída.
