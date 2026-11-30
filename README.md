# CotaPass

CotaPass é um app em desenvolvimento para quem faz compras no exterior e retorna ao Brasil. Ele reúne as viagens, os comprovantes e os valores em um só lugar para ajudar o viajante a acompanhar quanto da cota de bagagem já foi usado e estimar o imposto sobre um eventual excedente. A navegação principal reúne Viagens, Resumo e Ajustes. [Interface nativa](docs/12-interface-nativa.md)

## Minhas Viagens

Cadastre viagens por destino e período, busque por título ou destino, abra uma viagem e exclua registros. No cadastro, informe a moeda das compras e se a entrada no Brasil será por via aérea ou terrestre.

## Ajustes

Escolha o tema, a modalidade padrão de novas viagens e a moeda de exibição. Consulte a PTAX oficial USD/BRL do Banco Central, com data do boletim e última atualização. O app mantém o último fechamento salvo para uso offline e usa a cotação manual quando o cache está vazio. Você também pode informar uma taxa em euros por dólar e controlar o alerta de 80% da cota. [Como funciona a consulta](docs/11-ptax-oficial.md)

## Adicionar Nota

Abra uma viagem e fotografe o recibo ou selecione uma imagem da galeria. O OCR no dispositivo sugere o estabelecimento e o total. Revise valores, data e classificação antes de salvar. Se a leitura falhar, os campos continuam disponíveis para preenchimento manual. A foto fica no armazenamento local do aplicativo. [Como o OCR funciona](docs/10-ocr-nativo.md)

## Minha viagem e resumo da cota

Veja quanto da cota foi usado, quanto resta e a estimativa de imposto de 50% sobre o excedente. O resumo separa as compras que entram na cota dos itens classificados como uso pessoal isento. Consulte os totais em dólares e o equivalente na moeda escolhida quando houver uma taxa configurada. Busque notas por estabelecimento, classificação ou moeda e salve filtros personalizados por palavra-chave ou valor mínimo em USD.

## Detalhes da nota, guia e extrato

Abra uma nota para conferir o comprovante e os valores, simular o impacto de uma reclassificação, salvar a categoria ou excluir a nota. O resumo pode ser compartilhado como um arquivo de texto com todas as notas da viagem para consultar ao preparar a e-DBV. Em Ajustes, o Guia Alfandegário reúne orientações sobre bagagem, isenções, comprovantes e declaração com links da Receita Federal.

## Estado do app

O fluxo do MVP foi validado em builds de desenvolvimento no emulador Android e no simulador iOS. O [relatório da Etapa 9](docs/09-validacao-mvp.md) descreve o que foi testado e os pontos que ainda exigem aparelho físico. A publicação na App Store e no Google Play está planejada.

## Sobre o projeto

O CotaPass usa Kotlin Multiplatform para compartilhar a lógica e os dados. A interface é feita em Jetpack Compose no Android e SwiftUI no iOS. Os guias do [banco de dados](docs/02-room-kmp.md), do [repositório de viagens](docs/03-trips-repository.md), das [telas de viagens](docs/04-minhas-viagens.md), dos [ajustes e da cotação manual](docs/05-ajustes-e-ptax.md), do [scanner de notas](docs/06-adicionar-nota-scanner.md), do [resumo e filtros](docs/07-resumo-e-filtros.md) e dos [detalhes da nota, extrato e guia](docs/08-detalhe-declaracao-guia.md) documentam a implementação.

## Build local

O [guia de build](docs/build.md) reúne os pré-requisitos, os comandos para Android e iOS e a execução dos testes compartilhados.

## Direitos autorais

© 2026 Raellacerda. Todos os direitos reservados. O código é disponibilizado publicamente para consulta como portfólio. Consulte o [aviso de direitos autorais](LICENSE) para as condições de reutilização.
