# CotaPass

CotaPass é um app em desenvolvimento para quem faz compras no exterior e retorna ao Brasil. Ele reúne as viagens, os comprovantes e os valores em um só lugar para ajudar o viajante a acompanhar quanto da cota de bagagem já foi usado e estimar o imposto sobre um eventual excedente.

## Funcionalidades previstas

- **Minhas Viagens** organiza as compras por destino e período. Ao cadastrar uma viagem, o viajante informa a moeda das compras e se a entrada no Brasil será por via aérea ou terrestre.
- **Scanner de recibos** permite registrar uma compra com foto do comprovante, revisar os dados lidos pelo scanner e conferir os valores antes de salvar.
- **Detalhes da nota** reúne a imagem, o estabelecimento, o valor original, o valor convertido e a classificação entre compra que entra na cota e item de uso pessoal isento.
- **Resumo da cota** mostra quanto já foi usado, quanto resta e a estimativa de imposto sobre o excedente. O viajante poderá buscar e filtrar os recibos e exportar um extrato para consultar ao preparar a declaração.
- **Ajustes** reúne moeda de exibição, cotação de referência (PTAX), tema e alerta ao atingir 80% da cota. Também inclui um guia com orientações sobre bagagem, comprovantes e declaração.

## Estado do app

O CotaPass está em fase inicial. A persistência local de viagens e recibos e o repositório de viagens já estão implementados. As telas de cadastro e consulta de viagens são a próxima entrega. A publicação na App Store e no Google Play está planejada.

## Sobre o projeto

O CotaPass usa Kotlin Multiplatform para compartilhar a lógica e os dados. A interface é feita em Jetpack Compose no Android e SwiftUI no iOS. Os guias do [banco de dados](docs/02-room-kmp.md) e do [repositório de viagens](docs/03-trips-repository.md) mostram como a base foi construída.

## Direitos autorais

© 2026 Raellacerda. Todos os direitos reservados. O código é disponibilizado publicamente para consulta como portfólio. Consulte o [aviso de direitos autorais](LICENSE) para as condições de reutilização.
