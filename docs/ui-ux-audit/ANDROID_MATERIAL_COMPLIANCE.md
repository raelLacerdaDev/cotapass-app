# Android · avaliação pelo Material Design 3

O site do Material 3 exige JavaScript. Em 30/11/2026, as páginas foram renderizadas com Chromium e consultadas diretamente. A documentação de implementação do Compose complementou a consulta.

| Tema | Evidência e decisão |
| --- | --- |
| Folhas | O componente compartilhado de apresentação usa ModalBottomSheet. Há scrim, alça de sistema, saída textual fixa e conteúdo rolável. A cena de sobreposição do Navigation 3 mantém a tela de origem e o escopo da rota. O formulário abre expandido para edição e aceita dispensa quando o estado permite. [Material 3 · Bottom sheets, Behavior](https://m3.material.io/components/bottom-sheets/guidelines) · [Compose · Bottom sheets](https://developer.android.com/develop/ui/compose/components/bottom-sheets) |
| Color roles | A folha explicitamente usa surface. Na captura anterior Filtro e e-DBV herdavam uma superfície lilás diferente dos formulários de rota. O texto usa onSurface e os botões usam primary/onPrimary. A paleta da marca oferece versões clara e escura. Dynamic Color permanece uma escolha de produto. |
| Estados | FilterChip, seletor de data, TextButton, campos e alertas usam interação nativa. Itens personalizados usam selectable e clickable. Os códigos de cores são acompanhados de rótulos e estado quando disponíveis. [Material 3 · States](https://m3.material.io/foundations/interaction/states/overview) |
| Hierarquia e toque | Cabeçalhos das folhas e títulos dos painéis de leitura têm semântica de heading. Fechar/Cancelar é textual. Chips do resumo e carregar foto têm alvo explícito de ao menos 48 dp. [Material 3 · Structure](https://m3.material.io/foundations/designing/structure) · [Compose · API defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) |
| Sistema e navegação | Activity edge-to-edge, ícones das barras conforme o tema, navegação inferior entre três destinos, janela Material para modais, insets de teclado e rolagem. Voltar verificado em Nova viagem e PTAX. |
| Layout adaptativo | As colunas usam limite de largura e as opções dos formulários podem quebrar linha. Foram exercitadas larguras de 351 e 360 dp. Rail e drawer não foram adicionados a partir de evidência em telefone. |

Predictive Back tem suporte do componente de sistema. O teste com KEYCODE_BACK verifica o resultado da navegação. Progressão interativa, cancelamento no meio do gesto, teclado físico, tablet, dobrável e TalkBack com fala permanecem fora da cobertura empírica.
