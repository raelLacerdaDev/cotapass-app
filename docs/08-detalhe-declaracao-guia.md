# Etapa 8 — Detalhes da nota, extrato para a e-DBV e Guia Alfandegário

## Arquitetura e conceitos KMP aplicados

A lista de notas abre uma rota com o ID da viagem, o ID da nota e a modalidade da viagem. A rota mantém seu próprio ViewModel via Navigation 3 no Android e via `StateObject` e `ViewModelStore` no SwiftUI. Ambos usam a mesma fábrica do Koin. O Android coleta o estado respeitando o ciclo de vida da tela e o SwiftUI usa o `AsyncSequence` exposto pelo SKIE.

No detalhe em MVI, selecionar uma classificação modifica o rascunho e recalcula o impacto localmente. Salvar dispara a operação no Room. Uma falha preserva o rascunho para nova tentativa. O Room publica a classificação persistida para os coletores do resumo e do detalhe. A consulta de atualização usa os dois IDs e afeta somente a categoria. A foto continua associada à mesma nota. A exclusão pede confirmação e reaproveita a reconciliação de arquivos da Etapa 6. Um efeito `Deleted` leva a interface de volta à viagem depois da exclusão.

O modal usa a lista completa e os totais em USD já calculados para o resumo. A função Kotlin gera o mesmo conteúdo UTF-8 nas duas plataformas, com título, destino, datas ISO, modalidade, totais e notas. O rascunho da reclassificação fica na tela de detalhe até ser salvo. Fotos e caminhos locais ficam fora do extrato.

A apresentação do compartilhamento pertence à UI nativa. O Android gera o arquivo em um subdiretório de cache e usa um `content://` com permissão de leitura para o compartilhamento. O iOS grava atomicamente em um diretório temporário e passa a URL do arquivo ao `UIActivityViewController`. O iOS tenta limpar o arquivo após encerrar o compartilhamento. No Android, o arquivo precisa continuar disponível para o destinatário depois do retorno do seletor. Nas duas plataformas, uma nova geração também tenta limpar os extratos com mais de 24 horas. Esse prazo orienta a limpeza local em novas exportações. Uma cópia que o usuário envia ou salva segue o destino escolhido no compartilhamento.

### Conteúdo do Guia Alfandegário

O guia em Ajustes usa o mesmo conteúdo embarcado nas duas plataformas e identifica a revisão em **29/11/2026**. Os tópicos cobrem cotas da bagagem acompanhada e limites quantitativos, critérios de uso pessoal, situações que exigem declaração e apuração do imposto. Os links abrem as páginas oficiais. [Isenções, Cotas, Limites Quantitativos e Free Shop](https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/entrada-no-brasil/cota-de-isencao-duty-free-e-bagagem-tributavel) · [Perguntas e Respostas](https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/perguntas-e-respostas) · [Bens a Declarar, Cálculo do Imposto e Pagamento](https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/entrada-no-brasil/bens-a-declarar-tributacao-e-calculo-do-imposto)

