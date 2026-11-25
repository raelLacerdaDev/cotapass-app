# Etapa 2 — Room KMP

## Arquitetura e conceitos KMP aplicados

O CotaPass declara entidades, consultas e contrato do banco em `shared/src/commonMain/kotlin/com/cotapass/core/database`. O Room KMP acessa o SQLite pela abstração `SQLiteDriver`. O `BundledSQLiteDriver` fornece um motor SQLite compilado e distribuído com o aplicativo em cada alvo. Isso permite executar o SQL no iOS e usar o mesmo motor no Android. A plataforma continua responsável pelo caminho do arquivo no seu sandbox. [Android Developers — Set up Room database for KMP](https://developer.android.com/kotlin/multiplatform/room)

O plugin KSP executa o processador do Room para `kspAndroid`, `kspIosArm64` e `kspIosSimulatorArm64`. A partir das entidades e consultas comuns, o processador valida o SQL e gera a implementação do banco, os DAOs e o `actual` do construtor para cada compilação. `@ConstructedBy` associa o banco a esse construtor. Em Kotlin/Native, ele permite que o builder instancie a implementação gerada por uma referência resolvida na compilação. O driver e o processador têm papéis distintos. O primeiro executa SQLite em tempo de execução e o segundo gera código Kotlin durante o build.

O módulo de cada plataforma registra um `AppDatabaseBuilderProvider`. O `coreModule` usa esse provider para registrar um `AppDatabase` e os seus dois DAOs como `single`. O Koin resolve essas dependências sob demanda, então cada DAO reutiliza o mesmo banco e o mesmo mecanismo de invalidação. No Android, o provider usa `applicationContext.getDatabasePath("cotapass.db")`. No iOS, usa o diretório `Documents` do app. O DataStore continua no grafo por meio de `includes(preferencesModule)`.

### Contrato de persistência

| Decisão | Implicação |
| --- | --- |
| IDs `String` atribuídos pelo chamador | A identidade existe antes da inserção. O `@Insert` usa a estratégia padrão `ABORT` para conflitos de chave. |
| Valores em `Long` | `originalAmountMinor` usa a menor unidade da moeda original, inclusive moedas sem casas decimais. `convertedAmountUsdCents` guarda o valor convertido em centavos de dólar. A conversão e o arredondamento pertencem à camada de domínio. |
| Datas civis em dias desde 1970-01-01 | O dia da viagem ou da compra independe do fuso horário e pode ser ordenado como inteiro. O fim da viagem e o caminho da imagem admitem valor nulo. |
| `TravelMode` e `ReceiptCategory` como enums | O Room converte os valores pelo nome da constante. Renomear uma constante persistida exige tratar os dados existentes numa migração. A categoria distingue compras na cota de itens de uso pessoal isento. |
| Chave estrangeira `receipts.tripId → trips.id` com `CASCADE` | SQLite rejeita recibos órfãos e exclui as linhas associadas quando a viagem é removida. Arquivos de imagem ficam no sistema de arquivos e têm ciclo de vida próprio. |
| Índice `(tripId, purchasedOnEpochDay, id)` | O prefixo `tripId` atende à busca por viagem e à chave estrangeira. Os campos seguintes atendem à ordenação da consulta dos recibos, com desempate estável pelo ID. |
| Consultas `Flow<List<…>>` | O Room consulta os dados na coleta e reexecuta a leitura quando a tabela observada é invalidada. `update` e `delete` retornam a quantidade de linhas afetadas pela operação do DAO. |

O schema exportado de versão 1 fica em `shared/schemas/com.cotapass.core.database.AppDatabase/1.json`. Ele é o ponto de partida para comparar alterações e criar migrações.

## Análise linha a linha

### 1. Construtor gerado e configuração compartilhada

Arquivo `shared/src/commonMain/kotlin/com/cotapass/core/database/AppDatabase.kt`.

```kotlin
@Database(entities = [TripEntity::class, ReceiptEntity::class], version = 1, exportSchema = true)
@ConstructedBy(AppDatabaseConstructor::class)
internal abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun receiptDao(): ReceiptDao
}

@Suppress("KotlinNoActualForExpect")
internal expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

internal fun getRoomDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
```

1. `@Database(...)` lista as duas tabelas, define a versão inicial e habilita o snapshot do schema.
2. `@ConstructedBy(...)` aponta para a fábrica que o Room implementará no processamento de símbolos.
3. `abstract class AppDatabase : RoomDatabase()` define o contrato compartilhado. As duas funções abstratas expõem os DAOs tipados que `AppDatabase_Impl` implementa.
4. `@Suppress("KotlinNoActualForExpect")` suprime a inspeção que procura o `actual` nos fontes antes de o KSP gerar código.
5. `expect object ... : RoomDatabaseConstructor<AppDatabase>` define um objeto esperado nos targets. `initialize()` é o ponto que a implementação gerada usa para construir `AppDatabase_Impl`.
6. `getRoomDatabase(builder: ...)` recebe o builder já configurado com a localização do arquivo. A assinatura comum mantém `Context` e Foundation nos respectivos source sets.
7. `.setDriver(BundledSQLiteDriver())` escolhe o motor SQLite empacotado nos dois sistemas.
8. `.setQueryCoroutineContext(Dispatchers.IO)` configura o contexto de execução das operações assíncronas do Room. O DAO pode oferecer funções suspensas e consultas observáveis com essa configuração comum.
9. `.build()` constrói o `AppDatabase` com essas opções. O Room abre a conexão SQLite quando ela é necessária para uma operação.

### 2. Builder no iOS

Arquivo `shared/src/iosMain/kotlin/com/cotapass/core/database/AppDatabaseBuilderProvider.ios.kt`.

```kotlin
internal actual class AppDatabaseBuilderProvider {
    @OptIn(ExperimentalForeignApi::class)
    actual fun create(): RoomDatabase.Builder<AppDatabase> {
        val documents = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
        val directoryPath = checkNotNull(documents?.path) {
            "Não foi possível obter o caminho do diretório Documents para o banco de dados."
        }
        return Room.databaseBuilder<AppDatabase>(name = "$directoryPath/$DATABASE_FILE_NAME")
    }
}
```

1. `actual class AppDatabaseBuilderProvider` fornece a implementação que os dois targets iOS usam a partir de `iosMain`.
2. `@OptIn(ExperimentalForeignApi::class)` sinaliza que o método usa a interoperabilidade do Kotlin/Native com APIs Objective-C do Foundation.
3. `actual fun create()` cumpre a assinatura comum e retorna um builder tipado.
4. `NSFileManager.defaultManager.URLForDirectory(...)` pede ao Foundation uma URL para um diretório conhecido no sandbox.
5. `directory = NSDocumentDirectory` seleciona `Documents`. `inDomain = NSUserDomainMask` restringe a busca ao domínio do usuário.
6. `appropriateForURL = null` dispensa uma URL de referência. `create = true` permite que o Foundation crie o diretório caso necessário. `error = null` dispensa o parâmetro de saída `NSError`.
7. `checkNotNull(documents?.path)` extrai o caminho de filesystem e interrompe a criação com uma mensagem específica se ele estiver indisponível.
8. `Room.databaseBuilder<AppDatabase>(name = "$directoryPath/$DATABASE_FILE_NAME")` usa o caminho absoluto para `cotapass.db`. Driver e contexto são aplicados depois em `getRoomDatabase`.

## Onde consultar na documentação oficial

As seções abaixo ficam em **Android Developers → Set up Room database for KMP**.

- **Set up dependencies** — busque `KSP` e `schemaDirectory`.
- **Define database classes** — busque `@Database`, `@ConstructedBy` e `RoomDatabaseConstructor`.
- **Create platform-specific database builders → Android** — busque `Context.getDatabasePath`.
- **Create platform-specific database builders → iOS** — busque `NSFileManager` e `NSDocumentDirectory`.
- **Instantiate the database → Select a SQLite driver** — busque `BundledSQLiteDriver` e `NativeSQLiteDriver`.
- **Instantiate the database → Set a coroutine context** — busque `setQueryCoroutineContext` e `Dispatchers.IO`.

## Desafio de entrevista técnica

**Pergunta.** As entidades e os DAOs compilam para Android, mas o simulador iOS acusa que `AppDatabaseConstructor` está sem implementação `actual`. Onde você investigaria e o que o `BundledSQLiteDriver` tem a ver com esse erro?

**Resposta modelo.** Eu verificaria se `@ConstructedBy` aponta para o objeto esperado e se `room-compiler` está registrado em `kspIosSimulatorArm64`. Depois confirmaria se a tarefa desse target gerou o `actual` e o `AppDatabase_Impl`. Dispositivo e simulador têm compilações separadas, então o sucesso em `iosArm64` só confirma a geração para dispositivo. O `BundledSQLiteDriver` fornece o motor SQLite quando o banco precisa abrir uma conexão em tempo de execução.
