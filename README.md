# CotaPass

CotaPass é um app em desenvolvimento para quem faz compras no exterior e retorna ao Brasil. Ele reúne as viagens, os comprovantes e os valores em um só lugar para ajudar o viajante a acompanhar quanto da cota de bagagem já foi usado e estimar o imposto sobre um eventual excedente.

## Minhas Viagens

Cadastre viagens por destino e período, busque por título ou destino, abra uma viagem e exclua registros. No cadastro, informe a moeda das compras e se a entrada no Brasil será por via aérea ou terrestre.

## Ajustes

Escolha o tema, a modalidade padrão de novas viagens e a moeda de exibição. A cotação manual em reais guarda o dia de referência. Você também pode informar uma taxa em euros por dólar e controlar o alerta de 80% da cota. Os ajustes ficam disponíveis offline.

## Adicionar Nota

Abra uma viagem, selecione uma foto do comprovante e revise estabelecimento, valores, data e classificação antes de salvar. Nesta fase, a leitura é simulada. A foto fica no armazenamento local do aplicativo.

## Minha viagem e resumo da cota

Veja quanto da cota foi usado, quanto resta e a estimativa de imposto de 50% sobre o excedente. O resumo separa as compras que entram na cota dos itens classificados como uso pessoal isento. Consulte os totais em dólares e o equivalente na moeda escolhida quando houver uma taxa configurada. Busque notas por estabelecimento, classificação ou moeda e salve filtros personalizados por palavra-chave ou valor mínimo em USD.

## Funcionalidades planejadas

- **Detalhes da nota** reúne a imagem, o estabelecimento, o valor original, o valor convertido e a classificação entre compra que entra na cota e item de uso pessoal isento.
- **Extrato para a e-DBV** permite exportar um resumo para consultar ao preparar a declaração.
- **Guia alfandegário** reúne orientações sobre bagagem, comprovantes e declaração.

## Estado do app

Minhas Viagens, Ajustes, Adicionar Nota e Resumo da Cota estão disponíveis nos builds de desenvolvimento para Android e iOS. A publicação na App Store e no Google Play está planejada.

## Sobre o projeto

O CotaPass usa Kotlin Multiplatform para compartilhar a lógica e os dados. A interface é feita em Jetpack Compose no Android e SwiftUI no iOS. Os guias do [banco de dados](docs/02-room-kmp.md), do [repositório de viagens](docs/03-trips-repository.md), das [telas de viagens](docs/04-minhas-viagens.md), dos [ajustes e da cotação manual](docs/05-ajustes-e-ptax.md), do [scanner de notas](docs/06-adicionar-nota-scanner.md) e do [resumo e filtros](docs/07-resumo-e-filtros.md) documentam a implementação.

## Direitos autorais

© 2026 Raellacerda. Todos os direitos reservados. O código é disponibilizado publicamente para consulta como portfólio. Consulte o [aviso de direitos autorais](LICENSE) para as condições de reutilização.
