# Etapa 3 — Viagens com Room KMP

## Arquitetura e conceitos KMP aplicados

Em `commonMain`, a feature de Viagens define o modelo imutável `Trip` e o contrato `TripRepository`. A camada `data` liga esse contrato ao `TripDao` com `RoomTripRepository`. O módulo `tripsModule` registra a implementação no Koin pelo tipo da interface. Quando um futuro ViewModel pedir `TripRepository`, o Koin usará o DAO provido pelo `coreModule`.

| Decisão | Comportamento |
| --- | --- |
| Identidade criada no domínio | Um novo `Trip` recebe por padrão um UUID v4 da biblioteca padrão do Kotlin, convertido para `String`. O identificador existe antes de `insert` e permanece o mesmo em `copy()` e na leitura do Room. |
| Validação na escrita | `insert` e `update` exigem ID, título e destino preenchidos, moeda de três letras maiúsculas e fim no mesmo dia ou depois do início. O fim pode ser nulo. A validação da moeda é sintática. |
| Datas civis e schema v1 | O domínio e a entidade usam dias desde 1970-01-01. Os mappers mantêm essas datas, o ID e o código de moeda sem conversões intermediárias. |
| Dados já existentes | A leitura conserva o ID original e os dados existentes, inclusive um código antigo fora do formato. Uma atualização passa pela validação de escrita. |
| Retorno de escrita | `update` e `delete` retornam `true` quando afetam uma viagem e `false` quando o ID está ausente. Erros do banco são propagados ao chamador. |

O modelo de domínio e o enum de modalidade são Kotlin puro. O `when` exaustivo nos mappers permite ao compilador apontar o local a revisar quando surgir outra modalidade em um dos lados. O repositório mantém a ordem do DAO e transforma cada emissão. O Room continua responsável por consultar e invalidar a lista quando a tabela muda. [Kotlin — UUIDs](https://kotlinlang.org/docs/uuids.html) · [Android Developers — Write asynchronous DAO queries](https://developer.android.com/training/data-storage/room/async-queries)

## Análise de snippets linha a linha

### 1. Identidade e validação de uma viagem

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/trips/domain/Trip.kt`.

```kotlin
internal data class Trip(
    val title: String,
    val destination: String,
    val travelMode: TravelMode,
    val startsOnEpochDay: Long,
    val endsOnEpochDay: Long?,
    val baseCurrencyCode: String,
    val id: String = Uuid.random().toString(),
) {
    fun validateForWrite() {
        require(id.isNotBlank()) { "O identificador da viagem é obrigatório." }
        require(title.isNotBlank()) { "O título da viagem é obrigatório." }
        require(destination.isNotBlank()) { "O destino da viagem é obrigatório." }
        require(endsOnEpochDay == null || endsOnEpochDay >= startsOnEpochDay) {
            "O fim da viagem deve ocorrer no dia do início ou depois."
        }
        require(currencyCodePattern.matches(baseCurrencyCode)) {
            "A moeda base deve ter três letras maiúsculas, como USD."
        }
    }
}
```

1. `data class Trip` fornece igualdade por valor e `copy()`. As propriedades `val` mantêm cada instância imutável.
2. `startsOnEpochDay` e `endsOnEpochDay` representam datas civis comparáveis. O tipo anulável do fim representa uma viagem cujo término ainda está indefinido.
3. `id = Uuid.random().toString()` gera a identidade quando se omite o argumento. O mapper passa o ID salvo explicitamente. `copy()` usa o ID da instância de origem por padrão.
4. `validateForWrite()` explicita o momento da validação. O repositório pode observar viagens gravadas antes desta regra e ainda exigir dados válidos em uma nova escrita.
5. Os três primeiros `require` rejeitam valores vazios ou formados só por espaços. A próxima verificação aceita uma viagem que começa e termina no mesmo dia.
6. `currencyCodePattern.matches(...)` exige o formato completo `[A-Z]{3}`. Um `require` que falha lança `IllegalArgumentException` com a mensagem da regra.

### 2. Fluxo observável e operações no repositório

Arquivo `shared/src/commonMain/kotlin/com/cotapass/feature/trips/data/RoomTripRepository.kt`.

```kotlin
internal class RoomTripRepository(private val tripDao: TripDao) : TripRepository {
    override fun observeAll(): Flow<List<Trip>> =
        tripDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun insert(trip: Trip) {
        trip.validateForWrite()
        tripDao.insert(trip.toEntity())
    }

    override suspend fun update(trip: Trip): Boolean {
        trip.validateForWrite()
        return tripDao.update(trip.toEntity()) > 0
    }

    override suspend fun delete(id: String): Boolean = tripDao.deleteById(id) > 0
}
```

1. O construtor recebe `TripDao`. A classe pode usar o banco real ou um DAO fornecido pelo chamador de um teste.
2. `tripDao.observeAll()` expõe o fluxo do Room. O primeiro `map` transforma cada emissão, e o segundo converte cada elemento para `Trip` sem mudar sua posição na lista.
3. `insert` valida antes de mapear e suspender no DAO. A chave chega pronta ao Room, que aplica sua estratégia padrão de conflito para duplicatas.
4. `update` usa a mesma validação e traduz a contagem de linhas para o resultado do contrato. O ID da entidade determina a linha atualizada.
5. `deleteById` envia uma operação de exclusão por chave, com parâmetro vinculado pelo Room. A chave estrangeira do schema continua aplicando a exclusão em cascata aos recibos.

## Verificação com o banco real

O teste cria o `AppDatabase` em memória com `BundledSQLiteDriver`, resolve o repositório no Koin e mantém um coletor ativo durante a sequência lista vazia, inserção, atualização e exclusão. Cada emissão esperada é aguardada antes da próxima escrita. Outro teste valida as regras de escrita e a leitura de dados anteriores a essas regras. O banco em memória é criado e fechado em cada teste.

Executar no Mac com Xcode e um runtime de simulador iOS instalado.

```sh
./gradlew :shared:iosSimulatorArm64Test
```

## Onde consultar na documentação oficial

| Documentação | Página ou seção | Termos de busca |
| --- | --- | --- |
| Kotlin | **UUIDs** | `Uuid.random`, UUID v4 |
| Kotlin | **Asynchronous Flow** → **Intermediate flow operators** | `Flow.map` |
| Android Developers | **Write asynchronous DAO queries** → **Write observable queries** | `Flow`, Room invalidation |
| Android Developers | **Test and debug your database** → **Test your database** | `inMemoryDatabaseBuilder`, `BundledSQLiteDriver` |
| Koin | **Definitions** | `single`, `get()`, interface binding |

## Desafio de entrevista técnica

**Pergunta.** Por que uma leitura do repositório transforma `Flow<List<TripEntity>>` em `Flow<List<Trip>>`? Escreva a sequência esperada de um teste que cobre a atualização de uma viagem com um observador ativo.

**Resposta modelo.** A transformação mantém os detalhes do Room na camada de dados e publica o modelo de domínio sempre que o DAO emite. Eu abriria um Room em memória, iniciaria a coleta e aguardaria a lista inicial. Em seguida, inseriria a viagem e aguardaria a primeira leitura com o ID gerado. Atualizaria a viagem com o mesmo ID e verificaria a próxima emissão com os campos novos. Isso confirma que a escrita passa pelo DAO e que a invalidação dispara uma nova leitura para o coletor existente.
