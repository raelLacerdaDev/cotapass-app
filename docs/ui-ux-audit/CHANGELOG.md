# Alterações desta auditoria

Os caminhos abaixo identificam a diferença em relação à interface capturada em **before**. O diretório de trabalho já continha a implementação anterior de fidelidade ao protótipo.

## Kotlin compartilhado

- [DeclarationPreview.kt](../../shared/src/commonMain/kotlin/com/cotapass/feature/receipts/ui/DeclarationPreview.kt) carrega destino e três rubricas já calculadas junto ao texto integral. Os cálculos de cota, o cliente PTAX, o OCR, o esquema do Room e o conteúdo do TXT continuam usando os contratos existentes.

## Android

| Arquivos de apresentação | Alteração |
| --- | --- |
| [NightSkySheet.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/trips/NightSkySheet.kt), [TripsNavigation.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/trips/TripsNavigation.kt) | Janela Material e cena de sobreposição para as rotas de formulário e leitura. Cabeçalho comum, saída fixa e conteúdo rolável. |
| [NightSky.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/trips/NightSky.kt), [CustomsGuideScreen.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/settings/CustomsGuideScreen.kt) | Heading semântico nos painéis e Guia com a mesma saída das outras folhas. |
| [NewTripDialog.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/trips/NewTripDialog.kt), [CurrencySettingsDialog.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/settings/CurrencySettingsDialog.kt) | Campos obrigatórios indicados na instrução, ação de largura integral, erro de viagem trazido à vista, indicação de prioridade da cotação oficial. |
| [DeclarationDialog.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/receipts/DeclarationDialog.kt), [NewReceiptFilterDialog.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/receipts/NewReceiptFilterDialog.kt) | Agrupamento financeiro, expansão do extrato, superfície e hierarquia de ações consistentes. |
| [TripReceipts.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/receipts/TripReceipts.kt), [ReceiptScannerScreen.kt](../../androidApp/src/main/kotlin/com/raellacerda/developer/cotapass/receipts/ReceiptScannerScreen.kt) | Detalhamento identificado, limpeza única da busca, confirmação de remoção de filtro e alvos de toque ampliados. |

## iOS

| Arquivos de apresentação | Alteração |
| --- | --- |
| [NightSky.swift](../../iosApp/iosApp/NightSky.swift) | Modificador de cabeçalho de folha, suporte a menu em Dynamic Type e anúncio de erros. |
| [NewTripView.swift](../../iosApp/iosApp/NewTripView.swift), [CurrencySettingsView.swift](../../iosApp/iosApp/CurrencySettingsView.swift) | Rótulos persistentes e exemplos, seletores adaptativos, rolagem até a validação, foco e conclusão do teclado decimal no câmbio. |
| [DeclarationView.swift](../../iosApp/iosApp/DeclarationView.swift), [CustomsGuideView.swift](../../iosApp/iosApp/CustomsGuideView.swift) | Breve leitura inicial de totais, expansão para o TXT, altura da folha ajustável, fechamento visível e alvos para as fontes do Guia. |
| [TripReceiptsView.swift](../../iosApp/iosApp/TripReceiptsView.swift) | Detalhamento descoberto por rótulo, confirmação de exclusão de filtro, folha com campos identificados. |
| [TripsView.swift](../../iosApp/iosApp/TripsView.swift), [ReceiptScannerView.swift](../../iosApp/iosApp/ReceiptScannerView.swift) | Legendas revisadas que partiam de 10 ou 10,5 pt agora partem de 11 pt. |

## Evidências

[Avaliação geral](AUDIT.md) · [iOS](IOS_HIG_COMPLIANCE.md) · [Android](ANDROID_MATERIAL_COMPLIANCE.md) · [Modais](MODAL_REVIEW.md) · [Acessibilidade](ACCESSIBILITY.md) · [Design system](DESIGN_SYSTEM.md) · [Prioridades](IMPLEMENTATION_PLAN.md) · [Testes](VALIDATION_REPORT.md).
