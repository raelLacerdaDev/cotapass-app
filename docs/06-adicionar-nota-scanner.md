# Etapa 6 — Adicionar Nota e Scanner

Este guia registra o fluxo original com um scanner fake. A [integração pós-MVP](10-ocr-nativo.md) descreve o OCR nativo e a câmera usados atualmente.

## Arquitetura e conceitos KMP aplicados

Em **Minha viagem**, a lista observa as notas daquela viagem pelo Room. A ação **Adicionar nota** abre uma rota tipada com o ID da viagem e a moeda inicial. A interface nativa abre o seletor do sistema. O código compartilhado recebe uma cópia dos bytes da foto, preserva o rascunho durante a revisão e usa o ID da viagem na gravação. Android usa `PickVisualMedia`. iOS usa `PhotosPicker` e tenta importar uma representação de arquivo. Para itens que o seletor só entrega como `Data`, valida os bytes recebidos antes de passá-los ao código compartilhado. [Android Developers — Photo picker](https://developer.android.com/training/data-storage/shared/photopicker) · [Apple — Bringing Photos picker to your SwiftUI app](https://developer.apple.com/documentation/photokit/bringing-photos-picker-to-your-swiftui-app)

| Camada | Responsabilidade |
| --- | --- |
| `domain` | `Receipt` é imutável, `ReceiptRepository` controla o acesso às notas e `ReceiptScanner` define o contrato de leitura de imagem. |
| `data` | `FakeReceiptScanner` sugere dados fixos de demonstração. `RoomReceiptRepository` usa mappers explícitos entre `Receipt` e `ReceiptEntity`. |
| `ui` | O scanner MVI transita da seleção para leitura, revisão e gravação. A lista observa o `Flow` do Room. Foto, reclassificação e exclusão ficam em [Detalhes da nota](08-detalhe-declaracao-guia.md). |
| `core.platform` | `expect/actual` fornece o diretório privado de Android e iOS. O Okio lê e grava os arquivos, e um coordenador define quando eles podem ser removidos. |

O Koin associa `ReceiptScanner` à implementação fake. Ao selecionar a imagem, a interface indica que a leitura é simulada e oferece revisão de estabelecimento, valor, moeda, classificação e data. A nota usa o valor original em unidades mínimas. Para USD, esse mesmo valor é gravado como o equivalente em dólares. Para EUR, GBP, JPY ou BRL, o usuário informa o equivalente em USD. A PTAX da etapa anterior é uma referência USD/BRL e o scanner mantém a taxa cambial fora deste fluxo. O contrato de leitura dessa etapa é reutilizado pelas implementações nativas.

### Consistência entre Room e arquivos

- A foto é copiada para a área privada do aplicativo após a confirmação. A prévia é reduzida para exibição e o arquivo preserva os bytes importados, com limite de 12 MB. Android usa `filesDir/receipt-photos` e iOS usa `Application Support/receipt-photos`.
- A gravação começa em `.pending` e faz uma renomeação atômica no mesmo diretório. O Room guarda o nome relativo e recebe a nota depois que a foto está no lugar.
- O mesmo `Mutex` serializa as mutações de notas, a exclusão de viagens e a limpeza dentro do processo. A limpeza compara os nomes gerenciados com todos os caminhos ainda referenciados no Room. O código ignora outros nomes e nunca resolve caminhos absolutos ou com segmentos de diretório recebidos do banco.
- Se uma chave estrangeira ou inserção falhar, a foto recém-copiada fica sem referência e pode ser removida. Se uma exclusão falhar no banco, a referência preserva a foto. Se falhar no sistema de arquivos após o banco excluir a linha, a limpeza pode ser repetida na próxima consulta ou mutação.
- Ao reabrir a lista ou a viagem, o app também tenta limpar arquivos abandonados por uma interrupção anterior. Se a leitura do banco falhar, o app preserva os arquivos para uma verificação posterior. A cascata de viagens continua sendo executada pelo SQLite.

Room e o sistema de arquivos têm garantias próprias. A renomeação controla a publicação local do arquivo. O banco define quais imagens ainda estão em uso. A reconciliação cobre a diferença entre essas operações. [Android Developers — Room KMP, Convert transaction APIs](https://developer.android.com/kotlin/multiplatform/room)

## Análise de snippets linha a linha

### 1. Da seleção da foto à revisão MVI

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/receipts/ui/ReceiptScannerViewModel.kt`. Depois de validar o tamanho e copiar os bytes para o rascunho, o ViewModel publica o estado de leitura.

```kotlin
mutableState.value = reading
viewModelScope.launch {
    try {
        val suggestion = scanner.scan(selected, reading.currency)
        mutableState.value = reading.copy(
            phase = ScannerPhase.REVIEW,
            merchant = suggestion.merchantName,
            originalAmount = suggestion.originalAmountText,
        )
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        mutableState.value = reading.copy(
            phase = ScannerPhase.REVIEW,
            error = "A leitura da foto falhou. Preencha os campos manualmente.",
        )
    }
}
```

1. `mutableState.value = reading` publica a nova revisão da foto e bloqueia novos eventos de edição enquanto a leitura está em curso.
2. `viewModelScope.launch` vincula o trabalho ao ciclo de vida da rota do scanner.
3. `scanner.scan` chama o contrato injetado. A implementação fake sugere estabelecimento e valor, com ienes inteiros quando JPY está selecionado.
4. `reading.copy` muda para revisão e oferece valores editáveis. A classificação fica a cargo do usuário.
5. Relançar `CancellationException` mantém o cancelamento da corrotina. Outras falhas abrem a revisão manual com a foto preservada. Ao salvar, o scanner só envia o efeito `Saved` depois que o repositório retorna.

### 2. Compensar a falha da gravação

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/receipts/data/RoomReceiptRepository.kt`.

```kotlin
override suspend fun insert(receipt: Receipt, photo: ByteArray) {
    receipt.validateForWrite()
    photos.mutate {
        val key = storage.write(photo)
        dao.insert(receipt.copy(imagePath = key).toEntity())
    }
}
```

1. `validateForWrite()` valida o domínio antes de tocar no arquivo. Nova nota exige vínculo com viagem, estabelecimento e valores positivos.
2. `photos.mutate` adquire o mutex compartilhado e executa a operação junto com a tentativa de reconciliação. Uma vez iniciada, a seção protege a operação de um cancelamento da interface.
3. `storage.write` grava os bytes no arquivo intermediário, fecha o fluxo e publica o nome final. O nome é novo a cada gravação, inclusive quando o ID da nota entra em conflito.
4. `receipt.copy(imagePath = key).toEntity()` mantém o modelo imutável e entrega ao Room apenas o nome que o app gerencia. O SQLite aplica a chave estrangeira.
5. Ao sair da operação, `photos.mutate` consulta as referências antes de excluir órfãos. Um conflito de ID preserva o arquivo da nota anterior e permite remover a cópia que ficou sem referência.

## Verificação

```sh
./gradlew :androidApp:assembleDebug :shared:compileKotlinIosArm64 :shared:iosSimulatorArm64Test
```

Os testes compartilhados usam Room em memória e um diretório real temporário para verificar leitura e exclusão, falha de chave estrangeira, duplicidade, recuperação de arquivos abandonados e cascata de viagem. O teste MVI cobre os campos editáveis, o equivalente em USD, a classificação e a tentativa de gravação duplicada.

Uma foto sintética foi selecionada no Photo Picker do emulador Android e no PhotosPicker do simulador iOS. Nos dois aplicativos, a nota foi gravada, a foto foi aberta a partir do arquivo local e a nota foi excluída. No Android, a reabertura da foto foi verificada após reiniciar o aplicativo.

## Onde consultar na documentação oficial

| Documentação | Página ou seção | Termos de busca |
| --- | --- | --- |
| Android Developers | **Photo picker** | `PickVisualMedia`, `ImageOnly` |
| Apple Developer Documentation | **Bringing Photos picker to your SwiftUI app** | `PhotosPickerItem`, `loadTransferable`, `FileRepresentation` |
| Apple Developer Documentation | **CGImageSourceCreateThumbnailAtIndex(_:_:_:)** | `kCGImageSourceThumbnailMaxPixelSize`, transformação de orientação |
| JetBrains Kotlin Multiplatform | **Expected and actual declarations** | `expect`, `actual`, source sets |
| Android Developers | **Set up Room database for KMP** → **Convert transaction APIs** | transações Room, driver SQLite |
| Touchlab SKIE | **Flows** e **Sealed Classes** | `AsyncSequence`, `onEnum(of:)` |

## Desafio de entrevista técnica

**Pergunta.** Uma nota grava uma foto no disco e depois insere uma linha no Room. Como trataria uma interrupção do processo entre essas operações?

**Resposta modelo.** Eu publicaria a foto com um nome único e manteria o Room como fonte das referências válidas. Uma interrupção entre a renomeação e o insert deixa um arquivo órfão. Na próxima abertura, validaria os nomes gerenciados contra as referências do banco antes de apagar. Dentro do processo, colocaria gravação e reconciliação sob o mesmo mutex para a limpeza aguardar um insert em andamento. Se o banco estivesse indisponível, adiaria a exclusão dos arquivos.
