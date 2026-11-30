# Build e execução do CotaPass

Execute os comandos na raiz do repositório. Abra o mesmo diretório no Android Studio e use o Gradle Wrapper versionado. O arquivo `gradle/gradle-daemon-jvm.properties` solicita um daemon com JDK 21 da Azul. A primeira sincronização pode baixar o JDK e as dependências. Os repositórios estão declarados em `settings.gradle.kts`.

## Android

1. No SDK Manager, instale a plataforma Android API 37 e as Platform Tools. O projeto compila com API 37 e declara Android API 24 como mínimo em `gradle/libs.versions.toml`.
2. Configure o SDK pelo Android Studio ou informe `sdk.dir` no seu `local.properties`. Esse arquivo fica fora do Git.
3. Compile a variante de desenvolvimento.

```sh
./gradlew :androidApp:assembleDebug
```

O APK fica em `androidApp/build/outputs/apk/debug/androidApp-debug.apk`. Para abrir, selecione o módulo `androidApp` no Android Studio, escolha um emulador com acesso a uma foto local ou um aparelho USB e execute o módulo. Em uma estação com vários dispositivos, especifique o serial ao usar o ADB.

```sh
adb devices -l
adb -s SERIAL install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

## iOS

Use macOS com Xcode e um runtime de iOS instalado. A Etapa 9 usa Xcode 27.0. O projeto declara iOS 18.2 como versão mínima do app. Abra `iosApp/iosApp.xcodeproj`, selecione o esquema `iosApp`, escolha um simulador e execute. A fase **Compile Kotlin Framework** roda `:shared:embedAndSignAppleFrameworkForXcode` para montar o framework `Shared` configurado para o destino do Xcode.

Para confirmar compilação para simulador pela linha de comando:

```sh
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -configuration Debug -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO build
```

Um alvo genérico confirma a compilação. Para executar o app, escolha um simulador específico. Em um iPhone físico, configure a equipe e a assinatura do target antes de instalar.

## Testes do módulo compartilhado

Em um Mac Apple Silicon, execute a suíte compartilhada no alvo do simulador e compile o alvo do iPhone.

```sh
./gradlew :shared:iosSimulatorArm64Test :shared:compileKotlinIosArm64
```

O Gradle escreve o relatório HTML em `shared/build/reports/tests/iosSimulatorArm64Test/index.html` e os XML em `shared/build/test-results/iosSimulatorArm64Test/`. A suíte cobre lógica compartilhada, Room em memória, arquivos temporários e DataStore. A validação das interfaces, dos seletores e do compartilhamento usa o aplicativo em execução. Consulte o [roteiro da Etapa 9](09-validacao-mvp.md).
