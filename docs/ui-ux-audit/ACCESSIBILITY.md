# Acessibilidade · evidências e limites

## Contraste

Cálculo sobre os valores sRGB opacos dos tokens. Cada canal foi linearizado e ponderado com 0,2126 / 0,7152 / 0,0722. A razão usa a luminância maior acrescida de 0,05 dividida pela menor acrescida de 0,05.

| Par | Razão |
| --- | --- |
| Texto principal / fundo claro | 14,59:1 |
| Texto auxiliar iOS / cartão claro | 6,40:1 |
| onSurfaceVariant Android / cartão claro | 6,86:1 |
| Texto principal / fundo escuro | 15,96:1 |
| Texto auxiliar / cartão escuro | 7,51:1 |
| Texto do botão / ação clara ou escura | 12,12:1 e 8,40:1 |
| Texto terracota / aviso claro | 6,56:1 |

Esses pares superam 4,5:1 para texto comum. São resultados por par. Opacidade durante pressão, placeholders nativos, texto sobre foto, contornos dos campos e gradientes dependem da composição final de cada quadro. O critério para contraste não textual é distinto. [WCAG 2.2 · Contrast (Minimum)](https://www.w3.org/TR/WCAG22/#contrast-minimum) · [Non-text Contrast](https://www.w3.org/TR/WCAG22/#non-text-contrast)

## Interação

- **Toque.** A saída das folhas tem 44 pt no iOS. No Android usamos os controles Material e 48 dp nos alvos revisados. O critério AA web de tamanho mínimo tem unidade CSS e exceções próprias. [WCAG · Target Size (Minimum)](https://www.w3.org/TR/WCAG22/#target-size-minimum)
- **Foco e teclado.** Ordem visual de título, saída e conteúdo. Há rótulos persistentes nos campos revisados e botão Concluir no teclado decimal do câmbio iOS. A folha rola com o campo ativo. A volta do foco ao mesmo botão da tela anterior exige teste assistivo. [Focus Order](https://www.w3.org/TR/WCAG22/#focus-order) · [Focus Not Obscured](https://www.w3.org/TR/WCAG22/#focus-not-obscured-minimum)
- **Semântica.** Cabeçalhos, estado selecionado dos filtros, papéis de interruptor, nomes de ações por ícone e representação acessível de progresso foram inspecionados no código. A declaração iOS agrupa nome e valor para leitura. Erros têm anúncio no iOS e live region nos avisos de erro Compose. [Name, Role, Value](https://www.w3.org/TR/WCAG22/#name-role-value) · [Status Messages](https://www.w3.org/TR/WCAG22/#status-messages)
- **Texto e cor.** Estados de cota têm texto e valor. Classificação tem opções nomeadas. O formulário foi exercitado com fonte ampliada nos dois sistemas. A renderização pode mudar com idioma, conteúdo, dispositivo ou configurações de contraste. [Resize Text](https://www.w3.org/TR/WCAG22/#resize-text) · [Use of Color](https://www.w3.org/TR/WCAG22/#use-of-color)
- **Movimento.** O feixe aparece durante OCR. O código do iOS consulta Reduce Motion; o Android usa a animação de Compose, sujeita à escala de duração do sistema. As saídas incluem controles acionáveis sem gesto de arraste.

Os roteiros de árvore de acessibilidade e a auditoria XCTest são complementares à operação humana de TalkBack e VoiceOver. Conferir leitura contínua, ordem após apresentação e dispensa, Switch Control, teclado físico, ajustes de contraste e redução de movimento em aparelhos antes da publicação. [HIG · Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility) · [Compose · Accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults)
