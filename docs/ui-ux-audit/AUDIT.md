# Auditoria de produto · CotaPass

Revisão de 30/11/2026. O viajante cadastra uma viagem, fotografa ou importa comprovantes, revisa o reconhecimento, classifica cada compra e acompanha a parcela da cota utilizada. A decisão de declarar pertence ao viajante. A aplicação produz um extrato local de apoio.

## Inventário e percurso

| Superfície | Responsabilidade e observação |
| --- | --- |
| Minhas Viagens | Busca, seleção, datas, exclusão confirmada e estado vazio. O anel, o percentual e o texto comunicam situação da cota. Datas, destino e estados longos disputam espaço com a lixeira na capa. |
| Resumo | Destino ativo, progresso, excesso, inspeção, busca, agrupamentos, notas e exportação. O painel de imposto escondia valores e origem do câmbio atrás de um toque sem indicação visual. |
| Scanner | Câmera, galeria, leitura, cancelamento, revisão, classificação e gravação. Os valores vêm do rascunho do OCR. A permissão de câmera e os seletores são de plataforma. A foto continua necessária para gravar. |
| Detalhe | Foto quando disponível, total, moeda, classificação, impacto marginal, salvar, extrato e exclusão confirmada. Switch e seletor oferecem duas maneiras de editar a mesma classificação. |
| Ajustes | Moeda/PTAX, aparência, entrada padrão, alertas, Guia e consulta oficial. Tema e moeda afetam as telas anteriores. A ação para recuperar o tema do sistema fica depois dos grupos. |
| Edição e consulta | Nova viagem, Moeda e PTAX, Novo filtro, Guia e prévia e-DBV. Há calendários para datas, confirmação para exclusões, seletores de imagem e folha do sistema para compartilhar. Veja a [revisão dos modais](MODAL_REVIEW.md). |

A camada comum reúne domínio, Room, DataStore, repositórios, Koin e ViewModels por feature. Compose usa Navigation 3, Material 3 e modelos por entrada. SwiftUI usa NavigationStack, folhas e escopos que coletam o estado via SKIE. O protótipo React organiza as cinco telas como molduras simultâneas. Foram examinados o App.tsx, as vistas, os controles, as rotas e as fontes de estado. A análise dos PNGs considera uma tela de cada vez.

## Registro de achados

