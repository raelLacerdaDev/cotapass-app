# Etapa 4 — Minhas Viagens e Nova Viagem

## Arquitetura e conceitos KMP aplicados

A lista e o formulário usam o mesmo `TripRepository` registrado no Koin. O Room é a fonte de verdade. Depois de uma inclusão ou exclusão, a lista recebe o novo resultado pela consulta observável. O ViewModel combina esse resultado com a busca local e expõe uma cópia imutável do estado.

| Tela | Arquitetura | Estado e ações |
| --- | --- | --- |
| Minhas Viagens | MVVM | `TripsListViewModel` publica `StateFlow<TripsListState>` e oferece métodos de busca, nova tentativa e exclusão. |
| Nova Viagem | MVI | `NewTripViewModel` recebe `NewTripEvent`, publica `NewTripState` e emite `NewTripEffect.Saved` quando a escrita termina. |
| Minha viagem | MVVM | A rota recebe apenas o ID e usa o ViewModel da lista em uma instância própria para ler os dados da viagem. O [resumo e os filtros](07-resumo-e-filtros.md) têm estado compartilhado próprio. |

**Escopo por rota.** No Android, cada chave serializável entra no `rememberNavBackStack`. O decorador `rememberViewModelStoreNavEntryDecorator()` mantém um `ViewModelStore` por entrada. A função `viewModel { … }` pede ao Koin uma instância quando a entrada precisa dela. No iOS, cada tela ou modal tem um `@StateObject` que possui um `IosTripsScope`. Ele contém um `ViewModelStore` Kotlin e o limpa quando o dono é descartado. O `NavigationStack` recebe um array de rotas tipadas. O formulário é apresentado por uma rota de sheet. [Android Developers — Save and manage navigation state](https://developer.android.com/guide/navigation/navigation-3/save-state) · [Apple — Understanding the navigation stack](https://developer.apple.com/documentation/swiftui/understanding-the-navigation-stack)

**Interop com SKIE.** SwiftUI coleta `StateFlow` com `for await` dentro de `.task`. O SKIE gera um `AsyncSequence` tipado para o estado e para os efeitos. SwiftUI cancela a tarefa quando a view deixa de precisar dela. A limpeza do `ViewModelStore` encerra o escopo do ViewModel. Os enums Kotlin chegam como enums Swift com `allCases` e a hierarquia selada de efeitos ganha `onEnum(of:)`. [SKIE — Flows](https://skie.touchlab.co/features/flows) · [SKIE — Sealed Classes](https://skie.touchlab.co/features/sealed)

**Datas e apresentação.** Os seletores nativos trabalham com dias civis. A passagem pelo início do dia em UTC evita que o fuso horário mude a data persistida. O formulário usa os códigos USD, EUR, GBP e JPY do protótipo. A data de início é obrigatória e a data final é opcional. O modo claro ou escuro acompanha o sistema. Fraunces e Plus Jakarta Sans são distribuídas com o aplicativo, com suas licenças OFL em cada plataforma. [Fraunces](https://github.com/google/fonts/tree/main/ofl/fraunces) · [Plus Jakarta Sans](https://github.com/google/fonts/tree/main/ofl/plusjakartasans)

**Duração do estado.** O rascunho pertence à rota do formulário. Voltar para a lista e abrir outro formulário cria um rascunho novo. O Android restaura suas chaves de navegação quando o sistema restaura o estado da atividade. O rascunho em memória pode ser perdido se o processo for encerrado. A viagem salva é lida novamente do Room nas duas plataformas.

## Análise de snippets linha a linha

### 1. Salvar pelo fluxo MVI

Em `shared/src/commonMain/kotlin/com/cotapass/feature/trips/ui/NewTripViewModel.kt`, `onEvent` lê o estado corrente e ignora novos eventos durante a gravação. Para campos, o `when` cria uma cópia com o novo valor. Ao receber `Save`, o processamento segue para `save(draft)`.

```kotlin
mutableState.value = draft.copy(isSaving = true)
viewModelScope.launch {
    try {
        repository.insert(trip)
        effectChannel.send(NewTripEffect.Saved(trip.id))
    } catch (error: CancellationException) {
        throw error
    } catch (error: IllegalArgumentException) {
        mutableState.value = draft.copy(error = error.message)
    } catch (_: Exception) {
        mutableState.value = draft.copy(error = "Não foi possível salvar a viagem. Tente novamente.")
    }
}
```

1. `draft.copy(isSaving = true)` publica o bloqueio de ações antes de lançar a corrotina. Dois toques seguidos no botão produzem uma gravação.
2. `viewModelScope.launch` inicia uma operação cujo ciclo de vida acompanha a entrada de navegação.
3. `repository.insert(trip)` valida o domínio e suspende até o DAO terminar de gravar. O formulário já possui o UUID.
4. `effectChannel.send(...)` entrega a identidade salva à interface, que decide como fechar o modal e abrir a viagem.
5. A captura de `CancellationException` mantém a propagação de cancelamento. Nas demais falhas, a cópia de `draft` libera a ação de salvar e preserva os campos editados.

### 2. Coletar estado e efeitos em SwiftUI

Em `iosApp/iosApp/NewTripView.swift`, a view mantém o estado exibido em `@State` e coleta duas sequências em tarefas separadas.

```swift
.task {
    for await value in scope.newTripModel.state {
        state = value
    }
}
.task {
    for await effect in scope.newTripModel.effects {
        switch onEnum(of: effect) {
        case let .saved(value):
            onSaved(value.tripId)
        }
    }
}
```

1. Cada `.task` tem o ciclo de vida da view. O `for await` consome a ponte gerada pelo SKIE.
2. `state = value` atualiza os campos, erros e o estado de salvamento usados pelo corpo da view.
3. O coletor de efeitos tem uma única responsabilidade. Ele traduz um evento de apresentação em uma ação do roteador.
4. `onEnum(of: effect)` converte a interface selada em um enum Swift. O `switch` que trata `.saved` recebe o UUID tipado.
5. `onSaved(value.tripId)` registra a viagem criada e fecha o sheet. O roteador abre a rota selecionada quando o fechamento termina.

## Verificação

```sh
./gradlew :androidApp:assembleDebug :shared:compileKotlinIosArm64 :shared:iosSimulatorArm64Test
```

Os testes compartilhados verificam validação, preservação do rascunho, proteção contra gravação duplicada, busca por título e destino e atualização da lista após exclusão. Os testes de integração do repositório continuam cobrindo o fluxo com Room em memória. O aplicativo iOS é compilado pelo esquema `iosApp` no Xcode.

## Onde consultar na documentação oficial

| Documentação | Página ou seção | Termo de busca |
| --- | --- | --- |
| Android Developers | **Save and manage navigation state** | `rememberNavBackStack`, `rememberViewModelStoreNavEntryDecorator` |
| Android Developers | **Dialog Recipe** | `DialogSceneStrategy.dialog` |
| JetBrains Kotlin Multiplatform | **Multiplatform ViewModel** | `ViewModelStore`, `SwiftUI` |
| Touchlab SKIE | **Flows**, **Enums** e **Sealed Classes** | `AsyncSequence`, `allCases`, `onEnum(of:)` |
| Apple Developer Documentation | **Understanding the navigation stack** | `NavigationStack(path:)`, `navigationDestination(for:destination:)` |

## Desafio de entrevista técnica

**Pergunta.** Como faria um formulário MVI compartilhado sobreviver a uma recomposição sem repetir a navegação depois de salvar?

**Resposta modelo.** Eu manteria o rascunho em um `StateFlow` de um ViewModel com escopo de rota. Um coletor novo recebe o estado atual e redesenha o formulário. Depois que a gravação termina, um `Channel` envia um efeito com o ID da viagem ao coletor responsável pela navegação. Consumido o efeito, uma nova observação do estado continua capaz de redesenhar os campos sem disparar outro fechamento.