O extrato serve de consulta ao preencher a e-DBV no serviço da Receita Federal. A transmissão oficial gera seu próprio recibo. Em uma fronteira sem canais sinalizados, o guia oficial orienta o viajante a se apresentar à fiscalização. O câmbio usado pela Receita é, em regra, o vigente na transmissão da e-DBV. [Declarar bens para viagem internacional](https://www.gov.br/pt-br/servicos/declarar-bens-para-viagem-internacional-dbv) · [O que é e-DBV?](https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/e-dbv/edbv)

## Análise de snippets linha a linha

### 1. Simular a alteração antes de persistir

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/receipts/ui/ReceiptDetailViewModel.kt`, função `quotaImpact`.

| Trecho | O que acontece |
| --- | --- |
| `calculateTripQuota(mode, receipts)` | Calcula o cenário persistido com todas as notas da viagem, usando a mesma função do resumo. |
| `if (selected == target.classification) before` | Reaproveita o cenário original quando o usuário mantém a categoria. |
| `receipts.map { … }` | Cria um novo conjunto para simulação. Só o modelo com o ID selecionado tem sua categoria copiada com o valor do rascunho. |
| `calculateTripQuota(mode, ...)` | Calcula o cenário hipotético com o mesmo teto, a mesma separação de uso pessoal e o mesmo arredondamento. |
| `ReceiptQuotaImpact(…)` | Formata em USD a cota usada e o imposto estimado antes e depois. |
| `catch (_: IllegalArgumentException)` | Trata dados fora da capacidade do cálculo. A UI mostra que o impacto está indisponível e mantém a consulta da nota. |

Ao confirmar, `ReceiptDao.updateCategory` executa um único `UPDATE` delimitado por viagem e nota. A contagem de linhas serve para distinguir confirmação de uma nota que deixou de existir. Como a operação só grava a categoria, evita sobrescrever outros campos usando uma cópia antiga.

### 2. Entregar um arquivo do cache ao Android Sharesheet

Arquivo `androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/receipts/DeclarationDialog.kt`, função `declarationShareIntent`.

| Trecho | O que acontece |
| --- | --- |
| `File(context.cacheDir, "declarations")` | Seleciona a única pasta exposta pela configuração XML do FileProvider. |
| `File.createTempFile(…)` | Cria um arquivo por exportação. O nome não contém o título da viagem. |
| `file.writeText(text, Charsets.UTF_8)` | Grava o texto apresentado no modal, incluindo acentos. A chamada roda em `Dispatchers.IO`. |
| `FileProvider.getUriForFile(…)` | Converte o caminho privado do arquivo em um URI de conteúdo. |
| `Intent.ACTION_SEND` e `type = "text/plain"` | Identificam a ação e ajudam o sistema a selecionar apps que recebem texto. |
| `EXTRA_STREAM` e `clipData` | Indicam o arquivo a compartilhar e o URI para a propagação da concessão de acesso. |
| `FLAG_GRANT_READ_URI_PERMISSION` | Permite leitura temporária do URI ao destinatário. O provedor está marcado como privado no manifesto. |
| `Intent.createChooser(…)` | Abre o seletor do sistema no contexto da tela após concluir a gravação. |

## Onde consultar na documentação oficial

| Fonte | Seção e termos de busca |
| --- | --- |
| Android Developers | **Send data to other apps**, seção **Send binary content**. Busque `ACTION_SEND`, `EXTRA_STREAM` e `Intent.createChooser`. |
| Android Developers | **Sharing files**, lição **Setting up file sharing**. Busque `FileProvider`, `cache-path` e `FLAG_GRANT_READ_URI_PERMISSION`. |
| Android Developers | **Accessing data using Room DAOs**, seção **Query methods**. Busque `@Query`, `UPDATE` e contagem de linhas alteradas. |
| Touchlab SKIE | **Flows** e **Sealed Classes**. Busque `for await` e `onEnum(of:)`. |
| Apple Developer | **UIActivityViewController**, seções **Initializing the activity view controller** e **Accessing the completion handler**. Busque `activityItems` e `completionWithItemsHandler`. |

## Desafio de entrevista técnica

**Pergunta.** Uma nota foi marcada como isenta e o usuário passa a classificá-la como tributável. Como mostrar o novo imposto antes de gravar e manter as duas interfaces consistentes depois de salvar?

**Resposta modelo.** Eu faria a simulação com uma cópia imutável da última lista completa e aplicaria a função de cota ao cenário original e ao cenário com a nova categoria. Na confirmação, gravaria somente a categoria com uma consulta que identifica a nota pela viagem e pelo ID. Os coletores do Room atualizariam o detalhe e o resumo a partir dos dados persistidos. Se a escrita falhasse, o MVI manteria o rascunho e mostraria uma opção de nova tentativa.

## Verificação automatizada

```sh
./gradlew :androidApp:assembleDebug :shared:iosSimulatorArm64Test :shared:compileKotlinIosArm64
```

Os testes exercitam a simulação de um excedente antes do salvamento, a falha com nova tentativa e a confirmação de exclusão. O teste com Room verifica que o vínculo com a foto e os demais dados são preservados. O teste do extrato cobre uma busca sem resultados, datas ISO e o uso do mesmo imposto do resumo.

A suíte KMP passou com 18 testes. No emulador Android e no simulador iOS, verificamos a foto no detalhe, a reclassificação, a apresentação do arquivo no compartilhamento nativo, a exclusão e o acesso ao guia com a data de revisão. No Android, o teste também conferiu o conteúdo UTF-8 do arquivo e a remoção da foto no armazenamento local.
