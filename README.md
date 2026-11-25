# CotaPass

Aplicativo de portfólio para organizar viagens, recibos e estimativas de cota alfandegária. A interface é implementada em Jetpack Compose no Android e SwiftUI no iOS.

## Estrutura

| Local | Responsabilidade |
| --- | --- |
| `androidApp` | Aplicativo Android, interface Compose e navegação com Navigation 3 |
| `iosApp` | Aplicativo Xcode, interface SwiftUI e navegação com `NavigationStack` |
| `shared/src/commonMain` | Domínio, dados, ViewModels e composição de dependências |
| `shared/src/androidMain`, `shared/src/iosMain` | Implementações com APIs de cada plataforma |

Os pacotes `feature.trips`, `feature.receipts` e `feature.settings` têm camadas `ui`, `domain` e `data`. Em `commonMain`, a camada `ui` contém lógica de apresentação e estado. As telas ficam nos aplicativos nativos.

Nesta etapa os aplicativos iniciam o Koin e exibem uma tela de abertura simples. O contêiner registra o DataStore Preferences com o caminho local fornecido pela plataforma. O build configura Room, KSP e SKIE.

## Compilação

- Android com SDK 37 e JDK 21 para o Gradle: `./gradlew :androidApp:assembleDebug`.
- iOS com Xcode no Mac: abra `iosApp/iosApp.xcodeproj` e execute o esquema `iosApp`. A fase de build chama `:shared:embedAndSignAppleFrameworkForXcode`.
- Framework iOS para simulador Apple Silicon: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`.
