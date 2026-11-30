# Pós-MVP — OCR nativo e câmera

## Arquitetura e conceitos KMP aplicados

O contrato suspenso `ReceiptScanner` permanece em `commonMain`. O módulo de cada plataforma registra sua implementação no Koin. O Android usa ML Kit Text Recognition com o modelo latino incluído no APK. O iOS chama o Vision por interoperabilidade do Kotlin/Native e usa reconhecimento com detecção automática de idioma. A seleção de imagem, a câmera e as permissões permanecem nas interfaces nativas. As duas implementações entregam texto ao mesmo interpretador Kotlin. [Google for Developers — Recognize text in images with ML Kit on Android](https://developers.google.com/ml-kit/vision/text-recognition/v2/android) · [Apple Developer — VNRecognizeTextRequest](https://developer.apple.com/documentation/vision/vnrecognizetextrequest)

O interpretador procura um nome plausível no início e um valor positivo com rótulo explícito de total. Subtotal, troco, valores incompatíveis com a moeda selecionada e totais conflitantes ficam fora da sugestão de valor. A revisão mantém estabelecimento, valor original, data, moeda e classificação editáveis. O equivalente em USD para outras moedas ainda é informado no formulário. Sem texto, com resultado parcial ou após uma falha, o formulário mantém a foto para preenchimento manual. Uma imagem que falha na importação mantém o rascunho anterior.

### Câmera e cancelamento

| Situação | Android | iOS |
| --- | --- | --- |
| Abertura | `TakePicture` abre a câmera do sistema. O CotaPass concede acesso a um URI temporário e a câmera do sistema administra o acesso ao hardware. | A ação verifica a disponibilidade e consulta `AVCaptureDevice.authorizationStatus`. O sistema pede autorização ao tocar em **Tirar foto** pela primeira vez. O motivo está em `NSCameraUsageDescription`. |
| Acesso indisponível | Se a captura não puder abrir, o app oferece a galeria. | Negação oferece os Ajustes do iOS e a galeria. Restrição ou hardware indisponível mantém a galeria acessível. |
| Cancelar a câmera ou a galeria | Preserva a foto e os campos anteriores. O arquivo de captura temporário é descartado. | Preserva a foto e os campos anteriores. A captura só entra no fluxo quando o usuário confirma a imagem. |
| Cancelar a leitura | O rascunho volta à revisão manual com a foto. ML Kit pode concluir internamente e libera seus recursos ao terminar. | O rascunho volta à revisão manual. A corrotina solicita cancelamento do `VNRequest`. |

O Android aceita a captura em um `FileProvider` restrito à pasta de câmera no cache. O iOS converte a captura em JPEG com o lado maior de até 2.400 pixels. A persistência definitiva continua no fluxo do Room e do armazenamento local. [Android Developers — ActivityResultContracts.TakePicture](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.TakePicture) · [Apple Developer — Requesting authorization to capture and save media](https://developer.apple.com/documentation/avfoundation/requesting-authorization-to-capture-and-save-media)

## Análise de snippets linha a linha

### 1. O resultado do motor pode chegar após cancelar

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/receipts/ui/ReceiptScannerViewModel.kt`.

| Trecho | O que acontece |
| --- | --- |
| `event == ReceiptScannerEvent.CancelReading && current.phase == ScannerPhase.READING` | O cancelamento só muda o estado durante a leitura. |
| `scanJob?.cancel()` | Cancela a corrotina que esperava o OCR. No Android, o listener nativo permanece responsável pelos recursos até o fim do trabalho. |
| `current.copy(phase = ScannerPhase.REVIEW, ...)` | Entra imediatamente na revisão manual com a foto selecionada e campos editáveis. |
| `scanner.scan(selected, reading.currency)` | Invoca a implementação da plataforma. A moeda escolhida limita a interpretação do valor. |
| `ensureActive()` | Impede que uma sugestão tardia substitua o que o usuário preencheu após cancelar. A mesma checagem protege a transição de falha. |
| `catch (error: CancellationException)` | Mantém a semântica de cancelamento quando a rota fecha ou o usuário abandona a leitura. |

### 2. Adaptar o resultado nativo do ML Kit à corrotina

Arquivo `shared/src/androidMain/kotlin/com/cotapass/feature/receipts/data/MlKitReceiptScanner.kt`.

| Trecho | O que acontece |
| --- | --- |
| `withContext(Dispatchers.Default)` | Move a decodificação e a interpretação para fora da thread de interface. A decodificação limita as dimensões e normaliza a orientação. |
| `suspendCancellableCoroutine` | Permite que o ViewModel espere um resultado baseado em callback e abandone a espera se for cancelado. |
| `TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)` | Usa o reconhecedor latino do ML Kit. A dependência é instalada junto com o aplicativo. |
| `recognizer.process(InputImage.fromBitmap(bitmap, 0))` | Entrega os pixels já orientados para reconhecimento. |
| `addOnCompleteListener` | Retoma a corrotina com o texto ou propaga a falha. |
| `recognizer.close()` e `bitmap.recycle()` no `finally` | Libera reconhecedor e bitmap depois da conclusão, inclusive se a tela já tiver cancelado a espera. |
| `suggestReceiptFields(text, currency)` | Interpreta as linhas com a mesma regra usada pelo Vision. |

## Onde consultar na documentação oficial

| Fonte | Seção e termos de busca |
| --- | --- |
| Google for Developers | **Recognize text in images with ML Kit on Android**, seções **Before you begin**, **Prepare the input image** e **Process the image**. Busque `InputImage`, modelo bundled e `TextRecognizer.close()`. |
| Android Developers | **ActivityResultContracts.TakePicture** e **Setting up file sharing**. Busque `FileProvider`, `ClipData` e permissões temporárias do URI. |
| Apple Developer | **Requesting authorization to capture and save media**, seções **Configure access alerts** e **Request authorization for media capture**. Busque `NSCameraUsageDescription` e `AVCaptureDevice.requestAccess`. |
| Apple Developer | **VNRecognizeTextRequest**, **VNImageRequestHandler** e **VNRequest.cancel()**. Busque `automaticallyDetectsLanguage`, `performRequests` e `topCandidates`. |
| Kotlin Coroutines API | **suspendCancellableCoroutine**, seção **Prompt cancellation guarantee**. Busque `ensureActive` e `invokeOnCancellation`. |

## Desafio de entrevista técnica

**Pergunta.** O usuário cancela o OCR e começa a preencher o formulário manualmente. O motor Android termina pouco depois. Como preservar o rascunho e liberar os recursos?

**Resposta modelo.** Eu cancelaria a corrotina de espera e publicaria a revisão manual imediatamente. O callback nativo permaneceria encarregado de liberar o reconhecedor e a imagem quando o processamento terminasse. Antes de publicar qualquer sugestão, o ViewModel verificaria se a corrotina ainda está ativa. Assim o resultado tardio não sobrescreve o formulário.

## Roteiro de verificação

- Importe um recibo legível com estabelecimento `COTA MARKET`, subtotal de US$ 35,00, imposto de US$ 7,81 e total de US$ 42,81. Confira que a sugestão usa o total e revise os campos antes de salvar.
- Importe uma imagem sem texto. Confira a foto e preencha estabelecimento e valor manualmente antes de salvar.
- Abra a câmera durante a revisão e cancele. Confira que os campos e a foto anterior foram preservados. Em outra sessão, confirme a captura e revise o resultado.
- Em um iPhone físico, negue o primeiro pedido, verifique o acesso à galeria, depois habilite a câmera pelos Ajustes do iOS e repita a captura.
- Quando uma imagem demorar a ser lida, use **Cancelar leitura** e confira que a foto continua disponível para preencher os dados.

```sh
./gradlew :androidApp:assembleDebug :shared:iosSimulatorArm64Test :shared:compileKotlinIosArm64
```

A suíte KMP passou com **24 testes**. Os novos casos cobrem reconhecimento parcial, falha com gravação manual, cancelamento com resposta tardia e interpretação de valores com diferentes separadores.

- **Android.** Em modo avião e sem rede padrão, o ML Kit reconheceu e gravou o recibo de US$ 42,81. Uma imagem vazia abriu a revisão manual. A câmera virtual confirmou a importação e a remoção do arquivo temporário. Cancelar a câmera durante a revisão preservou os dados da nota.
- **iOS.** O Vision reconheceu e gravou o mesmo recibo no simulador. Uma imagem vazia manteve a foto e abriu a revisão manual. O teste de câmera verificou a abertura e o cancelamento da interface nativa. Outra execução negou a permissão no alerta do sistema e conferiu o acesso à galeria e ao atalho dos Ajustes.
- **Aparelhos físicos.** A confirmação de uma foto da câmera em um iPhone físico e o reconhecimento em condições reais de iluminação ficam para a rodada pré-publicação.
