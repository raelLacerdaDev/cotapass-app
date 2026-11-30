# Etapa 5 — Ajustes e cotação manual

## Arquitetura e conceitos KMP aplicados

A feature `settings` publica um `Flow<AppPreferences>` por meio de um repositório ligado à instância de DataStore que o Koin já fornece. As interfaces observam o ViewModel em MVVM e enviam ações para tema, modalidade padrão e alerta de cota. O ViewModel que fornece o tema tem o escopo da raiz do aplicativo porque a preferência também vale enquanto Ajustes está fora da tela. O formulário Moeda e PTAX tem ViewModel próprio com escopo do modal. [Android Developers — Set up DataStore for KMP](https://developer.android.com/kotlin/multiplatform/datastore)

| Preferência | Valor inicial e integração |
| --- | --- |
| Tema | Sistema. Claro e Escuro forçam a aparência Night Sky no Android e no iOS. |
| Moeda de exibição | BRL, com as opções USD e EUR. A escolha controla o equivalente exibido em Minha viagem. As moedas originais das compras continuam armazenadas nos respectivos registros. |
| Modalidade padrão | Aérea. A navegação captura a preferência ao abrir Nova Viagem. O formulário pode alterar a modalidade da viagem em edição. |
| Cotação manual | Ausente na primeira execução. Ajustes exibe a taxa registrada em reais por US$ 1, a origem manual e a data informada. |
| Taxa manual em EUR | Opcional, informada em euros por US$ 1. A conversão em EUR usa essa taxa. |
| Alerta aos 80% | Ativado. Controla a mensagem no resumo da cota. |

O MVI usa eventos de edição, `StateFlow` para o rascunho e um `Channel` para o efeito de fechamento. Alterações no modal só chegam ao disco na confirmação. Cancelar descarta o rascunho. Se a escrita falhar, os campos continuam disponíveis para nova tentativa.

## Política da cotação

**Agora.** A fonte é o valor digitado pelo usuário. A data é o dia civil ao qual o valor se refere, informado pelo usuário e armazenado em dias desde a época Unix. O valor deve ser positivo e aceita vírgula ou ponto com até quatro casas decimais, sem separador de milhar. R$ 5,65 é o exemplo do protótipo mostrado no campo vazio. O app distingue esse exemplo de uma cotação confirmada. A cotação confirmada fica disponível após reabrir o app sem conexão. Remover a cotação mantém a moeda de exibição selecionada.

**Consulta futura.** A fonte escolhida é o serviço PTAX do Banco Central do Brasil, no conjunto **Dólar comercial (venda e compra) — cotações diárias**. Para USD/BRL, a regra de produto é usar a cotação de venda do boletim de fechamento e conservar a data do boletim separada do instante de consulta. É uma referência de exibição para o app. [Banco Central do Brasil — Dólar comercial (venda e compra)](https://dadosabertos.bcb.gov.br/dataset/dolar-americano-usd-todos-os-boletins-diarios)

Se a data pedida ainda não tiver fechamento, a integração poderá usar o último fechamento disponível em data anterior e exibir a data efetivamente utilizada. Na ausência de rede, usará o último valor oficial confirmado em cache, com sua data visível. Sem cache, exibirá a cotação manual se houver uma e indicará a origem. Quando ambos estiverem ausentes, a cotação ficará indisponível. A consulta oficial preservará o valor manual. A exibição em EUR usa a taxa manual introduzida na [Etapa 7](07-resumo-e-filtros.md).

## Análise de snippets linha a linha

### 1. Gravar moeda e cotação em uma transação

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/settings/data/DataStoreSettingsRepository.kt`.

```kotlin
override suspend fun saveExchange(currency: DisplayCurrency, quote: ManualPtaxQuote?, eurRate: Long?) {
    store.edit { preferences ->
        preferences[CURRENCY] = currency.code
        if (eurRate == null) preferences.remove(EUR_RATE) else preferences[EUR_RATE] = eurRate
        if (quote == null) {
            preferences.remove(PTAX_RATE)
            preferences.remove(PTAX_DAY)
        } else {
            preferences[PTAX_RATE] = quote.brlPerUsdTimesTenThousand
            preferences[PTAX_DAY] = quote.referenceEpochDay
        }
    }
}
```

1. `saveExchange` recebe moeda, cotação USD/BRL com data e taxa opcional EUR por USD.
2. `store.edit` transforma a versão corrente das preferências no DataStore. A edição preserva as demais chaves e é serializada com outras gravações.
3. `preferences[CURRENCY]` grava o código de exibição, inclusive quando a pessoa confirma a moeda com o campo de cotação vazio.
4. A edição grava ou remove a chave da taxa EUR. Quando `quote` é nula, a taxa e a data são removidas juntas. Quando existe, ambas entram na mesma edição.
5. `brlPerUsdTimesTenThousand` guarda um inteiro exato. Por exemplo, 5,6501 vira 56.501 unidades de 0,0001 real por dólar. O fluxo publica a taxa e a data já consistentes.

### 2. Interpretar a entrada manual sem usar ponto flutuante

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/settings/ui/CurrencySettingsViewModel.kt`.

```kotlin
private val ratePattern = Regex("([0-9]+)(?:[,.]([0-9]{1,4}))?")

private fun CurrencySettingsState.parseQuote(todayEpochDay: Long): ManualPtaxQuote? {
    val input = rateInput.trim()
    if (input.isEmpty() && referenceEpochDay == null) return null
    val scaledRate = requireNotNull(parseScaledRate(input)) {
        "Informe uma cotação positiva com até quatro casas decimais."
    }
    val day = requireNotNull(referenceEpochDay) { "Selecione a data de referência da cotação." }
    require(day <= todayEpochDay) { "A data de referência não pode estar no futuro." }
    return ManualPtaxQuote(scaledRate, day)
}

private fun parseScaledRate(input: String): Long? {
    val parts = ratePattern.matchEntire(input)?.groupValues ?: return null
    return (parts[1].trimStart('0') + parts[2].padEnd(4, '0')).toLongOrNull()?.takeIf { it > 0 }
}
```

1. `ratePattern` separa a parte inteira da fração e aceita os dois separadores decimais.
2. `trim()` descarta espaços nas extremidades. Campo e data vazios representam cotação ausente.
3. `matchEntire` exige que toda a entrada seja válida. Expoentes, sinais e dois separadores são rejeitados.
4. `padEnd(4, '0')` completa a fração antes da conversão. `toLongOrNull()` identifica valores fora do intervalo do tipo. `takeIf` rejeita zero e o formulário apresenta o erro antes da escrita.
5. A data é obrigatória para uma taxa preenchida e é comparada com o dia civil atual fornecido pela interface. Uma falha volta ao rascunho como mensagem de validação antes da escrita.

## Verificação

```sh
./gradlew :androidApp:assembleDebug :shared:compileKotlinIosArm64 :shared:iosSimulatorArm64Test
```

Os testes de Ajustes verificam escrita concorrente de preferências distintas, reabertura do arquivo real do DataStore, remoção da cotação, validação decimal e de data, toque duplicado e cancelamento. Os testes de viagens verificam que a modalidade padrão é aplicada na criação do ViewModel e pode ser alterada no formulário.

## Onde consultar na documentação oficial

| Documentação | Página ou seção | Termos de busca |
| --- | --- | --- |
| Android Developers | **Set up DataStore for KMP** → **Define the DataStore classes** | `PreferenceDataStoreFactory`, `createWithPath` |
| Android Developers | **DataStore** → **Read from DataStore** e **Write to DataStore** → **Preferences DataStore** | `Preferences`, `edit`, `data` |
| Touchlab SKIE | **Flows** e **Sealed Classes** | `AsyncSequence`, `onEnum(of:)` |
| Apple Developer Documentation | **preferredColorScheme(_:)** | `ColorScheme`, apresentação |
| Banco Central do Brasil | Portal de Dados Abertos → **Dólar comercial (venda e compra) — cotações diárias** → **Dados e recursos** | boletim de fechamento, `cotacaoVenda`, data da cotação |

## Desafio de entrevista técnica

**Pergunta.** O modal confirma uma moeda, uma taxa e uma data. Ao mesmo tempo, outra tela grava o tema. Como garantir que todos os valores fiquem consistentes?

**Resposta modelo.** Eu editaria moeda, taxa e data em uma única chamada de `DataStore.edit`, usando as preferências correntes entregues pela transação. A gravação do tema atualizaria apenas a chave do tema. O DataStore serializa essas edições, então os campos confirmados chegam juntos ao observador e a escrita de uma feature não apaga as chaves da outra.