| ID e prioridade | Evidência anterior e impacto | Plataforma | Intervenção e verificação |
| --- | --- | --- | --- |
| 01 · P1 | Nova viagem, PTAX e Guia usavam uma janela com Voltar e toque externo bloqueados. A alça desenhada não arrastava. O usuário precisava localizar a saída. | Android | Uma folha real Material e uma cena de sobreposição por rota. Fechar/Cancelar acessível no cabeçalho. Evidência nas folhas e teste de Voltar. [M3 · Behavior](https://m3.material.io/components/bottom-sheets/guidelines) |
| 02 · P1 | O Guia colocava Fechar após a última fonte no iPhone. Os formulários também deslocavam a saída com o conteúdo. A alternativa visível ao gesto desaparecia durante a leitura. | iOS | Cabeçalho fixo, botão com nome acessível, área de 44 pt e rolagem independente. Captura do Guia antes/depois. [HIG · Sheets](https://developer.apple.com/design/human-interface-guidelines/sheets) |
| 03 · P1 | e-DBV exibia uma versão corrida do TXT. A estimativa aparecia depois do período e de seis valores e podia ficar abaixo da dobra. | Ambas | Destino e três totais reais antes do extrato expansível. Compartilhamento e serviço oficial identificados como ações distintas. Conferido com a viagem Orlando. Decisão de hierarquia do produto. |
| 04 · P2 | O título do campo desaparecia depois de digitar em Nova viagem e Novo filtro no iOS. Os teclados decimais do câmbio careciam de conclusão explícita. | iOS | Rótulos persistentes, rolagem com dispensa de teclado e ação Concluir no câmbio. Teclado fotografado em Nova viagem. [WCAG · Labels or Instructions](https://www.w3.org/TR/WCAG22/#labels-or-instructions) |
| 05 · P2 | A exclusão de filtro salvo disparava diretamente da lista com um toque. | Ambas | Confirmação com nome do filtro, ação destrutiva e Cancelar. Revisão de código. Princípio de prevenção de erros. |
| 06 · P2 | O painel de imposto parecia estático. Busca de nota tinha duas ações de limpeza em Compose. | Ambas, duplicação no Android | Ação de detalhamento identificada por texto e estado. O campo Compose conserva a limpeza integrada. Conferido no Resumo. |
| 07 · P2 | Chips do Resumo e ação de carregar foto reservavam 40 e 36 dp. Tags no iOS chegavam a 10 pt e seletores segmentados tinham largura finita com texto ampliado. | Ambas | 48 dp para esses alvos, ajuste de legendas iOS e menu nativo nos seletores das folhas em categorias de acessibilidade. [Compose · API defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) · [HIG · Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility) |
| 08 · P2 | O formulário de câmbio apresentava uma cotação manual mesmo quando a oficial em cache regia os totais. A diferença entre editar e usar a cotação ficava implícita. | Ambas | Texto de ajuda junto ao campo explica a prioridade. A origem e a atualização continuam nos Ajustes. Captura de PTAX. |
| 09 · P2 | Os erros do formulário no iOS só entravam na hierarquia visual. | iOS | O componente de aviso anuncia novos erros via API de acessibilidade. Validação da mensagem e da árvore, sem sessão de escuta com VoiceOver. |
| 10 · P3 | Seletor e switch repetem a classificação no detalhe. O botão de criar filtro pode exigir deslizar a faixa horizontal. | Ambas | Mantidos para preservar os dois meios de operação e os filtros salvos. Avaliar o custo com viajantes em teste de tarefas. |

Nenhum impedimento P0 foi observado nos roteiros executados. Os achados 03, 05, 06 e 08 são decisões de produto, avaliadas pela visibilidade do estado, prevenção de erros, reconhecimento das ações e controle pelo usuário. As recomendações de plataforma e critérios WCAG têm escopos próprios, descritos nos relatórios específicos.

No teste do achado 04 com fonte ampliada, parte da mensagem de data obrigatória apareceu abaixo da área visível. A rolagem programática passou a revelá-la integralmente em Nova viagem, nas duas plataformas. [Evidência](screenshots/after/texto-ampliado.webp)

## Antes e depois

Antes, o usuário precisava descobrir o painel tributário por tentativa, ler boa parte do arquivo para identificar os totais e rolar o Guia para encontrar Fechar no iPhone. Depois, os sinais verificáveis são o rótulo de detalhamento no cartão, os três valores agrupados na prévia e a saída disponível no primeiro quadro do Guia. A aparência das cinco telas mantém as famílias tipográficas e o vocabulário de cores da marca. Os comparativos e as lacunas de teste estão no [relatório de validação](VALIDATION_REPORT.md).

## Heurísticas aplicadas às tarefas

| Critério de Nielsen | Aplicação no CotaPass |
| --- | --- |
| Visibilidade do estado e correspondência com a tarefa | Relacionar destino, cota usada, bens isentos e imposto antes de oferecer o arquivo. |
| Controle do usuário e prevenção de erro | Fechar folha pelo cabeçalho, cancelar leitura e confirmar remoção de um filtro pelo nome. |
| Consistência e reconhecimento | Cabeçalho previsível por plataforma e rótulos de campo que continuam legíveis após a edição. |
| Eficiência e simplicidade | Filtros salvos aceleram consultas recorrentes. Extrato integral sob demanda reduz o conteúdo a percorrer na primeira leitura. |
| Recuperação e ajuda | Erro da data inicial leva ao aviso. PTAX sem rede explica o uso do cache. O Guia indica a fonte de cada assunto. |

Trata-se de inspeção heurística e execução de fluxos controlados. Aprendizado, conforto com uma mão e tempo de conclusão precisam de observação com pessoas. [Nielsen Norman Group · 10 Usability Heuristics](https://www.nngroup.com/articles/ten-usability-heuristics/)
