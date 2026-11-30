# Night Sky · componentes e critérios

| Papel | Claro | Escuro | Uso |
| --- | --- | --- | --- |
| Fundo | #F8F6F0 | #121720 | Tela e folha |
| Superfície secundária | #EFECE4 | #1B2330 | Campos, Guia e totais |
| Texto principal | #10233E | #EDF2F8 | Conteúdo |
| Ação / sobre a ação | #1B365D / branco | #8AB8F0 / #0D1B2E | Seleção, links e ação primária |
| Superfície selecionada | #DCE8F7 | #172B47 | Viagem ativa |
| Aviso | #E5B8A8 / #5E2816 | Varia conforme a superfície | Excesso, mensagem textual, classificação |

Fraunces organiza títulos e números de destaque. Plus Jakarta Sans acompanha texto e navegação. Os campos e seletores de sistema podem usar a fonte da plataforma. O cabeçalho das folhas usa título de seção, controle de saída separado e margem compatível com o restante da interface. Android usa 20 dp nas laterais, 12 dp entre elementos e corpo rolável. iOS reaproveita nightSkyContent, com 16 pt nas laterais e largura máxima de 600 pt. Os títulos aceitam múltiplas linhas. A cápsula identifica uma ação ou seleção. O raio de 16 do bloco e-DBV indica um grupo de valores relacionados.

**Reutilização.** NightSkySheet hospeda as cinco folhas Compose. NightSkySheetStrategy faz a ligação das três folhas de rota com Navigation 3. NightSkySheetHeader e NightSkyChoiceStyle ficam em NightSky.swift. Cores, botões, avisos e tipografia seguem nos arquivos nativos. DeclarationPreview expõe uma projeção compartilhada das rubricas e do destino. A classe não possui dependência de UI ou armazenamento.

**Estados e movimento.** A gravação bloqueia o fechamento durante a operação. Inativação visual acompanha o estado do ViewModel. As folhas delegam a transição ao sistema. O texto expandido da declaração continua disponível para leitura e exportação. Uma sombra adicional ou gradiente na folha não ajudaria a distinguir esses níveis.

## Dois trechos para estudo

1. Em NightSkySheetStrategy, a última entrada identifica a apresentação modal. previousEntries guarda a pilha subjacente. entry.Content() compõe a entrada decorada pelo Navigation 3. A janela Material recebe o estado de gravação e decide quando disponibilizar a saída.
2. Em buildDeclaration, o domínio já forneceu a lista de QuotaAmount. A projeção mantém USED, PERSONAL e TAX. Cada UI agrupa label, usd e converted. A função de compartilhamento continua lendo text, cujo conteúdo inclui todas as notas.

**Pergunta de entrevista.** Onde deve viver a seleção das rubricas de uma prévia financeira em KMP?

**Resposta.** Na apresentação compartilhada, sobre o resultado de cálculo do domínio. Assim o mesmo valor alimenta Android, iOS e extrato, e cada plataforma pode decidir como organizar texto, navegação e acessibilidade. [Compose · Semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics) · [Apple HIG · Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility)
